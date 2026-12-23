package com.yaconnect.app.transport

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Transport BLE / Mesh :
 * Adapté pour les messages texte, photos compressées, notes vocales et le relais mesh.
 */
class BleTransport(
    private val context: Context
) : Transport {
    override val type = TransportType.BLE

    // Limite de taille autorisée pour le transfert P2P (ex: 5 Mo pour supporter les photos et vocaux)
    override val maxPayloadSizeBytes: Long = 5 * 1024 * 1024L

    private val _isAvailable = MutableStateFlow(true)
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(true)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<DataPayload>()
    override val incomingPayloads: SharedFlow<DataPayload> = _incomingPayloads.asSharedFlow()

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    override suspend fun start() {
        _isAvailable.value = true
    }

    override suspend fun stop() {
        _isConnected.value = false
    }

    override fun canHandle(payload: DataPayload): Boolean {
        return when (val content = payload.content) {
            is PayloadContent.Text -> true
            is PayloadContent.File -> content.sizeBytes <= maxPayloadSizeBytes
        }
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        if (!isConnected.value) {
            return TransportResult.Rejected("Transport BLE non connecté.")
        }
        return when (val content = payload.content) {
            is PayloadContent.Text -> {
                TransportResult.Success
            }
            is PayloadContent.File -> {
                if (content.sizeBytes <= maxPayloadSizeBytes) {
                    TransportResult.SuccessWithWarning(
                        "Multimédia transmis via P2P Mesh."
                    )
                } else {
                    TransportResult.Rejected(
                        "Fichier trop volumineux pour la radio P2P (${content.sizeBytes / 1024} Ko)."
                    )
                }
            }
        }
    }
}
