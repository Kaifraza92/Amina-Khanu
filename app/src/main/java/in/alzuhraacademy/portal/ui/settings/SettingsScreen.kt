package `in`.alzuhraacademy.portal.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import `in`.alzuhraacademy.portal.core.security.StoredSessionUser
import `in`.alzuhraacademy.portal.core.util.DateFormatters
import `in`.alzuhraacademy.portal.data.local.CacheStats
import `in`.alzuhraacademy.portal.data.local.UserPreferencesSnapshot
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import `in`.alzuhraacademy.portal.data.local.PreferencesStore
import `in`.alzuhraacademy.portal.push.NotificationHelper
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Rose500
import `in`.alzuhraacademy.portal.ui.theme.UrduScriptFont
import `in`.alzuhraacademy.portal.ui.theme.arabicMessageTextStyle
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    user: StoredSessionUser,
    prefs: UserPreferencesSnapshot,
    circles: List<CircleEntity>,
    cacheStats: CacheStats,
    onRefreshCacheStats: suspend () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectUrduFont: (String) -> Unit,
    onToggleGlobalNotifications: (Boolean) -> Unit,
    onToggleCircleMute: (batchId: Int) -> Unit,
    onSyncFcmToken: suspend () -> Result<String>,
    onClearMediaCache: suspend () -> Unit,
    onSignOut: suspend () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var isSyncingFcm by remember { mutableStateOf(false) }
    var fcmDiagnostic by remember { mutableStateOf<String?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleGlobalNotifications(true)
            scope.launch { onSyncFcmToken() }
        } else {
            onShowToast("Notification permission denied by Android.")
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onRefreshCacheStats()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen")
    ) {
        Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_appearance_section)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_dark_mode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (prefs.darkTheme) "Obsidian monochrome dark" else "Pure crisp light",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = prefs.darkTheme,
                            onCheckedChange = onToggleDarkTheme,
                            modifier = Modifier.testTag("settings_dark_mode_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(14.dp))

                    val selectedUrduFont = UrduScriptFont.fromKey(prefs.urduFont)
                    Text(
                        text = stringResource(R.string.settings_urdu_font_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val options = listOf(
                            PreferencesStore.URDU_FONT_AMIRI to stringResource(R.string.settings_urdu_font_amiri),
                            PreferencesStore.URDU_FONT_MIRZA to stringResource(R.string.settings_urdu_font_mirza)
                        )
                        options.forEach { (key, label) ->
                            val isSelected = prefs.urduFont.equals(key, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) colors.textPrimary else colors.surface,
                                border = BorderStroke(1.2.dp, if (isSelected) colors.textPrimary else colors.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectUrduFont(key) }
                                    .testTag("settings_urdu_font_$key")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) colors.appBackground else colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = stringResource(R.string.settings_urdu_font_preview),
                                style = arabicMessageTextStyle(selectedUrduFont),
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Push Notifications & FCM Status
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_notifications_section)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (prefs.notificationsEnabled) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = if (prefs.notificationsEnabled) Emerald500 else colors.textMuted
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_push_global),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                val permOk = NotificationHelper.hasNotificationPermission(context)
                                Text(
                                    text = if (!permOk) {
                                        "Android notification permission required"
                                    } else if (prefs.fcmTokenSynced) {
                                        "Native Android FCM synced (alzuhra_alerts)"
                                    } else {
                                        "Pending FCM registration sync"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (prefs.fcmTokenSynced && permOk) Emerald500 else colors.textSecondary
                                )
                            }
                        }
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !NotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleGlobalNotifications(enable)
                                }
                            },
                            modifier = Modifier.testTag("settings_global_push_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            if (!isSyncingFcm) {
                                isSyncingFcm = true
                                scope.launch {
                                    onSyncFcmToken()
                                        .onSuccess {
                                            fcmDiagnostic = "FCM token registered (${it.take(12)}…)"
                                            onShowToast("FCM token synced with Al Zuhra server")
                                        }
                                        .onFailure {
                                            fcmDiagnostic = it.message ?: "FCM sync unavailable"
                                        }
                                    isSyncingFcm = false
                                }
                            }
                        },
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth().testTag("settings_fcm_sync_button")
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.textPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSyncingFcm) "Syncing…" else stringResource(R.string.settings_push_sync),
                            color = colors.textPrimary
                        )
                    }

                    if (!fcmDiagnostic.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = fcmDiagnostic!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            // Per-Circle Mute Controls
            if (circles.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.settings_muted_circles).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(circles, key = { "mute_${it.batchId}" }) { circle ->
                    val isMuted = circle.batchId.toString() in prefs.mutedBatches
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = circle.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isMuted) "Muted" else "Active alerts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = isMuted,
                                onCheckedChange = { onToggleCircleMute(circle.batchId) },
                                modifier = Modifier.testTag("settings_mute_circle_${circle.batchId}")
                            )
                        }
                    }
                }
            }

            // Cache Stats & Clear Media Cache
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_cache_section)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CacheStatTile(label = "Cached Texts", value = cacheStats.messageCount.toString(), modifier = Modifier.weight(1f))
                        CacheStatTile(label = "Media Blobs", value = "${cacheStats.mediaCount} / 300", modifier = Modifier.weight(1f))
                        CacheStatTile(label = "Local Media", value = DateFormatters.formatFileSize(cacheStats.mediaBytes), modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                onClearMediaCache()
                                onRefreshCacheStats()
                                onShowToast("Local media cache cleared")
                            }
                        },
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_clear_cache_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.textPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_clear_cache), color = colors.textPrimary)
                    }
                }
            }

            // Account & Explicit Sign Out (fixing React null LogoutConfirmModal stub)
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_account_section)) {
                    Text(
                        text = "${user.name} (@${user.username})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Role: ${user.role.replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { showLogoutDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Rose500, contentColor = colors.appBackground),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_sign_out), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.surfaceCard,
            title = { Text(stringResource(R.string.logout_dialog_title), color = colors.textPrimary) },
            text = { Text(stringResource(R.string.logout_dialog_message), color = colors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        scope.launch { onSignOut() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Rose500, contentColor = colors.appBackground),
                    modifier = Modifier.testTag("logout_confirm_button")
                ) {
                    Text(stringResource(R.string.logout_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun CacheStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalAlZuhraColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Storage, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}
