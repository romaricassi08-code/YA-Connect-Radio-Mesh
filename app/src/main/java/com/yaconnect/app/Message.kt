package com.yaconnect.app

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

object MediaType {
    const val TEXT = "TEXT"
    const val IMAGE = "IMAGE"
    const val AUDIO = "AUDIO"
}

/**
 * Fichier : Message.kt - Modèles de données des messages, des identifiants vus et de la file d'attente hors-ligne Room.
 */
@Entity(tableName = "messages")
data class Message(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val author: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val ttl: Int = 3,
    val status: String = MessageStatus.PENDING,
    val transport: String = "Local",
    val outgoing: Boolean = false,
    val mediaType: String = MediaType.TEXT,
    val mediaData: String? = null,
    val recipientId: String? = null,
    val isPrivate: Boolean = false
)

/** Identifiants conservés temporairement pour ne pas traiter deux fois un relais. */
@Entity(tableName = "messages_seen")
data class SeenMessage(
    @PrimaryKey val id: String,
    val seenAt: Long = System.currentTimeMillis()
)

/** File persistante des messages à envoyer ou à relayer dès qu'un voisin est connecté. */
@Entity(tableName = "pending_transmissions", primaryKeys = ["messageId", "ttl"])
data class PendingTransmission(
    val messageId: String,
    val author: String,
    val text: String,
    val timestamp: Long,
    val ttl: Int,
    val isLocalMessage: Boolean,
    val recipientId: String? = null
)

object MessageStatus {
    const val PENDING = "En attente"
    const val SENT = "Envoyé"
    const val RECEIVED = "Reçu"
}
