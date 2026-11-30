package `in`.alzuhraacademy.portal.ui.info

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.remote.dto.AttachmentDto
import `in`.alzuhraacademy.portal.data.remote.dto.CircleInfoResponseDto
import `in`.alzuhraacademy.portal.data.remote.dto.CircleMemberDto
import `in`.alzuhraacademy.portal.data.repository.ChatRepository
import `in`.alzuhraacademy.portal.data.repository.MediaRepository
import `in`.alzuhraacademy.portal.ui.chat.ForwardCircleSheet
import `in`.alzuhraacademy.portal.ui.components.CircleGroupLogoAvatar
import `in`.alzuhraacademy.portal.ui.theme.Blue400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Purple400
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CircleInfoScreen(
    circle: CircleEntity,
    allCircles: List<CircleEntity>,
    chatRepository: ChatRepository,
    mediaRepository: MediaRepository,
    onOpenImage: (url: String, caption: String?) -> Unit,
    onOpenPdf: (AttachmentEntity) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.circle_tab_media),
        stringResource(R.string.circle_tab_documents),
        stringResource(R.string.circle_tab_audio),
        stringResource(R.string.circle_tab_members)
    )

    var infoData by remember { mutableStateOf<CircleInfoResponseDto?>(null) }
    var mediaItems by remember { mutableStateOf<List<AttachmentDto>>(emptyList()) }
    var docItems by remember { mutableStateOf<List<AttachmentDto>>(emptyList()) }
    var audioItems by remember { mutableStateOf<List<AttachmentDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var memberSearch by remember { mutableStateOf("") }

    // Multi-select mode for batch download / forward
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchForwardSheet by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        } else {
            onBack()
        }
    }

    LaunchedEffect(circle.batchId) {
        isLoading = true
        chatRepository.fetchCircleInfo(circle.batchId).onSuccess { infoData = it }
        chatRepository.fetchCircleMedia(circle.batchId, "images").onSuccess { mediaItems = it }
        chatRepository.fetchCircleMedia(circle.batchId, "documents").onSuccess { docItems = it }
        chatRepository.fetchCircleMedia(circle.batchId, "audio").onSuccess { audioItems = it }
        isLoading = false
    }

    fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun allLoadedAttachments(): List<AttachmentDto> = mediaItems + docItems + audioItems

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("circle_info_screen")
    ) {
        // TopAppBar or Multi-Select Action Bar
        Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
            if (selectedIds.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("circle_info_selection_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear selection", tint = colors.textPrimary)
                        }
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { showBatchForwardSheet = true },
                            modifier = Modifier.testTag("circle_info_batch_forward")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = stringResource(R.string.cd_forward), tint = colors.textPrimary)
                        }
                        IconButton(
                            onClick = {
                                val chosen = allLoadedAttachments().filter { it.id in selectedIds }
                                scope.launch {
                                    var saved = 0
                                    chosen.forEach { att ->
                                        val url = ChatRepository.resolveAttachmentUrl(att.streamUrl, att.fileUrl, att.storagePath)
                                        val res = mediaRepository.saveToDeviceDownloads(
                                            url = url,
                                            fileName = att.originalFilename,
                                            mimeType = att.mimeType,
                                            isImage = att.category == "images"
                                        )
                                        if (res.isSuccess) saved++
                                    }
                                    selectedIds = emptySet()
                                    onShowToast("Downloaded $saved of ${chosen.size} files")
                                }
                            },
                            modifier = Modifier.testTag("circle_info_batch_download")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.cd_download), tint = colors.textPrimary)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("circle_info_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
                    }
                    CircleGroupLogoAvatar(size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = circle.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${circle.courseCode} • ${infoData?.totalSeekers ?: circle.enrolledCount} seekers",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = colors.surface,
            contentColor = colors.textPrimary
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                    modifier = Modifier.testTag("circle_info_tab_$idx")
                )
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.textPrimary)
            }
        } else {
            when (selectedTab) {
                0 -> {
                    if (mediaItems.isEmpty()) {
                        EmptyTabMessage("No shared photos or videos yet.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 110.dp),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(mediaItems, key = { it.id }) { att ->
                                val isSel = att.id in selectedIds
                                val url = ChatRepository.resolveAttachmentUrl(att.streamUrl, att.fileUrl, att.storagePath)
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSel) 2.5.dp else 1.dp,
                                            color = if (isSel) Emerald500 else colors.border,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                if (selectedIds.isNotEmpty()) toggleSelection(att.id)
                                                else onOpenImage(url, att.originalFilename)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                toggleSelection(att.id)
                                            }
                                        )
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = att.originalFilename,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isSel) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = Emerald500,
                                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (docItems.isEmpty()) {
                        EmptyTabMessage("No shared documents yet.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(docItems, key = { it.id }) { att ->
                                val isSel = att.id in selectedIds
                                val url = ChatRepository.resolveAttachmentUrl(att.streamUrl, att.fileUrl, att.storagePath)
                                AttachmentListCard(
                                    att = att,
                                    isSelected = isSel,
                                    icon = Icons.Filled.Description,
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) {
                                            toggleSelection(att.id)
                                        } else if (att.originalFilename.endsWith(".pdf", true)) {
                                            onOpenPdf(
                                                AttachmentEntity(
                                                    id = att.id,
                                                    messageId = att.messageId,
                                                    batchId = circle.batchId,
                                                    category = att.category,
                                                    originalFilename = att.originalFilename,
                                                    storagePath = att.storagePath,
                                                    fileUrl = url,
                                                    streamUrl = url,
                                                    mimeType = att.mimeType,
                                                    fileSize = att.fileSize
                                                )
                                            )
                                        } else {
                                            scope.launch {
                                                mediaRepository.saveToDeviceDownloads(url, att.originalFilename, att.mimeType)
                                                    .onSuccess { onShowToast("Saved ${att.originalFilename}") }
                                                    .onFailure { onShowToast(it.message ?: "Download failed") }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggleSelection(att.id)
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    if (audioItems.isEmpty()) {
                        EmptyTabMessage("No shared audio files yet.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(audioItems, key = { it.id }) { att ->
                                val isSel = att.id in selectedIds
                                val url = ChatRepository.resolveAttachmentUrl(att.streamUrl, att.fileUrl, att.storagePath)
                                AttachmentListCard(
                                    att = att,
                                    isSelected = isSel,
                                    icon = Icons.Filled.Headphones,
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) {
                                            toggleSelection(att.id)
                                        } else {
                                            scope.launch {
                                                mediaRepository.saveToDeviceDownloads(url, att.originalFilename, att.mimeType)
                                                    .onSuccess { onShowToast("Saved ${att.originalFilename}") }
                                                    .onFailure { onShowToast(it.message ?: "Download failed") }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        toggleSelection(att.id)
                                    }
                                )
                            }
                        }
                    }
                }

                3 -> {
                    val info = infoData
                    val filteredStudents = remember(info, memberSearch) {
                        val q = memberSearch.trim().lowercase()
                        info?.students.orEmpty().filter {
                            q.isEmpty() || it.displayName.lowercase().contains(q) || it.username.orEmpty().lowercase().contains(q)
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!info?.admins.isNullOrEmpty()) {
                            item { MemberSectionHeader("Admins", Purple400) }
                            items(info!!.admins) { MemberRow(it, "Admin", Purple400) }
                        }
                        if (!info?.teachers.isNullOrEmpty()) {
                            item { MemberSectionHeader("Faculty / Teachers", Emerald500) }
                            items(info!!.teachers) { MemberRow(it, "Teacher", Emerald500) }
                        }
                        item {
                            MemberSectionHeader("Students (${info?.students?.size ?: 0})", Blue400)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = memberSearch,
                                onValueChange = { memberSearch = it },
                                placeholder = { Text(stringResource(R.string.circle_members_search)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.textPrimary,
                                    unfocusedBorderColor = colors.border,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(filteredStudents) { MemberRow(it, "Student", Blue400) }
                    }
                }
            }
        }
    }

    if (showBatchForwardSheet && selectedIds.isNotEmpty()) {
        val chosen = allLoadedAttachments().filter { it.id in selectedIds }
        ForwardCircleSheet(
            sourceBatchId = circle.batchId,
            snippetText = "Forwarding ${chosen.size} selected attachment(s)",
            circles = allCircles,
            onConfirmForward = { targetBatchId ->
                showBatchForwardSheet = false
                scope.launch {
                    var ok = 0
                    chosen.forEach { att ->
                        if (chatRepository.forwardMessage(targetBatchId, att.originalFilename, att.id).isSuccess) ok++
                    }
                    selectedIds = emptySet()
                    onShowToast("Forwarded $ok of ${chosen.size} files")
                }
            },
            onDismiss = { showBatchForwardSheet = false }
        )
    }
}

@Composable
private fun EmptyTabMessage(message: String) {
    val colors = LocalAlZuhraColors.current
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AttachmentListCard(
    att: AttachmentDto,
    isSelected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) Emerald500.copy(alpha = 0.14f) else colors.surfaceCard,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Emerald500 else colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = att.originalFilename.ifBlank { "File" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${att.senderName.orEmpty()} • ${DateFormatters.formatFileSize(att.fileSize)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
            if (isSelected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = Emerald500)
            }
        }
    }
}

@Composable
private fun MemberSectionHeader(title: String, tint: androidx.compose.ui.graphics.Color) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun MemberRow(
    member: CircleMemberDto,
    roleLabel: String,
    tint: androidx.compose.ui.graphics.Color
) {
    val colors = LocalAlZuhraColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.displayName.take(1).uppercase(),
                    color = tint,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(member.displayName, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                if (!member.username.isNullOrBlank()) {
                    Text("@${member.username}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                }
            }
            Text(roleLabel, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
