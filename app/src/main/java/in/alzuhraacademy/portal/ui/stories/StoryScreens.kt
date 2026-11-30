package `in`.alzuhraacademy.portal.ui.stories

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.data.remote.dto.StoryDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryViewItemDto
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.PureBlack
import `in`.alzuhraacademy.portal.ui.theme.PureWhite
import `in`.alzuhraacademy.portal.ui.theme.Rose500
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerScreen(
    circleTitle: String,
    stories: List<StoryDto>,
    isAdmin: Boolean,
    onMarkViewed: (storyId: String) -> Unit,
    onReply: suspend (storyId: String, replyText: String) -> Result<Unit>,
    onLoadViews: suspend (storyId: String) -> Result<List<StoryViewItemDto>>,
    onDelete: suspend (storyId: String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val currentStory = stories[safeIndex]

    var progress by remember(safeIndex) { mutableFloatStateOf(0f) }
    var isPaused by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var isSendingReply by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    var showViewsSheet by remember { mutableStateOf(false) }
    var viewsList by remember { mutableStateOf<List<StoryViewItemDto>>(emptyList()) }
    var loadingViews by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(currentStory.id) {
        onMarkViewed(currentStory.id)
    }

    // 50ms tick timer: 5000ms image, 12000ms video, paused while holding or viewing drawer/typing
    LaunchedEffect(safeIndex, isPaused, showViewsSheet, replyText.isNotEmpty()) {
        val totalDurationMs = if (currentStory.mediaType == "video") {
            AppConfig.STORY_VIDEO_DURATION_MS
        } else {
            AppConfig.STORY_IMAGE_DURATION_MS
        }
        val tickMs = 50L
        while (progress < 1f) {
            delay(tickMs)
            if (!isPaused && !showViewsSheet && replyText.isBlank()) {
                progress = (progress + tickMs.toFloat() / totalDurationMs.toFloat()).coerceAtMost(1f)
            }
        }
        if (progress >= 1f) {
            if (safeIndex < stories.lastIndex) {
                currentIndex = safeIndex + 1
            } else {
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("story_viewer_dialog")
        ) {
            // Story media layer + tap/hold gestures
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(safeIndex, stories.size) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                tryAwaitRelease()
                                isPaused = false
                            },
                            onTap = { offset ->
                                if (offset.x < size.width * 0.4f) {
                                    if (safeIndex > 0) {
                                        currentIndex = safeIndex - 1
                                    } else {
                                        progress = 0f
                                    }
                                } else {
                                    if (safeIndex < stories.lastIndex) {
                                        currentIndex = safeIndex + 1
                                    } else {
                                        onDismiss()
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (currentStory.mediaType == "video") {
                    StoryVideoPlayer(
                        url = currentStory.mediaUrl,
                        paused = isPaused || showViewsSheet || replyText.isNotEmpty()
                    )
                } else {
                    AsyncImage(
                        model = currentStory.mediaUrl,
                        contentDescription = currentStory.caption ?: circleTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Top progress bars + header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(PureBlack.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val barProgress = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { barProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = PureWhite,
                            trackColor = PureWhite.copy(alpha = 0.3f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = circleTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "${currentStory.authorName} • ${currentStory.createdAt}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.75f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAdmin) {
                            IconButton(
                                onClick = {
                                    showViewsSheet = true
                                    loadingViews = true
                                    scope.launch {
                                        onLoadViews(currentStory.id).onSuccess { viewsList = it }
                                        loadingViews = false
                                    }
                                },
                                modifier = Modifier.testTag("story_views_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = "Story viewers",
                                    tint = PureWhite
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        onDelete(currentStory.id).onSuccess {
                                            if (stories.size <= 1) onDismiss()
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("story_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = Rose500
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("story_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = PureWhite
                            )
                        }
                    }
                }
            }

            // Bottom Caption + Reply Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(PureBlack.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!currentStory.caption.isNullOrBlank()) {
                    Text(
                        text = currentStory.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite
                    )
                }
                if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite.copy(alpha = 0.85f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.stories_reply_placeholder),
                                color = PureWhite.copy(alpha = 0.6f)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PureWhite,
                            unfocusedBorderColor = PureWhite.copy(alpha = 0.4f),
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("story_reply_input")
                    )

                    IconButton(
                        onClick = {
                            val text = replyText.trim()
                            if (text.isNotEmpty() && !isSendingReply) {
                                isSendingReply = true
                                scope.launch {
                                    onReply(currentStory.id, text)
                                        .onSuccess {
                                            replyText = ""
                                            feedbackMessage = "Reply sent to circle chat"
                                        }
                                        .onFailure {
                                            feedbackMessage = it.message ?: "Reply failed"
                                        }
                                    isSendingReply = false
                                }
                            }
                        },
                        modifier = Modifier.testTag("story_reply_send")
                    ) {
                        if (isSendingReply) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = PureWhite
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send),
                                tint = PureWhite
                            )
                        }
                    }
                }
            }
        }
    }

    if (showViewsSheet) {
        val colors = LocalAlZuhraColors.current
        ModalBottomSheet(
            onDismissRequest = { showViewsSheet = false },
            containerColor = colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = "Viewed by (${viewsList.size.coerceAtLeast(currentStory.viewsCount)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (loadingViews) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.textPrimary)
                    }
                } else if (viewsList.isEmpty()) {
                    Text(
                        text = "No views recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        items(viewsList) { viewer ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = viewer.displayName.ifBlank { "Member" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                    if (viewer.displayRole.isNotBlank()) {
                                        Text(
                                            text = viewer.displayRole,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = viewer.viewedAt.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryVideoPlayer(url: String, paused: Boolean) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    LaunchedEffect(paused) {
        if (paused) player.pause() else player.play()
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = false
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryUploadSheet(
    batchId: Int,
    circleTitle: String,
    onUpload: suspend (batchId: Int, uri: Uri, fileName: String, mimeType: String?, caption: String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            var displayName = "story_${System.currentTimeMillis()}.jpg"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = c.getString(idx) ?: displayName
                }
            }
            selectedName = displayName
            errorMsg = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Post 24h Status — $circleTitle",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )

            OutlinedButton(
                onClick = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                border = BorderStroke(1.5.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story_upload_pick_media")
            ) {
                Icon(Icons.Filled.Image, contentDescription = null, tint = colors.textPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedName.isBlank()) "Select Image or Video" else selectedName,
                    color = colors.textPrimary
                )
            }

            if (selectedUri != null) {
                AsyncImage(
                    model = selectedUri,
                    contentDescription = "Selected story preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                placeholder = { Text(stringResource(R.string.stories_caption_placeholder)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story_upload_caption_input"),
                shape = RoundedCornerShape(14.dp)
            )

            if (!errorMsg.isNullOrBlank()) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = Rose500
                )
            }

            Button(
                onClick = {
                    val uri = selectedUri
                    if (uri == null) {
                        errorMsg = "Please select a photo or video first."
                        return@Button
                    }
                    isUploading = true
                    errorMsg = null
                    scope.launch {
                        val mime = context.contentResolver.getType(uri)
                        onUpload(batchId, uri, selectedName, mime, caption.trim())
                            .onSuccess { onDismiss() }
                            .onFailure { errorMsg = it.message ?: "Upload failed" }
                        isUploading = false
                    }
                },
                enabled = !isUploading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("story_upload_publish_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.textPrimary,
                    contentColor = colors.appBackground
                )
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.appBackground
                    )
                } else {
                    Text(stringResource(R.string.stories_publish_button))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
