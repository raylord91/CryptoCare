package it.cryptocare.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.ai.AiActCompliance
import it.cryptocare.ai.LocalModelInstallStatus
import it.cryptocare.ai.LocalModelItemUi
import it.cryptocare.ai.LocalModelSpec
import it.cryptocare.ai.RequirementStatus
import it.cryptocare.ai.SystemCapabilities
import it.cryptocare.ai.SystemRequirementsChecker
import it.cryptocare.export.DataImporter
import it.cryptocare.export.FileShareHelper
import it.cryptocare.export.Hl7Exporter
import it.cryptocare.export.ImportedFormatKind
import it.cryptocare.export.ParsedImportResult
import it.cryptocare.model.AccessibilitySettings
import it.cryptocare.model.AppThemeMode
import it.cryptocare.model.AppointmentEntry
import it.cryptocare.model.ConsentAuditEntry
import it.cryptocare.model.ConsentState
import it.cryptocare.model.FamilyProfile
import it.cryptocare.ui.components.MedicalTermInfoButton
import it.cryptocare.ui.theme.EmergencyRed
import it.cryptocare.ui.theme.JetBrainsMono
import it.cryptocare.ui.theme.accessibleMinTouchHeight

@Composable
fun PrivacyGdprCenter(
    profiles: List<FamilyProfile>,
    activeProfile: FamilyProfile,
    consentState: ConsentState,
    auditLog: List<ConsentAuditEntry>,
    accessibilitySettings: AccessibilitySettings,
    onUpdateAccessibilitySettings: (AccessibilitySettings) -> Unit,
    localModels: List<LocalModelItemUi>,
    systemCapabilities: SystemCapabilities,
    onRefreshSystemCapabilities: () -> Unit,
    onSelectLocalModel: (modelId: String) -> Unit,
    onDownloadLocalModel: (modelId: String) -> Unit,
    onCancelModelDownload: (modelId: String) -> Unit,
    onImportLocalModel: (uri: Uri) -> Unit,
    onDeleteLocalModel: (modelId: String) -> Unit,
    onUpdateConsents: (emergency: Boolean?, llm: Boolean?, bio: Boolean?, autoLockMin: Int?) -> Unit,
    compilationWizardPromptEnabled: Boolean,
    onSetCompilationWizardPromptEnabled: (Boolean) -> Unit,
    onLaunchCompilationWizard: () -> Unit,
    onExportEncryptedBackup: (password: String, explicitRecoveryKey: String?) -> String?,
    onImportEncryptedBackup: (encryptedContent: String, secretOrRecoveryKey: String, isRecoveryKey: Boolean) -> Boolean,
    onImportClinicalProfiles: (profiles: List<FamilyProfile>, formatLabel: String, mergeIntoActive: Boolean) -> Unit,
    onImportIcsAppointments: (appointments: List<AppointmentEntry>) -> Unit,
    onDeleteProfile: (profileId: String) -> Unit,
    onWipeTotalMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var exportWholeFamily by remember { mutableStateOf(false) }
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var previewContent by remember { mutableStateOf<String?>(null) }
    var previewMime by remember { mutableStateOf("application/json") }
    var previewFilename by remember { mutableStateOf("cryptocare_export.json") }

    var showExportEncDialog by remember { mutableStateOf(false) }
    var pendingImportContent by remember { mutableStateOf<String?>(null) }
    var pendingClinicalImport by remember { mutableStateOf<ParsedImportResult?>(null) }
    var importErrorMsg by remember { mutableStateOf<String?>(null) }
    var showDeleteProfileConfirm by remember { mutableStateOf(false) }
    var showTotalWipeConfirm by remember { mutableStateOf(false) }
    var pendingCheckSpec by remember { mutableStateOf<LocalModelSpec?>(null) }

    val openEncDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                pendingImportContent = content
            } else {
                importErrorMsg = context.getString(R.string.privacy_file_empty_error)
            }
        }
    }

    val openClinicalImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (content.isNullOrBlank()) {
                importErrorMsg = context.getString(R.string.privacy_file_empty_error)
            } else {
                val parsed = DataImporter.detectAndParse(content, activeProfile.id, context)
                when (parsed.format) {
                    ImportedFormatKind.ENCRYPTED_ENC -> pendingImportContent = content
                    ImportedFormatKind.UNKNOWN -> importErrorMsg = parsed.summaryIt
                    else -> pendingClinicalImport = parsed
                }
            }
        }
    }

    val openLocalModelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLocalModel(uri)
        }
    }

    val minTouch = accessibleMinTouchHeight()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Accessibilità & Leggibilità (WCAG AA/AAA + Tema Sanità Italiana)
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_accessibility_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.privacy_a11y_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    Text(
                        stringResource(R.string.privacy_a11y_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(stringResource(R.string.privacy_a11y_font_label), style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            1.0f to R.string.privacy_a11y_font_std,
                            1.15f to R.string.privacy_a11y_font_large,
                            1.30f to R.string.privacy_a11y_font_xlarge,
                            1.45f to R.string.privacy_a11y_font_extra
                        ).forEach { (scale, lblRes) ->
                            FilterChip(
                                selected = kotlin.math.abs(accessibilitySettings.fontScale - scale) < 0.05f,
                                onClick = {
                                    onUpdateAccessibilitySettings(accessibilitySettings.copy(fontScale = scale))
                                },
                                label = { Text(stringResource(lblRes)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("a11y_font_${(scale * 100).toInt()}")
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_a11y_contrast_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_a11y_contrast_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = accessibilitySettings.highContrastMode,
                            onCheckedChange = {
                                onUpdateAccessibilitySettings(accessibilitySettings.copy(highContrastMode = it))
                            },
                            modifier = Modifier.testTag("a11y_high_contrast_switch")
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_a11y_targets_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_a11y_targets_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = accessibilitySettings.largeTouchTargets,
                            onCheckedChange = {
                                onUpdateAccessibilitySettings(accessibilitySettings.copy(largeTouchTargets = it))
                            },
                            modifier = Modifier.testTag("a11y_large_targets_switch")
                        )
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_a11y_motion_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_a11y_motion_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = accessibilitySettings.reduceAnimations,
                            onCheckedChange = {
                                onUpdateAccessibilitySettings(accessibilitySettings.copy(reduceAnimations = it))
                            },
                            modifier = Modifier.testTag("a11y_reduce_motion_switch")
                        )
                    }

                    Text(stringResource(R.string.privacy_a11y_theme_label), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = accessibilitySettings.themeMode == mode,
                                onClick = {
                                    onUpdateAccessibilitySettings(accessibilitySettings.copy(themeMode = mode))
                                },
                                label = { Text(stringResource(mode.labelRes)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("a11y_theme_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 1. Configurazione LLM Locale 100% Offline & AI Act (Reg. UE 2024/1689)
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_local_llm_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.privacy_llm_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(R.string.privacy_llm_ai_act_box_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "• ${stringResource(AiActCompliance.RISK_CLASSIFICATION_RES)}\n" +
                                    "• ${stringResource(AiActCompliance.AIR_GAPPED_GUARANTEE_RES)}\n" +
                                    "• ${stringResource(AiActCompliance.TRANSPARENCY_ART50_RES)}\n" +
                                    "• ${stringResource(AiActCompliance.HUMAN_OVERSIGHT_ART14_RES)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Telemetria Requisiti di Sistema del Dispositivo
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("system_capabilities_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.privacy_sys_caps_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(
                                    onClick = onRefreshSystemCapabilities,
                                    modifier = Modifier.testTag("refresh_system_requirements_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.privacy_refresh_btn), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            val netLabel = when {
                                !systemCapabilities.isNetworkConnected -> stringResource(R.string.privacy_net_offline)
                                systemCapabilities.isUnmeteredNetwork -> stringResource(R.string.privacy_net_wifi)
                                else -> stringResource(R.string.privacy_net_mobile)
                            }
                            Text(
                                text = stringResource(
                                    R.string.privacy_sys_caps_summary,
                                    SystemRequirementsChecker.formatMbAsGb(systemCapabilities.totalRamMb, context),
                                    systemCapabilities.availableRamMb,
                                    if (systemCapabilities.isLowRamDevice) " [Low-RAM]" else "",
                                    SystemRequirementsChecker.formatMbAsGb(systemCapabilities.freeStorageMb, context),
                                    systemCapabilities.localizedPrimaryAbi(context),
                                    systemCapabilities.cpuCores,
                                    if (systemCapabilities.is64Bit) "64-bit" else "32-bit",
                                    systemCapabilities.androidSdkInt,
                                    netLabel
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        stringResource(R.string.privacy_llm_select_prompt),
                        style = MaterialTheme.typography.labelMedium
                    )

                    localModels.forEach { item ->
                        LocalModelConfigRow(
                            item = item,
                            onSelect = { onSelectLocalModel(item.spec.id) },
                            onRequestDownloadCheck = {
                                onRefreshSystemCapabilities()
                                pendingCheckSpec = item.spec
                            },
                            onCancelDownload = { onCancelModelDownload(item.spec.id) },
                            onDelete = { onDeleteLocalModel(item.spec.id) }
                        )
                    }

                    OutlinedButton(
                        onClick = { openLocalModelLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_local_model_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_import_local_model_btn))
                    }
                }
            }
        }

        // 1b. Assistente alla Compilazione (Wizard attivabile / skippabile)
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_wizard_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_wizard_banner_toggle), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_wizard_banner_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = compilationWizardPromptEnabled,
                            onCheckedChange = onSetCompilationWizardPromptEnabled,
                            modifier = Modifier.testTag("settings_wizard_prompt_switch")
                        )
                    }
                    OutlinedButton(
                        onClick = onLaunchCompilationWizard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_launch_wizard_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.privacy_wizard_launch_btn, activeProfile.displayName))
                    }
                }
            }
        }

        // 2. Consensi Granulari Art. 7.3 GDPR
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_consents_title), style = MaterialTheme.typography.titleMedium)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_consent_emergency_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_consent_emergency_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = consentState.emergencyModeEnabled,
                            onCheckedChange = { onUpdateConsents(it, null, null, null) },
                            modifier = Modifier.testTag("gdpr_emergency_switch")
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_consent_llm_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_consent_llm_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = consentState.localLlmEnabled,
                            onCheckedChange = { onUpdateConsents(null, it, null, null) },
                            modifier = Modifier.testTag("gdpr_llm_switch")
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.privacy_consent_bio_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.privacy_consent_bio_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = consentState.biometricEnabled,
                            onCheckedChange = { onUpdateConsents(null, null, it, null) }
                        )
                    }

                    Text(stringResource(R.string.privacy_autolock_label), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to R.string.onboarding_autolock_bg,
                            1 to R.string.privacy_autolock_1m,
                            2 to R.string.privacy_autolock_2m,
                            5 to R.string.privacy_autolock_5m
                        ).forEach { (mins, lblRes) ->
                            FilterChip(
                                selected = consentState.autoLockMinutes == mins,
                                onClick = { onUpdateConsents(null, null, null, mins) },
                                label = { Text(stringResource(lblRes)) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Esportazione & Importazione Dati (Art. 15 & Art. 20 GDPR: JSON, HL7 FHIR R4, HL7 v2.x, .ics)
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ImportExport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.privacy_portability_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
                        )
                        MedicalTermInfoButton("HL7_FHIR")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = exportWholeFamily, onCheckedChange = { exportWholeFamily = it })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (exportWholeFamily) stringResource(R.string.privacy_export_whole_family, profiles.size)
                            else stringResource(R.string.privacy_export_single_profile, activeProfile.displayName),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    val targetList = if (exportWholeFamily) profiles else listOf(activeProfile)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                previewTitle = context.getString(R.string.privacy_preview_json_title)
                                previewContent = Hl7Exporter.exportStructuredJson(targetList)
                                previewMime = "application/json"
                                previewFilename = "cryptocare_export.json"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = minTouch)
                                .testTag("export_json_button")
                        ) { Text(stringResource(R.string.privacy_btn_json)) }

                        OutlinedButton(
                            onClick = {
                                previewTitle = context.getString(R.string.privacy_preview_fhir_title)
                                previewContent = Hl7Exporter.exportFhirR4Bundle(targetList)
                                previewMime = "application/fhir+json"
                                previewFilename = "cryptocare_fhir_r4.json"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = minTouch)
                                .testTag("export_fhir_button")
                        ) { Text(stringResource(R.string.privacy_btn_fhir)) }

                        OutlinedButton(
                            onClick = {
                                previewTitle = context.getString(R.string.privacy_preview_hl7_title)
                                previewContent = targetList.joinToString("\n\n") { Hl7Exporter.exportHl7V2(it) }
                                previewMime = "text/plain"
                                previewFilename = "cryptocare_hl7_v2.hl7"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = minTouch)
                                .testTag("export_hl7v2_button")
                        ) { Text(stringResource(R.string.privacy_btn_hl7)) }
                    }

                    HorizontalDivider()

                    Text(
                        stringResource(R.string.privacy_import_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = { openClinicalImportLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minTouch)
                            .testTag("import_clinical_data_button")
                    ) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_import_clinical_btn))
                    }
                }
            }
        }

        // 4. Backup Cifrato Portatile (.enc)
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EnhancedEncryption, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.privacy_enc_backup_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    Text(
                        stringResource(R.string.privacy_enc_backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showExportEncDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = minTouch)
                                .testTag("export_enc_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.privacy_export_enc_btn))
                        }
                        OutlinedButton(
                            onClick = { openEncDocumentLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = minTouch)
                                .testTag("import_enc_button")
                        ) {
                            Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.privacy_import_enc_btn))
                        }
                    }
                }
            }
        }

        // 5. Registro Cronologico Consensi (Audit Log Locale)
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.privacy_audit_title), style = MaterialTheme.typography.titleMedium)
                    if (auditLog.isEmpty()) {
                        Text(stringResource(R.string.privacy_audit_empty), style = MaterialTheme.typography.bodySmall)
                    } else {
                        auditLog.take(10).forEach { entry ->
                            Text(
                                text = "• [${entry.timestampIso.replace("T", " ").take(16)}] ${entry.action}: ${entry.details}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // 6. Diritto all'Oblio / Cancellazione Totale (Art. 17 GDPR)
        item {
            OutlinedCard(
                border = BorderStroke(1.5.dp, EmergencyRed),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = EmergencyRed)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_oblio_title), style = MaterialTheme.typography.titleMedium, color = EmergencyRed)
                    }

                    if (profiles.size > 1) {
                        OutlinedButton(
                            onClick = { showDeleteProfileConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRed),
                            border = BorderStroke(1.dp, EmergencyRed),
                            modifier = Modifier.fillMaxWidth().testTag("delete_profile_button")
                        ) {
                            Text(stringResource(R.string.privacy_delete_profile_btn, activeProfile.displayName))
                        }
                    }

                    Button(
                        onClick = { showTotalWipeConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                        modifier = Modifier.fillMaxWidth().testTag("total_wipe_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.privacy_wipe_app_btn), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 7. Licenza Open Source (MIT) & Disclaimer Didattico
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_license_disclaimer_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.privacy_license_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    Text(
                        stringResource(R.string.privacy_license_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Export Preview & Share Dialog
    if (previewContent != null && previewTitle != null) {
        AlertDialog(
            onDismissRequest = { previewContent = null },
            title = { Text(previewTitle!!) },
            text = {
                Box(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = previewContent!!,
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    FileShareHelper.shareFile(
                        context = context,
                        fileName = previewFilename,
                        content = previewContent!!,
                        mimeType = previewMime,
                        chooserTitle = context.getString(R.string.privacy_share_export_chooser)
                    )
                    previewContent = null
                }) { Text(stringResource(R.string.privacy_download_share_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { previewContent = null }) { Text(stringResource(R.string.common_close)) }
            }
        )
    }

    // Export .enc Password Dialog
    if (showExportEncDialog) {
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExportEncDialog = false },
            title = { Text(stringResource(R.string.privacy_export_enc_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.privacy_export_enc_dialog_desc),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text(stringResource(R.string.privacy_export_enc_pwd_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("export_enc_password_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val enc = onExportEncryptedBackup(pwd, null)
                        showExportEncDialog = false
                        if (enc != null) {
                            FileShareHelper.shareFile(
                                context,
                                "cryptocare_backup.enc",
                                enc,
                                "application/octet-stream",
                                context.getString(R.string.privacy_save_enc_chooser)
                            )
                        }
                    },
                    enabled = pwd.length >= 6
                ) { Text(stringResource(R.string.privacy_encrypt_export_btn)) }
            },
            dismissButton = { TextButton(onClick = { showExportEncDialog = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    // Import .enc Password OR Recovery Key Dialog
    if (pendingImportContent != null) {
        var useRecoveryKey by remember { mutableStateOf(false) }
        var secretInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingImportContent = null },
            title = { Text(stringResource(R.string.privacy_import_enc_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.privacy_import_enc_method_label),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useRecoveryKey,
                            onClick = {
                                useRecoveryKey = false
                                secretInput = ""
                            },
                            label = { Text(stringResource(R.string.onboarding_chip_password)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("import_enc_use_password_chip")
                        )
                        FilterChip(
                            selected = useRecoveryKey,
                            onClick = {
                                useRecoveryKey = true
                                secretInput = ""
                            },
                            label = { Text(stringResource(R.string.onboarding_chip_recovery_key)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("import_enc_use_recovery_chip")
                        )
                    }
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = {
                            secretInput = if (useRecoveryKey) it.uppercase() else it
                        },
                        label = {
                            Text(
                                if (useRecoveryKey) stringResource(R.string.privacy_import_enc_recovery_label)
                                else stringResource(R.string.privacy_import_enc_pwd_label)
                            )
                        },
                        visualTransformation = if (useRecoveryKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_enc_secret_input")
                    )
                    if (useRecoveryKey) {
                        Text(
                            stringResource(R.string.privacy_import_enc_recovery_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportEncryptedBackup(pendingImportContent!!, secretInput.trim(), useRecoveryKey)
                        pendingImportContent = null
                    },
                    enabled = secretInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("import_enc_confirm_button")
                ) { Text(stringResource(R.string.onboarding_decrypt_restore_btn)) }
            },
            dismissButton = { TextButton(onClick = { pendingImportContent = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    // Clinical / .ics Multi-Format Import Preview & Merge Dialog
    pendingClinicalImport?.let { parsed ->
        AlertDialog(
            onDismissRequest = { pendingClinicalImport = null },
            title = { Text(stringResource(R.string.privacy_import_clinical_title, stringResource(parsed.format.labelRes))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = parsed.summaryIt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (parsed.format == ImportedFormatKind.ICS_CALENDAR) {
                        Text(
                            stringResource(R.string.privacy_import_ics_note, activeProfile.displayName),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            stringResource(R.string.privacy_import_profiles_note, activeProfile.displayName),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                if (parsed.format == ImportedFormatKind.ICS_CALENDAR) {
                    Button(
                        onClick = {
                            onImportIcsAppointments(parsed.appointments)
                            pendingClinicalImport = null
                        },
                        modifier = Modifier.testTag("confirm_import_ics_button")
                    ) { Text(stringResource(R.string.privacy_import_ics_confirm)) }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                onImportClinicalProfiles(parsed.profiles, context.getString(parsed.format.labelRes), true)
                                pendingClinicalImport = null
                            },
                            modifier = Modifier.fillMaxWidth().testTag("confirm_import_merge_button")
                        ) {
                            Text(stringResource(R.string.privacy_import_merge_confirm, activeProfile.displayName.substringBefore(" ")))
                        }
                        FilledTonalButton(
                            onClick = {
                                onImportClinicalProfiles(parsed.profiles, context.getString(parsed.format.labelRes), false)
                                pendingClinicalImport = null
                            },
                            modifier = Modifier.fillMaxWidth().testTag("confirm_import_new_profiles_button")
                        ) { Text(stringResource(R.string.privacy_import_new_profiles_confirm)) }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClinicalImport = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (importErrorMsg != null) {
        AlertDialog(
            onDismissRequest = { importErrorMsg = null },
            title = { Text(stringResource(R.string.privacy_import_error_title)) },
            text = { Text(importErrorMsg!!) },
            confirmButton = {
                Button(onClick = { importErrorMsg = null }) { Text(stringResource(R.string.common_ok)) }
            }
        )
    }

    // Delete Profile Confirm
    if (showDeleteProfileConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteProfileConfirm = false },
            title = { Text(stringResource(R.string.privacy_delete_profile_dialog_title, activeProfile.displayName)) },
            text = { Text(stringResource(R.string.privacy_delete_profile_dialog_body)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                    onClick = {
                        onDeleteProfile(activeProfile.id)
                        showDeleteProfileConfirm = false
                    }
                ) { Text(stringResource(R.string.privacy_delete_forever_btn)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteProfileConfirm = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    // Conferma svuotamento dati applicazione ("SVUOTA" / "ERASE")
    if (showTotalWipeConfirm) {
        var confirmText by remember { mutableStateOf("") }
        val confirmWord = stringResource(R.string.privacy_wipe_confirm_word)
        AlertDialog(
            onDismissRequest = { showTotalWipeConfirm = false },
            title = { Text(stringResource(R.string.privacy_wipe_app_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.privacy_wipe_dialog_body))
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it.uppercase() },
                        label = { Text(stringResource(R.string.privacy_wipe_confirm_label)) },
                        singleLine = true,
                        modifier = Modifier.testTag("wipe_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                    enabled = confirmText == confirmWord,
                    onClick = {
                        showTotalWipeConfirm = false
                        onWipeTotalMemory()
                    },
                    modifier = Modifier.testTag("wipe_execute_button")
                ) { Text(stringResource(R.string.privacy_wipe_execute_btn)) }
            },
            dismissButton = { TextButton(onClick = { showTotalWipeConfirm = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    // Pre-Download System Requirements Verification Dialog
    pendingCheckSpec?.let { spec ->
        val report = SystemRequirementsChecker.evaluateCompatibility(spec, systemCapabilities, context)
        AlertDialog(
            onDismissRequest = { pendingCheckSpec = null },
            title = {
                Text(stringResource(R.string.privacy_req_dialog_title, spec.name))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.privacy_req_dialog_subtitle, spec.estimatedSizeMb),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    report.checks.forEach { check ->
                        val (icon, tint) = when (check.status) {
                            RequirementStatus.PASS -> Icons.Filled.CheckCircle to MaterialTheme.colorScheme.primary
                            RequirementStatus.WARNING -> Icons.Filled.Warning to MaterialTheme.colorScheme.tertiary
                            RequirementStatus.FAIL -> Icons.Filled.Cancel to EmergencyRed
                        }
                        val checkTitle = if (check.titleRes != 0) stringResource(check.titleRes) else check.titleIt
                        val checkDetail = if (check.detailRes != 0) {
                            if (check.detailArgs.isEmpty()) stringResource(check.detailRes)
                            else stringResource(check.detailRes, *check.detailArgs.toTypedArray())
                        } else check.detailIt
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(checkTitle, style = MaterialTheme.typography.labelLarge, color = tint)
                                Text(checkDetail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (!report.canDownload) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.privacy_req_blocked_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingCheckSpec = null
                        onDownloadLocalModel(spec.id)
                    },
                    enabled = report.canDownload,
                    modifier = Modifier.testTag("confirm_verified_download_${spec.id}")
                ) {
                    Text(
                        stringResource(
                            if (report.canDownload) R.string.privacy_req_start_download else R.string.privacy_req_insufficient
                        )
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onRefreshSystemCapabilities) { Text(stringResource(R.string.privacy_req_retry)) }
                    TextButton(onClick = { pendingCheckSpec = null }) { Text(stringResource(R.string.common_close)) }
                }
            }
        )
    }
}

@Composable
private fun LocalModelConfigRow(
    item: LocalModelItemUi,
    onSelect: () -> Unit,
    onRequestDownloadCheck: () -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val spec = item.spec
    val compat = item.compatibility
    val specName = spec.nameRes?.let { stringResource(it) } ?: spec.name
    val specQuant = spec.quantizationRes?.let { stringResource(it) } ?: spec.quantization
    val specLicense = spec.licenseRes?.let { stringResource(it) } ?: spec.license
    val specDesc = spec.descriptionRes?.let { stringResource(it) } ?: spec.descriptionIt

    OutlinedCard(
        border = BorderStroke(
            width = if (item.isSelected) 1.5.dp else 1.dp,
            color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (item.isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(specName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val sizePart = if (spec.estimatedSizeMb == 0) {
                        stringResource(R.string.model_row_builtin_size)
                    } else {
                        "~${spec.estimatedSizeMb} MB"
                    }
                    Text(
                        stringResource(R.string.model_row_meta_fmt, specQuant, sizePart, specLicense),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.isSelected) {
                    AssistChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.common_active), style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            if (!spec.isBuiltIn && !spec.isCustomImported && compat != null) {
                val (badgeLabel, badgeColor) = when {
                    !compat.canDownload -> stringResource(R.string.model_row_badge_fail) to EmergencyRed
                    compat.hasWarnings -> stringResource(R.string.model_row_badge_warn) to MaterialTheme.colorScheme.tertiary
                    else -> stringResource(R.string.model_row_badge_ok) to MaterialTheme.colorScheme.primary
                }
                Text(
                    text = stringResource(
                        R.string.model_row_reqs_line,
                        SystemRequirementsChecker.formatMbAsGb(spec.minTotalRamMb.toLong(), context),
                        SystemRequirementsChecker.formatMbAsGb(spec.requiredStorageMb, context),
                        badgeLabel
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = badgeColor
                )
            }

            Text(
                specDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (val status = item.status) {
                is LocalModelInstallStatus.BuiltInReady -> {
                    if (!item.isSelected) {
                        Button(
                            onClick = onSelect,
                            modifier = Modifier.testTag("select_model_${spec.id}")
                        ) { Text(stringResource(R.string.model_row_activate_builtin)) }
                    }
                }

                is LocalModelInstallStatus.NotDownloaded -> {
                    OutlinedButton(
                        onClick = onRequestDownloadCheck,
                        modifier = Modifier.testTag("download_model_${spec.id}")
                    ) {
                        Icon(
                            imageVector = if (compat?.canDownload == false) Icons.Filled.Block else Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (compat?.canDownload == false) R.string.model_row_verify_blocked
                                else R.string.model_row_verify_download
                            )
                        )
                    }
                }

                is LocalModelInstallStatus.Downloading -> {
                    if (status.progressPercent != null) {
                        LinearProgressIndicator(
                            progress = { status.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val totalTxt = status.totalMb?.let { " / $it MB" } ?: ""
                        Text(
                            stringResource(R.string.model_row_downloading, status.downloadedMb, totalTxt),
                            style = MaterialTheme.typography.labelSmall
                        )
                        TextButton(onClick = onCancelDownload) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }

                is LocalModelInstallStatus.Installed -> {
                    val installedMb = (status.fileSizeBytes / (1024L * 1024L)).coerceAtLeast(1L)
                    Text(
                        stringResource(R.string.model_row_installed_sandbox, installedMb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!item.isSelected) {
                            Button(
                                onClick = onSelect,
                                modifier = Modifier.testTag("select_model_${spec.id}")
                            ) { Text(stringResource(R.string.model_row_use_offline)) }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_model_${spec.id}")
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.model_row_delete_cd, specName),
                                tint = EmergencyRed
                            )
                        }
                    }
                }

                is LocalModelInstallStatus.Error -> {
                    Text(
                        status.messageIt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = onRequestDownloadCheck,
                        modifier = Modifier.testTag("retry_model_${spec.id}")
                    ) { Text(stringResource(R.string.model_row_retry_verify)) }
                }
            }
        }
    }
}
