package com.yaconnect.app

import com.yaconnect.app.transport.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class MockTransport(
    override val type: TransportType,
    override val maxPayloadSizeBytes: Long,
    initialConnected: Boolean = true
) : Transport {
    private val _isConnected = MutableStateFlow(initialConnected)
    override val isConnected: StateFlow<Boolean> = _isConnected
    override val isAvailable: StateFlow<Boolean> = MutableStateFlow(true)
    override val incomingPayloads: SharedFlow<DataPayload> = MutableSharedFlow()

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    override suspend fun start() {}
    override suspend fun stop() {}

    override fun canHandle(payload: DataPayload): Boolean {
        return when (val content = payload.content) {
            is PayloadContent.Text -> true
            is PayloadContent.File -> content.sizeBytes <= maxPayloadSizeBytes
        }
    }

    override suspend fun send(payload: DataPayload, targetPeerId: String?): TransportResult {
        if (!isConnected.value) return TransportResult.Rejected("Non connecté")
        return when (val content = payload.content) {
            is PayloadContent.Text -> TransportResult.Success
            is PayloadContent.File -> {
                if (type == TransportType.BLE && content.sizeBytes <= maxPayloadSizeBytes) {
                    TransportResult.SuccessWithWarning("Envoi BLE en morceaux")
                } else if (content.sizeBytes <= maxPayloadSizeBytes) {
                    TransportResult.Success
                } else {
                    TransportResult.Rejected("Taille dépassée pour le BLE")
                }
            }
        }
    }
}

class TransportManagerTest {

    @Test
    fun textMessage_routesToBle() = runBlocking {
        val ble = BleTransportStub(initialConnected = true)
        val wifi = WifiTransportStub(initialConnected = false)
        val lora = LoraTransportStub(initialConnected = false)
        val manager = TransportManager(listOf(ble, wifi, lora))

        val payload = DataPayload(
            id = "1",
            author = "Alice",
            content = PayloadContent.Text("Bonjour les amis")
        )

        val result = manager.send(payload)
        assertTrue(result is TransportResult.Success)
    }

    @Test
    fun filePayload_routesToWifi_whenAvailable() = runBlocking {
        val ble = BleTransportStub(initialConnected = true)
        val wifi = WifiTransportStub(initialConnected = true)
        val manager = TransportManager(listOf(ble, wifi))

        val payload = DataPayload(
            id = "2",
            author = "Bob",
            content = PayloadContent.File("photo.jpg", "image/jpeg", sizeBytes = 500 * 1024)
        )

        val result = manager.send(payload)
        assertTrue("Devrait passer par le Wi-Fi sans avertissement", result is TransportResult.Success)
    }

    @Test
    fun smallFilePayload_fallsBackToBle_withWarning_whenWifiUnavailable() = runBlocking {
        val ble = BleTransportStub(initialConnected = true)
        val wifi = WifiTransportStub(initialConnected = false)
        val manager = TransportManager(listOf(ble, wifi))

        val payload = DataPayload(
            id = "3",
            author = "Charlie",
            content = PayloadContent.File("small_doc.txt", "text/plain", sizeBytes = 50 * 1024)
        )

        val result = manager.send(payload)
        assertTrue("Devrait envoyer en BLE avec avertissement", result is TransportResult.SuccessWithWarning)
        val warning = (result as TransportResult.SuccessWithWarning).warningMessage
        assertTrue(warning.contains("BLE en morceaux"))
    }

    @Test
    fun largeFilePayload_rejectedWithInfoMessage_whenWifiUnavailable() = runBlocking {
        val ble = BleTransportStub(initialConnected = true)
        val wifi = WifiTransportStub(initialConnected = false)
        val manager = TransportManager(listOf(ble, wifi))

        val payload = DataPayload(
            id = "4",
            author = "Dave",
            content = PayloadContent.File("video.mp4", "video/mp4", sizeBytes = 50 * 1024 * 1024)
        )

        val result = manager.send(payload)
        assertTrue("Devrait être refusé avec message explicatif", result is TransportResult.Rejected)
        val reason = (result as TransportResult.Rejected).reason
        assertTrue(reason.contains("BLE"))
    }
}

// Custom stubs extending real classes for pure unit testing
private fun BleTransportStub(initialConnected: Boolean) = MockTransport(TransportType.BLE, 100 * 1024L, initialConnected)
private fun WifiTransportStub(initialConnected: Boolean) = MockTransport(TransportType.WIFI_DIRECT, 500 * 1024 * 1024L, initialConnected)
private fun LoraTransportStub(initialConnected: Boolean) = MockTransport(TransportType.LORA, 200L, initialConnected)
