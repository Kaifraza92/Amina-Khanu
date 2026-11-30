package `in`.alzuhraacademy.portal.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonQualifier
import com.squareup.moshi.JsonReader

@Retention(AnnotationRetention.RUNTIME)
@JsonQualifier
annotation class FlexibleStoriesMap

// --- Auth ---

data class LoginRequestDto(
    val username: String,
    val password: String
)

data class SsoExchangeRequestDto(
    @Json(name = "sso_token") val ssoToken: String,
    val token: String? = null
)

data class AuthUserDto(
    val id: Int = 0,
    val role: String = "student",
    val username: String = "",
    val name: String = "",
    val avatar: String? = null,
    val token: String? = null,
    @Json(name = "session_id") val sessionId: Int? = null
)

data class AuthResponseDto(
    val success: Boolean = false,
    val token: String? = null,
    val user: AuthUserDto? = null,
    val error: String? = null,
    val message: String? = null
)

data class GenericResponseDto(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

// --- Batches / Circles ---

data class LatestMessageDto(
    val id: Long = 0L,
    @Json(name = "message_text") val messageText: String? = null,
    @Json(name = "message_type") val messageType: String? = "text",
    @Json(name = "sender_name") val senderName: String? = null,
    @Json(name = "created_at") val createdAt: String? = null
)

data class BatchDto(
    val id: Int = 0,
    @Json(name = "batch_id") val batchId: Int = 0,
    @Json(name = "group_id") val groupId: Int = 0,
    val title: String = "",
    @Json(name = "course_code") val courseCode: String = "",
    val badge: String? = null,
    @Json(name = "teacher_name") val teacherName: String = "",
    @Json(name = "teachers_count") val teachersCount: Int = 0,
    @Json(name = "enrolled_count") val enrolledCount: Int = 0,
    @Json(name = "students_count") val studentsCount: Int = 0,
    @Json(name = "latest_message") val latestMessage: LatestMessageDto? = null,
    @Json(name = "total_messages") val totalMessages: Int = 0,
    @Json(name = "latest_message_id") val latestMessageId: Long = 0L,
    @Json(name = "batch_status") val batchStatus: String = "active",
    @Json(name = "can_post") val canPost: Boolean = true,
    @Json(name = "status_reason") val statusReason: String = "",
    @Json(name = "status_message") val statusMessage: String = "",
    @Json(name = "end_date") val endDate: String? = null,
    val slug: String = "",
    @Json(name = "payment_url") val paymentUrl: String? = null
)

data class BatchesResponseDto(
    val success: Boolean = false,
    @Json(name = "user_role") val userRole: String? = null,
    val batches: List<BatchDto> = emptyList(),
    val error: String? = null
)

// --- Messages, Attachments, Reactions ---

data class ReplyToDto(
    val id: Long = 0L,
    @Json(name = "sender_name") val senderName: String? = null,
    @Json(name = "message_text") val messageText: String? = null,
    @Json(name = "message_type") val messageType: String? = null
)

data class AttachmentDto(
    val id: Long = 0L,
    @Json(name = "message_id") val messageId: Long = 0L,
    val category: String = "documents",
    @Json(name = "original_filename") val originalFilename: String = "",
    @Json(name = "storage_path") val storagePath: String = "",
    @Json(name = "mime_type") val mimeType: String = "application/octet-stream",
    @Json(name = "file_size") val fileSize: Long = 0L,
    @Json(name = "voice_duration_seconds") val voiceDurationSeconds: Int? = null,
    @Json(name = "sender_name") val senderName: String? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "file_url") val fileUrl: String? = null,
    @Json(name = "stream_url") val streamUrl: String? = null
)

data class ReactionDto(
    val reaction: String = "",
    val count: Int = 1,
    @Json(name = "user_id") val userId: Int? = null
)

