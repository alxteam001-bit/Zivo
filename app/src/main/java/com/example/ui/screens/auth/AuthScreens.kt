package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusBanner
import com.example.ui.components.ZivoLogoMark
import com.example.ui.components.ZivoTextField
import com.example.ui.theme.*
import com.example.utils.DateFormatter
import com.example.utils.PasswordStrength
import com.example.utils.PasswordStrengthLevel

@Composable
fun LoginScreen(
    initialEmail: String,
    initialRememberMe: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onDismissMessage: () -> Unit,
    onLogin: (String, String, Boolean) -> Unit,
    onNavigateToSignup: () -> Unit
) {
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember(initialRememberMe) { mutableStateOf(initialRememberMe) }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))
            ZivoLogoMark(72)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "zivo",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Sign in to your zivo account",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))
            StatusBanner(
                errorMessage = localError ?: errorMessage,
                successMessage = successMessage,
                onDismiss = {
                    localError = null
                    onDismissMessage()
                }
            )
            Spacer(Modifier.height(10.dp))

            GlassCard(modifier = Modifier.widthIn(max = 520.dp)) {
                ZivoTextField(
                    value = email,
                    onValueChange = { email = it; localError = null },
                    label = "Email Address",
                    placeholder = "name@example.com",
                    leadingIcon = Icons.Filled.Email,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.testTag("login_email_input")
                )

                Spacer(Modifier.height(14.dp))

                ZivoTextField(
                    value = password,
                    onValueChange = { password = it; localError = null },
                    label = "Password",
                    leadingIcon = Icons.Filled.Lock,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingContent = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password visibility",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.testTag("login_password_input")
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { rememberMe = !rememberMe }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberMe,
                        onCheckedChange = { rememberMe = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AccentViolet,
                            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("remember_me_checkbox")
                    )
                    Text(
                        text = "Remember email on this device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        when {
                            email.isBlank() || !email.contains("@") ->
                                localError = "Please enter a valid email address"
                            password.length < 6 ->
                                localError = "Password must be at least 6 characters"
                            else -> onLogin(email.trim(), password, rememberMe)
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("login_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Sign In", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("New to zivo?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(
                    onClick = onNavigateToSignup,
                    modifier = Modifier.testTag("go_to_signup_button")
                ) {
                    Text("Create Account", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SignupScreen(
    initialReferralCode: String?,
    isLoading: Boolean,
    errorMessage: String?,
    onDismissMessage: () -> Unit,
    onSignup: (fullName: String, phoneLocal10: String, email: String, password: String, refCode: String?) -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phoneLocal10 by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var referralCode by remember(initialReferralCode) { mutableStateOf(initialReferralCode.orEmpty()) }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val strength = remember(password) { PasswordStrength.evaluate(password) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZivoLogoMark(44)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Join zivo", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Create your verified account", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(14.dp))
            StatusBanner(
                errorMessage = localError ?: errorMessage,
                successMessage = null,
                onDismiss = {
                    localError = null
                    onDismissMessage()
                }
            )
            Spacer(Modifier.height(8.dp))

            GlassCard(modifier = Modifier.widthIn(max = 520.dp)) {
                ZivoTextField(
                    value = fullName,
                    onValueChange = { fullName = it; localError = null },
                    label = "Full Name",
                    leadingIcon = Icons.Filled.Person,
                    modifier = Modifier.testTag("signup_name_input")
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🇵🇰 +92", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    ZivoTextField(
                        value = phoneLocal10,
                        onValueChange = { input ->
                            phoneLocal10 = input.filter(Char::isDigit).take(10)
                            localError = null
                        },
                        label = "Mobile (10 digits)",
                        placeholder = "3001234567",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = phoneLocal10.isNotEmpty() && !DateFormatter.isValidSignupLocal10(phoneLocal10),
                        supportingText = "Enter 10 local digits starting with 3 (without leading 0)",
                        modifier = Modifier.weight(1f).testTag("signup_phone_input")
                    )
                }

                Spacer(Modifier.height(12.dp))

                ZivoTextField(
                    value = email,
                    onValueChange = { email = it; localError = null },
                    label = "Email Address",
                    leadingIcon = Icons.Filled.Email,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.testTag("signup_email_input")
                )

                Spacer(Modifier.height(12.dp))

                ZivoTextField(
                    value = password,
                    onValueChange = { password = it; localError = null },
                    label = "Password",
                    leadingIcon = Icons.Filled.Lock,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingContent = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.testTag("signup_password_input")
                )

                if (strength != PasswordStrengthLevel.EMPTY) {
                    Spacer(Modifier.height(8.dp))
                    val barColor = when (strength) {
                        PasswordStrengthLevel.WEAK -> RedAlert
                        PasswordStrengthLevel.FAIR -> AmberAlert
                        PasswordStrengthLevel.STRONG -> EmeraldGreen
                        PasswordStrengthLevel.EMPTY -> Color.Transparent
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { strength.fraction },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = strength.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = barColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                ZivoTextField(
                    value = referralCode,
                    onValueChange = { referralCode = it.filter(Char::isDigit).take(12) },
                    label = "Referral Code (Optional)",
                    placeholder = "10-digit referrer ID",
                    leadingIcon = Icons.Filled.CardGiftcard,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("signup_ref_input")
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        when {
                            fullName.trim().length < 2 ->
                                localError = "Enter your full name"
                            !DateFormatter.isValidSignupLocal10(phoneLocal10) ->
                                localError = "Enter exactly 10 local mobile digits starting with 3 (e.g. 3001234567)"
                            email.isBlank() || !email.contains("@") ->
                                localError = "Enter a valid email address"
                            password.length < 6 ->
                                localError = "Password must be at least 6 characters"
                            else -> onSignup(fullName, phoneLocal10, email, password, referralCode.ifBlank { null })
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("signup_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Create Account & Send OTP", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Already have an account?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(
                    onClick = onNavigateToLogin,
                    modifier = Modifier.testTag("go_to_login_button")
                ) {
                    Text("Sign In", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun OtpVerifyScreen(
    email: String,
    cooldownSeconds: Int,
    isLoading: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onDismissMessage: () -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResendOtp: () -> Unit,
    onBack: () -> Unit
) {
    var otp by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = onBack) {
                    Text("Back to Signup", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(24.dp))
            Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(14.dp))
            Text("Verify Email OTP", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(
                "Enter the 6-digit verification code sent to\n$email",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))
            StatusBanner(errorMessage, successMessage, onDismissMessage)
            Spacer(Modifier.height(18.dp))

            BasicTextField(
                value = otp,
                onValueChange = { input ->
                    otp = input.filter(Char::isDigit).take(6)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("otp_code_input"),
                decorationBox = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(6) { index ->
                            val char = otp.getOrNull(index)?.toString() ?: ""
                            val active = index == otp.length
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        BorderStroke(
                                            1.5.dp,
                                            if (active) MaterialTheme.colorScheme.secondary
                                            else if (char.isNotEmpty()) AccentViolet
                                            else MaterialTheme.colorScheme.outline
                                        ),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            )

            Spacer(Modifier.height(28.dp))

            Button(
                onClick = { if (otp.length == 6) onVerifyOtp(otp) },
                enabled = otp.length == 6 && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .height(52.dp)
                    .testTag("verify_otp_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Verify & Continue", style = MaterialTheme.typography.titleMedium)
                }
            }

            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = onResendOtp,
                enabled = !isLoading && cooldownSeconds == 0,
                modifier = Modifier.testTag("resend_otp_button")
            ) {
                Text(
                    text = if (cooldownSeconds > 0) {
                        "Resend OTP in ${cooldownSeconds}s"
                    } else {
                        "Didn't receive code? Resend 6-digit OTP"
                    },
                    color = if (cooldownSeconds > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
