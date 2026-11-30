package `in`.alzuhraacademy.portal.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.local.entity.DraftEntity
import `in`.alzuhraacademy.portal.data.local.entity.MediaCacheIndexEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageWithAttachments
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CircleDao {
    @Query("SELECT * FROM circles ORDER BY latestCreatedAtMs DESC, batchId DESC")
    fun observeCircles(): Flow<List<CircleEntity>>

    @Query("SELECT * FROM circles WHERE batchId = :batchId LIMIT 1")
    fun observeCircle(batchId: Int): Flow<CircleEntity?>

    @Query("SELECT * FROM circles WHERE batchId = :batchId LIMIT 1")
    suspend fun getCircle(batchId: Int): CircleEntity?

    @Query("SELECT batchId, lastReadMessageId FROM circles")
    suspend fun getLastReadIds(): List<CircleLastReadTuple>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(circles: List<CircleEntity>)

    @Query("UPDATE circles SET lastReadMessageId = :lastReadMessageId WHERE batchId = :batchId")
    suspend fun markRead(batchId: Int, lastReadMessageId: Long)

    @Query("DELETE FROM circles WHERE batchId NOT IN (:activeBatchIds)")
    suspend fun deleteStaleCircles(activeBatchIds: List<Int>)

    @Query("DELETE FROM circles")
    suspend fun clearAll()
}

data class CircleLastReadTuple(
    val batchId: Int,
    val lastReadMessageId: Long
)

@Dao
interface MessageDao {
    @Transaction
    @Query("SELECT * FROM messages WHERE batchId = :batchId ORDER BY id ASC")
    fun observeBatchMessages(batchId: Int): Flow<List<MessageWithAttachments>>

    @Transaction
    @Query("SELECT * FROM messages WHERE batchId = :batchId ORDER BY id ASC")
    suspend fun getBatchMessagesSnapshot(batchId: Int): List<MessageWithAttachments>

    @Query("SELECT COUNT(*) FROM messages")
    suspend fun getTotalMessageCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE messageId IN (:messageIds)")
    suspend fun deleteAttachmentsForMessages(messageIds: List<Long>)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)

    @Query(
        """
        DELETE FROM messages
        WHERE batchId = :batchId
          AND (createdAtMs >= :archiveCutoffMs OR id >= :oldestServerId)
          AND id NOT IN (:serverIds)
        """
    )
    suspend fun deleteRemovedServerWindowMessages(
        batchId: Int,
        archiveCutoffMs: Long,
        oldestServerId: Long,
        serverIds: List<Long>
    )

    @Query(
        """
        DELETE FROM messages
        WHERE batchId = :batchId
          AND createdAtMs >= :archiveCutoffMs
        """
    )
    suspend fun deleteRecentMessagesWhenServerEmpty(
        batchId: Int,
        archiveCutoffMs: Long
    )

    @Query(
        """
        DELETE FROM messages
        WHERE batchId = :batchId
          AND id NOT IN (
              SELECT id FROM messages
              WHERE batchId = :batchId
              ORDER BY id DESC
              LIMIT :maxPerBatch
          )
        """
    )
    suspend fun trimBatchToLimit(
        batchId: Int,
        maxPerBatch: Int = AppConfig.MAX_STORED_MESSAGES_PER_BATCH
    )

    /**
     * Exact parity with indexedDb.js mergeMessagesWithArchive:
     * Preserves local archive messages older than 30 days (with 1h buffer) or older than oldestServerId,
     * removes messages deleted on the server within the active window, upserts fresh server rows,
     * and enforces the 2,000 messages/batch ceiling.
     */
    @Transaction
    suspend fun syncBatchMessages(
        batchId: Int,
        serverMessages: List<MessageEntity>,
        serverAttachments: List<AttachmentEntity>,
        nowMs: Long = System.currentTimeMillis(),
        maxPerBatch: Int = AppConfig.MAX_STORED_MESSAGES_PER_BATCH
    ) {
        val thirtyDaysMs = AppConfig.ARCHIVE_DAYS * 24L * 60L * 60L * 1000L
        val archiveCutoffMs = nowMs - thirtyDaysMs + AppConfig.ARCHIVE_GRACE_MS

        if (serverMessages.isEmpty()) {
            deleteRecentMessagesWhenServerEmpty(batchId, archiveCutoffMs)
        } else {
            val serverIds = serverMessages.map { it.id }
            val oldestServerId = serverIds.minOrNull() ?: Long.MAX_VALUE
            deleteRemovedServerWindowMessages(
                batchId = batchId,
                archiveCutoffMs = archiveCutoffMs,
                oldestServerId = oldestServerId,
                serverIds = serverIds
            )
            upsertMessages(serverMessages)
            deleteAttachmentsForMessages(serverIds)
            if (serverAttachments.isNotEmpty()) {
                upsertAttachments(serverAttachments)
            }
        }
        trimBatchToLimit(batchId, maxPerBatch)
    }

    @Query("DELETE FROM messages")
    suspend fun clearAll()
}

@Dao
interface PendingMessageDao {
    @Query("SELECT * FROM pending_messages WHERE batchId = :batchId ORDER BY createdAtMs ASC")
    fun observePendingForBatch(batchId: Int): Flow<List<PendingMessageEntity>>

    @Query("SELECT * FROM pending_messages WHERE status IN ('SENDING', 'QUEUED') ORDER BY createdAtMs ASC")
    suspend fun getRetryablePending(): List<PendingMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PendingMessageEntity)

    @Query("UPDATE pending_messages SET status = :status, errorMessage = :errorMessage, retryCount = retryCount + 1 WHERE localId = :localId")
    suspend fun updateStatus(localId: String, status: String, errorMessage: String?)

    @Query("DELETE FROM pending_messages WHERE localId = :localId")
    suspend fun deleteByLocalId(localId: String)

    @Query("DELETE FROM pending_messages WHERE idempotencyKey = :idempotencyKey")
    suspend fun deleteByIdempotencyKey(idempotencyKey: String)

    @Query("DELETE FROM pending_messages")
    suspend fun clearAll()
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts WHERE batchId = :batchId LIMIT 1")
    suspend fun getDraft(batchId: Int): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: DraftEntity)

    @Query("DELETE FROM drafts WHERE batchId = :batchId")
    suspend fun deleteDraft(batchId: Int)

    @Query("DELETE FROM drafts")
    suspend fun clearAll()
}

@Dao
interface MediaCacheDao {
    @Query("SELECT * FROM media_cache_index WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): MediaCacheIndexEntity?

    @Query("SELECT * FROM media_cache_index ORDER BY cachedAtMs ASC")
    suspend fun getAllOldestFirst(): List<MediaCacheIndexEntity>

    @Query("SELECT COUNT(*) FROM media_cache_index")
    suspend fun getCount(): Int

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM media_cache_index")
    suspend fun getTotalBytes(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MediaCacheIndexEntity)

    @Query("DELETE FROM media_cache_index WHERE cacheKey = :cacheKey")
    suspend fun deleteByKey(cacheKey: String)

    @Query("DELETE FROM media_cache_index")
    suspend fun clearAll()
}
