package it.cryptocare.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.crypto.CryptoService
import it.cryptocare.model.ClinicalPresets
import it.cryptocare.model.ConsentState
import it.cryptocare.model.FamilyProfile
import it.cryptocare.model.FieldValidators
import it.cryptocare.model.LegalBasisRole
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.ValidatedSupportingText
import it.cryptocare.ui.theme.JetBrainsMono
import it.cryptocare.ui.theme.LocalAccessibilitySettings
import it.cryptocare.ui.theme.accessibleMinTouchHeight
import java.util.UUID

@Composable
fun OnboardingWizard(
    onComplete: (
        consents: ConsentState,
        pin: String,
        recoveryKey: String,
        titolareName: String,
        titolareBirthYear: Int,
        loadSampleFamily: Boolean,
        extraMembers: List<FamilyProfile>
    ) -> Unit,
    onRestoreEncryptedBackup: ((
        encryptedContent: String,
        secretOrRecoveryKey: String,
        isRecoveryKey: Boolean,
        newPin: String,
        newRecoveryKey: String
    ) -> Result<Int>)? = null
) {
    val context = LocalContext.current
    val a11y = LocalAccessibilitySettings.current
    val minTouch = accessibleMinTouchHeight(52.dp)
    var step by remember { mutableIntStateOf(1) }

    // Step 2 Consents
    var disclaimerAccepted by remember { mutableStateOf(false) }
    var healthDataConsent by remember { mutableStateOf(false) }
    var emergencyEnabled by remember { mutableStateOf(true) }
    var localLlmEnabled by remember { mutableStateOf(true) }

    // Step 3 Security
    var pin by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var biometricEnabled by remember { mutableStateOf(true) }
    var autoLockMinutes by remember { mutableIntStateOf(2) }
    val recoveryKey = remember { CryptoService.generateRecoveryKey() }
    var recoverySavedChecked by remember { mutableStateOf(false) }

    // Step 4 Family Setup
    var titolareName by remember { mutableStateOf("") }
    var titolareBirthYear by remember { mutableStateOf("1985") }
    var extraMembers by remember { mutableStateOf<List<FamilyProfile>>(emptyList()) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var pendingRestoreEncContent by remember { mutableStateOf<String?>(null) }
    var restoreErrorMsg by remember { mutableStateOf<String?>(null) }

    val openEncRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                pendingRestoreEncContent = content
                restoreErrorMsg = null
            } else {
                restoreErrorMsg = context.getString(R.string.onboarding_restore_empty_error)
            }
        }
    }

    val clipboard = LocalClipboardManager.current
    var copiedRecoveryBanner by remember { mutableStateOf(false) }

    BackHandler(enabled = step > 1) {
        step -= 1
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 620.dp)
        ) {
            // Header + Progress
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = stringResource(R.string.onboarding_logo_cd),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = stringResource(R.string.onboarding_step_subtitle, step),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { step / 4f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (a11y.reduceAnimations) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    }
                },
                modifier = Modifier.weight(1f),
                label = "OnboardingStep"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (currentStep) {
                        1 -> {
                            Step1ClinicalDisclaimer()
                            if (onRestoreEncryptedBackup != null) {
                                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            stringResource(R.string.onboarding_restore_card_title),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            stringResource(R.string.onboarding_restore_card_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = { openEncRestoreLauncher.launch(arrayOf("*/*")) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = minTouch)
                                                .testTag("onboarding_restore_enc_button")
                                        ) {
                                            Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.onboarding_restore_enc_btn))
                                        }
                                    }
                                }
                            }
                        }
                        2 -> Step2GdprAndConsents(
                            disclaimerAccepted = disclaimerAccepted,
                            onDisclaimerChange = { disclaimerAccepted = it },
                            healthDataConsent = healthDataConsent,
                            onHealthDataConsentChange = { healthDataConsent = it },
                            emergencyEnabled = emergencyEnabled,
                            onEmergencyChange = { emergencyEnabled = it },
                            localLlmEnabled = localLlmEnabled,
                            onLocalLlmChange = { localLlmEnabled = it }
                        )
                        3 -> Step3SecuritySetup(
                            pin = pin,
                            onPinChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                            pinConfirm = pinConfirm,
                            onPinConfirmChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinConfirm = it },
                            biometricEnabled = biometricEnabled,
                            onBiometricChange = { biometricEnabled = it },
                            autoLockMinutes = autoLockMinutes,
                            onAutoLockChange = { autoLockMinutes = it },
                            recoveryKey = recoveryKey,
                            recoverySavedChecked = recoverySavedChecked,
                            onRecoverySavedChange = { recoverySavedChecked = it },
                            copiedBanner = copiedRecoveryBanner,
                            onCopyRecovery = {
                                clipboard.setText(AnnotatedString(recoveryKey))
                                copiedRecoveryBanner = true
                            }
                        )
                        4 -> Step4FamilyPopulation(
                            titolareName = titolareName,
                            onTitolareNameChange = { titolareName = it },
                            titolareBirthYear = titolareBirthYear,
                            onTitolareBirthYearChange = {
                                if (it.length <= 4 && it.all(Char::isDigit)) titolareBirthYear = it
                            },
                            extraMembers = extraMembers,
                            onRemoveMember = { id -> extraMembers = extraMembers.filterNot { it.id == id } },
                            onOpenAddMember = { showAddMemberDialog = true },
                            onLoadSampleFamily = {
                                onComplete(
                                    ConsentState(
                                        clinicalDisclaimerAccepted = true,
                                        healthDataConsentAccepted = true,
                                        emergencyModeEnabled = emergencyEnabled,
                                        localLlmEnabled = localLlmEnabled,
                                        biometricEnabled = biometricEnabled,
                                        autoLockMinutes = autoLockMinutes
                                    ),
                                    pin,
                                    recoveryKey,
                                    titolareName.ifBlank { context.getString(R.string.onboarding_default_demo_holder_name) },
                                    titolareBirthYear.toIntOrNull() ?: 1982,
                                    true,
                                    emptyList()
                                )
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val canProceedStep2 = disclaimerAccepted && healthDataConsent
            val pinValid = pin.length == 6 && pin == pinConfirm && recoverySavedChecked
            val canFinishStep4 = titolareName.trim().isNotEmpty() && (titolareBirthYear.toIntOrNull() in 1900..2026)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("onboarding_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.common_back))
                    }
                }

                if (step < 4) {
                    val enabled = when (step) {
                        2 -> canProceedStep2
                        3 -> pinValid
                        else -> true
                    }
                    Button(
                        onClick = { step += 1 },
                        enabled = enabled,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        Text(stringResource(R.string.common_continue))
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = stringResource(R.string.common_continue))
                    }
                } else {
                    Button(
                        onClick = {
                            onComplete(
                                ConsentState(
                                    clinicalDisclaimerAccepted = true,
                                    healthDataConsentAccepted = true,
                                    emergencyModeEnabled = emergencyEnabled,
                                    localLlmEnabled = localLlmEnabled,
                                    biometricEnabled = biometricEnabled,
                                    autoLockMinutes = autoLockMinutes
                                ),
                                pin,
                                recoveryKey,
                                titolareName.trim(),
                                titolareBirthYear.toIntOrNull() ?: 1985,
                                false,
                                extraMembers
                            )
                        },
                        enabled = canFinishStep4,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("onboarding_finish_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.onboarding_create_vault_cd))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.onboarding_create_vault_btn))
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        AddOnboardingMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onAdd = { name, relation, basis, year ->
                extraMembers = extraMembers + FamilyProfile(
                    id = UUID.randomUUID().toString(),
                    displayName = name,
                    relationLabel = relation,
                    legalBasis = basis,
                    birthYear = year
                )
                showAddMemberDialog = false
            }
        )
    }

    if (pendingRestoreEncContent != null && onRestoreEncryptedBackup != null) {
        var useRecoveryKey by remember { mutableStateOf(false) }
        var secretInput by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var localError by remember { mutableStateOf(restoreErrorMsg) }

        AlertDialog(
            onDismissRequest = { pendingRestoreEncContent = null },
            title = { Text(stringResource(R.string.onboarding_restore_dialog_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.onboarding_restore_dialog_desc),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useRecoveryKey,
                            onClick = {
                                useRecoveryKey = false
                                secretInput = ""
                                localError = null
                            },
                            label = { Text(stringResource(R.string.onboarding_chip_password)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        FilterChip(
                            selected = useRecoveryKey,
                            onClick = {
                                useRecoveryKey = true
                                secretInput = ""
                                localError = null
                            },
                            label = { Text(stringResource(R.string.onboarding_chip_recovery_key)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = if (useRecoveryKey) it.uppercase() else it },
                        label = {
                            Text(
                                stringResource(
                                    if (useRecoveryKey) R.string.onboarding_label_recovery_key
                                    else R.string.onboarding_label_backup_password
                                )
                            )
                        },
                        visualTransformation = if (useRecoveryKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(stringResource(R.string.onboarding_label_new_local_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (localError != null) {
                        Text(localError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val effectiveRecovery = if (useRecoveryKey && secretInput.trim().length >= 16) {
                            secretInput.trim().uppercase()
                        } else {
                            recoveryKey
                        }
                        val res = onRestoreEncryptedBackup(
                            pendingRestoreEncContent!!,
                            secretInput.trim(),
                            useRecoveryKey,
                            newPin,
                            effectiveRecovery
                        )
                        res.onSuccess {
                            pendingRestoreEncContent = null
                        }.onFailure { err ->
                            localError = err.message ?: context.getString(R.string.onboarding_decrypt_fallback_error)
                        }
                    },
                    enabled = secretInput.trim().isNotEmpty() && newPin.length == 6
                ) { Text(stringResource(R.string.onboarding_decrypt_restore_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreEncContent = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (restoreErrorMsg != null && pendingRestoreEncContent == null) {
        AlertDialog(
            onDismissRequest = { restoreErrorMsg = null },
            title = { Text(stringResource(R.string.onboarding_backup_error_title)) },
            text = { Text(restoreErrorMsg!!) },
            confirmButton = { Button(onClick = { restoreErrorMsg = null }) { Text(stringResource(R.string.common_ok)) } }
        )
    }
}

@Composable
private fun Step1ClinicalDisclaimer() {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.MedicalInformation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.onboarding_disclaimer_title), style = MaterialTheme.typography.titleLarge)
            }
            Text(
                stringResource(R.string.onboarding_disclaimer_mdr_ref),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.onboarding_disclaimer_body),
                style = MaterialTheme.typography.bodyLarge
            )
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.onboarding_disclaimer_alert_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        stringResource(R.string.onboarding_disclaimer_alert_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.onboarding_disclaimer_license_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        stringResource(R.string.onboarding_disclaimer_license_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun Step2GdprAndConsents(
    disclaimerAccepted: Boolean,
    onDisclaimerChange: (Boolean) -> Unit,
    healthDataConsent: Boolean,
    onHealthDataConsentChange: (Boolean) -> Unit,
    emergencyEnabled: Boolean,
    onEmergencyChange: (Boolean) -> Unit,
    localLlmEnabled: Boolean,
    onLocalLlmChange: (Boolean) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.onboarding_privacy_notice_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(R.string.onboarding_privacy_bullet_1),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                stringResource(R.string.onboarding_privacy_bullet_2),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    Text(stringResource(R.string.onboarding_consents_header), style = MaterialTheme.typography.titleMedium)

    ConsentCheckCard(
        title = stringResource(R.string.onboarding_consent_disclaimer_title),
        subtitle = stringResource(R.string.onboarding_consent_disclaimer_sub),
        checked = disclaimerAccepted,
        onCheckedChange = onDisclaimerChange,
        mandatory = true,
        tag = "consent_disclaimer_checkbox"
    )
    ConsentCheckCard(
        title = stringResource(R.string.onboarding_consent_art9_title),
        subtitle = stringResource(R.string.onboarding_consent_art9_sub),
        checked = healthDataConsent,
        onCheckedChange = onHealthDataConsentChange,
        mandatory = true,
        tag = "consent_art9_checkbox"
    )
    ConsentCheckCard(
        title = stringResource(R.string.onboarding_consent_emergency_title),
        subtitle = stringResource(R.string.onboarding_consent_emergency_sub),
        checked = emergencyEnabled,
        onCheckedChange = onEmergencyChange,
        mandatory = false,
        tag = "consent_emergency_checkbox"
    )
    ConsentCheckCard(
        title = stringResource(R.string.onboarding_consent_llm_title),
        subtitle = stringResource(R.string.onboarding_consent_llm_sub),
        checked = localLlmEnabled,
        onCheckedChange = onLocalLlmChange,
        mandatory = false,
        tag = "consent_llm_checkbox"
    )
}

@Composable
private fun ConsentCheckCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    mandatory: Boolean,
    tag: String
) {
    OutlinedCard(
        onClick = { onCheckedChange(!checked) },
        border = BorderStroke(
            width = if (checked) 1.5.dp else 1.dp,
            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(checked = checked, onCheckedChange = onCheckedChange)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (mandatory && !checked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Step3SecuritySetup(
    pin: String,
    onPinChange: (String) -> Unit,
    pinConfirm: String,
    onPinConfirmChange: (String) -> Unit,
    biometricEnabled: Boolean,
    onBiometricChange: (Boolean) -> Unit,
    autoLockMinutes: Int,
    onAutoLockChange: (Int) -> Unit,
    recoveryKey: String,
    recoverySavedChecked: Boolean,
    onRecoverySavedChange: (Boolean) -> Unit,
    copiedBanner: Boolean,
    onCopyRecovery: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EnhancedEncryption, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.onboarding_security_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(R.string.onboarding_security_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = pin,
                onValueChange = onPinChange,
                label = { Text(stringResource(R.string.onboarding_pin_label)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_pin_input")
            )

            OutlinedTextField(
                value = pinConfirm,
                onValueChange = onPinConfirmChange,
                label = { Text(stringResource(R.string.onboarding_pin_confirm_label)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                isError = pinConfirm.isNotEmpty() && pin != pinConfirm,
                supportingText = {
                    if (pinConfirm.isNotEmpty() && pin != pinConfirm) {
                        Text(stringResource(R.string.onboarding_pin_mismatch))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_pin_confirm_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.onboarding_biometric_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.onboarding_biometric_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = biometricEnabled, onCheckedChange = onBiometricChange)
            }

            Text(stringResource(R.string.onboarding_autolock_title), style = MaterialTheme.typography.titleSmall)
            val autoLockOptions = listOf(
                0 to stringResource(R.string.onboarding_autolock_bg),
                1 to stringResource(R.string.onboarding_autolock_1m),
                2 to stringResource(R.string.onboarding_autolock_2m),
                5 to stringResource(R.string.onboarding_autolock_5m)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                autoLockOptions.forEach { (mins, label) ->
                    FilterChip(
                        selected = autoLockMinutes == mins,
                        onClick = { onAutoLockChange(mins) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.onboarding_recovery_card_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(
                stringResource(R.string.onboarding_recovery_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = recoveryKey,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onCopyRecovery, modifier = Modifier.testTag("copy_recovery_key_button")) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.onboarding_copy_recovery_cd))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (copiedBanner) R.string.onboarding_copied else R.string.onboarding_copy_key))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = recoverySavedChecked,
                    onCheckedChange = onRecoverySavedChange,
                    modifier = Modifier.testTag("recovery_saved_checkbox")
                )
                Text(
                    stringResource(R.string.onboarding_recovery_saved_confirm),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

@Composable
private fun Step4FamilyPopulation(
    titolareName: String,
    onTitolareNameChange: (String) -> Unit,
    titolareBirthYear: String,
    onTitolareBirthYearChange: (String) -> Unit,
    extraMembers: List<FamilyProfile>,
    onRemoveMember: (String) -> Unit,
    onOpenAddMember: () -> Unit,
    onLoadSampleFamily: () -> Unit
) {
    val yearFieldLabel = stringResource(R.string.family_birth_year_validator_label)

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.onboarding_sample_family_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                stringResource(R.string.onboarding_sample_family_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Button(
                onClick = onLoadSampleFamily,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("load_sample_family_button")
            ) {
                Icon(Icons.Filled.GroupAdd, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.onboarding_sample_family_btn))
            }
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.onboarding_create_holder_title), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = titolareName,
                onValueChange = onTitolareNameChange,
                label = { Text(stringResource(R.string.onboarding_holder_name_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("titolare_name_input")
            )
            val birthYearCheck = remember(titolareBirthYear, yearFieldLabel) {
                FieldValidators.validateIntRange(titolareBirthYear, 1900, 2026, yearFieldLabel)
            }
            OutlinedTextField(
                value = titolareBirthYear,
                onValueChange = onTitolareBirthYearChange,
                label = { Text(stringResource(R.string.onboarding_birth_year_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = !birthYearCheck.isValid,
                supportingText = { ValidatedSupportingText(birthYearCheck) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("titolare_birth_year_input")
            )

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.onboarding_other_members_count, extraMembers.size), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onOpenAddMember) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.common_add))
                }
            }

            extraMembers.forEach { m ->
                ListItem(
                    headlineContent = { Text("${m.displayName} (${m.birthYear})") },
                    supportingContent = { Text("${m.relationLabel} • ${stringResource(m.legalBasis.labelRes)}") },
                    trailingContent = {
                        IconButton(onClick = { onRemoveMember(m.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.onboarding_remove_member_cd))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AddOnboardingMemberDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, relation: String, basis: LegalBasisRole, birthYear: Int) -> Unit
) {
    val context = LocalContext.current
    val defaultRelation = stringResource(R.string.family_default_relation_child)
    val relationSuggestions = remember(context) { ClinicalPresets.familyRelationSuggestions(context) }
    val yearFieldLabel = stringResource(R.string.family_birth_year_validator_label)

    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf(defaultRelation) }
    var birthYear by remember { mutableStateOf("2016") }
    var basis by remember { mutableStateOf(LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE) }

    val memberYearCheck = remember(birthYear, yearFieldLabel) {
        FieldValidators.validateIntRange(birthYear, 1900, 2026, yearFieldLabel)
    }
    val validYear = birthYear.toIntOrNull()?.let { it in 1900..2026 } == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.onboarding_add_member_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.onboarding_member_full_name)) }, singleLine = true)
                ClinicalAutocompleteField(
                    label = stringResource(R.string.onboarding_member_relation_hint),
                    value = relation,
                    onValueChange = { relation = it },
                    suggestions = relationSuggestions
                )
                OutlinedTextField(
                    value = birthYear,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) birthYear = it },
                    label = { Text(stringResource(R.string.onboarding_member_birth_year_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !memberYearCheck.isValid,
                    supportingText = { ValidatedSupportingText(memberYearCheck) },
                    singleLine = true
                )
                Text(stringResource(R.string.onboarding_legal_basis_prompt), style = MaterialTheme.typography.labelMedium)
                LegalBasisRole.entries.filter { it != LegalBasisRole.TITOLARE }.forEach { role ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = basis == role, onClick = { basis = role })
                        Text(stringResource(role.labelRes), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), relation.trim(), basis, birthYear.toIntOrNull() ?: 2000) },
                enabled = name.isNotBlank() && relation.isNotBlank() && validYear && memberYearCheck.isValid
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
