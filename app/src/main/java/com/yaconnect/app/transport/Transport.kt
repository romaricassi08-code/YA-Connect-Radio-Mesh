package com.yaconnect.app.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface commune que chaque technologie de transport (BLE, Wi-Fi, LoRa, etc.) doit implémenter.
 */
interface Transport {
    val type: TransportType
    val isAvailable: StateFlow<Boolean>
    val isConnected: StateFlow<Boolean>
    val maxPayloadSizeBytes: Long

    suspend fun start()
    suspend fun stop()

    /**
     * Indique si ce transport peut prendre en charge le payload spécifié.
     */
    fun canHandle(payload: DataPayload): Boolean

    /**
     * Transmet le payload sur le réseau.
     */
    suspend fun send(payload: DataPayload, targetPeerId: String? = null): TransportResult

    /**
     * Flux d'entrée des payloads reçus via cette technologie de transport.
     */
    val incomingPayloads: Flow<DataPayload>
}
