package `in`.alzuhraacademy.portal.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.core.util.UploadValidator
import `in`.alzuhraacademy.portal.data.local.AlZuhraDatabase
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.local.entity.DraftEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageWithAttachments
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import `in`.alzuhraacademy.portal.data.remote.dto.AppCircleEventsResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppDeliveredRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppHeartbeatRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppMarkReadRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.AttachmentDto
import `in`.alzuhraacademy.portal.data.remote.dto.CircleInfoResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.DeleteMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.ForwardMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.MessageDto
import `in`.alzuhraacademy.portal.data.remote.dto.PinRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.ReactRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.SendMessageRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.TypingRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.TypingUserDto
import `in`.alzuhraacademy.portal.data.worker.PendingMessageWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.net.URLEncoder
import java.util.UUID

class ChatRepository(
    private val context: Context,
    private val apiService: ChatApiService,
    private val database: AlZuhraDatabase
) {
    private val circleDao = database.circleDao()
    private val messageDao = database.messageDao()
    private val pendingDao = database.pendingMessageDao()
    private val draftDao = database.draftDao()

    /**
     * Critical Identity Rule: chat_messages.sender_id FKs users(id), whereas auth.php may return
     * students.id, teachers.id, or admins.id. Always track current_user_id from messages.php!
     */
    private val _currentChatUserId = MutableStateFlow<Int?>(null)
    val currentChatUserId: StateFlow<Int?> = _currentChatUserId.asStateFlow()

    fun observeCircles(): Flow<List<CircleEntity>> = circleDao.observeCircles()

    fun observeCircle(batchId: Int): Flow<CircleEntity?> = circleDao.observeCircle(batchId)

    fun observeMessages(batchId: Int): Flow<List<MessageWithAttachments>> =
        messageDao.observeBatchMessages(batchId)

    fun observePendingMessages(batchId: Int): Flow<List<PendingMessageEntity>> =
        pendingDao.observePendingForBatch(batchId)

    suspend fun markCircleRead(batchId: Int, latestMessageId: Long) {
        if (latestMessageId > 0L) {
            circleDao.markRead(batchId, latestMessageId)
        }
    }

    suspend fun refreshBatches(): Result<List<CircleEntity>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getBatches()
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                val existingReadMap = circleDao.getLastReadIds().associate { it.batchId to it.lastReadMessageId }
                val entities = body.batches.map { dto ->
                    val bId = if (dto.batchId > 0) dto.batchId else dto.id
                    val latestAt = dto.latestMessage?.createdAt
                    val latestId = maxOf(dto.latestMessageId, dto.latestMessage?.id ?: 0L)
                    CircleEntity(
                        batchId = bId,
                        groupId = dto.groupId,
                        title = dto.title,
                        courseCode = dto.courseCode,
                        badge = dto.badge,
                        teacherName = dto.teacherName,
                        teachersCount = dto.teachersCount,
                        enrolledCount = maxOf(dto.enrolledCount, dto.studentsCount),
                        latestMessageId = latestId,
                        latestMessageText = dto.latestMessage?.messageText,
                        latestMessageType = dto.latestMessage?.messageType,
                        latestSenderName = dto.latestMessage?.senderName,
                        latestCreatedAt = latestAt,
                        latestCreatedAtMs = DateFormatters.parseServerTimestampMs(latestAt),
                        totalMessages = dto.totalMessages,
                        batchStatus = dto.batchStatus,
                        canPost = dto.canPost,
                        statusReason = dto.statusReason,
                        statusMessage = dto.statusMessage,
                        endDate = dto.endDate,
                        slug = dto.slug,
                        lastReadMessageId = existingReadMap[bId] ?: 0L
                    )
                }
                if (entities.isNotEmpty()) {
                    circleDao.upsertAll(entities)
                    circleDao.deleteStaleCircles(entities.map { it.batchId })
                } else {
                    circleDao.clearAll()
                }
                Result.success(entities)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Failed to load circles (HTTP ${response.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshBatchMessages(batchId: Int, limit: Int = 100): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getMessages(batchId = batchId, limit = limit)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                if (body.currentUserId > 0) {
                    _currentChatUserId.value = body.currentUserId
                }
                val msgEntities = mutableListOf<MessageEntity>()
                val attEntities = mutableListOf<AttachmentEntity>()

                body.messages.forEach { dto ->
                    msgEntities.add(dto.toEntity(batchId))
                    dto.attachments.forEach { att ->
                        attEntities.add(att.toEntity(batchId = batchId, fallbackMessageId = dto.id))
                    }
                }
                messageDao.syncBatchMessages(
                    batchId = batchId,
                    serverMessages = msgEntities,
                    serverAttachments = attEntities
                )
                Result.success(body.currentUserId)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Failed to load messages"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(batchId: Int, text: String, parentId: Long?): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty"))

        val localId = UUID.randomUUID().toString()
        val idempotencyKey = UUID.randomUUID().toString()
        val pending = PendingMessageEntity(
            localId = localId,
            batchId = batchId,
            messageText = trimmed,
            parentId = parentId,
            idempotencyKey = idempotencyKey,
            status = PendingMessageEntity.STATUS_SENDING
        )
        pendingDao.upsert(pending)
        draftDao.deleteDraft(batchId)

        try {
            val response = apiService.sendMessage(
                SendMessageRequestDto(
                    batchId = batchId,
                    messageText = trimmed,
                    parentId = parentId,
                    idempotencyKey = idempotencyKey
                )
            )
            val body = response.body()
            when {
                response.isSuccessful && body?.success == true -> {
                    pendingDao.deleteByLocalId(localId)
                    body.message?.let { serverMsg ->
                        messageDao.upsertMessages(listOf(serverMsg.toEntity(batchId)))
                    }
                    refreshBatchMessages(batchId)
                    Result.success(Unit)
                }
                response.code() in 400..499 -> {
                    val err = body?.error ?: "Unable to send (HTTP ${response.code()})"
                    pendingDao.updateStatus(localId, PendingMessageEntity.STATUS_FAILED, err)
                    if (response.code() == 403) refreshBatches()
                    Result.failure(IllegalStateException(err))
                }
                else -> {
                    pendingDao.updateStatus(
                        localId,
                        PendingMessageEntity.STATUS_QUEUED,
                        "Queued for retry (HTTP ${response.code()})"
                    )
                    enqueuePendingSyncWorker()
                    Result.failure(IllegalStateException("Queued for retry"))
                }
            }
        } catch (e: Exception) {
            pendingDao.updateStatus(
                localId,
                PendingMessageEntity.STATUS_QUEUED,
                "Offline — will send automatically when connected"
            )
            enqueuePendingSyncWorker()
            Result.failure(e)
        }
    }

    suspend fun retryPendingMessage(localId: String) {
        pendingDao.updateStatus(localId, PendingMessageEntity.STATUS_QUEUED, null)
        enqueuePendingSyncWorker()
    }

    suspend fun discardPendingMessage(localId: String) {
        pendingDao.deleteByLocalId(localId)
    }

    suspend fun deleteMessage(messageId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.deleteMessage(body = DeleteMessageRequestDto(messageId = messageId))
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                messageDao.deleteMessageById(messageId)
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Failed to delete message"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun forwardMessage(
        targetBatchId: Int,
        messageText: String,
        attachmentId: Long?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = if (attachmentId != null && attachmentId > 0L) {
                apiService.forwardAttachment(
                    body = ForwardMessageRequestDto(
                        batchId = targetBatchId,
                        forwardAttachmentId = attachmentId,
                        messageText = messageText
                    )
                )
            } else {
                apiService.sendMessage(
                    body = SendMessageRequestDto(
                        batchId = targetBatchId,
                        messageText = messageText,
                        idempotencyKey = UUID.randomUUID().toString()
                    )
                )
            }
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Forward failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadUriAttachment(
        batchId: Int,
        uri: Uri,
        caption: String,
        parentId: Long?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val meta = resolveUriMetadata(uri)
            val category = UploadValidator.inferCategory(meta.fileName, meta.mimeType)
            val mediaType = (meta.mimeType ?: "application/octet-stream").toMediaTypeOrNull()

            // Stream directly from ContentResolver so 50 MB files never load into heap ByteArray
            val streamingBody = object : RequestBody() {
                override fun contentType(): MediaType? = mediaType
                override fun contentLength(): Long = if (meta.sizeBytes > 0L) meta.sizeBytes else -1L
                override fun writeTo(sink: BufferedSink) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        sink.writeAll(input.source())
                    } ?: throw IllegalStateException("Cannot open selected file")
                }
            }

            val filePart = MultipartBody.Part.createFormData("file", meta.fileName, streamingBody)
            val textMedia = "text/plain".toMediaTypeOrNull()

            val response = apiService.uploadAttachment(
                file = filePart,
                batchId = batchId.toString().toRequestBody(textMedia),
                fileCategory = category.toRequestBody(textMedia),
                caption = caption.toRequestBody(textMedia),
                messageText = caption.toRequestBody(textMedia),
                parentId = parentId?.toString()?.toRequestBody(textMedia)
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                refreshBatchMessages(batchId)
                Result.success(Unit)
            } else {
                if (response.code() == 403) refreshBatches()
                Result.failure(IllegalStateException(body?.error ?: "Upload failed (HTTP ${response.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendTyping(batchId: Int, isTyping: Boolean) = withContext(Dispatchers.IO) {
        try {
            apiService.sendTyping(TypingRequestDto(batchId = batchId, isTyping = isTyping))
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    suspend fun fetchTypingUsers(batchId: Int): List<TypingUserDto> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.getTypingUsers(batchId = batchId)
            if (res.isSuccessful && res.body()?.success == true) {
                res.body()?.typingUsers.orEmpty()
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchAppCircleEvents(batchId: Int): AppCircleEventsResponseDto? = withContext(Dispatchers.IO) {
        try {
            val res = apiService.getAppCircleEvents(batchId = batchId)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) body else null
        } catch (_: Exception) {
            // Silent graceful fallback if app_events.php is not yet uploaded or offline
            null
        }
    }

    suspend fun postAppMarkRead(batchId: Int, lastReadMessageId: Long) = withContext(Dispatchers.IO) {
        if (lastReadMessageId <= 0L) return@withContext
        try {
            apiService.postAppMarkRead(
                body = AppMarkReadRequestDto(
                    batchId = batchId,
                    lastReadMessageId = lastReadMessageId
                )
            )
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    suspend fun postAppDelivered(batchId: Int, lastDeliveredMessageId: Long) = withContext(Dispatchers.IO) {
        if (lastDeliveredMessageId <= 0L) return@withContext
        try {
            apiService.postAppDelivered(
                body = AppDeliveredRequestDto(
                    batchId = batchId,
                    lastDeliveredMessageId = lastDeliveredMessageId
                )
            )
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    suspend fun postAppHeartbeat(batchId: Int) = withContext(Dispatchers.IO) {
        try {
            apiService.postAppHeartbeat(body = AppHeartbeatRequestDto(batchId = batchId))
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    suspend fun toggleReaction(batchId: Int, messageId: Long, reaction: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val res = apiService.toggleReaction(ReactRequestDto(messageId = messageId, reaction = reaction))
                if (res.isSuccessful && res.body()?.success == true) {
                    refreshBatchMessages(batchId)
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(res.body()?.error ?: "Reaction failed"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun togglePin(batchId: Int, messageId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val res = apiService.togglePin(PinRequestDto(messageId = messageId))
                if (res.isSuccessful && res.body()?.success == true) {
                    refreshBatchMessages(batchId)
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(res.body()?.error ?: "Pin failed"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchCircleInfo(batchId: Int): Result<CircleInfoResponseDto> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.getCircleInfo(batchId)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Unable to load circle info"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCircleMedia(batchId: Int, tab: String): Result<List<AttachmentDto>> =
        withContext(Dispatchers.IO) {
            try {
                val res = apiService.getCircleMedia(batchId = batchId, tab = tab)
                val body = res.body()
                if (res.isSuccessful && body?.success == true) {
                    Result.success(body.items)
                } else {
                    Result.failure(IllegalStateException(body?.error ?: "Unable to load media"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveDraft(batchId: Int, text: String, replyToId: Long?) {
        if (text.isBlank() && replyToId == null) {
            draftDao.deleteDraft(batchId)
        } else {
            draftDao.upsert(DraftEntity(batchId = batchId, draftText = text, replyToMessageId = replyToId))
        }
    }

    suspend fun loadDraft(batchId: Int): DraftEntity? = draftDao.getDraft(batchId)

    data class UriFileMeta(val fileName: String, val sizeBytes: Long, val mimeType: String?)

    fun resolveUriMetadata(uri: Uri): UriFileMeta {
        var name = "attachment"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        val mime = context.contentResolver.getType(uri)
        return UriFileMeta(fileName = name, sizeBytes = size, mimeType = mime)
    }

    private fun enqueuePendingSyncWorker() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<PendingMessageWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                PendingMessageWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                req
            )
        } catch (_: Throwable) {
            // Safe no-op in isolated unit tests
        }
    }

    private fun MessageDto.toEntity(batchId: Int): MessageEntity {
        val groupedReactions = if (reactions.isEmpty()) {
            null
        } else {
            reactions.groupBy { it.reaction }
                .entries
                .joinToString("|") { (emoji, list) -> "$emoji:${list.sumOf { it.count.coerceAtLeast(1) }}" }
        }
        return MessageEntity(
            id = id,
            batchId = batchId,
            groupId = groupId,
            senderId = senderId,
            senderRole = senderRole,
            senderName = senderName,
            messageType = messageType,
            messageText = messageText,
            statusReplyText = statusReplyText,
            parentId = parentId,
            replySenderName = replyTo?.senderName,
            replyText = replyTo?.messageText,
            replyType = replyTo?.messageType,
            isPinned = isPinned,
            isEdited = isEdited,
            reactionsSummary = groupedReactions,
            createdAt = createdAt,
            createdAtMs = DateFormatters.parseServerTimestampMs(createdAt)
        )
    }

    private fun AttachmentDto.toEntity(batchId: Int, fallbackMessageId: Long): AttachmentEntity {
        val resolvedStream = resolveAttachmentUrl(streamUrl, fileUrl, storagePath)
        val resolvedFile = resolveAttachmentUrl(fileUrl, streamUrl, storagePath)
        return AttachmentEntity(
            id = id,
            messageId = if (messageId > 0L) messageId else fallbackMessageId,
            batchId = batchId,
            category = category,
            originalFilename = originalFilename.ifBlank { storagePath.substringAfterLast('/') },
            storagePath = storagePath,
            fileUrl = resolvedFile,
            streamUrl = resolvedStream,
            mimeType = mimeType,
            fileSize = fileSize,
            voiceDurationSec = voiceDurationSeconds
        )
    }

    companion object {
        fun resolveAttachmentUrl(
            streamUrl: String?,
            fileUrl: String?,
            storagePath: String?
        ): String {
            val candidate = streamUrl?.takeIf { it.isNotBlank() }
                ?: fileUrl?.takeIf { it.isNotBlank() }
            if (candidate != null) {
                return when {
                    candidate.startsWith("http://") || candidate.startsWith("https://") -> candidate
                    candidate.startsWith("/") -> "${AppConfig.MAIN_SITE_URL}$candidate"
                    else -> "${AppConfig.CHAT_API_BASE_URL}$candidate"
                }
            }
            val encoded = URLEncoder.encode(storagePath.orEmpty(), "UTF-8")
            return "${AppConfig.CHAT_API_BASE_URL}file.php?f=$encoded"
        }
    }
}