data class MessageDto(
    val id: Long = 0L,
    @Json(name = "group_id") val groupId: Int = 0,
    @Json(name = "sender_id") val senderId: Int = 0,
    @Json(name = "sender_role") val senderRole: String = "student",
    @Json(name = "sender_name") val senderName: String = "",
    @Json(name = "message_type") val messageType: String = "text",
    @Json(name = "message_text") val messageText: String? = null,
    @Json(name = "status_reply_text") val statusReplyText: String? = null,
    @Json(name = "parent_id") val parentId: Long? = null,
    @Json(name = "reply_to") val replyTo: ReplyToDto? = null,
    @Json(name = "is_pinned") val isPinned: Boolean = false,
    @Json(name = "is_edited") val isEdited: Boolean = false,
    @Json(name = "created_at") val createdAt: String = "",
    val attachments: List<AttachmentDto> = emptyList(),
    val reactions: List<ReactionDto> = emptyList()
)

data class MessagesResponseDto(
    val success: Boolean = false,
    @Json(name = "batch_id") val batchId: Int = 0,
    @Json(name = "group_id") val groupId: Int = 0,
    @Json(name = "current_user_id") val currentUserId: Int = 0,
    val messages: List<MessageDto> = emptyList(),
    val error: String? = null
)

data class SendMessageRequestDto(
    @Json(name = "batch_id") val batchId: Int,
    @Json(name = "message_text") val messageText: String,
    @Json(name = "parent_id") val parentId: Long? = null,
    @Json(name = "idempotency_key") val idempotencyKey: String? = null
)

data class SendMessageResponseDto(
    val success: Boolean = false,
    val message: MessageDto? = null,
    val error: String? = null
)

data class DeleteMessageRequestDto(
    @Json(name = "message_id") val messageId: Long
)

data class ForwardMessageRequestDto(
    @Json(name = "batch_id") val batchId: Int,
    @Json(name = "forward_attachment_id") val forwardAttachmentId: Long,
    @Json(name = "message_text") val messageText: String = ""
)

data class UploadResponseDto(
    val success: Boolean = false,
    @Json(name = "message_id") val messageId: Long = 0L,
    @Json(name = "attachment_id") val attachmentId: Long = 0L,
    @Json(name = "storage_path") val storagePath: String? = null,
    @Json(name = "file_url") val fileUrl: String? = null,
    @Json(name = "stream_url") val streamUrl: String? = null,
    val filename: String? = null,
    @Json(name = "file_size") val fileSize: Long = 0L,
    val error: String? = null
)

data class ReactRequestDto(
    @Json(name = "message_id") val messageId: Long,
    val reaction: String
)

data class PinRequestDto(
    @Json(name = "message_id") val messageId: Long
)

// --- Media Repo & Circle Info ---

data class MediaRepoResponseDto(
    val success: Boolean = false,
    val items: List<AttachmentDto> = emptyList(),
    val error: String? = null
)

data class CircleMemberDto(
    val id: Int = 0,
    val name: String? = null,
    @Json(name = "full_name") val fullName: String? = null,
    val username: String? = null,
    val role: String? = null,
    val status: String? = null,
    val avatar: String? = null
) {
    val displayName: String get() = fullName?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: username.orEmpty()
}

data class CircleInfoResponseDto(
    val success: Boolean = false,
    @Json(name = "batch_id") val batchId: Int = 0,
    val title: String = "",
    @Json(name = "course_code") val courseCode: String = "",
    val badge: String? = null,
    @Json(name = "teacher_name") val teacherName: String = "",
    val admins: List<CircleMemberDto> = emptyList(),
    val teachers: List<CircleMemberDto> = emptyList(),
    val students: List<CircleMemberDto> = emptyList(),
    @Json(name = "total_seekers") val totalSeekers: Int = 0,
    val error: String? = null
)

// --- Typing ---

data class TypingRequestDto(
    @Json(name = "batch_id") val batchId: Int,
    @Json(name = "is_typing") val isTyping: Boolean
)

data class TypingUserDto(
    @Json(name = "user_id") val userId: Int = 0,
    @Json(name = "user_name") val userName: String = "",
    @Json(name = "user_role") val userRole: String = "student"
)

