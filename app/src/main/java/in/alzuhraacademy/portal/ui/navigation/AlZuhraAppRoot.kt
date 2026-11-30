package `in`.alzuhraacademy.portal.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import `in`.alzuhraacademy.portal.AppContainer
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.config.RouteDecision
import `in`.alzuhraacademy.portal.core.network.SessionEvent
import `in`.alzuhraacademy.portal.data.local.CacheStats
import `in`.alzuhraacademy.portal.data.local.UserPreferencesSnapshot
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.remote.dto.NotificationPreferencesRequestDto
import `in`.alzuhraacademy.portal.data.repository.AuthState
import `in`.alzuhraacademy.portal.push.ForegroundPushBanner
import `in`.alzuhraacademy.portal.push.ForegroundPushBus
import `in`.alzuhraacademy.portal.push.NotificationHelper
import `in`.alzuhraacademy.portal.ui.admin.AdminUsersScreen
import `in`.alzuhraacademy.portal.ui.auth.BootSplashScreen
import `in`.alzuhraacademy.portal.ui.auth.LoginScreen
import `in`.alzuhraacademy.portal.ui.auth.SessionKickoutDialog
import `in`.alzuhraacademy.portal.ui.auth.WelcomeAuthScreen
import `in`.alzuhraacademy.portal.ui.auth.launchPortalGoogleSignIn
import `in`.alzuhraacademy.portal.ui.chat.ChatThreadScreen
import `in`.alzuhraacademy.portal.ui.circles.CirclesListPane
import `in`.alzuhraacademy.portal.ui.info.CircleInfoScreen
import `in`.alzuhraacademy.portal.ui.settings.SettingsScreen
import `in`.alzuhraacademy.portal.ui.stories.StoryUploadSheet
import `in`.alzuhraacademy.portal.ui.stories.StoryViewerScreen
import `in`.alzuhraacademy.portal.ui.theme.AlZuhraTheme
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.UrduScriptFont
import `in`.alzuhraacademy.portal.ui.viewers.ImageLightboxScreen
import `in`.alzuhraacademy.portal.ui.viewers.InAppPdfViewerScreen
import `in`.alzuhraacademy.portal.ui.webview.DashboardWebViewScreen
import `in`.alzuhraacademy.portal.ui.webview.openInExternalBrowserOrApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed class AppDeepLink {
    data class SsoCallback(val ssoToken: String, val deviceToken: String?) : AppDeepLink()
    data class OpenChatThread(val batchId: Int) : AppDeepLink()
    data class OpenWebView(val url: String) : AppDeepLink()
}

private sealed class SecondaryDestination {
    data object None : SecondaryDestination()
    data class CircleInfo(val batchId: Int) : SecondaryDestination()
    data object Settings : SecondaryDestination()
    data object AdminUsers : SecondaryDestination()
    data class PdfViewer(val attachment: AttachmentEntity) : SecondaryDestination()
    data class DashboardWebView(val url: String) : SecondaryDestination()
}

