package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.repository.PinVerificationResult
import com.example.security.PinHasher
import com.example.ui.theme.DangerRose
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val PRESET_DURATIONS_MINUTES = listOf(5, 10, 15, 20, 30, 45, 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerSelectionContent(
    appName: String,
    packageName: String,
    onStartSession: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPreset by remember { mutableIntStateOf(15) }
    var useCustom by remember { mutableStateOf(false) }
    var customSliderValue by remember { mutableFloatStateOf(25f) }

    val effectiveMinutes = if (useCustom) customSliderValue.roundToInt().coerceIn(1, 180) else selectedPreset

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIconAvatar(packageName = packageName, appName = appName, size = 64.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Choose Session Duration",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "How long would you like to use $appName?",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PRESET_DURATIONS_MINUTES.forEach { mins ->
                val isSelected = !useCustom && selectedPreset == mins
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        useCustom = false
                        selectedPreset = mins
                    },
                    label = { Text("$mins min", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("timer_chip_$mins"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
            FilterChip(
                selected = useCustom,
                onClick = { useCustom = true },
                label = { Text("Custom", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.testTag("timer_chip_custom"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                )
            )
        }

        if (useCustom) {
            Spacer(modifier = Modifier.height(14.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Duration", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$effectiveMinutes min",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = customSliderValue,
                        onValueChange = { customSliderValue = it },
                        valueRange = 1f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("custom_duration_slider")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = { onStartSession(effectiveMinutes) },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("start_timed_session_button"),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Rounded.Timer, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Start $effectiveMinutes-Min Session",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("cancel_timer_button"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text("Stay Focused Instead")
        }
    }
}

@Composable
fun EmergencyPinVerificationDialog(
    appName: String,
    hasAdminPin: Boolean,
    onVerifyPin: suspend (pin: String, reason: String) -> PinVerificationResult,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var reasonInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (hasAdminPin) Icons.Rounded.LockOpen else Icons.Rounded.WarningAmber,
                contentDescription = "Emergency Access",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (hasAdminPin) "Emergency Access (5 min)" else "Admin PIN Not Set",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            if (!hasAdminPin) {
                Text(
                    "For security, FocusGuard has no default PIN. Open FocusGuard Settings to create your Administrator PIN before using Emergency Access.",
                    style = MaterialTheme.typography.bodyLarge
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your Administrator PIN to temporarily unlock $appName for 5 minutes. Every attempt is recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { value ->
                            if (value.length <= 8 && value.all { it.isDigit() }) {
                                pinInput = value
                                errorText = null
                            }
                        },
                        label = { Text("Admin PIN (4-8 digits)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emergency_pin_input")
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { if (it.length <= 80) reasonInput = it },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("e.g., Urgent message or 2FA code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emergency_reason_input")
                    )
                    errorText?.let { err ->
                        Text(
                            text = err,
                            color = DangerRose,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (hasAdminPin) {
                Button(
                    enabled = !isVerifying && PinHasher.isValidPinFormat(pinInput),
                    onClick = {
                        scope.launch {
                            isVerifying = true
                            val result = onVerifyPin(pinInput, reasonInput)
                            isVerifying = false
                            when (result) {
                                is PinVerificationResult.Success -> onSuccess()
                                is PinVerificationResult.NoPinConfigured -> {
                                    errorText = "No Admin PIN configured in Settings."
                                }
                                is PinVerificationResult.InvalidPin -> {
                                    errorText = "Incorrect PIN (attempt ${result.attemptsUsed}/5)."
                                    pinInput = ""
                                }
                                is PinVerificationResult.LockedOut -> {
                                    errorText = "Too many attempts. Try again in ${result.remainingSeconds}s."
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.testTag("confirm_emergency_pin_button")
                ) {
                    Text(if (isVerifying) "Verifying..." else "Unlock 5 Min")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Got It")
                }
            }
        },
        dismissButton = {
            if (hasAdminPin) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
fun AdminPinSetupDialog(
    hasExistingPin: Boolean,
    onSavePin: suspend (currentPin: String?, newPin: String) -> Boolean,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = "Admin PIN",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (hasExistingPin) "Update Admin PIN" else "Create Admin PIN",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Your PIN is hashed locally with PBKDF2-SHA256 and never stored in plain text.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasExistingPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { v ->
                            if (v.length <= 8 && v.all { it.isDigit() }) {
                                currentPin = v
                                errorMessage = null
                            }
                        },
                        label = { Text("Current PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("current_pin_input")
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { v ->
                        if (v.length <= 8 && v.all { it.isDigit() }) {
                            newPin = v
                            errorMessage = null
                        }
                    },
                    label = { Text("New PIN (4-8 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { v ->
                        if (v.length <= 8 && v.all { it.isDigit() }) {
                            confirmPin = v
                            errorMessage = null
                        }
                    },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_new_pin_input")
                )
                errorMessage?.let {
                    Text(it, color = DangerRose, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !PinHasher.isValidPinFormat(newPin) -> {
                            errorMessage = "PIN must be 4 to 8 numeric digits."
                        }
                        newPin != confirmPin -> {
                            errorMessage = "PIN confirmation does not match."
                        }
                        else -> {
                            scope.launch {
                                val saved = onSavePin(if (hasExistingPin) currentPin else null, newPin)
                                if (saved) {
                                    onDismiss()
                                } else {
                                    errorMessage = "Current PIN is incorrect."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("save_pin_button")
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
