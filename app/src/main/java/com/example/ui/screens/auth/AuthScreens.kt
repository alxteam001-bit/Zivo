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
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF140D2A), DeepSpaceNavy, DeepSpaceNavy)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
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
                color = TextPrimary
            )
            Text(
                text = "Sign in to manage your VIP wallet & earnings",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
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
                                tint = TextSecondary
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
                            uncheckedColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("remember_me_checkbox")
                    )
                    Text(
                        text = "Remember Me",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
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
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = TextPrimary, strokeWidth = 2.dp)
                    } else {
                        Text("Sign In", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("New to zivo?", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                TextButton(
                    onClick = onNavigateToSignup,
                    modifier = Modifier.testTag("go_to_signup_button")
                ) {
                    Text("Create Account", color = ElectricBlue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SignupScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onDismissMessage: () -> Unit,
    onSignup: (fullName: String, phone: String, email: String, password: String, refCode: String?) -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var referralCode by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF140D2A), DeepSpaceNavy, DeepSpaceNavy)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZivoLogoMark(44)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Join zivo", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Create your verified account", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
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

                ZivoTextField(
                    value = phone,
                    onValueChange = { input ->
                        phone = input.filter(Char::isDigit).take(11)
                        localError = null
                    },
                    label = "Pakistan Mobile (03XXXXXXXXX)",
                    placeholder = "03001234567",
                    leadingIcon = Icons.Filled.PhoneAndroid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    supportingText = "11-digit format starting with 03 (stored as 10-digit local)",
                    modifier = Modifier.testTag("signup_phone_input")
                )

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
                                tint = TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.testTag("signup_password_input")
                )

                Spacer(Modifier.height(12.dp))

                ZivoTextField(
                    value = referralCode,
                    onValueChange = { referralCode = it },
                    label = "Referral Code (Optional)",
                    placeholder = "10-digit referrer ID",
                    leadingIcon = Icons.Filled.CardGiftcard,
                    modifier = Modifier.testTag("signup_ref_input")
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        when {
                            fullName.trim().length < 2 ->
                                localError = "Enter your full name"
                            !DateFormatter.isValidPakistanMobile11(phone) ->
                                localError = "Enter a valid 11-digit Pakistan number starting with 03"
                            email.isBlank() || !email.contains("@") ->
                                localError = "Enter a valid email address"
                            password.length < 6 ->
                                localError = "Password must be at least 6 characters"
                            else -> onSignup(fullName, phone, email, password, referralCode.ifBlank { null })
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("signup_submit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = TextPrimary, strokeWidth = 2.dp)
                    } else {
                        Text("Create Account & Send OTP", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Already have an account?", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                TextButton(
                    onClick = onNavigateToLogin,
                    modifier = Modifier.testTag("go_to_login_button")
                ) {
                    Text("Sign In", color = ElectricBlue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun OtpVerifyScreen(
    email: String,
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
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                    Text("Back to Signup", color = TextSecondary)
                }
            }

            Spacer(Modifier.height(24.dp))
            Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(14.dp))
            Text("Verify Email OTP", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                "Enter the 6-digit verification code sent to\n$email",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))
            StatusBanner(errorMessage, successMessage, onDismissMessage)
            Spacer(Modifier.height(18.dp))

            BasicTextField(
                value = otp,
                onValueChange = { input ->
                    val filtered = input.filter(Char::isDigit).take(6)
                    otp = filtered
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.testTag("otp_code_input"),
                decorationBox = {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(6) { index ->
                            val char = otp.getOrNull(index)?.toString() ?: ""
                            val active = index == otp.length
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElevatedNavy)
                                    .border(
                                        BorderStroke(
                                            1.5.dp,
                                            if (active) ElectricBlue else if (char.isNotEmpty()) AccentVioletLight else GlassBorder
                                        ),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = TextPrimary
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
                    .height(52.dp)
                    .testTag("verify_otp_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = TextPrimary, strokeWidth = 2.dp)
                } else {
                    Text("Verify & Continue", style = MaterialTheme.typography.titleMedium)
                }
            }

            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = onResendOtp,
                enabled = !isLoading,
                modifier = Modifier.testTag("resend_otp_button")
            ) {
                Text("Didn't receive code? Resend OTP", color = ElectricBlue)
            }
        }
    }
}
