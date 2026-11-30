package `in`.alzuhraacademy.portal.ui.circles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import `in`.alzuhraacademy.portal.core.security.StoredSessionUser
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.remote.dto.StoryDto
import `in`.alzuhraacademy.portal.ui.components.CircleGroupLogoAvatar
import `in`.alzuhraacademy.portal.ui.theme.Amber500
import `in`.alzuhraacademy.portal.ui.theme.Cyan400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Teal400

@Composable
fun CirclesListPane(
    user: StoredSessionUser,
    circles: List<CircleEntity>,
    activeBatchId: Int?,
    storiesByBatch: Map<Int, List<StoryDto>>,
    mutedBatches: Set<String>,
    isDarkTheme: Boolean,
    onSelectCircle: (CircleEntity) -> Unit,
    onOpenStoriesForBatch: (batchId: Int, circleTitle: String) -> Unit,
    onOpenStoryUpload: (batchId: Int) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenAdminUsers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAlZuhraColors.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredCircles = remember(circles, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val list = if (q.isEmpty()) {
            circles
        } else {
            circles.filter {
                it.title.lowercase().contains(q) ||
                    it.courseCode.lowercase().contains(q) ||
                    it.teacherName.lowercase().contains(q)
            }
        }
        list.sortedWith(compareByDescending<CircleEntity> { it.latestCreatedAtMs }.thenByDescending { it.batchId })
    }

    val storyBatches = remember(circles, storiesByBatch) {
        circles.mapNotNull { circle ->
            val list = storiesByBatch[circle.batchId].orEmpty()
            if (list.isNotEmpty()) circle to list else null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Brand Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(
                        if (colors.isDark) R.drawable.logo_al_zuhra_dark else R.drawable.logo_al_zuhra_light
                    ),
                    contentDescription = stringResource(R.string.cd_logo),
                    modifier = Modifier.size(30.dp),
                    contentScale = ContentScale.Fit
                )
                Column {
                    Text(
                        text = stringResource(R.string.brand_connect_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${circles.size} Learning Circles",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (user.role == "admin") {
                    IconButton(
                        onClick = onOpenAdminUsers,
                        modifier = Modifier.testTag("circles_admin_users_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = stringResource(R.string.cd_admin_users),
                            tint = colors.textPrimary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenDashboard,
                    modifier = Modifier.testTag("circles_dashboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Dashboard,
                        contentDescription = stringResource(R.string.cd_dashboard),
                        tint = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("circles_theme_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                        tint = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("circles_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = colors.textPrimary
                    )
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.circles_search_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.textPrimary,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("circles_search_input")
        )

        // 24h Stories Strip
        if (storyBatches.isNotEmpty() || user.role == "admin") {
            StoriesStrip(
                isAdmin = user.role == "admin",
                defaultUploadBatchId = circles.firstOrNull()?.batchId,
                storyBatches = storyBatches,
                onOpenStories = onOpenStoriesForBatch,
                onUploadStory = onOpenStoryUpload
            )
            HorizontalDivider(color = colors.border, thickness = 1.dp)
        }

        // Circles List
        if (filteredCircles.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) {
                        stringResource(R.string.circles_empty_search)
                    } else {
                        stringResource(R.string.circles_empty_assigned)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("circles_lazy_list"),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(filteredCircles, key = { it.batchId }) { circle ->
                    val hasActiveStory = !storiesByBatch[circle.batchId].isNullOrEmpty()
                    val isMuted = circle.batchId.toString() in mutedBatches
                    CircleRowItem(
                        circle = circle,
                        isSelected = circle.batchId == activeBatchId,
                        hasActiveStory = hasActiveStory,
                        isMuted = isMuted,
                        onClick = { onSelectCircle(circle) }
                    )
                }
            }
        }

        // Bottom User Card -> Opens Academy Dashboard WebView
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDashboard)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("circles_user_footer_card"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceCard)
                    .border(1.5.dp, colors.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = user.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.role.replaceFirstChar { it.uppercase() }} • Open Academy Dashboard",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.Dashboard,
                contentDescription = stringResource(R.string.cd_dashboard),
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StoriesStrip(
    isAdmin: Boolean,
    defaultUploadBatchId: Int?,
    storyBatches: List<Pair<CircleEntity, List<StoryDto>>>,
    onOpenStories: (batchId: Int, circleTitle: String) -> Unit,
    onUploadStory: (batchId: Int) -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val activeRingBrush = Brush.linearGradient(listOf(Emerald500, Teal400, Cyan400))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = stringResource(R.string.stories_section_label),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (storyBatches.isEmpty() && !isAdmin) {
            Text(
                text = stringResource(R.string.stories_empty),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isAdmin && defaultUploadBatchId != null) {
                    item(key = "add_story") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clickable { onUploadStory(defaultUploadBatchId) }
                                .testTag("stories_add_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceCard)
                                    .border(1.5.dp, colors.border, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.stories_add_label),
                                    tint = colors.textPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Post",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                items(storyBatches, key = { it.first.batchId }) { (circle, stories) ->
                    val hasUnseen = stories.any { !it.hasViewed }
                    val latest = stories.last()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onOpenStories(circle.batchId, circle.title) }
                            .testTag("story_chip_${circle.batchId}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .then(
                                    if (hasUnseen) {
                                        Modifier.border(2.5.dp, activeRingBrush, CircleShape)
                                    } else {
                                        Modifier.border(1.5.dp, colors.border, CircleShape)
                                    }
                                )
                                .padding(3.dp)
                        ) {
                            if (latest.mediaType == "image" && latest.mediaUrl.isNotBlank()) {
                                AsyncImage(
                                    model = latest.mediaUrl,
                                    contentDescription = circle.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                CircleGroupLogoAvatar(
                                    size = 50.dp,
                                    hasActiveStory = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = circle.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleRowItem(
    circle: CircleEntity,
    isSelected: Boolean,
    hasActiveStory: Boolean,
    isMuted: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val hasUnread = circle.latestMessageId > circle.lastReadMessageId && circle.latestMessageId > 0L

    val previewText = remember(circle) {
        val raw = circle.latestMessageText?.trim().orEmpty()
        val typeLabel = when (circle.latestMessageType) {
            "image" -> "📷 Photo"
            "video" -> "🎬 Video"
            "audio" -> "🎧 Audio"
            "document" -> "📄 Document"
            else -> ""
        }
        val content = raw.ifBlank { typeLabel.ifBlank { "Tap to view discussions" } }
        val senderPrefix = circle.latestSenderName?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
        if (raw.isNotBlank() || typeLabel.isNotBlank()) "$senderPrefix$content" else content
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("circle_row_${circle.batchId}"),
        color = if (isSelected) colors.surfaceHover else colors.appBackground,
        border = if (isSelected) BorderStroke(1.dp, colors.border) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Branded Al Zuhra Academy Logo Group Icon with optional story ring
            CircleGroupLogoAvatar(
                size = 48.dp,
                hasActiveStory = hasActiveStory,
                modifier = Modifier.testTag("circle_logo_avatar_${circle.batchId}")
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = circle.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!circle.canPost) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Posting restricted",
                                tint = Amber500,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (isMuted) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Muted",
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Text(
                        text = DateFormatters.formatListPreviewTime(circle.latestCreatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasUnread) Emerald500 else colors.textMuted
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasUnread) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (hasUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Emerald500)
                        )
                    }
                }
            }
        }
    }
}
