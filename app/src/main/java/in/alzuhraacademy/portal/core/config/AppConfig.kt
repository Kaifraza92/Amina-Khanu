package `in`.alzuhraacademy.portal.core.config

object AppConfig {
    const val MAIN_SITE_URL = "https://alzuhraacademy.in"
    const val CHAT_API_BASE_URL = "https://alzuhraacademy.in/dashboard/chat-app/api/"
    const val DASHBOARD_URL = "https://alzuhraacademy.in/dashboard/"
    const val STUDENT_PAYMENTS_URL = "https://alzuhraacademy.in/dashboard/student/payments.php"
    const val ADMIN_DETAILS_URL = "https://alzuhraacademy.in/dashboard/admin/details.php"
    const val PORTAL_LOGIN_URL = "https://alzuhraacademy.in/login.php?app_callback=alzuhra://auth"
    const val PORTAL_LOGOUT_URL = "https://alzuhraacademy.in/logout.php"
    const val COOKIE_DOMAIN = ".alzuhraacademy.in"
    const val DEVICE_TOKEN_COOKIE_NAME = "alzuhra_device_token"
    const val THEME_COOKIE_NAME = "alzuhra_theme"
    const val AUTH_CALLBACK_SCHEME = "alzuhra"
    const val AUTH_CALLBACK_HOST = "auth"
    const val PLATFORM_ANDROID_APK = "android_apk"
    const val WEBVIEW_USER_AGENT_SUFFIX = " AlZuhraAndroidAPK/1.0"

    // Polling cadences (exact parity with React web client)
    const val POLL_BATCHES_MS = 5_000L
    const val POLL_MESSAGES_MS = 3_000L
    const val POLL_TYPING_MS = 2_500L
    const val POLL_STORIES_MS = 15_000L
    const val POLL_APP_EVENTS_MS = 4_000L
    const val HEARTBEAT_INTERVAL_MS = 20_000L
    const val TYPING_SEND_THROTTLE_MS = 3_000L
    const val TYPING_IDLE_STOP_MS = 5_000L

    // Archive, Cache & Upload Limits
    const val ARCHIVE_DAYS = 30L
    const val ARCHIVE_GRACE_MS = 60L * 60L * 1000L // 1 hour buffer matching indexedDb.js
    const val MAX_STORED_MESSAGES_PER_BATCH = 2_000
    const val MAX_MEDIA_FILE_BYTES = 20L * 1024L * 1024L // 20 MB
    const val MAX_MEDIA_TOTAL_BYTES = 120L * 1024L * 1024L // 120 MB
    const val MAX_MEDIA_ITEMS = 300
    const val MAX_UPLOAD_FILES = 25
    const val MAX_UPLOAD_FILE_BYTES = 50L * 1024L * 1024L // 50 MB
    const val MAX_VIDEO_DURATION_SECONDS = 300L
    const val STUDENT_DELETE_WINDOW_MS = 30L * 60L * 1000L // 30 minutes
    const val STORY_IMAGE_DURATION_MS = 5_000L
    const val STORY_VIDEO_DURATION_MS = 12_000L
    const val TOAST_DURATION_MS = 4_500L

    // Notification Channels (alzuhra_alerts matches FcmClient.php)
    const val CHANNEL_ALERTS = "alzuhra_alerts"
    const val CHANNEL_CHAT_MESSAGES = "alzuhra_chat_messages"
    const val CHANNEL_ANNOUNCEMENTS = "alzuhra_announcements"

    val ALLOWED_REACTIONS = listOf("👍", "❤️", "🤲", "💡", "👏", "⭐", "🔥")
}
