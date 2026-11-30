package `in`.alzuhraacademy.portal.ui.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import `in`.alzuhraacademy.portal.data.remote.dto.AdminUserDto
import `in`.alzuhraacademy.portal.data.remote.dto.AdminUserUpdateRequestDto
import `in`.alzuhraacademy.portal.ui.auth.ErrorBanner
import `in`.alzuhraacademy.portal.ui.theme.Blue400
import `in`.alzuhraacademy.portal.ui.theme.Emerald500
import `in`.alzuhraacademy.portal.ui.theme.LocalAlZuhraColors
import `in`.alzuhraacademy.portal.ui.theme.Purple400
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    onLoadUsers: suspend (search: String, role: String) -> Result<List<AdminUserDto>>,
    onUpdateUser: suspend (AdminUserUpdateRequestDto) -> Result<String>,
    onOpenAdminDetailsWebView: () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalAlZuhraColors.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<AdminUserDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }

    var editingUser by remember { mutableStateOf<AdminUserDto?>(null) }
    var editError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val roles = listOf("" to "All", "student" to "Student", "teacher" to "Teacher", "admin" to "Admin")

    BackHandler { onBack() }

    suspend fun fetchList() {
        isLoading = true
        listError = null
        onLoadUsers(searchQuery.trim(), selectedRole)
            .onSuccess { users = it }
            .onFailure { listError = it.message ?: "Failed to load users" }
        isLoading = false
    }

    LaunchedEffect(searchQuery, selectedRole) {
        fetchList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.appBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_users_screen")
    ) {
        Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.textPrimary)
                    }
                    Text(
                        text = stringResource(R.string.admin_users_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = onOpenAdminDetailsWebView,
                    modifier = Modifier.testTag("admin_open_details_webview")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.admin_users_open_details),
                        tint = colors.textPrimary
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.admin_users_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.textPrimary,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(roles) { (value, label) ->
                    FilterChip(
                        selected = selectedRole == value,
                        onClick = { selectedRole = value },
                        label = { Text(label) }
                    )
                }
            }

            // Visibly render list/API errors (fixing React's unrendered errorMessage bug!)
            if (!listError.isNullOrBlank()) {
                ErrorBanner(message = listError!!, modifier = Modifier.testTag("admin_list_error_banner"))
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.textPrimary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(users, key = { "${it.role}_${it.id}_${it.username}" }) { item ->
                    val roleTint = when (item.role.lowercase()) {
                        "admin" -> Purple400
                        "teacher" -> Emerald500
                        else -> Blue400
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingUser = item
                                editError = null
                            }
                            .testTag("admin_user_row_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "@${item.username} • ${item.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = roleTint.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = item.role.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = roleTint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Icon(Icons.Filled.Edit, contentDescription = "Edit user", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    val target = editingUser
    if (target != null) {
        var fullName by remember(target) { mutableStateOf(target.displayName) }
        var username by remember(target) { mutableStateOf(target.username) }
        var newRole by remember(target) { mutableStateOf(target.role) }
        var status by remember(target) { mutableStateOf(target.status.ifBlank { "active" }) }
        var newPassword by remember(target) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { if (!isSaving) editingUser = null },
            containerColor = colors.surfaceCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Edit Account — ${target.displayName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                // Visible inline error rendering in edit sheet (fixing React bug)
                if (!editError.isNullOrBlank()) {
                    ErrorBanner(message = editError!!, modifier = Modifier.testTag("admin_edit_error_banner"))
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("student", "teacher", "admin").forEach { r ->
                        FilterChip(
                            selected = newRole.equals(r, ignoreCase = true),
                            onClick = { newRole = r },
                            label = { Text(r.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("active", "inactive").forEach { s ->
                        FilterChip(
                            selected = status.equals(s, ignoreCase = true),
                            onClick = { status = s },
                            label = { Text(s.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Password (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        isSaving = true
                        editError = null
                        scope.launch {
                            val req = AdminUserUpdateRequestDto(
                                targetId = target.id,
                                targetRole = target.role,
                                fullName = fullName.trim(),
                                username = username.trim(),
                                newRole = newRole,
                                status = status,
                                password = newPassword.takeIf { it.isNotBlank() }
                            )
                            onUpdateUser(req)
                                .onSuccess { msg ->
                                    editingUser = null
                                    onShowToast(msg)
                                    fetchList()
                                }
                                .onFailure { err ->
                                    editError = err.message ?: "Failed to update account"
                                }
                            isSaving = false
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_edit_save_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.textPrimary,
                        contentColor = colors.appBackground
                    )
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.appBackground)
                    } else {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.admin_edit_save), fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        editingUser = null
                        onOpenAdminDetailsWebView()
                    },
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.admin_users_open_details), color = colors.textPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
