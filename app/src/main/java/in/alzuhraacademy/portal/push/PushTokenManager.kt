package `in`.alzuhraacademy.portal.push

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.data.local.PreferencesStore
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import `in`.alzuhraacademy.portal.data.remote.dto.PushSubscribeRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.PushUnsubscribeRequestDto
import `in`.alzuhraacademy.portal.data.worker.FcmTokenSyncWorker
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class PushTokenManager(
    private val context: Context,
    private val apiService: ChatApiService,
    private val preferencesStore: PreferencesStore
) {

    fun isFirebaseConfigured(): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun fetchAndRegisterFcmToken(): Result<String> {
        if (!isFirebaseConfigured()) {
            return Result.failure(IllegalStateException("Firebase google-services.json for alzuhra-shop not yet bundled."))
        }
        val token = fetchFirebaseToken()
            ?: return Result.failure(IllegalStateException("Unable to fetch FCM registration token."))
        return subscribeTokenWithServer(token)
    }

    suspend fun subscribeTokenWithServer(fcmToken: String): Result<String> {
        if (fcmToken.length < 40) {
            return Result.failure(IllegalArgumentException("Invalid FCM token length"))
        }
        preferencesStore.saveFcmToken(fcmToken, synced = false)
        return try {
            val response = apiService.subscribePush(
                body = PushSubscribeRequestDto(
                    fcmToken = fcmToken,
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    browser = "AndroidNative",
                    os = "Android ${Build.VERSION.RELEASE}",
                    platform = AppConfig.PLATFORM_ANDROID_APK
                )
            )
            if (response.isSuccessful && response.body()?.success == true) {
                preferencesStore.saveFcmToken(fcmToken, synced = true)
                Result.success(fcmToken)
            } else {
                scheduleBackgroundRetry()
                Result.failure(IllegalStateException(response.body()?.error ?: "FCM subscribe HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            scheduleBackgroundRetry()
            Result.failure(e)
        }
    }

    suspend fun unsubscribeAndDeleteToken() {
        val currentToken = preferencesStore.getSnapshot().fcmToken
        if (!currentToken.isNullOrBlank()) {
            try {
                apiService.unsubscribePush(
                    body = PushUnsubscribeRequestDto(deviceToken = currentToken)
                )
            } catch (_: Exception) {
                // Best-effort server unsubscribe before token deletion
            }
        }
        if (isFirebaseConfigured()) {
            try {
                suspendCancellableCoroutine<Unit> { cont ->
                    FirebaseMessaging.getInstance().deleteToken()
                        .addOnCompleteListener {
                            if (cont.isActive) cont.resume(Unit)
                        }
                }
            } catch (_: Throwable) {
                // Safe ignore
            }
        }
    }

    private suspend fun fetchFirebaseToken(): String? = suspendCancellableCoroutine { cont ->
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (cont.isActive) cont.resume(token)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }

    fun scheduleBackgroundRetry() {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val work = OneTimeWorkRequestBuilder<FcmTokenSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                FcmTokenSyncWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                work
            )
        } catch (_: Throwable) {
            // WorkManager may not be initialized in isolated unit tests
        }
    }
}
