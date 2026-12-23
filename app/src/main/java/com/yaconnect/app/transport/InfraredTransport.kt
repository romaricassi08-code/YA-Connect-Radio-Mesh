package com.yaconnect.app.transport

import android.content.Context
import android.hardware.ConsumerIrManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fichier : InfraredTransport.kt - Module d'expérimentation de la communication infrarouge via ConsumerIrManager.
 *
 * NOTE TECHNIQUE & COMPATIBILITÉ :
 * Android permet d'émettre des signaux IR via ConsumerIrManager.transmit(), mais le système d'exploitation ne fournit pas
 * d'API standard de réception Infrarouge entre deux téléphones sans récepteur matériel externe.
 */
class InfraredTransport(
    context: Context
) : Transport {
    override val type = TransportType.LORA

    override val maxPayloadSizeBytes: Long = 64L

    private val irManager: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    private val _isAvailable = MutableStateFlow(irManager?.hasIrEmitter() == true)
    override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _incomingPayloads = MutableSharedFlow<DataPayload>()
    override val incomingPayloads: SharedFlow<DataPayload> = _incomingPayloads.asSharedFlow()

    override suspend fun start() {
        _isAvailable.value = irManager?.hasIrEmitter() == true
    }

    override suspend fun stop() {
        _isConnected.value = false
    }

    override fun canHandle(payload: DataPayload): Boolean {
        val content = payload.content
        return isAvailable.value && content is PayloadContent.Text && content.text.length <= 32
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        val manager = irManager
        if (manager == null || !manager.hasIrEmitter()) {
            return TransportResult.Rejected("Infrarouge non pris en charge sur cet appareil (Aucun émetteur IR disponible).")
        }

        return try {
            val frequency = 38000
            val pattern = intArrayOf(190, 190, 190, 190, 190, 190)
            manager.transmit(frequency, pattern)
            TransportResult.SuccessWithWarning("Trame Infrarouge transmise à 38kHz (Émission seule).")
        } catch (error: Exception) {
            TransportResult.Error(error)
        }
    }
}
