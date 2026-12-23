package com.yaconnect.app.transport

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.yaconnect.app.server.CloudServerRelay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Fichier : InternetGcmTransport.kt - Module de transport complémentaire par Données Internet et GCM / Cloud Messaging.
 *
 * Fonctionnalité : Permet d'envoyer les messages via le réseau Internet / GCM Cloud lorsque la 4G/5G ou le Wi-Fi Internet est actif,
 * en complément du réseau Mesh autonome sans Internet.
 */
class InternetGcmTransport(
    context: Context
) : Transport {
    companion object {
        private const val TAG = "YAConnect_BLE"
    }

    override val type = TransportType.WIFI_DIRECT

    override val maxPayloadSizeBytes: Long = 100 * 1024 * 1024L

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    val cloudServerRelay = CloudServerRelay(context)

    private val _isAvailable = MutableStateFlow(checkInternetAvailable())
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(checkInternetAvailable())
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<DataPayload>()
    override val incomingPayloads: SharedFlow<DataPayload> = _incomingPayloads.asSharedFlow()

    private fun checkInternetAvailable(): Boolean {
        val cm = connectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override suspend fun start() {
        val available = checkInternetAvailable()
        _isAvailable.value = available
        _isConnected.value = available
        Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Démarrage du transport Internet. Disponible : $available")
    }

    override suspend fun stop() {
        _isConnected.value = false
        cloudServerRelay.stopEmbeddedServer()
    }

    override fun canHandle(payload: DataPayload): Boolean {
        return checkInternetAvailable()
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        val hasInternet = checkInternetAvailable()
        _isAvailable.value = hasInternet
        _isConnected.value = hasInternet

        Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Tentative d'envoi du payload ${payload.id} par Internet (4G/5G/Wi-Fi). Actif: $hasInternet")

        if (!hasInternet) {
            Log.w(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Réseau Internet indisponible. Fallback sur le réseau Mesh local P2P...")
            return TransportResult.Rejected("Option Données Internet / GCM indisponible (Pas de connexion Internet). Le réseau Mesh autonome prend le relais.")
        }

        val payloadJson = JSONObject()
            .put("id", payload.id)
            .put("author", payload.author)
            .put("timestamp", payload.timestamp)
            .put("ttl", payload.ttl)
            .toString()

        val postedSuccess = cloudServerRelay.postPayloadToCloudServer(payloadJson)
        return if (postedSuccess) {
            Log.d(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Payload ${payload.id} transmis avec succès au serveur Cloud Internet & GCM ☁️")
            TransportResult.SuccessWithWarning("Message transmis via l'option Données Internet & GCM Cloud ☁️.")
        } else {
            Log.e(TAG, "[ÉTAPE 4 INTERNET & CLOUD] Échec de transmission du payload vers le serveur Cloud")
            TransportResult.Rejected("Erreur de transmission vers le serveur Cloud Internet.")
        }
    }
}
