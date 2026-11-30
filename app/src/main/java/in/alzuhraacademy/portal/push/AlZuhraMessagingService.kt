package `in`.alzuhraacademy.portal.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import `in`.alzuhraacademy.portal.AlZuhraApp
import `in`.alzuhraacademy.portal.core.config.RoutePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

data class ForegroundPushBanner(
    val title: String,
    val body: String,
    val type: String,
    val batchId: Int?,
    val url: String?
)

object ForegroundPushBus {
    @Volatile
    var activeBatchId: Int? = null

    @Volatile
    var isAppForeground: Boolean = false

    private val _banners = MutableSharedFlow<ForegroundPushBanner>(extraBufferCapacity = 8)
    val banners: SharedFlow<ForegroundPushBanner> = _banners.asSharedFlow()

    fun emitBanner(banner: ForegroundPushBanner) {
        _banners.tryEmit(banner)
    }
}

class AlZuhraMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = application as? AlZuhraApp ?: return
        val container = app.container
        serviceScope.launch {
            if (!container.secureTokenStore.getDeviceToken().isNullOrBlank()) {
                container.pushTokenManager.subscribeTokenWithServer(token)
            } else {
                container.preferencesStore.saveFcmToken(token, synced = false)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val app = application as? AlZuhraApp ?: return
        val container = app.container

        val data = remoteMessage.data
        val type = data["type"].orEmpty().ifBlank { "announcement" }
        val url = data["url"] ?: data["click_action"]
        val batchId = data["batch_id"]?.toIntOrNull() ?: RoutePolicy.extractBatchIdFromUrl(url)
        val senderName = data["sender_name"].orEmpty()
        val messageId = data["message_id"]
        val title = remoteMessage.notification?.title ?: data["title"].orEmpty().ifBlank { "Al Zuhra Portal" }
        val body = remoteMessage.notification?.body ?: data["body"].orEmpty()

        serviceScope.launch {
            val prefs = container.preferencesStore.getSnapshot()
            if (!prefs.notificationsEnabled) return@launch
            if (batchId != null && batchId.toString() in prefs.mutedBatches) return@launch

            if (ForegroundPushBus.isAppForeground) {
                // Suppress OS popup if user is already viewing this exact circle
                if (batchId != null && ForegroundPushBus.activeBatchId == batchId) {
                    return@launch
                }
                ForegroundPushBus.emitBanner(
                    ForegroundPushBanner(
                        title = title,
                        body = body.ifBlank { "New update received" },
                        type = type,
                        batchId = batchId,
                        url = url
                    )
                )
            } else {
                if (type == "chat_message" && batchId != null) {
                    NotificationHelper.showChatNotification(
                        context = applicationContext,
                        batchId = batchId,
                        circleTitle = title,
                        senderName = senderName.ifBlank { title },
                        body = body,
                        targetUrl = url,
                        messageId = messageId
                    )
                } else {
                    NotificationHelper.showGeneralNotification(
                        context = applicationContext,
                        type = type,
                        title = title,
                        body = body,
                        targetUrl = url,
                        batchId = batchId?.toString()
                    )
                }
            }
        }
    }
}
