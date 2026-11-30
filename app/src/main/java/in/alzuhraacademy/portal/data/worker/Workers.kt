package `in`.alzuhraacademy.portal.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import `in`.alzuhraacademy.portal.AlZuhraApp
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import `in`.alzuhraacademy.portal.data.remote.dto.SendMessageRequestDto

class PendingMessageWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AlZuhraApp ?: return Result.success()
        val container = app.container
        if (container.secureTokenStore.getDeviceToken().isNullOrBlank()) {
            return Result.success()
        }

        val pendingDao = container.database.pendingMessageDao()
        val pendingItems = pendingDao.getRetryablePending()
        if (pendingItems.isEmpty()) return Result.success()

        var needsRetry = false
        for (item in pendingItems) {
            try {
                val response = container.apiService.sendMessage(
                    SendMessageRequestDto(
                        batchId = item.batchId,
                        messageText = item.messageText,
                        parentId = item.parentId,
                        idempotencyKey = item.idempotencyKey
                    )
                )
                val body = response.body()
                when {
                    response.isSuccessful && body?.success == true -> {
                        pendingDao.deleteByLocalId(item.localId)
                        container.chatRepository.refreshBatchMessages(item.batchId)
                    }
                    response.code() in 400..499 -> {
                        // Never exact-retry 4xx errors (e.g., 403 fee_restricted or 401 unauthorized)
                        pendingDao.updateStatus(
                            localId = item.localId,
                            status = PendingMessageEntity.STATUS_FAILED,
                            errorMessage = body?.error ?: "Failed (HTTP ${response.code()})"
                        )
                        if (response.code() == 403) {
                            container.chatRepository.refreshBatches()
                        }
                    }
                    else -> {
                        pendingDao.updateStatus(
                            localId = item.localId,
                            status = PendingMessageEntity.STATUS_QUEUED,
                            errorMessage = "Server error HTTP ${response.code()}"
                        )
                        needsRetry = true
                    }
                }
            } catch (e: Exception) {
                pendingDao.updateStatus(
                    localId = item.localId,
                    status = PendingMessageEntity.STATUS_QUEUED,
                    errorMessage = e.message ?: "Offline — queued for retry"
                )
                needsRetry = true
            }
        }
        return if (needsRetry) Result.retry() else Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "alzuhra_pending_messages_sync"
    }
}

class FcmTokenSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AlZuhraApp ?: return Result.success()
        val container = app.container
        if (container.secureTokenStore.getDeviceToken().isNullOrBlank()) {
            return Result.success()
        }
        val snapshot = container.preferencesStore.getSnapshot()
        val token = snapshot.fcmToken
        val res = if (!token.isNullOrBlank()) {
            container.pushTokenManager.subscribeTokenWithServer(token)
        } else {
            container.pushTokenManager.fetchAndRegisterFcmToken()
        }
        return if (res.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "alzuhra_fcm_token_sync"
    }
}
