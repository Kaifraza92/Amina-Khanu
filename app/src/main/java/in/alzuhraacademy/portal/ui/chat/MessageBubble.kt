package `in`.alzuhraacademy.portal.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.core.util.ArabicTypography
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageWithAttachments
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity
import `in`.alzuhraacademy.portal.data.repository.AudioPlaybackState
import `in`.alzuhraacademy.portal.ui.theme.Amber500
import `in`.alzuhraacademy.portal.ui.theme.Blue400
import `in`.alzuhraacademy.portal.ui.theme.Cyan400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.LocalUrduScriptFont
import `in`.alzuhraacademy.portal.ui.theme.Purple400
import `in`.alzuhraacademy.portal.ui.theme.ReceivedBubbleShape
import `in`.alzuhraacademy.portal.ui.theme.Rose500
import `in`.alzuhraacademy.portal.ui.theme.SentBubbleShape
import `in`.alzuhraacademy.portal.ui.theme.arabicMessageTextStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class MessageReceiptStatus {
    SENT,
    DELIVERED,
    READ
}

@Composable
fun DatePillSeparator(label: String) {
    val colors = LocalAlZuhraColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.datePillBg,
            border = BorderStroke(1.dp, colors.datePillBorder)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.datePillText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubbleItem(
    item: MessageWithAttachments,
    isMe: Boolean,
    showSenderName: Boolean,
    searchQuery: String,
    isSearchFocused: Boolean,
    audioState: AudioPlaybackState,
    receiptStatus: MessageReceiptStatus = MessageReceiptStatus.SENT,
    onClickReceiptInfo: (() -> Unit)? = null,
    onSwipeReply: () -> Unit,
    onLongPress: () -> Unit,
    onOpenImage: (url: String, caption: String?) -> Unit,
    onOpenPdf: (attachment: AttachmentEntity) -> Unit,
    onDownloadAttachment: (attachment: AttachmentEntity) -> Unit,
    onToggleAudio: (url: String) -> Unit,
    onSeekAudio: (url: String, fraction: Float) -> Unit,
    onClickUrl: (url: String) -> Unit,
    onQuickReact: (emoji: String) -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val urduFont = LocalUrduScriptFont.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val msg = item.message

    var dragOffsetPx by remember(msg.id) { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(density) { 38.dp.toPx() }
    val maxDragPx = with(density) { 55.dp.toPx() }

    val bubbleBg = if (isMe) colors.sentBubbleBg else colors.receivedBubbleBg
    val bubbleText = if (isMe) colors.sentBubbleText else colors.receivedBubbleText
    val bubbleBorder = if (isSearchFocused) {
        Amber500
    } else if (isMe) {
        colors.sentBubbleBorder
    } else {
        colors.receivedBubbleBorder
    }
    val bubbleShape = if (isMe) SentBubbleShape else ReceivedBubbleShape

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (showSenderName) 10.dp else 4.dp,
                bottom = 2.dp,
                start = 12.dp,
                end = 12.dp
            )
            .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
            .pointerInput(msg.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragOffsetPx + dragAmount).coerceIn(0f, maxDragPx)
                        dragOffsetPx = next
                    },
                    onDragEnd = {
                        if (dragOffsetPx >= swipeThresholdPx) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSwipeReply()
                        }
                        dragOffsetPx = 0f
                    },
                    onDragCancel = { dragOffsetPx = 0f }
                )
            }
            .testTag("message_row_${msg.id}_${if (isMe) "me" else "other"}"),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 96.dp, max = 310.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .testTag("message_bubble_${msg.id}"),
            shape = bubbleShape,
            color = bubbleBg,
            border = BorderStroke(if (isSearchFocused) 2.dp else 1.5.dp, bubbleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Sender Header (when not consecutive and not own message, or pinned badge)
                if ((showSenderName && !isMe) || msg.isPinned) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showSenderName && !isMe) {
                            val roleColor = when (msg.senderRole.lowercase()) {
                                "admin" -> Purple400
                                "teacher" -> Emerald500
                                else -> Blue400
                            }
                            Text(
                                text = msg.senderName.ifBlank { "Member" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = roleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = roleColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = msg.senderRole.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = roleColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (msg.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = Amber500,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // Story Reply Quote Pill (status_reply_text)
                if (!msg.statusReplyText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.replyQuoteBg,
                        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = "Replied to Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald500
                            )
                            Text(
                                text = msg.statusReplyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Quoted Reply Banner (parent_id / reply_to)
                if (msg.parentId != null && (!msg.replySenderName.isNullOrBlank() || !msg.replyText.isNullOrBlank())) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.replyQuoteBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(38.dp)
                                .background(colors.replyQuoteAccent)
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = msg.replySenderName.orEmpty().ifBlank { "Reply" },
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = msg.replyText?.takeIf { it.isNotBlank() }
                                    ?: msg.replyType?.replaceFirstChar { it.uppercase() }
                                    ?: "Attachment",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Attachments
                item.attachments.forEach { att ->
                    AttachmentRenderer(
                        attachment = att,
                        caption = msg.messageText,
                        audioState = audioState,
                        onOpenImage = { onOpenImage(att.streamUrl, msg.messageText) },
                        onOpenPdf = { onOpenPdf(att) },
                        onDownload = { onDownloadAttachment(att) },
                        onToggleAudio = { onToggleAudio(att.streamUrl) },
                        onSeekAudio = { frac -> onSeekAudio(att.streamUrl, frac) }
                    )
                }

                // Message Text with Amiri/Mirza RTL, Linkification, Search Highlight, and Read More collapse
                val text = msg.messageText?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val isArabic = ArabicTypography.containsArabic(text)
                    val isCollapsible = remember(text) { ArabicTypography.shouldCollapseMessage(text) }
                    val forceExpandForSearch = remember(text, searchQuery) {
                        ArabicTypography.searchMatchesBeyondCollapse(text, searchQuery)
                    }
                    var isExpanded by remember(msg.id) { mutableStateOf(false) }
                    val effectiveExpanded = isExpanded || forceExpandForSearch
                    val displayText = remember(text, isCollapsible, effectiveExpanded) {
                        if (isCollapsible && !effectiveExpanded) {
                            ArabicTypography.collapsedPreviewText(text)
                        } else {
                            text
                        }
                    }

                    val annotated = remember(displayText, searchQuery, colors.linkColor, colors.searchHighlightBg) {
                        buildMessageAnnotatedString(
                            text = displayText,
                            searchQuery = searchQuery,
                            linkColor = colors.linkColor,
                            highlightBg = colors.searchHighlightBg
                        )
                    }
                    val style = if (isArabic) {
                        arabicMessageTextStyle(urduFont).copy(color = bubbleText)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(color = bubbleText)
                    }

                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            @Suppress("DEPRECATION")
                            ClickableText(
                                text = annotated,
                                style = style,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(if (isArabic) "arabic_text_${msg.id}" else "ltr_text_${msg.id}"),
                                onClick = { offset ->
                                    val url = annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                        .firstOrNull()?.item
                                    if (!url.isNullOrBlank()) {
                                        onClickUrl(url)
                                    }
                                }
                            )

                            if (isCollapsible && !forceExpandForSearch) {
                                Text(
                                    text = if (isExpanded) {
                                        stringResource(R.string.chat_show_less)
                                    } else {
                                        stringResource(R.string.chat_read_more)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Emerald500,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { isExpanded = !isExpanded }
                                        .padding(vertical = 2.dp, horizontal = 2.dp)
                                        .testTag("message_read_more_${msg.id}")
                                )
                            }
                        }
                    }
                }

                // Reactions chips (if any)
                val reactionPairs = remember(msg.reactionsSummary) {
                    msg.reactionsSummary?.split("|")
                        ?.mapNotNull { entry ->
                            val parts = entry.split(":")
                            if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 1) else null
                        }
                        .orEmpty()
                }
                if (reactionPairs.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        reactionPairs.forEach { (emoji, count) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surfaceCard,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.clickable { onQuickReact(emoji) }
                            ) {
                                Text(
                                    text = "$emoji $count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Timestamp + 3-Tier Read Receipt Ticks (Sent / Delivered / Read)
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .then(
                            if (isMe && onClickReceiptInfo != null) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onClickReceiptInfo)
                                    .padding(horizontal = 2.dp)
                            } else {
                                Modifier
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (msg.isEdited) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Text(
                        text = DateFormatters.formatMessageTime(msg.createdAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    if (isMe) {
                        val (tickIcon, tickColor, tickDesc) = when (receiptStatus) {
                            MessageReceiptStatus.READ -> Triple(Icons.Filled.DoneAll, Cyan400, "Read")
                            MessageReceiptStatus.DELIVERED -> Triple(Icons.Filled.DoneAll, colors.textSecondary, "Delivered")
                            MessageReceiptStatus.SENT -> Triple(Icons.Filled.Check, colors.textMuted, "Sent")
                        }
                        Icon(
                            imageVector = tickIcon,
                            contentDescription = tickDesc,
                            tint = tickColor,
                            modifier = Modifier
                                .size(15.dp)
                                .testTag("message_receipt_${msg.id}_${receiptStatus.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PendingMessageBubble(
    pending: PendingMessageEntity,
    onRetry: () -> Unit,
    onDiscard: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val urduFont = LocalUrduScriptFont.current
    val isFailed = pending.status == PendingMessageEntity.STATUS_FAILED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pending_message_${pending.localId}"),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(min = 120.dp, max = 300.dp),
            shape = SentBubbleShape,
            color = colors.sentBubbleBg.copy(alpha = 0.85f),
            border = BorderStroke(1.5.dp, if (isFailed) Rose500 else colors.sentBubbleBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = pending.messageText,
                    style = if (ArabicTypography.containsArabic(pending.messageText)) {
                        arabicMessageTextStyle(urduFont).copy(color = colors.sentBubbleText)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(color = colors.sentBubbleText)
                    }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        imageVector = if (isFailed) Icons.Filled.ErrorOutline else Icons.Filled.Schedule,
                        contentDescription = pending.status,
                        tint = if (isFailed) Rose500 else colors.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when (pending.status) {
                            PendingMessageEntity.STATUS_FAILED -> pending.errorMessage ?: "Failed"
                            PendingMessageEntity.STATUS_QUEUED -> "Queued offline"
                            else -> "Sending…"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFailed) Rose500 else colors.textMuted
                    )
                    if (isFailed || pending.status == PendingMessageEntity.STATUS_QUEUED) {
                        IconButton(onClick = onRetry, modifier = Modifier.size(24.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Retry",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = Rose500,
                            modifier = Modifier.clickable(onClick = onDiscard)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentRenderer(
    attachment: AttachmentEntity,
    caption: String?,
    audioState: AudioPlaybackState,
    onOpenImage: () -> Unit,
    onOpenPdf: () -> Unit,
    onDownload: () -> Unit,
    onToggleAudio: () -> Unit,
    onSeekAudio: (Float) -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val category = attachment.category.lowercase()
    val mime = attachment.mimeType.lowercase()
    val isImage = category == "images" || mime.startsWith("image/")
    val isAudio = category == "audio" || mime.startsWith("audio/")
    val isVideo = category == "videos" || mime.startsWith("video/")
    val isPdf = mime == "application/pdf" || attachment.originalFilename.endsWith(".pdf", ignoreCase = true)

    when {
        isImage -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceCard)
                    .clickable(onClick = onOpenImage)
            ) {
                AsyncImage(
                    model = attachment.streamUrl,
                    contentDescription = caption ?: attachment.originalFilename,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                )
            }
        }

        isAudio -> {
            AudioMessagePlayer(
                url = attachment.streamUrl,
                fileName = attachment.originalFilename,
                durationHintSec = attachment.voiceDurationSec,
                playbackState = audioState,
                onTogglePlayPause = onToggleAudio,
                onSeekFraction = onSeekAudio
            )
        }

        isVideo -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDownload)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Purple400.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = Purple400)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.originalFilename.ifBlank { "Video" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = DateFormatters.formatFileSize(attachment.fileSize),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = stringResource(R.string.cd_download),
                        tint = colors.textPrimary
                    )
                }
            }
        }

        else -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = if (isPdf) onOpenPdf else onDownload)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPdf) Rose500.copy(alpha = 0.16f) else Blue400.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                            contentDescription = null,
                            tint = if (isPdf) Rose500 else Blue400
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.originalFilename.ifBlank { "Document" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (isPdf) "PDF • Tap to view" else "Document"} • ${DateFormatters.formatFileSize(attachment.fileSize)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    IconButton(onClick = onDownload, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.cd_download),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioMessagePlayer(
    url: String,
    fileName: String,
    durationHintSec: Int?,
    playbackState: AudioPlaybackState,
    onTogglePlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val isActive = playbackState.activeUrl == url
    val isPlaying = isActive && playbackState.isPlaying
    val durationMs = if (isActive && playbackState.durationMs > 0L) {
        playbackState.durationMs
    } else {
        (durationHintSec ?: 0) * 1000L
    }
    val progress = if (isActive && durationMs > 0L) {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val barHeights = remember { listOf(8, 16, 12, 20, 10, 18, 22, 14, 19, 11, 16, 9) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.textPrimary)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = colors.appBackground,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    barHeights.forEachIndexed { index, heightDp ->
                        val frac = (index + 1).toFloat() / barHeights.size.toFloat()
                        val filled = frac <= progress
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heightDp.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (filled) Emerald500 else colors.border)
                                .clickable { onSeekFraction(frac) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = fileName.ifBlank { "Audio message" },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val shownSec = if (isActive && playbackState.positionMs > 0L) {
                        (playbackState.positionMs / 1000L).toInt()
                    } else {
                        (durationMs / 1000L).toInt()
                    }
                    Text(
                        text = DateFormatters.formatDuration(shownSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

private fun buildMessageAnnotatedString(
    text: String,
    searchQuery: String,
    linkColor: androidx.compose.ui.graphics.Color,
    highlightBg: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    append(text)

    // Highlight links
    ArabicTypography.findLinks(text).forEach { link ->
        addStyle(
            style = SpanStyle(
                color = linkColor,
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.Medium
            ),
            start = link.start,
            end = link.end
        )
        addStringAnnotation(tag = "URL", annotation = link.url, start = link.start, end = link.end)
    }

    // Highlight in-chat search matches
    val q = searchQuery.trim()
    if (q.isNotEmpty()) {
        val lowerText = text.lowercase()
        val lowerQ = q.lowercase()
        var startIdx = lowerText.indexOf(lowerQ)
        while (startIdx >= 0) {
            addStyle(
                style = SpanStyle(background = highlightBg, fontWeight = FontWeight.Bold),
                start = startIdx,
                end = startIdx + q.length
            )
            startIdx = lowerText.indexOf(lowerQ, startIdx + q.length)
        }
    }
}
