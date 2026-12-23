package com.yaconnect.app.transport

import java.io.InputStream

/**
 * Types de contenus transmissibles sur le réseau mesh / P2P.
 */
sealed class PayloadContent {
    data class Text(val text: String) : PayloadContent()

    data class File(
        val fileName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val inputStreamProvider: () -> InputStream? = { null }
    ) : PayloadContent()
}

enum class TransportType {
    BLE,
    WIFI_DIRECT,
    LORA
}

sealed class TransportResult {
    object Success : TransportResult()
    data class SuccessWithWarning(val warningMessage: String) : TransportResult()
    data class Rejected(val reason: String) : TransportResult()
    data class Error(val throwable: Throwable) : TransportResult()
}

/**
 * Encapsule un payload avec son identifiant et ses métadonnées de réseau.
 */
data class DataPayload(
    val id: String,
    val author: String,
    val content: PayloadContent,
    val timestamp: Long = System.currentTimeMillis(),
    val ttl: Int = 3
)
