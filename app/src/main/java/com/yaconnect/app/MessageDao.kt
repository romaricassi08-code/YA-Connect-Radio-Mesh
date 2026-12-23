package com.yaconnect.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Fichier : MessageDao.kt - Interface DAO définissant les requêtes SQL d'accès aux messages, suppression et file hors-ligne dans Room.
 */
@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMessage(message: Message)

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun findMessage(id: String): Message?

    @Query("UPDATE messages SET status = :status, transport = :transport WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, transport: String)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: String)

    @Query("DELETE FROM messages")
    suspend fun clearAllMessages()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markSeen(message: SeenMessage): Long

    @Query("DELETE FROM messages_seen WHERE seenAt < :cutoff")
    suspend fun removeOldSeenIds(cutoff: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(transmission: PendingTransmission)

    @Query("SELECT * FROM pending_transmissions ORDER BY timestamp ASC")
    suspend fun pendingTransmissions(): List<PendingTransmission>

    @Query("DELETE FROM pending_transmissions WHERE messageId = :messageId AND ttl = :ttl")
    suspend fun removePending(messageId: String, ttl: Int)
}
