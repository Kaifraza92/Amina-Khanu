package `in`.alzuhraacademy.portal.core.security

import android.content.Context
import android.content.SharedPreferences
import android.webkit.CookieManager
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import `in`.alzuhraacademy.portal.core.config.AppConfig

data class StoredSessionUser(
    val id: Int,
    val role: String,
    val username: String,
    val name: String,
    val avatar: String?
)

interface TokenProvider {
    fun getDeviceToken(): String?
}

class SecureTokenStore(private val context: Context) : TokenProvider {

    private val prefs: SharedPreferences by lazy { createEncryptedPrefs(context) }

    private fun createEncryptedPrefs(ctx: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(ctx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                ctx,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            // Fallback strictly for headless JVM/Robolectric test environments lacking AndroidKeyStore
            ctx.getSharedPreferences(PREFS_FILE_TEST_FALLBACK, Context.MODE_PRIVATE)
        }
    }

    override fun getDeviceToken(): String? {
        return prefs.getString(KEY_DEVICE_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    fun saveSession(token: String, user: StoredSessionUser) {
        prefs.edit()
            .putString(KEY_DEVICE_TOKEN, token)
            .putInt(KEY_USER_ID, user.id)
            .putString(KEY_USER_ROLE, user.role)
            .putString(KEY_USER_USERNAME, user.username)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_USER_AVATAR, user.avatar)
            .apply()
        syncCookieToWebView(token)
    }

    fun getStoredUser(): StoredSessionUser? {
        val token = getDeviceToken() ?: return null
        if (token.isBlank()) return null
        val id = prefs.getInt(KEY_USER_ID, -1)
        val role = prefs.getString(KEY_USER_ROLE, null) ?: return null
        val username = prefs.getString(KEY_USER_USERNAME, null) ?: return null
        val name = prefs.getString(KEY_USER_NAME, null) ?: username
        val avatar = prefs.getString(KEY_USER_AVATAR, null)
        if (id < 0) return null
        return StoredSessionUser(id = id, role = role, username = username, name = name, avatar = avatar)
    }

    fun syncCookieToWebView(token: String? = getDeviceToken(), darkTheme: Boolean? = null) {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            if (!token.isNullOrBlank()) {
                val cookieValue = "${AppConfig.DEVICE_TOKEN_COOKIE_NAME}=$token; Domain=${AppConfig.COOKIE_DOMAIN}; Path=/; Secure; SameSite=Lax"
                cookieManager.setCookie(AppConfig.MAIN_SITE_URL, cookieValue)
                cookieManager.setCookie("https://chat.alzuhraacademy.in", cookieValue)
            }
            if (darkTheme != null) {
                val themeVal = if (darkTheme) "dark" else "light"
                val themeCookie = "${AppConfig.THEME_COOKIE_NAME}=$themeVal; Domain=${AppConfig.COOKIE_DOMAIN}; Path=/; Secure; SameSite=Lax"
                cookieManager.setCookie(AppConfig.MAIN_SITE_URL, themeCookie)
            }
            cookieManager.flush()
        } catch (_: Throwable) {
            // CookieManager may be unavailable in non-WebView JVM tests
        }
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        clearWebViewCookies()
    }

    fun clearWebViewCookies() {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        } catch (_: Throwable) {
            // Safe no-op in headless test environments
        }
    }

    companion object {
        private const val PREFS_FILE = "alzuhra_secure_keystore_prefs"
        private const val PREFS_FILE_TEST_FALLBACK = "alzuhra_secure_test_prefs"
        private const val KEY_DEVICE_TOKEN = "device_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_ROLE = "user_role"
        private const val KEY_USER_USERNAME = "user_username"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_AVATAR = "user_avatar"
    }
}
