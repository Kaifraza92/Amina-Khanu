package `in`.alzuhraacademy.portal.core.config

import android.content.Context
import android.net.Uri
import org.json.JSONObject

sealed class RouteDecision {
    data class NativeChat(val batchId: Int?) : RouteDecision()
    data class InAppWebView(val url: String) : RouteDecision()
    data class ExternalAppOrBrowser(val url: String) : RouteDecision()
    data class UpiOrPaymentIntent(val url: String) : RouteDecision()
    data object LogoutTrigger : RouteDecision()
    data object KickedToLogin : RouteDecision()
}

data class AllowedHostRule(
    val host: String,
    val allowAllPaths: Boolean,
    val allowedPathPrefixes: List<String>
)

data class RoutePolicyConfig(
    val allowedInApp: List<AllowedHostRule>,
    val externalHosts: Set<String>,
    val alzuhraPublicPrefixes: List<String>,
    val allowedPaymentHosts: Set<String>,
    val allowBank3dsWhenPaymentActive: Boolean,
    val upiIntentSchemes: Set<String>
)

class RoutePolicy(private val config: RoutePolicyConfig) {

    fun evaluate(rawUrl: String, isPaymentActive: Boolean = false): RouteDecision {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return RouteDecision.ExternalAppOrBrowser(trimmed)

        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return RouteDecision.ExternalAppOrBrowser(trimmed)
        }

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme in config.upiIntentSchemes) {
            return RouteDecision.UpiOrPaymentIntent(trimmed)
        }
        if (scheme == "mailto" || scheme == "tel" || scheme == "whatsapp") {
            return RouteDecision.ExternalAppOrBrowser(trimmed)
        }
        if (scheme != "http" && scheme != "https") {
            return RouteDecision.ExternalAppOrBrowser(trimmed)
        }

        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty().ifEmpty { "/" }

        // 1. Intercept Chat URLs back to native Chat UI
        if (host == "chat.alzuhraacademy.in") {
            return RouteDecision.NativeChat(extractBatchId(uri))
        }
        if (host == "alzuhraacademy.in" && (
                path == "/chat" ||
                path.startsWith("/chat/") ||
                path == "/chat.php" ||
                path == "/dashboard/chat" ||
                path.startsWith("/dashboard/chat/")
            )
        ) {
            return RouteDecision.NativeChat(extractBatchId(uri))
        }

        // 2. Intercept logout / kicked login redirects inside Dashboard WebView
        if (host == "alzuhraacademy.in" || host == "auth.alzuhraacademy.in") {
            if (path.startsWith("/logout")) {
                return RouteDecision.LogoutTrigger
            }
            if (path.startsWith("/login") && uri.getQueryParameter("kicked") == "1") {
                return RouteDecision.KickedToLogin
            }
        }

        // 3. Payment gateway hosts (Cashfree SDK v3 & bank 3DS/OTP redirects during checkout)
        if (host in config.allowedPaymentHosts || config.allowedPaymentHosts.any { host.endsWith(".$it") }) {
            return RouteDecision.InAppWebView(trimmed)
        }

        // 4. Explicit external browser / native app rules
        if (host in config.externalHosts || config.externalHosts.any { host.endsWith(".$it") }) {
            return RouteDecision.ExternalAppOrBrowser(trimmed)
        }

        if (host == "alzuhraacademy.in") {
            if (config.alzuhraPublicPrefixes.any { prefix -> pathMatchesPrefix(path, prefix) }) {
                return RouteDecision.ExternalAppOrBrowser(trimmed)
            }
        }

        // 5. Allowed in-app host & prefix allowlist
        val hostRule = config.allowedInApp.firstOrNull { it.host.equals(host, ignoreCase = true) }
        if (hostRule != null) {
            if (hostRule.allowAllPaths || hostRule.allowedPathPrefixes.any { prefix -> pathMatchesPrefix(path, prefix) }) {
                return RouteDecision.InAppWebView(trimmed)
            }
        }

        // 6. Bank 3DS / ACS OTP pages while Cashfree checkout is actively in progress
        if (isPaymentActive && config.allowBank3dsWhenPaymentActive) {
            return RouteDecision.InAppWebView(trimmed)
        }

        return RouteDecision.ExternalAppOrBrowser(trimmed)
    }

    fun isPaymentHost(rawUrl: String): Boolean {
        val host = try {
            Uri.parse(rawUrl).host?.lowercase().orEmpty()
        } catch (_: Exception) {
            ""
        }
        return host in config.allowedPaymentHosts ||
            config.allowedPaymentHosts.any { host.endsWith(".$it") } ||
            rawUrl.contains("/payments.php", ignoreCase = true) ||
            rawUrl.contains("create-payment-order", ignoreCase = true)
    }

    fun isTrustedAcademyOrigin(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = try {
            Uri.parse(rawUrl)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        return scheme == "https" && (host == "alzuhraacademy.in" || host == "chat.alzuhraacademy.in")
    }

    companion object {
        private val TRAILING_BATCH_ID_REGEX = Regex("_(\\d+)$")

        fun extractBatchId(uri: Uri): Int? {
            uri.getQueryParameter("batch_id")?.toIntOrNull()?.let { return it }
            val segments = uri.pathSegments
            if (segments.isEmpty()) return null
            val last = segments.last()
            last.toIntOrNull()?.let { return it }
            TRAILING_BATCH_ID_REGEX.find(last)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
            return null
        }

        fun extractBatchIdFromUrl(rawUrl: String?): Int? {
            if (rawUrl.isNullOrBlank()) return null
            return try {
                extractBatchId(Uri.parse(rawUrl))
            } catch (_: Exception) {
                null
            }
        }

        private fun pathMatchesPrefix(path: String, prefix: String): Boolean {
            if (prefix == "/") return true
            if (prefix.endsWith("/")) {
                return path.startsWith(prefix, ignoreCase = true)
            }
            return path.equals(prefix, ignoreCase = true) ||
                path.startsWith("$prefix/", ignoreCase = true) ||
                path.startsWith("$prefix.", ignoreCase = true)
        }

        fun fromAssets(context: Context): RoutePolicy {
            return try {
                val jsonText = context.assets.open("app-allowed-routes.json").bufferedReader().use { it.readText() }
                fromJson(jsonText)
            } catch (_: Exception) {
                RoutePolicy(defaultConfig())
            }
        }

        fun fromJson(jsonText: String): RoutePolicy {
            val root = JSONObject(jsonText)
            val allowedInApp = mutableListOf<AllowedHostRule>()
            val allowedArr = root.optJSONArray("allowed_in_app")
            if (allowedArr != null) {
                for (i in 0 until allowedArr.length()) {
                    val obj = allowedArr.getJSONObject(i)
                    val prefixes = mutableListOf<String>()
                    val pArr = obj.optJSONArray("allowed_path_prefixes")
                    if (pArr != null) {
                        for (j in 0 until pArr.length()) {
                            prefixes.add(pArr.getString(j))
                        }
                    }
                    allowedInApp.add(
                        AllowedHostRule(
                            host = obj.getString("host"),
                            allowAllPaths = obj.optBoolean("allow_all_paths", false),
                            allowedPathPrefixes = prefixes
                        )
                    )
                }
            }

            val extObj = root.optJSONObject("external_browser_rules")
            val externalHosts = mutableSetOf<String>()
            val extHostsArr = extObj?.optJSONArray("hosts")
            if (extHostsArr != null) {
                for (i in 0 until extHostsArr.length()) {
                    externalHosts.add(extHostsArr.getString(i).lowercase())
                }
            }
            val publicPrefixes = mutableListOf<String>()
            val pubArr = extObj?.optJSONArray("alzuhra_public_prefixes")
            if (pubArr != null) {
                for (i in 0 until pubArr.length()) {
                    publicPrefixes.add(pubArr.getString(i))
                }
            }

            val payObj = root.optJSONObject("payment_gateway")
            val paymentHosts = mutableSetOf<String>()
            val payHostsArr = payObj?.optJSONArray("allowed_payment_hosts")
            if (payHostsArr != null) {
                for (i in 0 until payHostsArr.length()) {
                    paymentHosts.add(payHostsArr.getString(i).lowercase())
                }
            }
            val upiSchemes = mutableSetOf<String>()
            val upiArr = payObj?.optJSONArray("upi_intent_schemes")
            if (upiArr != null) {
                for (i in 0 until upiArr.length()) {
                    upiSchemes.add(upiArr.getString(i).lowercase())
                }
            }

            return RoutePolicy(
                RoutePolicyConfig(
                    allowedInApp = allowedInApp,
                    externalHosts = externalHosts,
                    alzuhraPublicPrefixes = publicPrefixes,
                    allowedPaymentHosts = paymentHosts,
                    allowBank3dsWhenPaymentActive = payObj?.optBoolean("allow_bank_3ds_redirects_when_payment_active", true) ?: true,
                    upiIntentSchemes = upiSchemes
                )
            )
        }

        fun defaultConfig(): RoutePolicyConfig = RoutePolicyConfig(
            allowedInApp = listOf(
                AllowedHostRule("chat.alzuhraacademy.in", true, listOf("/")),
                AllowedHostRule(
                    "alzuhraacademy.in",
                    false,
                    listOf(
                        "/dashboard", "/dashboard/", "/student", "/teacher", "/admin",
                        "/member", "/receipt", "/invoice", "/marksheet", "/result",
                        "/meeting", "/chat", "/login", "/logout", "/forgot-password",
                        "/verify-receipt", "/api/", "/assets/", "/__/auth/"
                    )
                ),
                AllowedHostRule(
                    "auth.alzuhraacademy.in",
                    false,
                    listOf("/login", "/logout", "/forgot-password", "/__/auth/", "/api/", "/assets/")
                )
            ),
            externalHosts = setOf(
                "shop.alzuhraacademy.in", "wa.me", "api.whatsapp.com",
                "www.youtube.com", "youtu.be", "zoom.us", "meet.google.com"
            ),
            alzuhraPublicPrefixes = listOf(
                "/courses", "/course", "/articles", "/article", "/blogs", "/qna",
                "/donate", "/donation", "/shop", "/faculty", "/teachers", "/naat",
                "/notices", "/syllabus", "/about", "/contact", "/admission",
                "/privacy", "/terms"
            ),
            allowedPaymentHosts = setOf(
                "sdk.cashfree.com", "payments.cashfree.com", "checkout.cashfree.com",
                "api.cashfree.com", "sandbox.cashfree.com"
            ),
            allowBank3dsWhenPaymentActive = true,
            upiIntentSchemes = setOf(
                "upi", "tez", "gpay", "phonepe", "paytmmp", "bhim", "cred", "amazonpay", "intent"
            )
        )
    }
}
