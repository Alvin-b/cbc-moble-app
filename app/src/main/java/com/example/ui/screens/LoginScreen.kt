package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.decodeInvitationQrImage
import com.example.data.extractElimuBaseUrl
import com.example.data.extractElimuInvitationCode
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoginScreen(
    initialBackendUrl: String,
    errorMessage: String,
    isSigningIn: Boolean,
    onLogin: (String, String, String, String) -> Unit,
    onAcceptInvitation: (String, String, String) -> Unit
) {
    val c = ElimuTheme.colors
    var invitationMode by rememberSaveable { mutableStateOf(false) }
    var serverUrl by rememberSaveable(initialBackendUrl) {
        mutableStateOf(initialBackendUrl.ifBlank { BuildConfig.ELIMU_API_BASE_URL.trim() })
    }
    var schoolCode by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var readingQr by remember { mutableStateOf(false) }
    var qrMessage by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    fun applyInvitationQr(payload: String?) {
        val code = payload?.let(::extractElimuInvitationCode)
        val qrOrigin = payload?.let(::extractElimuBaseUrl)
        if (!qrOrigin.isNullOrBlank() && serverUrl.isBlank()) {
            serverUrl = qrOrigin
        }
        if (code == null) {
            qrMessage = "That QR is not a valid ElimuTrack invitation. Scan another or enter the code manually."
        } else {
            inviteCode = code
            qrMessage = "Invitation QR recognized. Choose a password to continue."
        }
    }

    val savedQrPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            readingQr = true
            qrMessage = "Reading saved QR image…"
            scope.launch {
                val payload = withContext(Dispatchers.IO) {
                    runCatching { decodeInvitationQrImage(context, uri) }.getOrNull()
                }
                if (payload == null) {
                    qrMessage = "Could not read a QR invitation from that image. Choose a clearer image or scan it with the camera."
                } else {
                    applyInvitationQr(payload)
                }
                readingQr = false
            }
        }
    }

    val submit = {
        focusManager.clearFocus()
        if (invitationMode) onAcceptInvitation(serverUrl, inviteCode, password)
        else onLogin(serverUrl, schoolCode, username, password)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .shadow(12.dp, RoundedCornerShape(20.dp), ambientColor = c.teal, spotColor = c.teal)
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.teal),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Description, "ElimuTrack Teacher", tint = c.tealInk, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("ElimuTrack Teacher", style = MaterialTheme.typography.headlineLarge, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                if (invitationMode) "Set up your teacher account using the invitation from your school."
                else "Connect to your school's ElimuTrack backend to generate Schemes of Work and sync classroom records.",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !invitationMode, onClick = { invitationMode = false }, label = { Text("Sign in") })
                FilterChip(selected = invitationMode, onClick = { invitationMode = true }, label = { Text("Accept invitation") })
            }

            ElimuTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = "School server URL",
                placeholder = "https://your-school.elimutrack.app",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                testTag = "server_url_input"
            )

            if (invitationMode) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            qrMessage = ""
                            readingQr = true
                            val options = GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .build()
                            try {
                                GmsBarcodeScanning.getClient(context, options).startScan()
                                    .addOnSuccessListener { barcode -> applyInvitationQr(barcode.rawValue) }
                                    .addOnCanceledListener { qrMessage = "QR scan cancelled. You can scan again, choose a saved image, or enter the code." }
                                    .addOnFailureListener { qrMessage = "Camera scanning is unavailable. Choose a saved QR image or enter the code." }
                                    .addOnCompleteListener { readingQr = false }
                            } catch (_: Exception) {
                                readingQr = false
                                qrMessage = "Camera scanning is unavailable. Choose a saved QR image or enter the code."
                            }
                        },
                        enabled = !readingQr && !isSigningIn,
                        modifier = Modifier.weight(1f)
                    ) { Text("Scan QR") }
                    OutlinedButton(
                        onClick = { qrMessage = ""; savedQrPicker.launch("image/*") },
                        enabled = !readingQr && !isSigningIn,
                        modifier = Modifier.weight(1f)
                    ) { Text("Choose QR image") }
                }
                if (readingQr || qrMessage.isNotBlank()) {
                    Text(
                        if (readingQr && qrMessage.isBlank()) "Opening QR scanner…" else qrMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (qrMessage.startsWith("Invitation QR")) c.teal else c.mute
                    )
                }
                ElimuTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it },
                    label = "Invitation code",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    testTag = "invite_code_input"
                )
            } else {
                ElimuTextField(
                    value = schoolCode,
                    onValueChange = { schoolCode = it },
                    label = "School code",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    testTag = "school_code_input"
                )
                ElimuTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Username",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    testTag = "username_input"
                )
            }
            ElimuTextField(
                value = password,
                onValueChange = { password = it },
                label = if (invitationMode) "Choose password" else "Password",
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            if (passwordVisible) "Hide password" else "Show password",
                            tint = c.mute
                        )
                    }
                },
                testTag = "password_input"
            )
            Spacer(Modifier.height(8.dp))
            AnimatedVisibility(errorMessage.isNotEmpty()) {
                Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = c.bad, modifier = Modifier.padding(bottom = 8.dp))
            }
            ElimuPrimaryButton(
                text = if (isSigningIn) "Connecting…" else if (invitationMode) "Create account" else "Sign in",
                onClick = submit,
                enabled = !isSigningIn,
                modifier = Modifier.fillMaxWidth(),
                testTag = if (invitationMode) "accept_invitation_button" else "login_button"
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (BuildConfig.DEBUG) {
                    "Enter your ElimuTrack server URL (https://...) to connect to the live backend. Leave Server URL blank in debug mode only for offline UI preview."
                } else {
                    "Your school server connection and session are encrypted on this device and verified with the backend when the app starts."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.mute
            )
        }
    }
}
