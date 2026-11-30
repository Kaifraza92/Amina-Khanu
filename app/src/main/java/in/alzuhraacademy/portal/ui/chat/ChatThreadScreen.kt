package `in`.alzuhraacademy.portal.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.core.security.StoredSessionUser
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.core.util.UploadCandidate
import `in`.alzuhraacademy.portal.core.util.UploadValidationResult
import `in`.alzuhraacademy.portal.core.util.UploadValidator
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageWithAttachments
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import `in`.alzuhraacademy.portal.data.remote.dto.AppCircleEventsResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.AppReceiptReaderDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryDto
import `in`.alzuhraacademy.portal.data.remote.dto.TypingUserDto
import `in`.alzuhraacademy.portal.data.repository.AudioPlaybackController
import `in`.alzuhraacademy.portal.data.repository.ChatRepository
import `in`.alzuhraacademy.portal.push.ForegroundPushBus
import `in`.alzuhraacademy.portal.ui.components.CircleGroupLogoAvatar
import `in`.alzuhraacademy.portal.ui.theme.Amber500
import `in`.alzuhraacademy.portal.ui.theme.Blue400
import `in`.alzuhraacademy.portal.ui.theme.Cyan400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Purple400
import `in`.alzuhraacademy.portal.ui.theme.Rose500
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    circle: CircleEntity,
    allCircles: List<CircleEntity>,
    user: StoredSessionUser,
    storiesForBatch: List<StoryDto>,
    chatRepository: ChatRepository,
    audioController: AudioPlaybackController,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenCircleInfo: () -> Unit,
    onOpenStories: () -> Unit,
    onOpenStoryUpload: () -> Unit,
    onOpenPayFees: () -> Unit,
    onOpenImageLightbox: (url: String, caption: String?) -> Unit,
    onOpenPdfViewer: (attachment: AttachmentEntity) -> Unit,
    onDownloadAttachment: (attachment: AttachmentEntity) -> Unit,
    onClickUrl: (url: String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAlZuhraColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val messages by chatRepository.observeMessages(circle.batchId).collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingMessages by chatRepository.observePendingMessages(circle.batchId).collectAsStateWithLifecycle(initialValue = emptyList())
    val serverCurrentUserId by chatRepository.currentChatUserId.collectAsStateWithLifecycle()
    val audioState by audioController.state.collectAsStateWithLifecycle()

    var composerText by remember(circle.batchId) { mutableStateOf("") }
    var replyTarget by remember(circle.batchId) { mutableStateOf<MessageEntity?>(null) }
    var pendingSingleDoc by remember(circle.batchId) { mutableStateOf<PendingAttachmentItem?>(null) }
    var previewMediaItems by remember { mutableStateOf<List<PendingAttachmentItem>>(emptyList()) }
    var uploadingProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    var typingUsers by remember(circle.batchId) { mutableStateOf<List<TypingUserDto>>(emptyList()) }
    var circleEvents by remember(circle.batchId) { mutableStateOf<AppCircleEventsResponseDto?>(null) }
    var lastPostedReadId by remember(circle.batchId) { mutableLongStateOf(0L) }
    var lastPostedDeliveredId by remember(circle.batchId) { mutableLongStateOf(0L) }
    var lastTypingPingMs by remember { mutableLongStateOf(0L) }
    var idleStopTypingJob by remember { mutableStateOf<Job?>(null) }

    // Search state
    var isSearchOpen by remember(circle.batchId) { mutableStateOf(false) }
    var searchQuery by remember(circle.batchId) { mutableStateOf("") }
    var searchCursor by remember(circle.batchId) { mutableIntStateOf(0) }
    var highlightedMsgId by remember { mutableStateOf<Long?>(null) }

    // Action sheets & dialogs
    var actionMessage by remember { mutableStateOf<MessageWithAttachments?>(null) }
    var receiptInfoMessage by remember { mutableStateOf<MessageWithAttachments?>(null) }
    var deleteConfirmMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var forwardMessage by remember { mutableStateOf<MessageWithAttachments?>(null) }

    // Camera capture URI holder
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFileName by remember { mutableStateOf("photo.jpg") }

    val listState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 6 && lastVisible < total - 3
        }
    }

    // Explicit BackHandler for compact mode
    BackHandler(enabled = showBackButton) {
        if (isSearchOpen) {
            isSearchOpen = false
            searchQuery = ""
        } else {
            onBack()
        }
    }

    // Track active batch in ForegroundPushBus so notifications for this open circle don't spam OS tray
    DisposableEffect(circle.batchId) {
        ForegroundPushBus.activeBatchId = circle.batchId
        onDispose {
            if (ForegroundPushBus.activeBatchId == circle.batchId) {
                ForegroundPushBus.activeBatchId = null
            }
            scope.launch {
                chatRepository.saveDraft(circle.batchId, composerText, replyTarget?.id)
                chatRepository.sendTyping(circle.batchId, false)
            }
        }
    }

    // Restore saved draft when switching circles
    LaunchedEffect(circle.batchId) {
        val draft = chatRepository.loadDraft(circle.batchId)
        if (draft != null && draft.draftText.isNotBlank()) {
            composerText = draft.draftText
        }
    }

    // 3s Messages Poller
    LaunchedEffect(circle.batchId) {
        while (isActive) {
            chatRepository.refreshBatchMessages(circle.batchId)
            delay(AppConfig.POLL_MESSAGES_MS)
        }
    }

    // 2.5s Typing Poller
    LaunchedEffect(circle.batchId) {
        while (isActive) {
            typingUsers = chatRepository.fetchTypingUsers(circle.batchId)
            delay(AppConfig.POLL_TYPING_MS)
        }
    }

    // 4s App-Only Events Poller (Read Receipts, Delivery Watermarks & Live Online Presence)
    LaunchedEffect(circle.batchId) {
        while (isActive) {
            val latest = chatRepository.fetchAppCircleEvents(circle.batchId)
            if (latest != null) {
                circleEvents = latest
            }
            delay(AppConfig.POLL_APP_EVENTS_MS)
        }
    }

    // 20s App-Only Online Presence Heartbeat
    LaunchedEffect(circle.batchId) {
        while (isActive) {
            chatRepository.postAppHeartbeat(circle.batchId)
            delay(AppConfig.HEARTBEAT_INTERVAL_MS)
        }
    }

    // Audio playback position ticker
    LaunchedEffect(audioState.isPlaying) {
        while (audioState.isPlaying) {
            audioController.refreshPosition()
            delay(250L)
        }
    }

    // Mark latest message delivered + read (both Room & app_events.php) and auto-scroll on new bottom message
    val latestMsgId = messages.lastOrNull()?.message?.id ?: 0L
    LaunchedEffect(circle.batchId, latestMsgId) {
        if (latestMsgId > 0L) {
            chatRepository.markCircleRead(circle.batchId, latestMsgId)
            if (latestMsgId > lastPostedDeliveredId) {
                lastPostedDeliveredId = latestMsgId
                chatRepository.postAppDelivered(circle.batchId, latestMsgId)
            }
            if (latestMsgId > lastPostedReadId) {
                lastPostedReadId = latestMsgId
                chatRepository.postAppMarkRead(circle.batchId, latestMsgId)
            }
        }
        val total = messages.size + pendingMessages.size
        if (total > 0 && !isSearchOpen && !showScrollToBottom) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    val searchMatches = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else messages.mapIndexedNotNull { idx, item ->
            val hit = item.message.messageText.orEmpty().lowercase().contains(q) ||
                item.message.senderName.lowercase().contains(q)
            if (hit) idx to item.message.id else null
        }
    }

    fun jumpToSearchMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
        searchCursor = wrapped
        val (listIndex, msgId) = searchMatches[wrapped]
        highlightedMsgId = msgId
        scope.launch {
            listState.animateScrollToItem(listIndex)
            delay(1800L)
            if (highlightedMsgId == msgId) highlightedMsgId = null
        }
    }

    fun handleSelectedUris(uris: List<Uri>, singleDocInline: Boolean = false) {
        if (uris.isEmpty()) return
        val candidates = mutableListOf<UploadCandidate>()
        val items = mutableListOf<PendingAttachmentItem>()
        for (uri in uris) {
            val meta = chatRepository.resolveUriMetadata(uri)
            val category = UploadValidator.inferCategory(meta.fileName, meta.mimeType)
            val durationSec = if (category == "videos") readVideoDurationSeconds(context, uri) else null
            candidates.add(
                UploadCandidate(
                    fileName = meta.fileName,
                    sizeBytes = meta.sizeBytes.coerceAtLeast(0L),
                    mimeType = meta.mimeType,
                    videoDurationSeconds = durationSec
                )
            )
            items.add(
                PendingAttachmentItem(
                    uri = uri,
                    fileName = meta.fileName,
                    sizeBytes = meta.sizeBytes.coerceAtLeast(0L),
                    mimeType = meta.mimeType,
                    category = category
                )
            )
        }
        when (val check = UploadValidator.validateBatch(candidates)) {
            is UploadValidationResult.Invalid -> {
                onShowToast(check.reason)
                return
            }
            UploadValidationResult.Valid -> {
                if (singleDocInline && items.size == 1 && items.first().category == "documents") {
                    pendingSingleDoc = items.first()
                } else {
                    previewMediaItems = items
                }
            }
        }
    }

    // Zero-permission Photo Picker & SAF pickers (Play Policy compliant)
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = AppConfig.MAX_UPLOAD_FILES)
    ) { uris -> handleSelectedUris(uris) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleSelectedUris(uris, singleDocInline = true) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris -> handleSelectedUris(uris) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            previewMediaItems = listOf(
                PendingAttachmentItem(
                    uri = uri,
                    fileName = pendingCameraFileName,
                    sizeBytes = chatRepository.resolveUriMetadata(uri).sizeBytes.coerceAtLeast(0L),
                    mimeType = "image/jpeg",
                    category = "images"
                )
            )
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val fileName = "IMG_${System.currentTimeMillis()}.jpg"
        val file = File(dir, fileName)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        pendingCameraFileName = fileName
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture() else onShowToast("Camera permission denied.")
    }

    fun onComposerTextChanged(updated: String) {
        composerText = updated
        val now = System.currentTimeMillis()
        if (updated.isNotBlank() && now - lastTypingPingMs >= AppConfig.TYPING_SEND_THROTTLE_MS) {
            lastTypingPingMs = now
            scope.launch { chatRepository.sendTyping(circle.batchId, true) }
        }
        idleStopTypingJob?.cancel()
        idleStopTypingJob = scope.launch {
            delay(AppConfig.TYPING_IDLE_STOP_MS)
            chatRepository.sendTyping(circle.batchId, false)
        }
    }

    fun triggerSend() {
        val doc = pendingSingleDoc
        val text = composerText.trim()
        val parentId = replyTarget?.id
        idleStopTypingJob?.cancel()
        scope.launch { chatRepository.sendTyping(circle.batchId, false) }

        if (doc != null) {
            uploadingProgress = 1 to 1
            scope.launch {
                chatRepository.uploadUriAttachment(circle.batchId, doc.uri, text, parentId)
                    .onSuccess {
                        pendingSingleDoc = null
                        composerText = ""
                        replyTarget = null
                    }
                    .onFailure { onShowToast(it.message ?: "Upload failed") }
                uploadingProgress = null
            }
        } else if (text.isNotEmpty()) {
            composerText = ""
            replyTarget = null
            scope.launch {
                chatRepository.sendMessage(circle.batchId, text, parentId)
                    .onFailure { err ->
                        onShowToast(err.message ?: "Message queued for retry")
                    }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.wallpaperBg)
            .statusBarsPadding()
    ) {
        // TopAppBar with EXPLICIT Back Button (fixing React missing-back UX bug)
        Surface(
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_top_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = colors.textPrimary
                            )
                        }
                    }

                    val onlineCount = circleEvents?.onlineCount ?: 0

                    CircleGroupLogoAvatar(
                        size = 40.dp,
                        hasActiveStory = storiesForBatch.isNotEmpty(),
                        showOnlineDot = onlineCount > 0,
                        modifier = Modifier
                            .clickable(onClick = onOpenCircleInfo)
                            .testTag("chat_header_group_logo")
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenCircleInfo)
                            .padding(horizontal = 4.dp)
                            .testTag("chat_header_info_trigger")
                    ) {
                        Text(
                            text = circle.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val activeLabel = when {
                            onlineCount == 1 -> stringResource(R.string.chat_active_now_singular)
                            onlineCount > 1 -> stringResource(R.string.chat_active_now_plural, onlineCount)
                            else -> null
                        }
                        val subtitle = when {
                            typingUsers.isNotEmpty() -> {
                                val names = typingUsers.joinToString(", ") { it.userName }
                                "$names typing…"
                            }
                            activeLabel != null && circle.teacherName.isNotBlank() ->
                                "${circle.teacherName} • $activeLabel"
                            activeLabel != null ->
                                "${circle.enrolledCount} seekers • $activeLabel"
                            circle.teacherName.isNotBlank() ->
                                "${circle.teacherName} • ${circle.enrolledCount} seekers"
                            else ->
                                "${circle.courseCode} • ${circle.enrolledCount} seekers"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (typingUsers.isNotEmpty() || onlineCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Emerald500)
                                )
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (typingUsers.isNotEmpty() || onlineCount > 0) Emerald500 else colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (storiesForBatch.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Emerald500.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Emerald500),
                            modifier = Modifier
                                .clickable(onClick = onOpenStories)
                                .testTag("chat_header_status_pill")
                        ) {
                            Text(
                                text = "Status (${storiesForBatch.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald500,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (user.role == "admin") {
                        IconButton(
                            onClick = onOpenStoryUpload,
                            modifier = Modifier.testTag("chat_header_add_story")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.stories_add_label),
                                tint = colors.textPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) searchQuery = ""
                        },
                        modifier = Modifier.testTag("chat_header_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = colors.textPrimary
                        )
                    }

                    IconButton(
                        onClick = onOpenCircleInfo,
                        modifier = Modifier.testTag("chat_header_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = stringResource(R.string.cd_circle_info),
                            tint = colors.textPrimary
                        )
                    }
                }

                // Expandable In-Chat Search Bar
                if (isSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                searchCursor = 0
                            },
                            placeholder = { Text(stringResource(R.string.chat_search_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.textPrimary,
                                unfocusedBorderColor = colors.border,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_search_input")
                        )
                        if (searchMatches.isNotEmpty()) {
                            Text(
                                text = "${searchCursor + 1}/${searchMatches.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            IconButton(onClick = { jumpToSearchMatch(searchCursor - 1) }) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match", tint = colors.textPrimary)
                            }
                            IconButton(onClick = { jumpToSearchMatch(searchCursor + 1) }) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match", tint = colors.textPrimary)
                            }
                        }
                        IconButton(onClick = {
                            isSearchOpen = false
                            searchQuery = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = colors.textSecondary)
                        }
                    }
                }
            }
        }

        // Fee / Upcoming / Completed Lock Banner
        if (!circle.canPost || circle.statusReason.equals("fee_restricted", ignoreCase = true)) {
            FeeRestrictedBanner(
                statusReason = circle.statusReason,
                statusMessage = circle.statusMessage,
                onPayFees = onOpenPayFees
            )
        }

        // Pinned message summary strip (if any message is pinned)
        val pinnedMessage = remember(messages) { messages.lastOrNull { it.message.isPinned } }
        if (pinnedMessage != null) {
            Surface(
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val idx = messages.indexOfFirst { it.message.id == pinnedMessage.message.id }
                        if (idx >= 0) {
                            scope.launch { listState.animateScrollToItem(idx) }
                        }
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = Amber500, modifier = Modifier.size(16.dp))
                    Text(
                        text = pinnedMessage.message.messageText?.ifBlank { "Pinned attachment" } ?: "Pinned message",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Message Feed with subtle 20dp Arabesque dot-grid wallpaper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 22.dp.toPx()
                val dotRadius = 1.dp.toPx()
                var x = step / 2f
                var col = 0
                while (x < size.width) {
                    var y = step / 2f
                    var row = 0
                    while (y < size.height) {
                        val r = if ((row + col) % 2 == 0) dotRadius * 1.15f else dotRadius * 0.75f
                        drawCircle(color = colors.wallpaperDot, radius = r, center = Offset(x, y))
                        y += step
                        row++
                    }
                    x += step
                    col++
                }
            }

            if (messages.isEmpty() && pendingMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircleGroupLogoAvatar(size = 64.dp)
                        Text(
                            text = stringResource(R.string.chat_empty_state),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                }
            } else {
                val maxReadByOthers = circleEvents?.maxReadByOthersId ?: 0L
                val maxDeliveredByOthers = circleEvents?.maxDeliveredByOthersId ?: 0L

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_messages_list"),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 14.dp)
                ) {
                    itemsIndexed(messages, key = { _, item -> "msg_${item.message.id}" }) { index, item ->
                        val prev = messages.getOrNull(index - 1)?.message
                        val currentDay = DateFormatters.getDayKey(item.message.createdAtMs)
                        val prevDay = prev?.let { DateFormatters.getDayKey(it.createdAtMs) }

                        if (currentDay != prevDay && currentDay.isNotEmpty()) {
                            DatePillSeparator(label = DateFormatters.getWhatsAppDateLabel(item.message.createdAtMs))
                        }

                        // Critical Identity Rule: compare senderId == current_user_id from messages.php!
                        val resolvedSelfId = serverCurrentUserId ?: -1
                        val isMe = resolvedSelfId > 0 && item.message.senderId == resolvedSelfId
                        val showSenderName = prev == null ||
                            currentDay != prevDay ||
                            prev.senderId != item.message.senderId ||
                            prev.senderRole != item.message.senderRole

                        val receiptStatus = when {
                            !isMe -> MessageReceiptStatus.SENT
                            maxReadByOthers > 0L && item.message.id <= maxReadByOthers -> MessageReceiptStatus.READ
                            maxDeliveredByOthers > 0L && item.message.id <= maxDeliveredByOthers -> MessageReceiptStatus.DELIVERED
                            else -> MessageReceiptStatus.SENT
                        }

                        MessageBubbleItem(
                            item = item,
                            isMe = isMe,
                            showSenderName = showSenderName,
                            searchQuery = searchQuery,
                            isSearchFocused = highlightedMsgId == item.message.id,
                            audioState = audioState,
                            receiptStatus = receiptStatus,
                            onClickReceiptInfo = if (isMe) {
                                { receiptInfoMessage = item }
                            } else {
                                null
                            },
                            onSwipeReply = { if (circle.canPost) replyTarget = item.message },
                            onLongPress = { actionMessage = item },
                            onOpenImage = onOpenImageLightbox,
                            onOpenPdf = onOpenPdfViewer,
                            onDownloadAttachment = onDownloadAttachment,
                            onToggleAudio = { audioController.togglePlayPause(it) },
                            onSeekAudio = { url, frac -> audioController.seekToFraction(url, frac) },
                            onClickUrl = onClickUrl,
                            onQuickReact = { emoji ->
                                scope.launch {
                                    chatRepository.toggleReaction(circle.batchId, item.message.id, emoji)
                                }
                            }
                        )
                    }

                    itemsIndexed(pendingMessages, key = { _, p -> "pending_${p.localId}" }) { _, pending ->
                        PendingMessageBubble(
                            pending = pending,
                            onRetry = { scope.launch { chatRepository.retryPendingMessage(pending.localId) } },
                            onDiscard = { scope.launch { chatRepository.discardPendingMessage(pending.localId) } }
                        )
                    }
                }

                // Floating Jump-to-Bottom Pill when scrolled up
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 14.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            val total = messages.size + pendingMessages.size
                            if (total > 0) {
                                scope.launch { listState.animateScrollToItem(total - 1) }
                            }
                        },
                        shape = CircleShape,
                        containerColor = colors.surfaceCard,
                        contentColor = colors.textPrimary,
                        modifier = Modifier.testTag("chat_scroll_to_bottom_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.chat_scroll_to_bottom),
                            tint = colors.textPrimary
                        )
                    }
                }
            }
        }

        // Composer OR Fee-Locked Footer
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        if (!circle.canPost || circle.statusReason.equals("fee_restricted", ignoreCase = true)) {
            FeeLockedComposerBar(
                statusReason = circle.statusReason,
                statusMessage = circle.statusMessage,
                onPayFees = onOpenPayFees
            )
        } else {
            MessageComposerBar(
                text = composerText,
                onTextChange = ::onComposerTextChanged,
                replyTarget = replyTarget,
                onClearReply = { replyTarget = null },
                pendingSingleDoc = pendingSingleDoc,
                onClearPendingDoc = { pendingSingleDoc = null },
                isUploading = uploadingProgress != null,
                onSend = ::triggerSend,
                onPickCamera = {
                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasCam) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onPickGallery = {
                    galleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onPickDocument = {
                    documentPicker.launch(
                        arrayOf(
                            "application/pdf",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "text/plain",
                            "application/zip",
                            "application/octet-stream"
                        )
                    )
                },
                onPickAudio = { audioPicker.launch("audio/*") }
            )
        }
    }

    // Media Preview Dialog
    if (previewMediaItems.isNotEmpty()) {
        MediaPreviewDialog(
            items = previewMediaItems,
            uploadingProgress = uploadingProgress,
            onRemoveItem = { idx ->
                previewMediaItems = previewMediaItems.filterIndexed { i, _ -> i != idx }
            },
            onConfirmUpload = { caption ->
                val queue = previewMediaItems
                val parentId = replyTarget?.id
                scope.launch {
                    queue.forEachIndexed { idx, item ->
                        uploadingProgress = (idx + 1) to queue.size
                        val capForFile = if (idx == 0) caption else ""
                        chatRepository.uploadUriAttachment(circle.batchId, item.uri, capForFile, parentId)
                            .onFailure { onShowToast("Upload failed (${item.fileName}): ${it.message}") }
                    }
                    uploadingProgress = null
                    previewMediaItems = emptyList()
                    replyTarget = null
                }
            },
            onDismiss = { previewMediaItems = emptyList() }
        )
    }

    // Long-Press Message Action Bottom Sheet
    val targetAction = actionMessage
    if (targetAction != null) {
        val msg = targetAction.message
        val isOwn = (serverCurrentUserId ?: -1) > 0 && msg.senderId == serverCurrentUserId
        val isStaff = user.role == "admin" || user.role == "teacher"
        val canDelete = isStaff || DateFormatters.canStudentDeleteMessage(isOwn, msg.createdAtMs)

        ModalBottomSheet(
            onDismissRequest = { actionMessage = null },
            containerColor = colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Quick reactions strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AppConfig.ALLOWED_REACTIONS.forEach { emoji ->
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier
                                .clickable {
                                    actionMessage = null
                                    scope.launch {
                                        chatRepository.toggleReaction(circle.batchId, msg.id, emoji)
                                    }
                                }
                                .padding(6.dp)
                        )
                    }
                }
                HorizontalDivider(color = colors.border)
                if (circle.canPost) {
                    ActionSheetRow(
                        icon = Icons.AutoMirrored.Filled.Reply,
                        label = "Reply",
                        tint = colors.textPrimary,
                        onClick = {
                            replyTarget = msg
                            actionMessage = null
                        }
                    )
                }
                if (!msg.messageText.isNullOrBlank()) {
                    val copiedToast = stringResource(R.string.chat_copied_toast)
                    ActionSheetRow(
                        icon = Icons.Filled.ContentCopy,
                        label = stringResource(R.string.chat_copy_text),
                        tint = colors.textPrimary,
                        onClick = {
                            clipboardManager.setText(AnnotatedString(msg.messageText))
                            actionMessage = null
                            onShowToast(copiedToast)
                        }
                    )
                }
                if (isOwn || isStaff) {
                    ActionSheetRow(
                        icon = Icons.Filled.Visibility,
                        label = stringResource(R.string.chat_message_info),
                        tint = Cyan400,
                        onClick = {
                            receiptInfoMessage = targetAction
                            actionMessage = null
                        }
                    )
                }
                ActionSheetRow(
                    icon = Icons.AutoMirrored.Filled.Forward,
                    label = "Forward to Circle",
                    tint = colors.textPrimary,
                    onClick = {
                        forwardMessage = targetAction
                        actionMessage = null
                    }
                )
                if (isStaff) {
                    ActionSheetRow(
                        icon = Icons.Filled.PushPin,
                        label = if (msg.isPinned) "Unpin Message" else "Pin Message",
                        tint = Amber500,
                        onClick = {
                            actionMessage = null
                            scope.launch {
                                chatRepository.togglePin(circle.batchId, msg.id)
                                    .onFailure { onShowToast(it.message ?: "Pin failed") }
                            }
                        }
                    )
                }
                if (canDelete) {
                    ActionSheetRow(
                        icon = Icons.Filled.Delete,
                        label = "Delete Message",
                        tint = Rose500,
                        onClick = {
                            deleteConfirmMessage = msg
                            actionMessage = null
                        }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Message Info & Read Receipts Bottom Sheet (App-Only Events)
    val infoTarget = receiptInfoMessage
    if (infoTarget != null) {
        val allReaders = circleEvents?.readers.orEmpty()
        val seenBy = allReaders.filter { it.lastReadMessageId >= infoTarget.message.id }
        val deliveredOnly = allReaders.filter {
            it.lastDeliveredMessageId >= infoTarget.message.id && it.lastReadMessageId < infoTarget.message.id
        }
        MessageInfoReceiptsSheet(
            message = infoTarget.message,
            seenBy = seenBy,
            deliveredTo = deliveredOnly,
            onDismiss = { receiptInfoMessage = null }
        )
    }

    // Delete Confirmation Dialog
    val toDelete = deleteConfirmMessage
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmMessage = null },
            containerColor = colors.surfaceCard,
            title = { Text(stringResource(R.string.chat_delete_title), color = colors.textPrimary) },
            text = { Text(stringResource(R.string.chat_delete_message), color = colors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        val id = toDelete.id
                        deleteConfirmMessage = null
                        scope.launch {
                            chatRepository.deleteMessage(id)
                                .onFailure { onShowToast(it.message ?: "Unable to delete message") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose500, contentColor = colors.appBackground)
                ) {
                    Text(stringResource(R.string.chat_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmMessage = null }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }

    // Forward Circle Sheet
    val toForward = forwardMessage
    if (toForward != null) {
        val attId = toForward.attachments.firstOrNull()?.id
        val textSnippet = toForward.message.messageText.orEmpty()
        ForwardCircleSheet(
            sourceBatchId = circle.batchId,
            snippetText = textSnippet.ifBlank { toForward.attachments.firstOrNull()?.originalFilename.orEmpty() },
            circles = allCircles,
            onConfirmForward = { targetBatchId ->
                forwardMessage = null
                scope.launch {
                    chatRepository.forwardMessage(targetBatchId, textSnippet, attId)
                        .onSuccess { onShowToast("Forwarded successfully") }
                        .onFailure { onShowToast(it.message ?: "Forward failed") }
                }
            },
            onDismiss = { forwardMessage = null }
        )
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageInfoReceiptsSheet(
    message: MessageEntity,
    seenBy: List<AppReceiptReaderDto>,
    deliveredTo: List<AppReceiptReaderDto>,
    onDismiss: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding()
                .testTag("message_info_receipts_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_message_info),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = message.messageText?.ifBlank { "Media attachment" } ?: "Media attachment",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Sent at ${DateFormatters.formatMessageTime(message.createdAtMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            if (seenBy.isEmpty() && deliveredTo.isEmpty()) {
                Text(
                    text = stringResource(R.string.chat_no_receipts_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (seenBy.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = Cyan400,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.chat_seen_by)} (${seenBy.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Cyan400,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(seenBy, key = { "seen_${it.userKey}" }) { reader ->
                            ReceiptMemberRow(reader = reader, timestamp = reader.readAt, isRead = true)
                        }
                    }

                    if (deliveredTo.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.chat_delivered_to)} (${deliveredTo.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(deliveredTo, key = { "deliv_${it.userKey}" }) { reader ->
                            ReceiptMemberRow(reader = reader, timestamp = reader.deliveredAt, isRead = false)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ReceiptMemberRow(
    reader: AppReceiptReaderDto,
    timestamp: String?,
    isRead: Boolean
) {
    val colors = LocalAlZuhraColors.current
    val roleTint = when (reader.userRole.lowercase()) {
        "admin" -> Purple400
        "teacher" -> Emerald500
        else -> Blue400
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(roleTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = reader.userName.ifBlank { "M" }.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = roleTint,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reader.userName.ifBlank { "Member" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = reader.userRole.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = roleTint
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Icon(
                    imageVector = Icons.Filled.DoneAll,
                    contentDescription = if (isRead) "Read" else "Delivered",
                    tint = if (isRead) Cyan400 else colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                if (!timestamp.isNullOrBlank()) {
                    val tsMs = DateFormatters.parseServerTimestampMs(timestamp)
                    Text(
                        text = if (tsMs > 0L) DateFormatters.formatMessageTime(tsMs) else timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

private fun readVideoDurationSeconds(context: Context, uri: Uri): Long? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        ms?.div(1000L)
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}
