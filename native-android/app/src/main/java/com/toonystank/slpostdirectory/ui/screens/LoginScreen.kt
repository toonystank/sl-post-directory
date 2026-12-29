package com.toonystank.slpostdirectory.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.MobileLoginOutcome
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch

private val EspressoDark = Color(0xFF1E1915)
private val GoldAccent = Color(0xFFF5B700)

@Composable
fun LoginScreen(
    apiClient: AdminApiClient,
    apiBaseUrl: String,
    onLoginSuccess: (AuthSessionState) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf("login") } // login | register | forgot
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var requires2FA by remember { mutableStateOf(false) }
    var twoFactorCode by remember { mutableStateOf("") }
    var unverifiedPrompt by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Style 1: Warm Espresso Hero Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EspressoDark)
                    .border(1.dp, Color(0xFF332B24), RoundedCornerShape(18.dp)),
            ) {
                PostalStripeBar(type = "airmail", height = 6.dp)
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "LANKA POST CONTROL DESK",
                        color = GoldAccent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = when {
                            requires2FA -> "Two-Factor Verification"
                            mode == "register" -> "Create Contributor Account"
                            mode == "forgot" -> "Reset Password"
                            else -> "Sign in to Lanka Post"
                        },
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = when {
                            requires2FA -> "Enter your 6-digit authenticator code or recovery backup code."
                            mode == "register" -> "Sync saved offices, villages, and verified directory updates across Web & Android."
                            mode == "forgot" -> "We will send a secure 1-hour password reset link to your email."
                            else -> "Access your profile, synced bookmarks, active devices, and staff tools."
                        },
                        color = Color(0xFFCFC4B4),
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }

        // Mode Tabs (Sign In / Sign Up)
        if (!requires2FA && mode != "forgot") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.muted)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("login" to "Sign In", "register" to "Create Account").forEach { (id, lbl) ->
                        val active = mode == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.card else Color.Transparent)
                                .clickable {
                                    mode = id
                                    errorMsg = null
                                    infoMsg = null
                                    unverifiedPrompt = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lbl,
                                color = if (active) colors.foreground else colors.mutedForeground,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Alerts
        if (!errorMsg.isNullOrBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primary.copy(alpha = 0.12f))
                        .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text(errorMsg!!, color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (unverifiedPrompt) {
                        TextButton(
                            onClick = {
                                loading = true
                                scope.launch {
                                    val res = apiClient.resendVerification(email)
                                    loading = false
                                    res.onSuccess { msg ->
                                        infoMsg = msg
                                        errorMsg = null
                                        unverifiedPrompt = false
                                    }.onFailure { err ->
                                        errorMsg = err.message
                                    }
                                }
                            },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text("Resend verification email", fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                }
            }
        }

        if (!infoMsg.isNullOrBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.statusOpen.copy(alpha = 0.12f))
                        .border(1.dp, colors.statusOpen.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(18.dp))
                    Text(infoMsg!!, color = colors.statusOpen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Form Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (requires2FA) {
                    OutlinedTextField(
                        value = twoFactorCode,
                        onValueChange = { twoFactorCode = it.trim().take(24) },
                        label = { Text("6-Digit Code or Backup Code") },
                        leadingIcon = { Icon(Icons.Outlined.Security, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            loading = true
                            errorMsg = null
                            scope.launch {
                                when (val out = apiClient.login(email, password, twoFactorCode)) {
                                    is MobileLoginOutcome.Success -> onLoginSuccess(out.session)
                                    is MobileLoginOutcome.Requires2FA -> errorMsg = "Verification code required"
                                    is MobileLoginOutcome.EmailNotVerified -> {
                                        unverifiedPrompt = true
                                        errorMsg = out.message
                                    }
                                    is MobileLoginOutcome.Error -> errorMsg = out.message
                                }
                                loading = false
                            }
                        },
                        enabled = !loading && twoFactorCode.length >= 6,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Verify & Sign In", fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            requires2FA = false
                            twoFactorCode = ""
                            errorMsg = null
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("← Back to password")
                    }
                } else {
                    if (mode == "register") {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Outlined.Person, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        leadingIcon = { Icon(Icons.Outlined.MailOutline, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )

                    if (mode != "forgot") {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle password visibility",
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )
                        if (mode == "register" && password.isNotEmpty()) {
                            val score = listOf(
                                password.length >= 8,
                                password.any { it.isUpperCase() } && password.any { it.isLowerCase() },
                                password.any { it.isDigit() },
                                password.any { !it.isLetterOrDigit() } || password.length >= 12,
                            ).count { it }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                repeat(4) { i ->
                                    val barColor = when {
                                        i >= score -> colors.muted
                                        score <= 1 -> colors.primary
                                        score == 2 -> colors.secondary
                                        else -> colors.statusOpen
                                    }
                                    Box(modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(4.dp)).background(barColor))
                                }
                            }
                            if (password.length < 8) {
                                Text("Password must be at least 8 characters", color = colors.mutedForeground, fontSize = 11.sp)
                            }
                        }
                    }

                    if (mode == "login") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(
                                onClick = {
                                    mode = "forgot"
                                    errorMsg = null
                                    infoMsg = null
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            ) {
                                Text("Forgot password?", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            loading = true
                            errorMsg = null
                            infoMsg = null
                            unverifiedPrompt = false
                            scope.launch {
                                when (mode) {
                                    "login" -> {
                                        when (val out = apiClient.login(email, password)) {
                                            is MobileLoginOutcome.Success -> onLoginSuccess(out.session)
                                            is MobileLoginOutcome.Requires2FA -> requires2FA = true
                                            is MobileLoginOutcome.EmailNotVerified -> {
                                                unverifiedPrompt = true
                                                errorMsg = out.message
                                            }
                                            is MobileLoginOutcome.Error -> errorMsg = out.message
                                        }
                                    }
                                    "register" -> {
                                        apiClient.register(name, email, password)
                                            .onSuccess { msg ->
                                                infoMsg = msg
                                                mode = "login"
                                            }
                                            .onFailure { err -> errorMsg = err.message }
                                    }
                                    "forgot" -> {
                                        apiClient.forgotPassword(email)
                                            .onSuccess { msg -> infoMsg = msg }
                                            .onFailure { err -> errorMsg = err.message }
                                    }
                                }
                                loading = false
                            }
                        },
                        enabled = !loading && email.contains("@") && when (mode) {
                            "forgot" -> true
                            "register" -> name.trim().length >= 2 && password.length >= 8
                            else -> password.isNotEmpty()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = when (mode) {
                                "register" -> "Create Account"
                                "forgot" -> "Send Reset Link"
                                else -> "Sign In"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }

                    if (mode == "forgot") {
                        OutlinedButton(
                            onClick = {
                                mode = "login"
                                errorMsg = null
                            },
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            Text("Back to Sign In", color = colors.foreground, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Server Endpoint Footnote
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Server: $apiBaseUrl",
                    color = colors.mutedForeground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                )
                TextButton(onClick = onBack) {
                    Text("Continue without signing in", fontSize = 12.sp, color = colors.mutedForeground)
                }
            }
        }
    }
}
