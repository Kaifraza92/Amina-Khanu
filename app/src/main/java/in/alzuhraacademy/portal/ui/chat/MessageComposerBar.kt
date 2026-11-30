package `in`.alzuhraacademy.portal.ui.chat

import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.ui.theme.Amber500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.PureBlack
import `in`.alzuhraacademy.portal.ui.theme.PureWhite
import kotlinx.coroutines.launch

data class PendingAttachmentItem(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val category: String
)

@Composable
fun FeeRestrictedBanner(
    statusReason: String,
    statusMessage: String,
    onPayFees: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAlZuhraColors.current
    val isFeeLock = statusReason.equals("fee_restricted", ignoreCase = true)
    val displayText = statusMessage.ifBlank {
        when (statusReason.lowercase()) {
            "fee_restricted" -> stringResource(R.string.chat_fee_restricted_default)
            "upcoming" -> stringResource(R.string.chat_upcoming_default)
            "completed_locked" -> stringResource(R.string.chat_completed_default)
            else -> stringResource(R.string.chat_fee_restricted_default)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fee_restricted_banner"),
        color = colors.feeBannerBg,
        border = BorderStroke(1.dp, colors.feeBannerBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Amber500,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.feeBannerText,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (isFeeLock) {
                Button(
                    onClick = onPayFees,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Amber500,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier.testTag("banner_pay_fees_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CreditCard,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.chat_fee_pay_button),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun FeeLockedComposerBar(
    statusReason: String,
    statusMessage: String,
    onPayFees: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val isFeeLock = statusReason.equals("fee_restricted", ignoreCase = true)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("fee_locked_composer"),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Amber500)
            Text(
                text = statusMessage.ifBlank {
                    if (isFeeLock) stringResource(R.string.chat_fee_restricted_default)
                    else stringResource(R.string.chat_completed_default)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (isFeeLock) {
                Button(
                    onClick = onPayFees,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Amber500,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier.testTag("composer_pay_fees_button")
                ) {
                    Text(
                        text = stringResource(R.string.chat_fee_pay_button),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun MessageComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    replyTarget: MessageEntity?,
    onClearReply: () -> Unit,
    pendingSingleDoc: PendingAttachmentItem?,
    onClearPendingDoc: () -> Unit,
    isUploading: Boolean,
    onSend: () -> Unit,
    onPickCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    var showAttachMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Quoted reply bar
        if (replyTarget != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceCard)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("composer_reply_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .background(colors.textPrimary)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Replying to ${replyTarget.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = replyTarget.messageText?.takeIf { it.isNotBlank() }
                            ?: replyTarget.messageType.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onClearReply, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Single pending document bar
        if (pendingSingleDoc != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceCard)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = colors.textPrimary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pendingSingleDoc.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = DateFormatters.formatFileSize(pendingSingleDoc.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
                IconButton(onClick = onClearPendingDoc, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                IconButton(
                    onClick = { showAttachMenu = true },
                    enabled = !isUploading,
                    modifier = Modifier.testTag("composer_attach_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = stringResource(R.string.cd_attach),
                        tint = colors.textPrimary
                    )
                }

                DropdownMenu(
                    expanded = showAttachMenu,
                    onDismissRequest = { showAttachMenu = false },
                    containerColor = colors.surfaceCard
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.attach_camera), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = colors.textPrimary) },
                        onClick = {
                            showAttachMenu = false
                            onPickCamera()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.attach_gallery), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, tint = colors.textPrimary) },
                        onClick = {
                            showAttachMenu = false
                            onPickGallery()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.attach_document), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, tint = colors.textPrimary) },
                        onClick = {
                            showAttachMenu = false
                            onPickDocument()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.attach_audio), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Filled.Headphones, contentDescription = null, tint = colors.textPrimary) },
                        onClick = {
                            showAttachMenu = false
                            onPickAudio()
                        }
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp, max = 120.dp),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.5.dp, colors.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.chat_composer_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.textPrimary),
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("composer_text_input")
                    )
                }
            }

            val canSend = (text.isNotBlank() || pendingSingleDoc != null) && !isUploading
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (canSend) colors.textPrimary else colors.surfaceHover)
                    .clickable(enabled = canSend, onClick = onSend)
                    .testTag("composer_send_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.appBackground
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = stringResource(R.string.cd_send),
                        tint = if (canSend) colors.appBackground else colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MediaPreviewDialog(
    items: List<PendingAttachmentItem>,
    uploadingProgress: Pair<Int, Int>?,
    onRemoveItem: (Int) -> Unit,
    onConfirmUpload: (caption: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) {
        onDismiss()
        return
    }
    var caption by remember { mutableStateOf("") }
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = { if (uploadingProgress == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("media_preview_dialog")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { if (uploadingProgress == null) onDismiss() }
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = PureWhite)
                }
                Text(
                    text = if (uploadingProgress != null) {
                        "Uploading ${uploadingProgress.first} of ${uploadingProgress.second}…"
                    } else {
                        "${pagerState.currentPage + 1} / ${items.size}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val item = items[page]
                Box(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.category == "images") {
                        AsyncImage(
                            model = item.uri,
                            contentDescription = item.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (item.category == "audio") Icons.Filled.Headphones else Icons.Filled.Description,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(item.fileName, color = PureWhite, style = MaterialTheme.typography.titleSmall)
                            Text(
                                DateFormatters.formatFileSize(item.sizeBytes),
                                color = PureWhite.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            if (items.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(items) { index, item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (index == pagerState.currentPage) 2.dp else 1.dp,
                                color = if (index == pagerState.currentPage) PureWhite else PureWhite.copy(alpha = 0.3f)
                            ),
                            color = PureBlack,
                            modifier = Modifier
                                .size(54.dp)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (item.category == "images") {
                                    AsyncImage(
                                        model = item.uri,
                                        contentDescription = item.fileName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.Description, contentDescription = null, tint = PureWhite)
                                }
                                if (uploadingProgress == null && items.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(PureBlack.copy(alpha = 0.8f))
                                            .clickable { onRemoveItem(index) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove",
                                            tint = PureWhite,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = {
                        Text(stringResource(R.string.media_preview_caption), color = PureWhite.copy(alpha = 0.6f))
                    },
                    enabled = uploadingProgress == null,
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = PureWhite.copy(alpha = 0.4f),
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = { onConfirmUpload(caption.trim()) },
                    enabled = uploadingProgress == null,
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("media_preview_send_button")
                ) {
                    if (uploadingProgress != null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PureBlack
                        )
                    } else {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.cd_send))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardCircleSheet(
    sourceBatchId: Int,
    snippetText: String,
    circles: List<CircleEntity>,
    onConfirmForward: (targetBatchId: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val targets = remember(circles, sourceBatchId) {
        circles.filter { it.batchId != sourceBatchId && it.canPost }
    }
    var selectedTargetId by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_forward_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            if (snippetText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = snippetText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            if (targets.isEmpty()) {
                Text(
                    text = "No other writable circles available.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 280.dp)
                ) {
                    items(targets, key = { it.batchId }) { circle ->
                        val selected = selectedTargetId == circle.batchId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.textPrimary else colors.surface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTargetId = circle.batchId }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = circle.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) colors.appBackground else colors.textPrimary
                                )
                                Text(
                                    text = circle.courseCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.appBackground.copy(alpha = 0.7f) else colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    selectedTargetId?.let { onConfirmForward(it) }
                },
                enabled = selectedTargetId != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("forward_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.textPrimary,
                    contentColor = colors.appBackground
                )
            ) {
                Text(stringResource(R.string.chat_forward_confirm))
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