data class TypingResponseDto(
    val success: Boolean = false,
    @Json(name = "batch_id") val batchId: Int = 0,
    @Json(name = "typing_users") val typingUsers: List<TypingUserDto> = emptyList()
)

// --- Notifications ---

data class NotificationPreferencesDto(
    val success: Boolean = false,
    @Json(name = "notifications_enabled") val notificationsEnabled: Boolean = true,
    @Json(name = "muted_batches") val mutedBatches: List<String> = emptyList(),
    val error: String? = null
)

data class NotificationPreferencesRequestDto(
    @Json(name = "notifications_enabled") val notificationsEnabled: Boolean,
    @Json(name = "muted_batches") val mutedBatches: List<String>
)

data class PushSubscribeRequestDto(
    @Json(name = "fcm_token") val fcmToken: String,
    @Json(name = "device_name") val deviceName: String,
    val browser: String = "AndroidNative",
    val os: String,
    val platform: String = "android_apk"
)

data class PushUnsubscribeRequestDto(
    @Json(name = "device_token") val deviceToken: String
)

// --- Stories ---

data class StoryDto(
    val id: String = "",
    @Json(name = "batch_id") val batchId: Int = 0,
    @Json(name = "media_url") val mediaUrl: String = "",
    @Json(name = "media_type") val mediaType: String = "image",
    val caption: String? = null,
    @Json(name = "author_name") val authorName: String = "Admin",
    @Json(name = "created_at") val createdAt: String = "",
    @Json(name = "expires_at") val expiresAt: String = "",
    @Json(name = "views_count") val viewsCount: Int = 0,
    @Json(name = "has_viewed") val hasViewed: Boolean = false
)

data class StoriesResponseDto(
    val success: Boolean = false,
    @Json(name = "stories_by_batch")
    @FlexibleStoriesMap
    val storiesByBatch: Map<String, List<StoryDto>> = emptyMap(),
    val error: String? = null
)

data class StoryUploadResponseDto(
    val success: Boolean = false,
    val story: StoryDto? = null,
    val error: String? = null
)

data class StoryActionRequestDto(
    @Json(name = "story_id") val storyId: String,
    @Json(name = "reply_text") val replyText: String? = null
)

data class StoryViewItemDto(
    @Json(name = "user_name") val userName: String? = null,
    val name: String? = null,
    @Json(name = "user_role") val userRole: String? = null,
    val role: String? = null,
    @Json(name = "viewed_at") val viewedAt: String? = null
) {
    val displayName: String get() = userName?.takeIf { it.isNotBlank() } ?: name.orEmpty()
    val displayRole: String get() = userRole?.takeIf { it.isNotBlank() } ?: role.orEmpty()
}

data class StoryViewsResponseDto(
    val success: Boolean = false,
    val views: List<StoryViewItemDto> = emptyList(),
    val count: Int = 0,
    val error: String? = null
)

// --- Admin Users ---

data class AdminUserDto(
    val id: Int = 0,
    @Json(name = "full_name") val fullName: String = "",
    val name: String? = null,
    val username: String = "",
    val email: String? = null,
    val phone: String? = null,
    val role: String = "student",
    val status: String = "active"
) {
    val displayName: String get() = fullName.ifBlank { name ?: username }
}

data class AdminUsersListResponseDto(
    val success: Boolean = false,
    val users: List<AdminUserDto> = emptyList(),
    val error: String? = null
)

data class AdminUserUpdateRequestDto(
    @Json(name = "target_id") val targetId: Int,
    @Json(name = "target_role") val targetRole: String,
    @Json(name = "full_name") val fullName: String,
    val username: String,
    @Json(name = "new_role") val newRole: String,
    val status: String,
    val password: String? = null
)

// --- App-Only Real-Time Events (app_events.php) ---

data class AppMarkReadRequestDto(
    @Json(name = "batch_id") val batchId: Int,
    @Json(name = "last_read_message_id") val lastReadMessageId: Long
)

