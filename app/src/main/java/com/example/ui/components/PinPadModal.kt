package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PinLockStatus
import com.example.ui.theme.*
import com.example.utils.DateFormatter
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinPadBottomSheet(
    title: String,
    subtitle: String,
    pinLockStatus: PinLockStatus,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: (() -> Unit)? = null,
    onPinComplete: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = { onDismiss?.invoke() },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AccentViolet.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = AccentViolet)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (pinLockStatus.failedAttempts > 0 || !pinLockStatus.lockedUntil.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberAlert.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberAlert, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        val warnText = if (!pinLockStatus.lockedUntil.isNullOrBlank()) {
                            "PIN temporarily locked until ${DateFormatter.formatKarachiDateTime(pinLockStatus.lockedUntil)}"
                        } else {
                            "Warning: ${pinLockStatus.failedAttempts}/5 failed attempts before lockout"
                        }
                        Text(warnText, style = MaterialTheme.typography.labelMedium, color = AmberAlert)
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = RedAlert, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(20.dp))
            PinCellsRow(pinLength = pin.length)
            Spacer(Modifier.height(22.dp))

            if (isLoading) {
                CircularProgressIndicator(color = AccentViolet, modifier = Modifier.padding(24.dp))
            } else {
                NumericKeypad(
                    onDigit = { digit ->
                        if (pin.length < 6) {
                            val next = pin + digit
                            pin = next
                            if (next.length == 6) {
                                onPinComplete(next)
                                pin = ""
                            }
                        }
                    },
                    onBackspace = {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    },
                    onClear = { pin = "" }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun FirstTimePinSetupDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onSetPin: (String) -> Unit
) {
    var firstPin by remember { mutableStateOf<String?>(null) }
    var currentInput by remember { mutableStateOf("") }
    var mismatchError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { /* Mandatory first-login user PIN setup */ },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ZivoLogoMark(56)
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = if (firstPin == null) "Set Withdrawal PIN" else "Confirm Your PIN",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (firstPin == null) {
                            "Create a 6-digit security PIN to protect all zivo payouts and wallet actions."
                        } else {
                            "Re-enter your 6-digit PIN to confirm."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    PinCellsRow(pinLength = currentInput.length)

                    val err = mismatchError ?: errorMessage
                    if (!err.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = RedAlert, textAlign = TextAlign.Center)
                    }
                }

                Box(modifier = Modifier.widthIn(max = 420.dp)) {
                    if (isLoading) {
                        CircularProgressIndicator(color = AccentViolet, modifier = Modifier.align(Alignment.Center))
                    } else {
                        NumericKeypad(
                            onDigit = { digit ->
                                mismatchError = null
                                if (currentInput.length < 6) {
                                    val next = currentInput + digit
                                    currentInput = next
                                    if (next.length == 6) {
                                        if (firstPin == null) {
                                            firstPin = next
                                            currentInput = ""
                                        } else if (firstPin == next) {
                                            onSetPin(next)
                                        } else {
                                            mismatchError = "PINs did not match. Please try again."
                                            firstPin = null
                                            currentInput = ""
                                        }
                                    }
                                }
                            },
                            onBackspace = {
                                if (currentInput.isNotEmpty()) currentInput = currentInput.dropLast(1)
                            },
                            onClear = {
                                firstPin = null
                                currentInput = ""
                                mismatchError = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PinCelebrationOverlay(onContinue: () -> Unit) {
    val context = LocalContext.current
    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val particles = remember {
        val colors = listOf(AccentVioletLight, ElectricBlue, EmeraldGreen, GoldCrown, Color(0xFFF472B6))
        List(40) {
            ConfettiParticle(
                angle = Random.nextFloat() * 360f,
                speed = 250f + Random.nextFloat() * 500f,
                size = 6f + Random.nextFloat() * 8f,
                color = colors[it % colors.size]
            )
        }
    }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 1400, easing = LinearEasing))
        }
    }

    Dialog(onDismissRequest = onContinue) {
        Box(contentAlignment = Alignment.Center) {
            if (!reducedMotion) {
                Canvas(modifier = Modifier.size(300.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val t = progress.value
                    particles.forEach { p ->
                        val rad = Math.toRadians(p.angle.toDouble())
                        val dist = p.speed * t
                        val x = center.x + (cos(rad) * dist).toFloat()
                        val y = center.y + (sin(rad) * dist).toFloat() + (120f * t * t)
                        drawCircle(
                            color = p.color.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                            radius = p.size,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldGreen.copy(alpha = 0.6f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(EmeraldGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Celebration, contentDescription = null, tint = GoldCrown, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("PIN Activated!", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Your 6-digit withdrawal PIN is active. Your zivo wallet is now protected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pin_celebration_continue"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = DeepSpaceNavy)
                    ) {
                        Text("Enter zivo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class ConfettiParticle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val color: Color
)

@Composable
fun PinCellsRow(pinLength: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(6) { index ->
            val filled = index < pinLength
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (filled) AccentViolet.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) AccentViolet else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (filled) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }
            }
        }
    }
}

@Composable
fun NumericKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("CLR", "0", "DEL")
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when (key) {
                                    "CLR", "DEL" -> MaterialTheme.colorScheme.surface
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .clickable {
                                when (key) {
                                    "CLR" -> onClear()
                                    "DEL" -> onBackspace()
                                    else -> onDigit(key)
                                }
                            }
                            .testTag("pin_key_$key"),
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "DEL" -> Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            "CLR" -> Text(
                                "CLR",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> Text(
                                key,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
