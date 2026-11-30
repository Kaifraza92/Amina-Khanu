package `in`.alzuhraacademy.portal.ui.webview

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.config.RouteDecision
import `in`.alzuhraacademy.portal.core.config.RoutePolicy
import `in`.alzuhraacademy.portal.core.security.SecureTokenStore
import `in`.alzuhraacademy.portal.data.repository.MediaRepository
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Bridges client-side jsPDF.save(), canvas.toDataURL(), and blob: downloads
 * (invoices, receipts, marksheets) cleanly to Android Downloads via MediaStore.
 */
class AlZuhraDownloadBridge(
    private val routePolicy: RoutePolicy,
    private val currentUrlProvider: () -> String?,
    private val mediaRepository: MediaRepository,
    private val scope: CoroutineScope,
    private val onSavedMessage: (String) -> Unit
) {
    @JavascriptInterface
    fun saveBase64File(base64Data: String, fileName: String, mimeType: String) {
        val origin = currentUrlProvider()
        if (!routePolicy.isTrustedAcademyOrigin(origin)) return

        val pureBase64 = base64Data.substringAfter("base64,", base64Data)
        val cleanName = fileName.ifBlank { "alzuhra_document_${System.currentTimeMillis()}" }
        val cleanMime = mimeType.ifBlank { "application/pdf" }

        scope.launch {
            try {
                val bytes = Base64.decode(pureBase64, Base64.DEFAULT)
                val isImg = cleanMime.startsWith("image/", ignoreCase = true)
                mediaRepository.saveBytesToPublicStorage(
                    bytes = bytes,
                    fileName = cleanName,
                    mimeType = cleanMime,
                    isImage = isImg
                ).onSuccess {
                    onSavedMessage("Saved $cleanName to Downloads")
                }.onFailure { err ->
                    onSavedMessage("Download failed: ${err.message}")
                }
            } catch (e: Exception) {
                onSavedMessage("Download decode error: ${e.message}")
            }
        }
    }
}

/**
 * Keeps browser WebPush isolated from native Android FCM while exposing a no-op/info bridge
 * for pages that check for window.AlZuhraPushBridge.
 */
