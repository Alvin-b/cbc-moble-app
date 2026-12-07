package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.theme.ElimuTheme
import com.example.ui.theme.ThemeMode
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onTermChange: (String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onConnectBackend: (String, String, String, String) -> Unit,
    onSyncWork: () -> Unit,
    onLogout: () -> Unit
) {
    val c = ElimuTheme.colors
    val classOptions = state.availableClasses()
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val termOptions = remember(state.activeTerm, year) {
        (listOf(state.activeTerm) + (year..year + 1).flatMap { y -> (1..3).map { "Term $it $y" } })
            .distinct()
            .sorted()
            .map { DropdownOption(it, it) }
    }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showConnectDialog by remember { mutableStateOf(false) }
    LaunchedEffect(state.backendConnected) {
        if (state.backendConnected) showConnectDialog = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = state.user.orEmpty(),
                subtitle = "${state.schoolName.ifBlank { "ElimuTrack School" }} \u00B7 Teacher",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = {},
                classOptions = classOptions
            )

            ElimuSectionTitle(title = "Your classes")

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                classOptions.forEach { cls ->
                    val selected = cls == state.selectedClass
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectClass(cls) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) c.teal.copy(alpha = 0.18f) else c.surf2
                    ) {
                        Text(
                            text = cls,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) c.teal else c.ink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            ElimuSectionTitle(title = "Academic term")

            ElimuDropdownField(
                label = "Active term",
                selectedValue = state.activeTerm,
                options = termOptions,
                onSelect = onTermChange,
                testTag = "me_term_dropdown"
            )

            ElimuSectionTitle(title = "Appearance")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElimuGhostButton(
                    text = "Light",
                    isActive = !c.isDark && state.themeMode == ThemeMode.LIGHT,
                    onClick = { onThemeChange(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f),
                    testTag = "theme_light_button"
                )
                ElimuGhostButton(
                    text = "Dark",
                    isActive = c.isDark && state.themeMode == ThemeMode.DARK,
                    onClick = { onThemeChange(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f),
                    testTag = "theme_dark_button"
                )
            }

            ElimuSectionTitle(title = "School backend connection")

            Text(
                text = if (state.backendConnected) {
                    "Connected to ${state.backendUrl.ifBlank { "ElimuTrack School Server" }}"
                } else {
                    "Not connected to backend. Connect to generate & load shared Schemes of Work."
                },
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = if (state.backendConnected) c.ok else c.warn,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            if (!state.backendConnected) {
                ElimuGhostButton(
                    text = "Connect to school backend",
                    onClick = { showConnectDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            ElimuSectionTitle(title = "Classroom sync")

            val pending = state.pendingSyncCount()
            Text(
                text = when {
                    pending == 0 -> "All lesson plans, records, observations & portfolio evidence are synced or clear."
                    state.backendConnected -> "$pending device-only classroom item${if (pending > 1) "s" else ""} ready to sync."
                    else -> "$pending classroom item${if (pending > 1) "s" else ""} stored safely on this device."
                },
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = c.mute,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            if (state.backendConnected) {
                ElimuGhostButton(
                    text = if (state.isSyncingWork) "Syncing\u2026" else "Sync classroom work",
                    onClick = { if (!state.isSyncingWork) onSyncWork() },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "sync_classroom_work_button"
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

            ElimuGhostButton(
                text = "Sign out",
                onClick = {
                    if (state.hasLocalUnsyncedWork()) {
                        showLogoutConfirm = true
                    } else {
                        onLogout()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "logout_button"
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = c.surf,
            title = {
                Text(
                    text = "Clear locally stored records?",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Signing out removes records stored on this phone, including queued or failed attendance, marks and observations that have not been confirmed by the school server, plus device-only lesson plans, records of work, portfolio evidence, timetable edits and report comments. Successfully synchronized records remain on the server.",
                    color = c.mute
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    }
                ) {
                    Text("Sign out", color = c.bad, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Stay signed in", color = c.teal)
                }
            }
        )
    }

    if (showConnectDialog) {
        ConnectBackendDialog(
            initialUrl = state.backendUrl.ifBlank { BuildConfig.ELIMU_API_BASE_URL.trim() },
            isSigningIn = state.isSigningIn,
            errorMessage = state.loginError,
            onDismiss = { showConnectDialog = false },
            onConnect = onConnectBackend
        )
    }
}
