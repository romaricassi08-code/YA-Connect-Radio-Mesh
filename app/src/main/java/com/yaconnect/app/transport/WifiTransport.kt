package com.yaconnect.app.transport

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Transport Wi-Fi Direct / Aware :
 * Dédié aux gros transferts directs d'images et de fichiers entre deux appareils proches.
 */
class WifiTransport(
    private val context: Context
) : Transport {
    override val type = TransportType.WIFI_DIRECT

    // Limite Wi-Fi élevée (ex: 500 Mo)
    override val maxPayloadSizeBytes: Long = 500 * 1024 * 1024L

    private val _isAvailable = MutableStateFlow(true)
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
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
        return isConnected.value && when (val content = payload.content) {
            is PayloadContent.Text -> true
            is PayloadContent.File -> content.sizeBytes <= maxPayloadSizeBytes
        }
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        if (!isConnected.value) {
            return TransportResult.Rejected("Wi-Fi Direct non connecté.")
        }
        return TransportResult.Success
    }
}