@Composable
fun AlZuhraAppRoot(
    container: AppContainer,
    incomingDeepLink: AppDeepLink?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by container.preferencesStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = UserPreferencesSnapshot()
    )
    val authState by container.authRepository.authState.collectAsStateWithLifecycle()
    val circles by container.chatRepository.observeCircles().collectAsStateWithLifecycle(initialValue = emptyList())
    val storiesByBatch by container.storyRepository.storiesByBatch.collectAsStateWithLifecycle()

    var showCredentialLogin by remember { mutableStateOf(false) }
    var loginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var ssoProcessing by remember { mutableStateOf(false) }
    var ssoError by remember { mutableStateOf<String?>(null) }

    var activeBatchId by remember { mutableStateOf<Int?>(null) }
    var secondaryDest by remember { mutableStateOf<SecondaryDestination>(SecondaryDestination.None) }
    var pendingPostAuthDeepLink by remember { mutableStateOf<AppDeepLink?>(null) }

    // Modal overlays
    var viewingStoriesBatch by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var uploadingStoryBatch by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var lightboxMedia by remember { mutableStateOf<Pair<String, String?>?>(null) }

    // Foreground push banner & snackbar
    var activePushBanner by remember { mutableStateOf<ForegroundPushBanner?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    var cacheStats by remember { mutableStateOf(CacheStats(0, 0, 0L)) }

    fun showToast(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Request POST_NOTIFICATIONS runtime permission on Android 13+ after authentication
    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch { container.pushTokenManager.fetchAndRegisterFcmToken() }
        }
    }

    // Boot session verification
    LaunchedEffect(Unit) {
        container.authRepository.verifyExistingSession()
    }

    // Listen for HTTP 401 Single-Device Kickout globally
    LaunchedEffect(Unit) {
        container.sessionEventBus.events.collect { event ->
            if (event is SessionEvent.Kicked) {
                activeBatchId = null
                secondaryDest = SecondaryDestination.None
                viewingStoriesBatch = null
                uploadingStoryBatch = null
                lightboxMedia = null
                container.audioPlaybackController.stopAll()
                container.authRepository.handleSessionKicked()
            }
        }
    }

    // Collect foreground FCM banners (auto-dismiss after 4.5s)
    LaunchedEffect(Unit) {
        ForegroundPushBus.banners.collect { banner ->
            activePushBanner = banner
            delay(AppConfig.TOAST_DURATION_MS)
            if (activePushBanner == banner) activePushBanner = null
        }
    }

    // Handle incoming Deep Links & SSO callbacks
    LaunchedEffect(incomingDeepLink, authState) {
        val link = incomingDeepLink ?: return@LaunchedEffect
        when (link) {
            is AppDeepLink.SsoCallback -> {
                onDeepLinkConsumed()
                ssoProcessing = true
                ssoError = null
                container.authRepository.exchangeSsoCallback(link.ssoToken, link.deviceToken)
                    .onSuccess { showCredentialLogin = false }
                    .onFailure { ssoError = it.message ?: "Portal sign-in failed" }
                ssoProcessing = false
            }
            is AppDeepLink.OpenChatThread -> {
                if (authState is AuthState.Authenticated) {
                    activeBatchId = link.batchId
                    secondaryDest = SecondaryDestination.None
                    onDeepLinkConsumed()
                } else {
                    pendingPostAuthDeepLink = link
                    onDeepLinkConsumed()
                }
            }
            is AppDeepLink.OpenWebView -> {
                if (authState is AuthState.Authenticated) {
                    secondaryDest = SecondaryDestination.DashboardWebView(link.url)
                    onDeepLinkConsumed()
                } else {
                    pendingPostAuthDeepLink = link
                    onDeepLinkConsumed()
                }
            }
        }
    }

    // Execute deferred deep link once authenticated + trigger Android 13+ notification permission + pollers
    LaunchedEffect(authState) {
        if (authState is AuthState.Authenticated) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationHelper.hasNotificationPermission(context)
            ) {
                postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val deferred = pendingPostAuthDeepLink
            if (deferred != null) {
                pendingPostAuthDeepLink = null
                when (deferred) {
                    is AppDeepLink.OpenChatThread -> {
                        activeBatchId = deferred.batchId
                        secondaryDest = SecondaryDestination.None
                    }
                    is AppDeepLink.OpenWebView -> {
                        secondaryDest = SecondaryDestination.DashboardWebView(deferred.url)
                    }
                    else -> {}
                }
            }
        }
    }

    // 5s Batches Poller while authenticated
    LaunchedEffect(authState) {
        if (authState !is AuthState.Authenticated) return@LaunchedEffect
        while (isActive) {
            container.chatRepository.refreshBatches()
            delay(AppConfig.POLL_BATCHES_MS)
        }
    }

    // 15s Stories Poller while authenticated
    LaunchedEffect(authState) {
        if (authState !is AuthState.Authenticated) return@LaunchedEffect
        while (isActive) {
            container.storyRepository.refreshStories()
            delay(AppConfig.POLL_STORIES_MS)
        }
    }

    fun handleInAppUrlClick(url: String) {
        when (val decision = container.routePolicy.evaluate(url)) {
            is RouteDecision.NativeChat -> {
                if (decision.batchId != null) {
                    activeBatchId = decision.batchId
                    secondaryDest = SecondaryDestination.None
                }
            }
            is RouteDecision.InAppWebView -> {
                secondaryDest = SecondaryDestination.DashboardWebView(decision.url)
            }
            else -> openInExternalBrowserOrApp(context, url)
        }
    }

    AlZuhraTheme(
        darkTheme = prefs.darkTheme,
        urduScriptFont = UrduScriptFont.fromKey(prefs.urduFont)
    ) {
        val colors = LocalAlZuhraColors.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.appBackground)
        ) {
            when (val state = authState) {
                AuthState.Checking -> BootSplashScreen()

                is AuthState.Unauthenticated -> {
                    if (showCredentialLogin) {
                        LoginScreen(
                            isLoading = loginLoading,
                            errorMessage = loginError,
                            onSubmit = { u, p ->
                                loginLoading = true
                                loginError = null
                                scope.launch {
                                    container.authRepository.loginWithCredentials(u, p)
                                        .onSuccess {
                                            showCredentialLogin = false
                                            loginError = null
                                        }
                                        .onFailure { err ->
                                            loginError = err.message ?: "Sign-in failed"
                                        }
                                    loginLoading = false
                                }
                            },
                            onPortalGoogleLogin = { launchPortalGoogleSignIn(context) },
                            onBack = {
                                showCredentialLogin = false
                                loginError = null
                            }
                        )
                    } else {
                        WelcomeAuthScreen(
                            isDarkTheme = prefs.darkTheme,
                            onToggleTheme = {
                                scope.launch {
                                    val next = !prefs.darkTheme
                                    container.preferencesStore.setDarkTheme(next)
                                    container.secureTokenStore.syncCookieToWebView(darkTheme = next)
                                }
                            },
                            onOpenCredentialLogin = { showCredentialLogin = true },
                            onPortalGoogleLogin = { launchPortalGoogleSignIn(context) },
                            isProcessingSso = ssoProcessing,
                            ssoErrorMessage = ssoError
                        )
                    }

                    if (!state.kickedNotice.isNullOrBlank()) {
                        SessionKickoutDialog(
                            message = state.kickedNotice,
                            onAcknowledge = { container.authRepository.clearKickoutNotice() }
                        )
                    }
                }

                is AuthState.Authenticated -> {
                    val user = state.user

                    when (val dest = secondaryDest) {
                        is SecondaryDestination.DashboardWebView -> {
                            DashboardWebViewScreen(
                                initialUrl = dest.url,
                                isDarkTheme = prefs.darkTheme,
                                routePolicy = container.routePolicy,
                                secureTokenStore = container.secureTokenStore,
                                mediaRepository = container.mediaRepository,
                                onNavigateToNativeChat = { bId ->
                                    if (bId != null) activeBatchId = bId
                                    secondaryDest = SecondaryDestination.None
                                },
                                onTriggerLogout = {
                                    secondaryDest = SecondaryDestination.None
                                    scope.launch { container.authRepository.logout() }
                                },
                                onTriggerKicked = {
                                    secondaryDest = SecondaryDestination.None
                                    scope.launch { container.authRepository.handleSessionKicked() }
                                },
                                onShowToast = ::showToast,
                                onClose = { secondaryDest = SecondaryDestination.None }
                            )
                        }

                        SecondaryDestination.Settings -> {
                            SettingsScreen(
                                user = user,
                                prefs = prefs,
                                circles = circles,
                                cacheStats = cacheStats,
                                onRefreshCacheStats = {
                                    cacheStats = container.mediaRepository.getCacheStats()
                                },
                                onToggleDarkTheme = { dark ->
                                    scope.launch {
                                        container.preferencesStore.setDarkTheme(dark)
                                        container.secureTokenStore.syncCookieToWebView(darkTheme = dark)
                                    }
                                },
                                onSelectUrduFont = { fontKey ->
                                    scope.launch {
                                        container.preferencesStore.setUrduFont(fontKey)
                                    }
                                },
                                onToggleGlobalNotifications = { enabled ->
                                    scope.launch {
                                        container.preferencesStore.setNotificationsEnabled(enabled)
                                        try {
                                            container.apiService.updateNotificationPreferences(
                                                body = NotificationPreferencesRequestDto(
                                                    notificationsEnabled = enabled,
                                                    mutedBatches = prefs.mutedBatches.toList()
                                                )
                                            )
                                        } catch (_: Exception) {
                                        }
                                    }
                                },
                                onToggleCircleMute = { batchId ->
                                    scope.launch {
                                        val updated = container.preferencesStore.toggleBatchMute(batchId)
                                        try {
                                            container.apiService.updateNotificationPreferences(
                                                body = NotificationPreferencesRequestDto(
                                                    notificationsEnabled = prefs.notificationsEnabled,
                                                    mutedBatches = updated.toList()
                                                )
                                            )
                                        } catch (_: Exception) {
                                        }
                                    }
                                },
                                onSyncFcmToken = { container.pushTokenManager.fetchAndRegisterFcmToken() },
                                onClearMediaCache = { container.mediaRepository.clearMediaCache() },
                                onSignOut = {
                                    secondaryDest = SecondaryDestination.None
                                    activeBatchId = null
                                    container.audioPlaybackController.stopAll()
                                    container.authRepository.logout()
                                },
                                onShowToast = ::showToast,
                                onBack = { secondaryDest = SecondaryDestination.None }
                            )
                        }

                        SecondaryDestination.AdminUsers -> {
                            AdminUsersScreen(
                                onLoadUsers = { s, r -> container.adminRepository.listUsers(s, r) },
                                onUpdateUser = { req -> container.adminRepository.updateUser(req) },
                                onOpenAdminDetailsWebView = {
                                    secondaryDest = SecondaryDestination.DashboardWebView(AppConfig.ADMIN_DETAILS_URL)
                                },
                                onShowToast = ::showToast,
                                onBack = { secondaryDest = SecondaryDestination.None }
                            )
                        }

                        is SecondaryDestination.CircleInfo -> {
                            val circle = circles.firstOrNull { it.batchId == dest.batchId }
                            if (circle != null) {
                                CircleInfoScreen(
                                    circle = circle,
                                    allCircles = circles,
                                    chatRepository = container.chatRepository,
                                    mediaRepository = container.mediaRepository,
                                    onOpenImage = { url, cap -> lightboxMedia = url to cap },
                                    onOpenPdf = { att -> secondaryDest = SecondaryDestination.PdfViewer(att) },
                                    onShowToast = ::showToast,
                                    onBack = { secondaryDest = SecondaryDestination.None }
                                )
                            } else {
                                secondaryDest = SecondaryDestination.None
                            }
                        }

                        is SecondaryDestination.PdfViewer -> {
                            InAppPdfViewerScreen(
                                attachment = dest.attachment,
                                mediaRepository = container.mediaRepository,
                                onShowToast = ::showToast,
                                onBack = { secondaryDest = SecondaryDestination.None }
                            )
                        }

                        SecondaryDestination.None -> {
                            // Responsive Master-Detail: >= 768.dp Tablet Two-Pane vs < 768.dp Phone Single-Pane
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val isExpanded = maxWidth >= 768.dp

                                LaunchedEffect(isExpanded, circles.size) {
                                    if (isExpanded && activeBatchId == null && circles.isNotEmpty()) {
                                        activeBatchId = circles.first().batchId
                                    }
                                }

                                val activeCircle = circles.firstOrNull { it.batchId == activeBatchId }

                                if (isExpanded) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        CirclesListPane(
                                            user = user,
                                            circles = circles,
                                            activeBatchId = activeBatchId,
                                            storiesByBatch = storiesByBatch,
                                            mutedBatches = prefs.mutedBatches,
                                            isDarkTheme = prefs.darkTheme,
                                            onSelectCircle = { activeBatchId = it.batchId },
                                            onOpenStoriesForBatch = { bId, title -> viewingStoriesBatch = bId to title },
                                            onOpenStoryUpload = { bId ->
                                                val t = circles.firstOrNull { it.batchId == bId }?.title ?: "Circle"
                                                uploadingStoryBatch = bId to t
                                            },
                                            onToggleTheme = {
                                                scope.launch {
                                                    val next = !prefs.darkTheme
                                                    container.preferencesStore.setDarkTheme(next)
                                                    container.secureTokenStore.syncCookieToWebView(darkTheme = next)
                                                }
                                            },
                                            onOpenSettings = { secondaryDest = SecondaryDestination.Settings },
                                            onOpenDashboard = {
                                                secondaryDest = SecondaryDestination.DashboardWebView(AppConfig.DASHBOARD_URL)
                                            },
                                            onOpenAdminUsers = { secondaryDest = SecondaryDestination.AdminUsers },
                                            modifier = Modifier.width(340.dp).fillMaxHeight()
                                        )
                                        VerticalDivider(color = colors.border, thickness = 1.dp)
                                        if (activeCircle != null) {
                                            ChatThreadScreen(
                                                circle = activeCircle,
                                                allCircles = circles,
                                                user = user,
                                                storiesForBatch = storiesByBatch[activeCircle.batchId].orEmpty(),
                                                chatRepository = container.chatRepository,
                                                audioController = container.audioPlaybackController,
                                                showBackButton = false,
                                                onBack = {},
                                                onOpenCircleInfo = { secondaryDest = SecondaryDestination.CircleInfo(activeCircle.batchId) },
                                                onOpenStories = { viewingStoriesBatch = activeCircle.batchId to activeCircle.title },
                                                onOpenStoryUpload = { uploadingStoryBatch = activeCircle.batchId to activeCircle.title },
                                                onOpenPayFees = {
                                                    secondaryDest = SecondaryDestination.DashboardWebView(AppConfig.STUDENT_PAYMENTS_URL)
                                                },
                                                onOpenImageLightbox = { url, cap -> lightboxMedia = url to cap },
                                                onOpenPdfViewer = { att -> secondaryDest = SecondaryDestination.PdfViewer(att) },
                                                onDownloadAttachment = { att ->
                                                    scope.launch {
                                                        container.mediaRepository.saveToDeviceDownloads(
                                                            url = att.fileUrl,
                                                            fileName = att.originalFilename,
                                                            mimeType = att.mimeType,
                                                            isImage = att.category == "images"
                                                        ).onSuccess { showToast("Saved ${att.originalFilename}") }
                                                            .onFailure { showToast(it.message ?: "Download failed") }
                                                    }
                                                },
                                                onClickUrl = ::handleInAppUrlClick,
                                                onShowToast = ::showToast,
                                                modifier = Modifier.weight(1f).fillMaxHeight()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.chat_select_circle_prompt),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.textMuted
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Compact phone single-pane: Circles List OR Chat Thread with explicit TopAppBar Back button
                                    if (activeCircle != null) {
                                        ChatThreadScreen(
                                            circle = activeCircle,
                                            allCircles = circles,
                                            user = user,
                                            storiesForBatch = storiesByBatch[activeCircle.batchId].orEmpty(),
                                            chatRepository = container.chatRepository,
                                            audioController = container.audioPlaybackController,
                                            showBackButton = true,
                                            onBack = { activeBatchId = null },
                                            onOpenCircleInfo = { secondaryDest = SecondaryDestination.CircleInfo(activeCircle.batchId) },
                                            onOpenStories = { viewingStoriesBatch = activeCircle.batchId to activeCircle.title },
                                            onOpenStoryUpload = { uploadingStoryBatch = activeCircle.batchId to activeCircle.title },
                                            onOpenPayFees = {
                                                secondaryDest = SecondaryDestination.DashboardWebView(AppConfig.STUDENT_PAYMENTS_URL)
                                            },
                                            onOpenImageLightbox = { url, cap -> lightboxMedia = url to cap },
                                            onOpenPdfViewer = { att -> secondaryDest = SecondaryDestination.PdfViewer(att) },
                                            onDownloadAttachment = { att ->
                                                scope.launch {
                                                    container.mediaRepository.saveToDeviceDownloads(
                                                        url = att.fileUrl,
                                                        fileName = att.originalFilename,
                                                        mimeType = att.mimeType,
                                                        isImage = att.category == "images"
                                                    ).onSuccess { showToast("Saved ${att.originalFilename}") }
                                                        .onFailure { showToast(it.message ?: "Download failed") }
                                                }
                                            },
                                            onClickUrl = ::handleInAppUrlClick,
                                            onShowToast = ::showToast
                                        )
                                    } else {
                                        CirclesListPane(
                                            user = user,
                                            circles = circles,
                                            activeBatchId = null,
                                            storiesByBatch = storiesByBatch,
                                            mutedBatches = prefs.mutedBatches,
                                            isDarkTheme = prefs.darkTheme,
                                            onSelectCircle = { activeBatchId = it.batchId },
                                            onOpenStoriesForBatch = { bId, title -> viewingStoriesBatch = bId to title },
                                            onOpenStoryUpload = { bId ->
                                                val t = circles.firstOrNull { it.batchId == bId }?.title ?: "Circle"
                                                uploadingStoryBatch = bId to t
                                            },
                                            onToggleTheme = {
                                                scope.launch {
                                                    val next = !prefs.darkTheme
                                                    container.preferencesStore.setDarkTheme(next)
                                                    container.secureTokenStore.syncCookieToWebView(darkTheme = next)
                                                }
                                            },
                                            onOpenSettings = { secondaryDest = SecondaryDestination.Settings },
                                            onOpenDashboard = {
                                                secondaryDest = SecondaryDestination.DashboardWebView(AppConfig.DASHBOARD_URL)
                                            },
                                            onOpenAdminUsers = { secondaryDest = SecondaryDestination.AdminUsers }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 24h Story Viewer Modal
                    val storyPair = viewingStoriesBatch
                    if (storyPair != null) {
                        val (batchId, title) = storyPair
                        val storyList = storiesByBatch[batchId].orEmpty()
                        if (storyList.isNotEmpty()) {
                            StoryViewerScreen(
                                circleTitle = title,
                                stories = storyList,
                                isAdmin = user.role == "admin",
                                onMarkViewed = { sId ->
                                    scope.launch { container.storyRepository.markViewed(sId) }
                                },
                                onReply = { sId, replyText ->
                                    val res = container.storyRepository.replyToStory(sId, replyText)
                                    if (res.isSuccess) {
                                        container.chatRepository.refreshBatchMessages(batchId)
                                    }
                                    res
                                },
                                onLoadViews = { sId -> container.storyRepository.fetchStoryViews(sId) },
                                onDelete = { sId -> container.storyRepository.deleteStory(sId) },
                                onDismiss = { viewingStoriesBatch = null }
                            )
                        } else {
                            viewingStoriesBatch = null
                        }
                    }

                    // Admin Story Upload Sheet
                    val uploadPair = uploadingStoryBatch
                    if (uploadPair != null && user.role == "admin") {
                        StoryUploadSheet(
                            batchId = uploadPair.first,
                            circleTitle = uploadPair.second,
                            onUpload = { bId, uri, name, mime, cap ->
                                container.storyRepository.uploadStory(bId, uri, name, mime, cap)
                            },
                            onDismiss = { uploadingStoryBatch = null }
                        )
                    }

                    // Image Lightbox Overlay
                    val lb = lightboxMedia
                    if (lb != null) {
                        ImageLightboxScreen(
                            url = lb.first,
                            caption = lb.second,
                            onDownload = {
                                scope.launch {
                                    container.mediaRepository.saveToDeviceDownloads(
                                        url = lb.first,
                                        fileName = "alzuhra_${System.currentTimeMillis()}.jpg",
                                        mimeType = "image/jpeg",
                                        isImage = true
                                    ).onSuccess { showToast("Saved image to gallery") }
                                        .onFailure { showToast(it.message ?: "Save failed") }
                                }
                            },
                            onDismiss = { lightboxMedia = null }
                        )
                    }
                }
            }

            // Foreground Push Toast Banner (4.5s matching App.jsx)
            AnimatedVisibility(
                visible = activePushBanner != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                val banner = activePushBanner
                if (banner != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.5.dp, Emerald500),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                activePushBanner = null
                                if (banner.batchId != null) {
                                    activeBatchId = banner.batchId
                                    secondaryDest = SecondaryDestination.None
                                } else if (!banner.url.isNullOrBlank()) {
                                    handleInAppUrlClick(banner.url)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = banner.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = banner.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
            )
        }
    }
}