class AlZuhraPushBridge(
    private val routePolicy: RoutePolicy,
    private val currentUrlProvider: () -> String?
) {
    @JavascriptInterface
    fun isNativeAndroidPushManaged(): Boolean {
        return routePolicy.isTrustedAcademyOrigin(currentUrlProvider())
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DashboardWebViewScreen(
    initialUrl: String,
    isDarkTheme: Boolean,
    routePolicy: RoutePolicy,
    secureTokenStore: SecureTokenStore,
    mediaRepository: MediaRepository,
    onNavigateToNativeChat: (batchId: Int?) -> Unit,
    onTriggerLogout: () -> Unit,
    onTriggerKicked: () -> Unit,
    onShowToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isPaymentCheckoutActive by remember { mutableStateOf(routePolicy.isPaymentHost(initialUrl)) }

    // File chooser state (supports CSV, images, and camera capture)
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        pendingFileCallback = null
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            pendingFileCallback?.onReceiveValue(arrayOf(uri))
        } else {
            pendingFileCallback?.onReceiveValue(null)
        }
        pendingFileCallback = null
        pendingCameraUri = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val uri = pendingCameraUri
        if (granted && uri != null) {
            cameraCaptureLauncher.launch(uri)
        } else {
            pendingCameraUri = null
            fileChooserLauncher.launch(arrayOf("image/*", "*/*"))
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun handleUrlNavigation(url: String): Boolean {
        if (routePolicy.isPaymentHost(url)) {
            isPaymentCheckoutActive = true
        }
        return when (val decision = routePolicy.evaluate(url, isPaymentActive = isPaymentCheckoutActive)) {
            is RouteDecision.NativeChat -> {
                onNavigateToNativeChat(decision.batchId)
                true
            }
            RouteDecision.LogoutTrigger -> {
                onTriggerLogout()
                true
            }
            RouteDecision.KickedToLogin -> {
                onTriggerKicked()
                true
            }
            is RouteDecision.UpiOrPaymentIntent -> {
                launchExternalPaymentIntent(context, decision.url, onShowToast)
                true
            }
            is RouteDecision.ExternalAppOrBrowser -> {
                openInExternalBrowserOrApp(context, decision.url)
                true
            }
            is RouteDecision.InAppWebView -> false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("dashboard_webview_screen")
    ) {
        Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (wv != null && wv.canGoBack()) wv.goBack() else onClose()
                        },
                        modifier = Modifier.testTag("webview_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pageTitle.ifBlank { stringResource(R.string.dashboard_title) },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrl.removePrefix("https://"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val wv = webViewRef ?: return@IconButton
                            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                            val jobName = pageTitle.ifBlank { "Al Zuhra Document" }
                            printManager?.print(
                                jobName,
                                wv.createPrintDocumentAdapter(jobName),
                                PrintAttributes.Builder().build()
                            )
                        },
                        modifier = Modifier.testTag("webview_print_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = stringResource(R.string.dashboard_print_pdf), tint = colors.textPrimary)
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.dashboard_refresh), tint = colors.textPrimary)
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("webview_close_to_chat_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dashboard_back_to_chat), tint = colors.textPrimary)
                    }
                }
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = colors.textPrimary
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // Pre-load CookieManager synchronization so zero second login is ever prompted
                    secureTokenStore.syncCookieToWebView(darkTheme = isDarkTheme)

                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            supportMultipleWindows()
                            setSupportMultipleWindows(true)
                            javaScriptCanOpenWindowsAutomatically = true
                            allowFileAccess = false
                            allowContentAccess = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            userAgentString = userAgentString + AppConfig.WEBVIEW_USER_AGENT_SUFFIX
                        }

                        addJavascriptInterface(
                            AlZuhraDownloadBridge(
                                routePolicy = routePolicy,
                                currentUrlProvider = { currentUrl },
                                mediaRepository = mediaRepository,
                                scope = scope,
                                onSavedMessage = onShowToast
                            ),
                            "AlZuhraDownloadBridge"
                        )
                        addJavascriptInterface(
                            AlZuhraPushBridge(
                                routePolicy = routePolicy,
                                currentUrlProvider = { currentUrl }
                            ),
                            "AlZuhraPushBridge"
                        )

                        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                            if (url.startsWith("blob:") || url.startsWith("data:")) {
                                evaluateJavascript(buildBlobFetchScript(url, URLUtil.guessFileName(url, contentDisposition, mimetype), mimetype), null)
                            } else {
                                enqueueStandardDownload(ctx, url, userAgent, contentDisposition, mimetype, onShowToast)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val target = request?.url?.toString() ?: return false
                                return handleUrlNavigation(target)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    if (routePolicy.isPaymentHost(url)) {
                                        isPaymentCheckoutActive = true
                                    } else if (url.contains("/dashboard/student/index.php") ||
                                        url.contains("/verify-payment.php")
                                    ) {
                                        isPaymentCheckoutActive = false
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                // Inject blob:/data: download interceptor AND disable browser WebPush inside WebView
                                view?.evaluateJavascript(WEBVIEW_BRIDGE_INJECTION_JS, null)
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val tempWebView = WebView(ctx).apply {
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                            val popupUrl = req?.url?.toString() ?: return true
                                            if (!handleUrlNavigation(popupUrl)) {
                                                webViewRef?.loadUrl(popupUrl)
                                            }
                                            return true
                                        }
                                    }
                                }
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                transport?.webView = tempWebView
                                resultMsg?.sendToTarget()
                                return true
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = filePathCallback

                                if (fileChooserParams?.isCaptureEnabled == true) {
                                    try {
                                        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
                                        val file = File(dir, "WV_${System.currentTimeMillis()}.jpg")
                                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                                        pendingCameraUri = uri
                                        val hasCamPerm = ContextCompat.checkSelfPermission(
                                            ctx,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCamPerm) {
                                            cameraCaptureLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                        return true
                                    } catch (_: Exception) {
                                        // Fall back to document picker
                                    }
                                }
                                val acceptTypes = fileChooserParams?.acceptTypes
                                    ?.filter { it.isNotBlank() }
                                    ?.toTypedArray()
                                    ?.takeIf { it.isNotEmpty() }
                                    ?: arrayOf("*/*")
                                fileChooserLauncher.launch(acceptTypes)
                                return true
                            }
                        }

                        loadUrl(initialUrl)
                    }
                }
            )
        }
    }
}

