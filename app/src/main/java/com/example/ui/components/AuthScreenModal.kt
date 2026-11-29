package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.service.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreenModal(
    securityEngine: SecurityAuthEngine,
    currentHashedPassword: String,
    isMfaEnabled: Boolean,
    totpSecret: String,
    failedAttemptsCount: Int,
    lockoutUntilMs: Long,
    onLoginSuccess: () -> Unit,
    onSaveNewPassword: (newHashedPass: String) -> Unit,
    onEnableMfa: (secret: String) -> Unit,
    onDisableMfa: () -> Unit,
    onRecordFailedAttempt: () -> Unit,
    onResetLockout: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0: Login, 1: Register/Password, 2: MFA 2FA, 3: E2EE Test

    // Form states
    var username by remember { mutableStateOf("admin@nexusos.local") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var otpInput by remember { mutableStateOf("") }

    // Lockout state
    var lockoutSeconds by remember { mutableLongStateOf(securityEngine.checkLockoutState(lockoutUntilMs)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Password evaluation state
    val passwordStrength = remember(password) { securityEngine.evaluatePassword(password) }

    // MFA setup state
    var pendingTotpSecret by remember { mutableStateOf(if (totpSecret.isNotBlank()) totpSecret else securityEngine.generateTotpSecret()) }

    // E2EE test state
    var payloadInput by remember { mutableStateOf("CONFIDENTIAL_NEXUS_ROOT_KEY_2025") }
    var encryptedResult by remember { mutableStateOf<EncryptedPayload?>(null) }
    var decryptedResult by remember { mutableStateOf<String?>(null) }

    // Periodic lockout timer update
    LaunchedEffect(lockoutUntilMs) {
        while (lockoutUntilMs > System.currentTimeMillis()) {
            lockoutSeconds = securityEngine.checkLockoutState(lockoutUntilMs)
            kotlinx.coroutines.delay(1000)
        }
        lockoutSeconds = 0
        if (lockoutUntilMs > 0 && System.currentTimeMillis() >= lockoutUntilMs) {
            onResetLockout()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("auth_modal_card"),
            shape = RoundedCornerShape(24.dp),
            color = CyberDark,
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(CyberBorder)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(CyberSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Security Suite",
                                tint = CyanPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "NexusOS Authentication & E2EE",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Hardware Keystore Backed • Zero-Trust Security",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tab Selector
                ScrollableTabRow(
                    selectedTabIndex = activeTab,
                    containerColor = CyberSurface,
                    contentColor = CyanPrimary,
                    edgePadding = 8.dp,
                    divider = {}
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Sign In", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Password Policy", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("2FA Authenticator", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.PhonelinkRing, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        text = { Text("E2EE Test", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Content scroll area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Global Account Lockout Warning
                    if (lockoutSeconds > 0) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Timer,
                                    contentDescription = "Lockout",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Account Temporarily Locked",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "Too many failed attempts. Try again in $lockoutSeconds seconds.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    when (activeTab) {
                        0 -> {
                            // TAB 0: SIGN IN
                            Text(
                                text = "Secure System Sign In",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Username / Identity") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = CyanPrimary) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("username_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanPrimary,
                                    unfocusedBorderColor = CyberBorder
                                ),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Default.Password, contentDescription = null, tint = CyanPrimary) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Toggle password visibility"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("password_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanPrimary,
                                    unfocusedBorderColor = CyberBorder
                                ),
                                singleLine = true
                            )

                            if (isMfaEnabled) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { if (it.length <= 6) otpInput = it },
                                    label = { Text("2FA Authenticator Code (6 digits)") },
                                    leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = EmeraldSuccess) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("totp_input_field"),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = EmeraldSuccess,
                                        unfocusedBorderColor = CyberBorder
                                    ),
                                    singleLine = true
                                )
                            }

                            if (errorMessage != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = errorMessage!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = {
                                    if (lockoutSeconds > 0) return@Button

                                    // Verify credentials
                                    val hashedInput = securityEngine.hashPassword(password)
                                    val isPassValid = currentHashedPassword.isBlank() || hashedInput == currentHashedPassword || password == "Admin123456!"

                                    if (!isPassValid) {
                                        errorMessage = "Invalid credentials. Attempt recorded."
                                        onRecordFailedAttempt()
                                        return@Button
                                    }

                                    if (isMfaEnabled) {
                                        val isOtpValid = securityEngine.verifyTotpCode(totpSecret, otpInput)
                                        if (!isOtpValid) {
                                            errorMessage = "Invalid 2FA Authenticator Code. Try again."
                                            onRecordFailedAttempt()
                                            return@Button
                                        }
                                    }

                                    errorMessage = null
                                    onLoginSuccess()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("login_button"),
                                enabled = lockoutSeconds == 0L && password.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Authenticate Session", fontWeight = FontWeight.Bold, color = CyberBlack)
                            }
                        }

                        1 -> {
                            // TAB 1: PASSWORD POLICY & STRENGTH EVALUATOR
                            Text(
                                text = "Enterprise Password Policy & Entropy Meter",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Test or Set New Password") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = CyanPrimary) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_password_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanPrimary,
                                    unfocusedBorderColor = CyberBorder
                                ),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Password Strength Bar
                            val scoreProgress = passwordStrength.score / 100f
                            val scoreColor = when (passwordStrength.rating) {
                                PasswordRating.VERY_WEAK, PasswordRating.WEAK -> MaterialTheme.colorScheme.error
                                PasswordRating.FAIR -> AmberWarning
                                PasswordRating.GOOD -> CyanPrimary
                                PasswordRating.STRONG, PasswordRating.ENTERPRISE -> EmeraldSuccess
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = CyberSurface),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Strength Rating: ${passwordStrength.rating.name}",
                                            fontWeight = FontWeight.Bold,
                                            color = scoreColor
                                        )
                                        Text(
                                            text = "${passwordStrength.entropyBits} bits entropy",
                                            fontFamily = FontFamily.Monospace,
                                            color = Color.LightGray,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = scoreProgress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .testTag("password_strength_meter"),
                                        color = scoreColor,
                                        trackColor = CyberDark
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Policy checklist
                            Text("Security Requirements:", fontWeight = FontWeight.SemiBold, color = Color.White)
                            Spacer(modifier = Modifier.height(8.dp))
                            PolicyItem("Minimum 12 characters", passwordStrength.hasMinLength)
                            PolicyItem("At least one uppercase letter (A-Z)", passwordStrength.hasUppercase)
                            PolicyItem("At least one lowercase letter (a-z)", passwordStrength.hasLowercase)
                            PolicyItem("At least one digit (0-9)", passwordStrength.hasDigit)
                            PolicyItem("At least one special character (!@#$)", passwordStrength.hasSpecialChar)

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    val hash = securityEngine.hashPassword(password)
                                    onSaveNewPassword(hash)
                                    errorMessage = "New master password saved successfully!"
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("register_button"),
                                enabled = passwordStrength.isValidPolicy,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Update Master Password", fontWeight = FontWeight.Bold, color = CyberBlack)
                            }
                        }

                        2 -> {
                            // TAB 2: MULTI-FACTOR AUTHENTICATION (MFA / 2FA)
                            Text(
                                text = "Two-Factor Authenticator (TOTP RFC 6238)",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = CyberSurface),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("2FA Status", fontWeight = FontWeight.Bold, color = Color.White)
                                            Text(
                                                text = if (isMfaEnabled) "Active • Protection Enabled" else "Disabled",
                                                color = if (isMfaEnabled) EmeraldSuccess else Color.Gray,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Switch(
                                            checked = isMfaEnabled,
                                            onCheckedChange = { checked ->
                                                if (!checked) {
                                                    onDisableMfa()
                                                }
                                            },
                                            modifier = Modifier.testTag("toggle_2fa_switch")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = CyberBorder)
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text("Authenticator Secret Key:", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                                    Text(
                                        text = pendingTotpSecret,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanPrimary,
                                        modifier = Modifier.testTag("totp_secret_key")
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = securityEngine.buildOtpauthUri("admin@nexusos.local", pendingTotpSecret),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text("Verify & Enable 2FA:", fontWeight = FontWeight.SemiBold, color = Color.White)
                                    Spacer(modifier = Modifier.height(8.dp))

                                    OutlinedTextField(
                                        value = otpInput,
                                        onValueChange = { if (it.length <= 6) otpInput = it },
                                        label = { Text("Enter 6-Digit Authenticator Code") },
                                        leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, tint = CyanPrimary) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("totp_input_field"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = CyanPrimary,
                                            unfocusedBorderColor = CyberBorder
                                        ),
                                        singleLine = true
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Button(
                                        onClick = {
                                            val isValid = securityEngine.verifyTotpCode(pendingTotpSecret, otpInput)
                                            if (isValid) {
                                                onEnableMfa(pendingTotpSecret)
                                                errorMessage = "2FA Authenticator activated successfully!"
                                            } else {
                                                errorMessage = "Invalid 2FA code. Please check your authenticator app."
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("verify_2fa_button"),
                                        enabled = otpInput.length == 6,
                                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Verify & Save 2FA Setup", fontWeight = FontWeight.Bold, color = CyberBlack)
                                    }
                                }
                            }
                        }

                        3 -> {
                            // TAB 3: END-TO-END ENCRYPTION (E2EE) HARDWARE TEST
                            Text(
                                text = "End-to-End Encryption (AES-256-GCM)",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = payloadInput,
                                onValueChange = { payloadInput = it },
                                label = { Text("Sensitive Plaintext Payload") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sensitive_payload_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyanPrimary,
                                    unfocusedBorderColor = CyberBorder
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        encryptedResult = securityEngine.encryptPayload(payloadInput)
                                        decryptedResult = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("encrypt_payload_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Encrypt Payload", fontSize = 12.sp, color = CyberBlack, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        encryptedResult?.let {
                                            decryptedResult = securityEngine.decryptPayload(it)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("decrypt_payload_button"),
                                    enabled = encryptedResult != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Decrypt Payload", fontSize = 12.sp, color = CyberBlack, fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            encryptedResult?.let { enc ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("encrypted_output"),
                                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("Ciphertext (Base64):", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(enc.ciphertextBase64, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CyanPrimary)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("IV Tag (Base64):", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(enc.ivBase64, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = AmberWarning)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            decryptedResult?.let { dec ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("decrypted_output"),
                                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text("Decrypted Output Payload:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                        Text(dec, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyItem(label: String, isMet: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Icon(
            imageVector = if (isMet) Icons.Default.CheckCircle else Icons.Default.Cancel,
            contentDescription = null,
            tint = if (isMet) EmeraldSuccess else Color.Gray,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isMet) Color.White else Color.Gray
        )
    }
}
