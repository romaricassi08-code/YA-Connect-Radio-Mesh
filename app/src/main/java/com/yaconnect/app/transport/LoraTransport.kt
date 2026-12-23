package com.yaconnect.app.transport

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Transport LoRa (Longue Portée) - prévu pour des modules externes (ex: Meshtastic / SX1262).
 * Capacité : messages très courts sur de longues distances.
 */
class LoraTransport : Transport {
    override val type = TransportType.LORA

    // Limite LoRa basse (ex: 200 octets par paquet)
    override val maxPayloadSizeBytes: Long = 200L

    private val _isAvailable = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<DataPayload>()
    override val incomingPayloads: SharedFlow<DataPayload> = _incomingPayloads.asSharedFlow()

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    override suspend fun start() {
        // Réservé pour la connexion à un module LoRa en Bluetooth / Série
    }

    override suspend fun stop() {
        _isConnected.value = false
    }

    override fun canHandle(payload: DataPayload): Boolean {
        return isConnected.value && when (val content = payload.content) {
            is PayloadContent.Text -> content.text.length <= 150
            is PayloadContent.File -> false // LoRa ne supporte pas le transfert de fichiers
        }
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        if (!isConnected.value) {
            return TransportResult.Rejected("Module LoRa non connecté.")
        }
        if (payload.content is PayloadContent.File) {
            return TransportResult.Rejected("LoRa ne prend pas en charge l'envoi de fichiers.")
        }
        return TransportResult.Success
    }
}
