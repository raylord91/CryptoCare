package it.cryptocare.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.crypto.BiometricCipherInitResult
import it.cryptocare.crypto.BiometricHelper
import it.cryptocare.ui.theme.EmergencyRed
import it.cryptocare.ui.theme.accessibleMinTouchHeight
import javax.crypto.Cipher

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    emergencyEnabled: Boolean,
    errorMessage: String?,
    onUnlockWithPin: (String) -> Unit,
    onPrepareBiometricCipher: () -> BiometricCipherInitResult,
    onUnlockWithBiometricCipher: (Cipher) -> Unit,
    onUnlockWithRecoveryKey: (String, String) -> Boolean,
    onOpenEmergencyView: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var biometricNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pinInput) {
        if (pinInput.length == 6) {
            onUnlockWithPin(pinInput)
            pinInput = ""
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Emergency 1-touch banner
            if (emergencyEnabled) {
                Button(
                    onClick = onOpenEmergencyView,
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .heightIn(min = accessibleMinTouchHeight(58.dp))
                        .testTag("lock_emergency_button")
                ) {
                    Icon(Icons.Filled.MedicalServices, contentDescription = stringResource(R.string.lock_emergency_cd))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.lock_emergency_btn),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }

            // Center: Shield, PIN dots, Keypad
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 360.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.lock_vault_cd),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.lock_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    stringResource(R.string.lock_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))

                // 6-dot PIN indicator
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(6) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (biometricNote != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = biometricNote!!,
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(Modifier.height(22.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "BIO" -> {
                                        FilledTonalIconButton(
                                            enabled = biometricEnabled,
                                            onClick = {
                                                when (val prep = onPrepareBiometricCipher()) {
                                                    is BiometricCipherInitResult.Ready -> {
                                                        BiometricHelper.authenticateWithCrypto(
                                                            context = context,
                                                            decryptCipher = prep.cipher,
                                                            onSuccess = onUnlockWithBiometricCipher,
                                                            onErrorOrFallback = { msg -> biometricNote = msg }
                                                        )
                                                    }
                                                    is BiometricCipherInitResult.KeyInvalidated -> {
                                                        biometricNote = context.getString(R.string.lock_biometric_invalidated)
                                                    }
                                                    is BiometricCipherInitResult.Unavailable -> {
                                                        biometricNote = context.getString(R.string.lock_biometric_unavailable)
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("biometric_unlock_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Fingerprint,
                                                contentDescription = stringResource(R.string.lock_biometric_cd),
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    "DEL" -> {
                                        FilledTonalIconButton(
                                            onClick = {
                                                if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            },
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("pin_backspace_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = stringResource(R.string.lock_pin_backspace_cd)
                                            )
                                        }
                                    }
                                    else -> {
                                        ElevatedButton(
                                            onClick = {
                                                if (pinInput.length < 6) pinInput += key
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("pin_key_$key")
                                        ) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.headlineSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = { showRecoveryDialog = true },
                modifier = Modifier.testTag("forgot_pin_recovery_button")
            ) {
                Icon(Icons.Filled.Key, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.lock_forgot_pin_btn))
            }
        }
    }

    if (showRecoveryDialog) {
        RecoveryKeyUnlockDialog(
            onDismiss = { showRecoveryDialog = false },
            onConfirm = { key, newPin ->
                val ok = onUnlockWithRecoveryKey(key, newPin)
                if (ok) showRecoveryDialog = false
            }
        )
    }
}

@Composable
private fun RecoveryKeyUnlockDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var recoveryInput by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_recovery_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.lock_recovery_dialog_desc), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = recoveryInput,
                    onValueChange = { recoveryInput = it.uppercase() },
                    label = { Text(stringResource(R.string.onboarding_label_recovery_key)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text(stringResource(R.string.lock_recovery_new_pin_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(recoveryInput.trim(), newPin) },
                enabled = recoveryInput.length >= 16 && newPin.length == 6
            ) { Text(stringResource(R.string.lock_recovery_confirm_btn)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
