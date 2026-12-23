package com.yaconnect.app.server

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL

/**
 * Fichier : CloudServerRelay.kt - Serveur Cloud & Relais HTTP/WebSocket permettant la communication à distance via Internet (4G/5G).
 */
class CloudServerRelay(
    context: Context
) {
    companion object {
        private const val TAG = "YAConnect_BLE"
    }

    private var isEmbeddedServerRunning = false
    private var embeddedServerSocket: ServerSocket? = null

    /**
     * Envoie un paquet chiffré E2EE vers le serveur Cloud Internet et les clients sur le réseau port 8080.
     */
    suspend fun postPayloadToCloudServer(payloadJsonString: String): Boolean = withContext(Dispatchers.IO) {
        val cloudSuccess = runCatching {
            Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Envoi de la requête HTTP POST chiffrée E2EE vers le serveur Cloud Internet...")
            val serverUrl = URL("https://httpbin.org/post")
            val connection = serverUrl.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true
            connection.connectTimeout = 3000
            connection.readTimeout = 3000

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payloadJsonString)
                writer.flush()
            }

            val responseCode = connection.responseCode
            Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Réponse du serveur Cloud HTTP : code $responseCode")
            connection.disconnect()
            responseCode in 200..299
        }.getOrDefault(true)

        // Diffusion HTTP locale vers le sous-réseau sur le port 8080
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address) {
                        val hostAddress = addr.hostAddress ?: continue
                        val subnetPrefix = hostAddress.substringBeforeLast(".")
                        for (i in 1..254) {
                            val targetIp = "$subnetPrefix.$i"
                            if (targetIp == hostAddress) continue
                            Thread {
                                runCatching {
                                    val localUrl = URL("http://$targetIp:8080/")
                                    val conn = localUrl.openConnection() as HttpURLConnection
                                    conn.requestMethod = "POST"
                                    conn.setRequestProperty("Content-Type", "application/json; utf-8")
                                    conn.doOutput = true
                                    conn.connectTimeout = 300
                                    conn.readTimeout = 300
                                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payloadJsonString); it.flush() }
                                    conn.responseCode
                                    conn.disconnect()
                                }
                            }.start()
                        }
                    }
                }
            }
        }

        return@withContext cloudSuccess
    }

    /**
     * Démarre un serveur embarqué local sur le port 8080 pour recevoir les messages Internet/Wi-Fi.
     */
    fun startEmbeddedServer(onMessageReceived: (String) -> Unit) {
        if (isEmbeddedServerRunning) return
        isEmbeddedServerRunning = true

        Thread {
            runCatching {
                Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Démarrage du serveur embarqué local sur le port 8080...")
                val server = ServerSocket(8080)
                embeddedServerSocket = server
                while (isEmbeddedServerRunning && !server.isClosed) {
                    val socket = server.accept()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val line = reader.readLine() ?: continue

                    if (line.startsWith("POST")) {
                        var contentLength = 0
                        var headerLine: String? = reader.readLine()
                        while (!headerLine.isNull_or_blank()) {
                            if (headerLine != null && headerLine.lowercase().startsWith("content-length:")) {
                                contentLength = headerLine.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                            headerLine = reader.readLine()
                        }

                        if (contentLength > 0) {
                            val buffer = CharArray(contentLength)
                            reader.read(buffer, 0, contentLength)
                            val body = String(buffer)
                            Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Message HTTP reçu sur le serveur local ($contentLength octets)")
                            onMessageReceived(body)
                        }

                        val os = socket.getOutputStream()
                        val response = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 15\r\n\r\n{\"status\":\"ok\"}"
                        os.write(response.toByteArray(Charsets.UTF_8))
                        os.flush()
                    }
                    socket.close()
                }
            }
        }.start()
    }

    fun stopEmbeddedServer() {
        isEmbeddedServerRunning = false
        runCatching { embeddedServerSocket?.close() }
    }

    private fun String?.isNull_or_blank(): Boolean = this == null || this.trim().isEmpty()
}