private fun enqueueStandardDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    onShowToast: (String) -> Unit
) {
    try {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val cookie = CookieManager.getInstance().getCookie(url)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setMimeType(mimeType)
            if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
            if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)
        onShowToast("Downloading $fileName…")
    } catch (e: Exception) {
        onShowToast("Download error: ${e.message}")
    }
}

private fun launchExternalPaymentIntent(
    context: Context,
    url: String,
    onShowToast: (String) -> Unit
) {
    try {
        val intent = if (url.startsWith("intent://", ignoreCase = true)) {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onShowToast("No compatible UPI or payment app installed.")
    } catch (e: Exception) {
        onShowToast("Unable to launch payment app: ${e.message}")
    }
}

fun openInExternalBrowserOrApp(context: Context, url: String) {
    val uri = Uri.parse(url)
    try {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            val host = uri.host?.lowercase().orEmpty()
            // Native apps (Meet, Zoom, WhatsApp, YouTube) work better via ACTION_VIEW
            if (host.contains("meet.google.com") || host.contains("zoom.us") ||
                host.contains("wa.me") || host.contains("whatsapp.com") ||
                host.contains("youtube.com") || host.contains("youtu.be")
            ) {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
            }
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}

private fun buildBlobFetchScript(blobUrl: String, fileName: String, mimeType: String?): String {
    val safeUrl = blobUrl.replace("'", "\\'")
    val safeName = fileName.replace("'", "\\'")
    val safeMime = (mimeType ?: "application/pdf").replace("'", "\\'")
    return """
        (function() {
            var u = '$safeUrl';
            if (u.indexOf('data:') === 0) {
                if (window.AlZuhraDownloadBridge) {
                    window.AlZuhraDownloadBridge.saveBase64File(u, '$safeName', '$safeMime');
                }
                return;
            }
            fetch(u).then(function(r){ return r.blob(); }).then(function(b){
                var reader = new FileReader();
                reader.onloadend = function() {
                    if (window.AlZuhraDownloadBridge) {
                        window.AlZuhraDownloadBridge.saveBase64File(reader.result, '$safeName', b.type || '$safeMime');
                    }
                };
                reader.readAsDataURL(b);
            }).catch(function(){});
        })();
    """.trimIndent()
}

private val WEBVIEW_BRIDGE_INJECTION_JS = """
(function() {
    if (window.__alzuhraAndroidInjected) return;
    window.__alzuhraAndroidInjected = true;

    // 1. Keep browser push disabled inside WebView so native Android FCM never collides
    try {
        if ('Notification' in window) {
            Notification.requestPermission = function() { return Promise.resolve('denied'); };
        }
        window.__ALZUHRA_DISABLE_WEB_PUSH__ = true;
    } catch (e) {}

    // 2. Intercept <a download href="blob:..."> and <a download href="data:..."> (jsPDF / canvas / marksheets / invoices)
    document.addEventListener('click', function(ev) {
        var el = ev.target;
        while (el && el.tagName !== 'A') { el = el.parentElement; }
        if (!el || !el.href) return;
        var href = el.href;
        if (href.indexOf('blob:') === 0 || href.indexOf('data:') === 0) {
            ev.preventDefault();
            var fname = el.getAttribute('download') || ('alzuhra_' + Date.now() + '.pdf');
            if (href.indexOf('data:') === 0) {
                var mimeMatch = href.match(/^data:([^;]+);/);
                var mime = mimeMatch ? mimeMatch[1] : 'application/octet-stream';
                if (window.AlZuhraDownloadBridge) {
                    window.AlZuhraDownloadBridge.saveBase64File(href, fname, mime);
                }
            } else {
                fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
                    var reader = new FileReader();
                    reader.onloadend = function() {
                        if (window.AlZuhraDownloadBridge) {
                            window.AlZuhraDownloadBridge.saveBase64File(reader.result, fname, blob.type || 'application/pdf');
                        }
                    };
                    reader.readAsDataURL(blob);
                }).catch(function(){});
            }
        }
    }, true);
})();
""".trimIndent()
