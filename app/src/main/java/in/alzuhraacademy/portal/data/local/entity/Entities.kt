package `in`.alzuhraacademy.portal.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "circles")
data class CircleEntity(
    @PrimaryKey val batchId: Int,
    val groupId: Int,
    val title: String,
    val courseCode: String,
    val badge: String?,
    val teacherName: String,
    val teachersCount: Int,
    val enrolledCount: Int,
    val latestMessageId: Long,
    val latestMessageText: String?,
    val latestMessageType: String?,
    val latestSenderName: String?,
    val latestCreatedAt: String?,
    val latestCreatedAtMs: Long,
    val totalMessages: Int,
    val batchStatus: String,
    val canPost: Boolean,
    val statusReason: String,
    val statusMessage: String,
    val endDate: String?,
    val slug: String,
    val lastReadMessageId: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["batchId"]),
        Index(value = ["groupId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class MessageEntity(
    @PrimaryKey val id: Long,
    val batchId: Int,
    val groupId: Int,
    val senderId: Int,
    val senderRole: String,
    val senderName: String,
    val messageType: String,
    val messageText: String?,
    val statusReplyText: String?,
    val parentId: Long?,
    val replySenderName: String?,
    val replyText: String?,
    val replyType: String?,
    val isPinned: Boolean,
    val isEdited: Boolean,
    val reactionsSummary: String? = null,
    val createdAt: String,
    val createdAtMs: Long,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["messageId"]),
        Index(value = ["batchId"])
    ]
)
data class AttachmentEntity(
    @PrimaryKey val id: Long,
    val messageId: Long,
    val batchId: Int,
    val category: String,
    val originalFilename: String,
    val storagePath: String,
    val fileUrl: String,
    val streamUrl: String,
    val mimeType: String,
    val fileSize: Long,
    val voiceDurationSec: Int? = null
)

data class MessageWithAttachments(
    @Embedded val message: MessageEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "messageId"
    )
    val attachments: List<AttachmentEntity>
)

@Entity(
    tableName = "pending_messages",
    indices = [Index(value = ["batchId"])]
)
data class PendingMessageEntity(
    @PrimaryKey val localId: String,
    val batchId: Int,
    val messageText: String,
    val parentId: Long? = null,
    val idempotencyKey: String,
    val localFileUri: String? = null,
    val fileCategory: String? = null,
    val status: String = STATUS_SENDING,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_SENDING = "SENDING"
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_FAILED = "FAILED"
    }
}

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val batchId: Int,
    val draftText: String,
    val replyToMessageId: Long? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "media_cache_index",
    indices = [
        Index(value = ["batchId"]),
        Index(value = ["cachedAtMs"])
    ]
)
data class MediaCacheIndexEntity(
    @PrimaryKey val cacheKey: String,
    val batchId: Int,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val fileName: String,
    val cachedAtMs: Long = System.currentTimeMillis()
)
