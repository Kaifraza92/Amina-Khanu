package `in`.alzuhraacademy.portal

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.config.RouteDecision
import `in`.alzuhraacademy.portal.core.config.RoutePolicy
import `in`.alzuhraacademy.portal.push.ForegroundPushBus
import `in`.alzuhraacademy.portal.push.NotificationHelper
import `in`.alzuhraacademy.portal.ui.navigation.AlZuhraAppRoot
import `in`.alzuhraacademy.portal.ui.navigation.AppDeepLink

class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<AppDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseIntent(intent)

        val container = (application as AlZuhraApp).container

        setContent {
            AlZuhraAppRoot(
                container = container,
                incomingDeepLink = pendingDeepLink,
                onDeepLinkConsumed = { pendingDeepLink = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        ForegroundPushBus.isAppForeground = true
    }

    override fun onStop() {
        super.onStop()
        ForegroundPushBus.isAppForeground = false
    }

    private fun parseIntent(intent: Intent?) {
        if (intent == null) return

        // 1. Check Custom Scheme SSO Callback (alzuhra://auth?token=...&sso=...) and Android App Links
        val dataUri = intent.data
        if (dataUri != null) {
            if (dataUri.scheme == AppConfig.AUTH_CALLBACK_SCHEME &&
                dataUri.host == AppConfig.AUTH_CALLBACK_HOST
            ) {
                val sso = dataUri.getQueryParameter("sso") ?: dataUri.getQueryParameter("sso_token")
                val token = dataUri.getQueryParameter("token")
                if (!sso.isNullOrBlank()) {
                    pendingDeepLink = AppDeepLink.SsoCallback(ssoToken = sso, deviceToken = token)
                    return
                }
            }

            val rawUrl = dataUri.toString()
            val policy = (application as? AlZuhraApp)?.container?.routePolicy ?: RoutePolicy(RoutePolicy.defaultConfig())
            when (val decision = policy.evaluate(rawUrl)) {
                is RouteDecision.NativeChat -> {
                    decision.batchId?.let {
                        pendingDeepLink = AppDeepLink.OpenChatThread(it)
                        return
                    }
                }
                is RouteDecision.InAppWebView -> {
                    pendingDeepLink = AppDeepLink.OpenWebView(decision.url)
                    return
                }
                else -> {}
            }
        }

        // 2. Check FCM Notification Tap Extras (Foreground, Background, & Terminated states)
        val extras = intent.extras ?: return
        val pushType = extras.getString(NotificationHelper.EXTRA_PUSH_TYPE)
        val pushUrl = extras.getString(NotificationHelper.EXTRA_PUSH_URL) ?: extras.getString("click_action")
        val batchIdExtra = extras.getString(NotificationHelper.EXTRA_PUSH_BATCH_ID)?.toIntOrNull()
            ?: RoutePolicy.extractBatchIdFromUrl(pushUrl)

        when {
            (pushType == "chat_message" || (batchIdExtra != null && pushUrl?.contains("chat") == true)) && batchIdExtra != null -> {
                pendingDeepLink = AppDeepLink.OpenChatThread(batchIdExtra)
            }
            !pushUrl.isNullOrBlank() -> {
                val policy = (application as? AlZuhraApp)?.container?.routePolicy ?: RoutePolicy(RoutePolicy.defaultConfig())
                when (val decision = policy.evaluate(pushUrl)) {
                    is RouteDecision.NativeChat -> {
                        decision.batchId?.let { pendingDeepLink = AppDeepLink.OpenChatThread(it) }
                    }
                    is RouteDecision.InAppWebView -> {
                        pendingDeepLink = AppDeepLink.OpenWebView(decision.url)
                    }
                    else -> {
                        pendingDeepLink = AppDeepLink.OpenWebView(pushUrl)
                    }
                }
            }
        }
    }
}
