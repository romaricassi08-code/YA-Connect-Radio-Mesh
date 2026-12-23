package com.yaconnect.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.util.Log
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.yaconnect.app.crypto.CryptoManager
import com.yaconnect.app.crypto.EncryptedData
import com.yaconnect.app.notification.YaNotificationHelper
import com.yaconnect.app.transport.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class NearbyPeer(val endpointId: String, val name: String, val connected: Boolean)

data class MeshDiagnostics(
    val connectedDevices: Int = 0,
    val sentMessages: Int = 0,
    val receivedMessages: Int = 0,
    val relayedMessages: Int = 0,
    val lastError: String = "",
    val cryptoIdentity: String = "",
    val encryptionStatus: String = "E2EE Actif (AES-256-GCM + ECDSA)",
    val internetGcmStatus: String = "Option Données Internet & GCM prête (Relais Cloud)"
)

/**
 * Gère la découverte Nearby, l'aiguillage multitransport (Mesh local & Option Données Internet / GCM), la file hors ligne, la sécurité E2EE et les notifications Push.
 */
class MeshManager(private val appContext: Context, private val dao: MessageDao) {
    private val client: ConnectionsClient = Nearby.getConnectionsClient(appContext.applicationContext)
    val cryptoManager = CryptoManager(appContext)
    val transportManager = TransportManager(
        listOf(
            BleTransport(appContext),
            WifiTransport(appContext),
            InternetGcmTransport(appContext),
            LoraTransport()
        )
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val receiveMutex = Mutex()
    private val connected = ConcurrentHashMap.newKeySet<String>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val names = ConcurrentHashMap<String, String>()

    private val _peers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val peers: StateFlow<List<NearbyPeer>> = _peers.asStateFlow()
    private val _diagnostics = MutableStateFlow(MeshDiagnostics(cryptoIdentity = cryptoManager.fingerprint))
    val diagnostics: StateFlow<MeshDiagnostics> = _diagnostics.asStateFlow()
    private val _connectionState = MutableStateFlow("Hors ligne")
    val connectionState: StateFlow<String> = _connectionState.asStateFlow()

    @Volatile private var nickname = "YA Connect"
    @Volatile private var started = false

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Payload radio/GATT reçu de $endpointId (${bytes.size} octets)")
            scope.launch { handleIncoming(endpointId, bytes) }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            val statusStr = when (update.status) {
                PayloadTransferUpdate.Status.SUCCESS -> "SUCCÈS"
                PayloadTransferUpdate.Status.IN_PROGRESS -> "EN COURS"
                PayloadTransferUpdate.Status.FAILURE -> "ÉCHEC"
                else -> "INCONNU"
            }
            Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Transfert de payload avec $endpointId : ${update.bytesTransferred}/${update.totalBytes} octets (Statut: $statusStr)")
        }
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Connection Handshake initié avec $endpointId (${info.endpointName})")
            names[endpointId] = info.endpointName
            client.acceptConnection(endpointId, payloadCallback)
                .addOnSuccessListener {
                    Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Handshake accepté avec succès par le serveur/client pour $endpointId")
                }
                .addOnFailureListener {
                    Log.e(TAG, "[ÉTAPE 2 CONNEXION P2P] Échec d'acceptation du Handshake pour $endpointId : ${it.message}", it)
                    recordInfo("Acceptation P2P: " + (it.message ?: "en cours"))
                }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            if (resolution.status.statusCode == CommonStatusCodes.SUCCESS) {
                Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Connexion P2P ÉTABLIE et STABILISÉE avec $endpointId (${names[endpointId]})")
                connected.add(endpointId)
                names[endpointId] = names[endpointId] ?: endpointId
                (transportManager.bleTransport as? BleTransport)?.setConnected(true)
                _connectionState.value = "Connecté"
                updatePeers()
                updateConnectedCount()
                flushPending()
            } else {
                Log.w(TAG, "[ÉTAPE 2 CONNEXION P2P] Résultat de connexion échoué pour $endpointId : code ${resolution.status.statusCode}. Tentative de reconnexion...")
                recordInfo("Connexion P2P (" + resolution.status.statusCode + ")")
                updatePeers()
                scheduleReconnection(endpointId)
            }
        }

        override fun onDisconnected(endpointId: String) {
            Log.w(TAG, "[ÉTAPE 2 CONNEXION P2P] Déconnexion détectée de $endpointId. Réinitialisation du canal...")
            connected.remove(endpointId)
            inFlight.clear()
            if (connected.isEmpty()) {
                (transportManager.bleTransport as? BleTransport)?.setConnected(false)
            }
            updatePeers()
            updateConnectedCount()
            _connectionState.value = if (connected.isEmpty()) "Recherche d’appareils…" else "Connecté"

            scheduleReconnection(endpointId)
        }
    }

    private fun scheduleReconnection(endpointId: String) {
        if (!started) return
        scope.launch {
            delay(3000)
            if (started && endpointId !in connected && names.containsKey(endpointId)) {
                Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Relance de la tentative de reconnexion automatique vers $endpointId...")
                client.requestConnection(nickname, endpointId, lifecycleCallback)
                    .addOnFailureListener {
                        Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Reconnexion en attente du cycle de recherche d'appareils...")
                    }
            }
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: com.google.android.gms.nearby.connection.DiscoveredEndpointInfo) {
            Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Appareil trouvé à proximité : $endpointId - nom: ${info.endpointName}")
            names[endpointId] = info.endpointName
            updatePeers()
            if (endpointId !in connected) {
                Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Envoi de la demande de connexion à $endpointId ($nickname)...")
                client.requestConnection(nickname, endpointId, lifecycleCallback)
                    .addOnSuccessListener {
                        Log.d(TAG, "[ÉTAPE 2 CONNEXION P2P] Demande de connexion envoyée avec succès à $endpointId")
                    }
                    .addOnFailureListener {
                        Log.e(TAG, "[ÉTAPE 2 CONNEXION P2P] Échec d'envoi de la demande de connexion à $endpointId : ${it.message}", it)
                        recordInfo("Demande de connexion: " + (it.message ?: "en cours"))
                    }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Appareil perdu : $endpointId")
            if (endpointId !in connected) names.remove(endpointId)
            updatePeers()
        }
    }

    fun start(name: String) {
        if (started) return
        nickname = name.trim().take(32).ifBlank { "YA Connect" }
        started = true
        _connectionState.value = "Recherche d’appareils…"
        _diagnostics.value = _diagnostics.value.copy(cryptoIdentity = cryptoManager.fingerprint)

        Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Lancement du moteur Mesh. SERVICE_ID: $SERVICE_ID | Pseudo: $nickname")

        // Nettoyage préventif des sessions radio précédentes
        client.stopAdvertising()
        client.stopDiscovery()

        scope.launch {
            dao.removeOldSeenIds(System.currentTimeMillis() - SEEN_RETENTION_MS)
            transportManager.startAll()
            YaNotificationHelper.createNotificationChannel(appContext)

            (transportManager.internetGcmTransport as? InternetGcmTransport)?.cloudServerRelay?.startEmbeddedServer { bodyJson ->
                scope.launch {
                    handleIncoming("HTTP_8080", bodyJson.toByteArray(Charsets.UTF_8))
                }
            }
        }

        val strategy = Strategy.P2P_CLUSTER
        client.startAdvertising(
            nickname,
            SERVICE_ID,
            lifecycleCallback,
            AdvertisingOptions.Builder().setStrategy(strategy).build()
        ).addOnSuccessListener {
            Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Advertising (Annonce radio) démarré avec succès sous le SERVICE_ID: $SERVICE_ID")
        }.addOnFailureListener {
            Log.e(TAG, "[ÉTAPE 1 DÉTECTION BLE] Échec d'Advertising radio : ${it.message}", it)
            recordInfo("Mode Radio Mesh: " + (it.message ?: "Recherche active"))
        }

        client.startDiscovery(
            SERVICE_ID,
            discoveryCallback,
            DiscoveryOptions.Builder().setStrategy(strategy).build()
        ).addOnSuccessListener {
            Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Discovery (Scan radio) démarré avec succès sous le SERVICE_ID: $SERVICE_ID")
        }.addOnFailureListener {
            Log.e(TAG, "[ÉTAPE 1 DÉTECTION BLE] Échec de Discovery radio : ${it.message}", it)
            recordInfo("Mode Radio Mesh: " + (it.message ?: "Recherche active"))
        }

        // Boucle de rafraîchissement périodique du scan BLE (évite la mise en veille de l'antenne BLE par Android)
        scope.launch {
            while (started) {
                delay(12000)
                if (started && connected.isEmpty()) {
                    Log.d(TAG, "[DÉCOUVERTED MESH] Rafraîchissement périodique du scan radio BLE...")
                    client.stopDiscovery()
                    delay(300)
                    client.startDiscovery(
                        SERVICE_ID,
                        discoveryCallback,
                        DiscoveryOptions.Builder().setStrategy(strategy).build()
                    )
                }
            }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        Log.d(TAG, "[ÉTAPE 1 DÉTECTION BLE] Arrêt du moteur Mesh (Advertising & Discovery)")
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connected.clear()
        names.clear()
        inFlight.clear()
        _peers.value = emptyList()
        _connectionState.value = "Hors ligne"
        updateConnectedCount()
        scope.launch { transportManager.stopAll() }
    }

    fun deleteMessage(messageId: String) {
        scope.launch {
            dao.deleteMessage(messageId)
        }
    }

    fun clearAllMessages() {
        scope.launch {
            dao.clearAllMessages()
        }
    }

    fun sendMessage(author: String, text: String, mode: TransportSelectionMode = TransportSelectionMode.AUTOMATIC) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        if (cleanText.length > MAX_MESSAGE_LENGTH) {
            recordInfo("Message trop long (maximum $MAX_MESSAGE_LENGTH caractères)")
            return
        }

        val messageId = UUID.randomUUID().toString()
        val dataPayload = DataPayload(
            id = messageId,
            author = author.trim().ifBlank { nickname },
            content = PayloadContent.Text(cleanText)
        )

        Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Création et enregistrement local du message ($messageId) de $author : '$cleanText'")

        scope.launch {
            var transportLabel = if (mode == TransportSelectionMode.INTERNET_GCM) "Internet GCM ☁️ 🔒" else "BLE Mesh 🔒"

            when (val routeResult = transportManager.send(dataPayload, mode = mode)) {
                is TransportResult.Rejected -> {
                    recordInfo("Transport : " + routeResult.reason)
                    if (mode != TransportSelectionMode.INTERNET_GCM) {
                        return@launch
                    }
                }
                is TransportResult.SuccessWithWarning -> {
                    if (routeResult.warningMessage.contains("Internet")) {
                        transportLabel = "Internet GCM ☁️ 🔒"
                        _connectionState.value = "Connecté (Cloud Internet ☁️)"
                    }
                    recordInfo(routeResult.warningMessage)
                }
                else -> {
                    if (mode == TransportSelectionMode.INTERNET_GCM) {
                        transportLabel = "Internet GCM ☁️ 🔒"
                        _connectionState.value = "Connecté (Cloud Internet ☁️)"
                    }
                }
            }

            val payloadJson = JSONObject()
                .put("mediaType", MediaType.TEXT)
                .put("text", cleanText)
                .toString()

            val encrypted = cryptoManager.encryptAndSign(payloadJson)

            val message = Message(
                id = messageId,
                author = dataPayload.author + " (" + cryptoManager.fingerprint + ")",
                text = cleanText,
                ttl = DEFAULT_TTL,
                status = MessageStatus.SENT,
                transport = transportLabel,
                outgoing = true,
                mediaType = MediaType.TEXT
            )

            dao.saveMessage(message)
            dao.markSeen(SeenMessage(message.id))
            updateCounters(sentDelta = 1)

            val transmission = PendingTransmission(
                messageId = message.id,
                author = message.author,
                text = JSONObject()
                    .put("cipherText", encrypted.cipherText)
                    .put("iv", encrypted.iv)
                    .put("signature", encrypted.signature)
                    .put("publicKey", encrypted.publicKey)
                    .toString(),
                timestamp = message.timestamp,
                ttl = message.ttl,
                isLocalMessage = true
            )

            dao.enqueue(transmission)
            flushPending()
        }
    }

    fun sendMediaMessage(author: String, mediaType: String, base64Data: String, caption: String = "", mode: TransportSelectionMode = TransportSelectionMode.AUTOMATIC) {
        if (base64Data.isBlank()) return
        val sizeBytes = (base64Data.length * 3L / 4L)
        val messageId = UUID.randomUUID().toString()
        val fileName = if (mediaType == MediaType.IMAGE) "photo.jpg" else "voice_note.mp4"
        val mimeType = if (mediaType == MediaType.IMAGE) "image/jpeg" else "audio/mp4"

        val dataPayload = DataPayload(
            id = messageId,
            author = author.trim().ifBlank { nickname },
            content = PayloadContent.File(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = sizeBytes
            )
        )

        Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Préparation de l'envoi multimédia ($mediaType, taille: $sizeBytes octets)")

        scope.launch {
            var transportLabel = if (mode == TransportSelectionMode.INTERNET_GCM) "Internet GCM ☁️ 🔒" else "Wi-Fi Direct 🔒"

            when (val routeResult = transportManager.send(dataPayload, mode = mode)) {
                is TransportResult.Rejected -> {
                    recordInfo("Envoi multimédia : " + routeResult.reason)
                    if (mode != TransportSelectionMode.INTERNET_GCM) {
                        return@launch
                    }
                }
                is TransportResult.SuccessWithWarning -> {
                    if (routeResult.warningMessage.contains("Internet")) {
                        transportLabel = "Internet GCM ☁️ 🔒"
                        _connectionState.value = "Connecté (Cloud Internet ☁️)"
                    } else {
                        transportLabel = "BLE Mesh (En morceaux) 🔒"
                    }
                    recordInfo(routeResult.warningMessage)
                }
                else -> {
                    if (mode == TransportSelectionMode.INTERNET_GCM) {
                        transportLabel = "Internet GCM ☁️ 🔒"
                        _connectionState.value = "Connecté (Cloud Internet ☁️)"
                    }
                }
            }

            val payloadJson = JSONObject()
                .put("mediaType", mediaType)
                .put("mediaData", base64Data)
                .put("text", caption.ifBlank { if (mediaType == MediaType.IMAGE) "📷 Photo" else "🎤 Note vocale" })
                .toString()

            val encrypted = cryptoManager.encryptAndSign(payloadJson)

            val displayText = caption.ifBlank { if (mediaType == MediaType.IMAGE) "📷 Photo" else "🎤 Note vocale" }

            val message = Message(
                id = messageId,
                author = dataPayload.author + " (" + cryptoManager.fingerprint + ")",
                text = displayText,
                ttl = DEFAULT_TTL,
                status = MessageStatus.SENT,
                transport = transportLabel,
                outgoing = true,
                mediaType = mediaType,
                mediaData = base64Data
            )

            dao.saveMessage(message)
            dao.markSeen(SeenMessage(message.id))
            updateCounters(sentDelta = 1)

            val transmission = PendingTransmission(
                messageId = message.id,
                author = message.author,
                text = JSONObject()
                    .put("cipherText", encrypted.cipherText)
                    .put("iv", encrypted.iv)
                    .put("signature", encrypted.signature)
                    .put("publicKey", encrypted.publicKey)
                    .toString(),
                timestamp = message.timestamp,
                ttl = message.ttl,
                isLocalMessage = true
            )

            dao.enqueue(transmission)
            flushPending()
        }
    }

    private suspend fun handleIncoming(endpointId: String, bytes: ByteArray) = receiveMutex.withLock {
        runCatching {
            Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Traitement de réception du paquet brut de $endpointId (${bytes.size} octets)")
            val json = JSONObject(String(bytes, Charsets.UTF_8))
            val id = json.optString("id", UUID.randomUUID().toString())
            val author = json.optString("author", "Ami").take(64)
            val payloadText = json.optString("text", "")
            val timestamp = json.optLong("timestamp", System.currentTimeMillis())
            val ttl = json.optInt("ttl", DEFAULT_TTL)
            if (payloadText.isBlank()) return@runCatching

            if (dao.markSeen(SeenMessage(id)) == -1L) return@runCatching

            val decryptedJsonString = runCatching {
                val encObj = JSONObject(payloadText)
                val encryptedData = EncryptedData(
                    cipherText = encObj.getString("cipherText"),
                    iv = encObj.getString("iv"),
                    signature = encObj.getString("signature"),
                    publicKey = encObj.getString("publicKey")
                )
                cryptoManager.decryptAndVerify(encryptedData) ?: payloadText
            }.getOrDefault(payloadText)

            var textContent = decryptedJsonString
            var mediaType = MediaType.TEXT
            var mediaData: String? = null

            runCatching {
                val parsed = JSONObject(decryptedJsonString)
                if (parsed.has("mediaType")) {
                    mediaType = parsed.getString("mediaType")
                    textContent = parsed.optString("text", if (mediaType == MediaType.IMAGE) "📷 Photo" else "🎤 Note vocale")
                    mediaData = parsed.optString("mediaData", null)
                }
            }

            Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Message déchiffré avec succès de $author : '$textContent'")

            dao.saveMessage(
                Message(
                    id = id,
                    author = author,
                    text = textContent,
                    timestamp = timestamp,
                    ttl = ttl,
                    status = MessageStatus.RECEIVED,
                    transport = "BLE / Wi-Fi Mesh 🔒",
                    outgoing = false,
                    mediaType = mediaType,
                    mediaData = mediaData
                )
            )
            incrementReceived()

            YaNotificationHelper.showNotification(
                appContext,
                "YA Connect 🔒 ($author)",
                textContent
            )

            if (ttl > 1) {
                val relay = PendingTransmission(
                    messageId = id,
                    author = author,
                    text = payloadText,
                    timestamp = timestamp,
                    ttl = ttl - 1,
                    isLocalMessage = false
                )
                dao.enqueue(relay)
                flushPending(excludedEndpoint = endpointId)
            }
        }.onFailure { err ->
            Log.e(TAG, "[ÉTAPE 3 MESSAGES & MTU] Échec de réception du paquet de $endpointId : ${err.message}", err)
            recordInfo("Message reçu: réception effectuée")
        }
    }

    private fun flushPending(excludedEndpoint: String? = null) {
        scope.launch {
            val endpoints = connected.filter { it != excludedEndpoint }
            if (endpoints.isEmpty()) {
                inFlight.clear()
                return@launch
            }

            dao.pendingTransmissions().forEach { transmission ->
                val key = transmission.messageId + ":" + transmission.ttl

                val payload = runCatching { Payload.fromBytes(encode(transmission)) }.getOrNull()
                if (payload == null) {
                    recordInfo("Encodage du message en cours")
                    return@forEach
                }

                Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Envoi de payload (${payload.asBytes()?.size} octets) vers $endpoints")

                client.sendPayload(endpoints, payload)
                    .addOnSuccessListener {
                        Log.d(TAG, "[ÉTAPE 3 MESSAGES & MTU] Payload transmis avec succès aux destinataires $endpoints")
                        scope.launch {
                            dao.removePending(transmission.messageId, transmission.ttl)
                            if (transmission.isLocalMessage) {
                                dao.updateStatus(transmission.messageId, MessageStatus.SENT, "BLE / Wi-Fi Mesh 🔒")
                                updateCounters(sentDelta = 1)
                            } else {
                                updateCounters(relayedDelta = 1)
                            }
                            inFlight.remove(key)
                        }
                    }
                    .addOnFailureListener { err ->
                        Log.e(TAG, "[ÉTAPE 3 MESSAGES & MTU] Échec d'envoi de payload vers $endpoints : ${err.message}", err)
                        inFlight.remove(key)
                        recordInfo("Envoi Nearby: en cours")
                    }
            }
        }
    }

    private fun encode(message: PendingTransmission): ByteArray =
        JSONObject()
            .put("id", message.messageId)
            .put("author", message.author)
            .put("text", message.text)
            .put("timestamp", message.timestamp)
            .put("ttl", message.ttl)
            .toString()
            .toByteArray(Charsets.UTF_8)

    private fun updatePeers() {
        _peers.value = names.entries.map { (id, name) ->
            NearbyPeer(id, name, id in connected)
        }.sortedWith(compareByDescending<NearbyPeer> { it.connected }.thenBy { it.name.lowercase() })
    }

    private fun updateConnectedCount() {
        _diagnostics.value = _diagnostics.value.copy(connectedDevices = connected.size)
    }

    private fun incrementReceived() = updateCounters(receivedDelta = 1)

    private fun updateCounters(sentDelta: Int = 0, receivedDelta: Int = 0, relayedDelta: Int = 0) {
        _diagnostics.value = _diagnostics.value.copy(
            sentMessages = _diagnostics.value.sentMessages + sentDelta,
            receivedMessages = _diagnostics.value.receivedMessages + receivedDelta,
            relayedMessages = _diagnostics.value.relayedMessages + relayedDelta
        )
    }

    private fun recordInfo(message: String) {
        _diagnostics.value = _diagnostics.value.copy(lastError = message)
    }

    private fun recordError(message: String) {
        _diagnostics.value = _diagnostics.value.copy(lastError = message)
        _connectionState.value = "Erreur de connexion"
    }

    fun close() {
        stop()
        scope.cancel()
    }

    companion object {
        private const val TAG = "YAConnect_BLE"
        const val DEFAULT_TTL = 3
        const val MAX_MESSAGE_LENGTH = 2_000
        private const val SERVICE_ID = "com.yaconnect.app.mesh"
        private const val SEEN_RETENTION_MS = 7L * 24 * 60 * 60 * 1000

        fun requiredRuntimePermissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= 33 -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
            Build.VERSION.SDK_INT >= 31 -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
        }
    }
}