data class AppDeliveredRequestDto(
    @Json(name = "batch_id") val batchId: Int,
    @Json(name = "last_delivered_message_id") val lastDeliveredMessageId: Long
)

data class AppHeartbeatRequestDto(
    @Json(name = "batch_id") val batchId: Int
)

data class AppReceiptReaderDto(
    @Json(name = "user_key") val userKey: String = "",
    @Json(name = "chat_user_id") val chatUserId: Int? = null,
    @Json(name = "user_name") val userName: String = "",
    @Json(name = "user_role") val userRole: String = "student",
    @Json(name = "last_delivered_message_id") val lastDeliveredMessageId: Long = 0L,
    @Json(name = "last_read_message_id") val lastReadMessageId: Long = 0L,
    @Json(name = "delivered_at") val deliveredAt: String? = null,
    @Json(name = "read_at") val readAt: String? = null
)

data class AppOnlineUserDto(
    @Json(name = "user_key") val userKey: String = "",
    @Json(name = "user_name") val userName: String = "",
    @Json(name = "user_role") val userRole: String = "student",
    @Json(name = "last_active_at") val lastActiveAt: String? = null
)

data class AppCircleEventsResponseDto(
    val success: Boolean = false,
    @Json(name = "batch_id") val batchId: Int = 0,
    @Json(name = "max_delivered_by_others_id") val maxDeliveredByOthersId: Long = 0L,
    @Json(name = "max_read_by_others_id") val maxReadByOthersId: Long = 0L,
    val readers: List<AppReceiptReaderDto> = emptyList(),
    @Json(name = "online_count") val onlineCount: Int = 0,
    @Json(name = "online_users") val onlineUsers: List<AppOnlineUserDto> = emptyList(),
    val error: String? = null
)

/**
 * PHP encodes empty associative arrays as `[]` rather than `{}`.
 * Implemented as a Moshi JsonAdapter.Factory to avoid Kotlin wildcard variance mismatches
 * while cleanly converting `[]` -> `emptyMap()` and `{ "<batchId>": [ StoryDto, ... ] }`.
 */
class FlexibleStoriesMapAdapter : com.squareup.moshi.JsonAdapter.Factory {
    override fun create(
        type: java.lang.reflect.Type,
        annotations: MutableSet<out Annotation>,
        moshi: com.squareup.moshi.Moshi
    ): com.squareup.moshi.JsonAdapter<*>? {
        if (annotations.none { it is FlexibleStoriesMap }) return null
        val storyAdapter = moshi.adapter(StoryDto::class.java)
        return object : com.squareup.moshi.JsonAdapter<Map<String, List<StoryDto>>>() {
            override fun fromJson(reader: JsonReader): Map<String, List<StoryDto>> {
                return when (reader.peek()) {
                    JsonReader.Token.BEGIN_ARRAY -> {
                        reader.skipValue()
                        emptyMap()
                    }
                    JsonReader.Token.NULL -> {
                        reader.nextNull<Unit>()
                        emptyMap()
                    }
                    JsonReader.Token.BEGIN_OBJECT -> {
                        val result = linkedMapOf<String, List<StoryDto>>()
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val key = reader.nextName()
                            if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                                val list = mutableListOf<StoryDto>()
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    storyAdapter.fromJson(reader)?.let { list.add(it) }
                                }
                                reader.endArray()
                                result[key] = list
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                        result
                    }
                    else -> {
                        reader.skipValue()
                        emptyMap()
                    }
                }
            }

            override fun toJson(
                writer: com.squareup.moshi.JsonWriter,
                value: Map<String, List<StoryDto>>?
            ) {
                if (value == null) {
                    writer.nullValue()
                    return
                }
                writer.beginObject()
                for ((key, stories) in value) {
                    writer.name(key)
                    writer.beginArray()
                    for (story in stories) {
                        storyAdapter.toJson(writer, story)
                    }
                    writer.endArray()
                }
                writer.endObject()
            }
        }
    }
}
