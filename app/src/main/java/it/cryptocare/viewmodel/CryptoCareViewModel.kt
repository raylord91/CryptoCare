package it.cryptocare.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.cryptocare.R
import it.cryptocare.ai.AssistantActionDraft
import it.cryptocare.ai.AssistantContextSection
import it.cryptocare.ai.LocalLlmAssistantService
import it.cryptocare.ai.LocalModelCatalog
import it.cryptocare.ai.LocalModelInstallStatus
import it.cryptocare.ai.LocalModelItemUi
import it.cryptocare.ai.LocalModelManager
import it.cryptocare.ai.SystemCapabilities
import it.cryptocare.ai.SystemRequirementsChecker
import it.cryptocare.crypto.Base64Codec
import it.cryptocare.crypto.BiometricCipherInitResult
import it.cryptocare.crypto.CryptoService
import it.cryptocare.data.SampleFamilySeeder
import it.cryptocare.data.VaultRepository
import it.cryptocare.export.DataImporter
import it.cryptocare.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher

sealed interface VaultUiState {
    data object Onboarding : VaultUiState
    data class Locked(
        val biometricEnabled: Boolean,
        val emergencyEnabled: Boolean,
        val emergencySnapshot: EmergencySnapshot,
        val errorMessage: String? = null
    ) : VaultUiState

    data class Unlocked(
        val vault: VaultData,
        val unlockedProtectedProfileIds: Set<String> = emptySet(),
        val statusBanner: String? = null
    ) : VaultUiState
}

data class AssistantChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val sourceEngine: String? = null,
    val note: String? = null,
    val proposedAction: AssistantActionDraft? = null,
    val actionSaved: Boolean = false
)

class CryptoCareViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VaultRepository(application.applicationContext)
    private val modelManager = LocalModelManager(application.filesDir)

    private val _uiState = MutableStateFlow<VaultUiState>(determineInitialState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AssistantChatMessage>> = _chatMessages.asStateFlow()

    private val _isAssistantThinking = MutableStateFlow(false)
    val isAssistantThinking: StateFlow<Boolean> = _isAssistantThinking.asStateFlow()

    val modelDownloadProgress: StateFlow<Map<String, LocalModelInstallStatus>> = modelManager.downloadProgress

    private val _systemCapabilities = MutableStateFlow(
        SystemRequirementsChecker.readDeviceCapabilities(application.applicationContext, application.filesDir)
    )
    val systemCapabilities: StateFlow<SystemCapabilities> = _systemCapabilities.asStateFlow()

    private val _accessibilitySettings = MutableStateFlow(repository.loadAccessibilitySettings())
    val accessibilitySettings: StateFlow<AccessibilitySettings> = _accessibilitySettings.asStateFlow()

    private var lastActivityTimestampMs: Long = System.currentTimeMillis()

    init {
        startAutoLockWatcher()
    }

    private fun determineInitialState(): VaultUiState {
        return if (!repository.isVaultInitialized()) {
            VaultUiState.Onboarding
        } else {
            val header = repository.loadHeader()
            val emergency = repository.loadEmergencySnapshot()
            VaultUiState.Locked(
                biometricEnabled = header?.biometricEnabled ?: false,
                emergencyEnabled = emergency.enabled,
                emergencySnapshot = emergency
            )
        }
    }

    private fun startAutoLockWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val current = _uiState.value
                if (current is VaultUiState.Unlocked) {
                    val timeoutMin = current.vault.consentState.autoLockMinutes
                    if (timeoutMin > 0) {
                        val elapsedMs = System.currentTimeMillis() - lastActivityTimestampMs
                        if (elapsedMs >= timeoutMin * 60_000L) {
                            lockVault()
                        }
                    }
                }
            }
        }
    }

    fun registerUserInteraction() {
        lastActivityTimestampMs = System.currentTimeMillis()
    }

    fun onAppBackgrounded() {
        val current = _uiState.value
        if (current is VaultUiState.Unlocked && current.vault.consentState.autoLockMinutes == 0) {
            lockVault()
        }
    }

    private fun str(resId: Int, vararg args: Any): String {
        val ctx = getApplication<Application>()
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    fun completeOnboarding(
        consents: ConsentState,
        pin: String,
        recoveryKey: String,
        titolareName: String,
        titolareBirthYear: Int,
        loadSampleFamily: Boolean,
        extraMembers: List<FamilyProfile>
    ) {
        val now = VaultRepository.nowIso()
        val profiles = if (loadSampleFamily) {
            SampleFamilySeeder.buildSampleFamily(titolareName.ifBlank { str(R.string.onboarding_default_demo_holder_name) })
        } else {
            val holderLabel = str(R.string.family_default_relation_holder)
            val main = FamilyProfile(
                id = UUID.randomUUID().toString(),
                displayName = titolareName.ifBlank { holderLabel },
                relationLabel = holderLabel,
                legalBasis = LegalBasisRole.TITOLARE,
                birthYear = titolareBirthYear
            )
            listOf(main) + extraMembers
        }

        val initialAudit = buildList {
            add(ConsentAuditEntry(timestampIso = now, action = "ATTIVAZIONE_DISCLAIMER_MDR", details = str(R.string.audit_onboarding_mdr)))
            add(ConsentAuditEntry(timestampIso = now, action = "CONSENSO_ART9_GDPR", details = str(R.string.audit_onboarding_art9)))
            add(
                ConsentAuditEntry(
                    timestampIso = now,
                    action = if (consents.emergencyModeEnabled) "EMERGENZA_ABILITATA" else "EMERGENZA_DISABILITATA",
                    details = str(if (consents.emergencyModeEnabled) R.string.audit_onboarding_emergency_on else R.string.audit_onboarding_emergency_off)
                )
            )
            add(
                ConsentAuditEntry(
                    timestampIso = now,
                    action = if (consents.localLlmEnabled) "ASSISTENTE_LOCALE_ABILITATO" else "ASSISTENTE_LOCALE_DISABILITATO",
                    details = str(if (consents.localLlmEnabled) R.string.audit_onboarding_llm_on else R.string.audit_onboarding_llm_off)
                )
            )
        }

        val vault = VaultData(
            profiles = profiles,
            activeProfileId = profiles.first().id,
            consentState = consents,
            auditLog = initialAudit,
            accessibilitySettings = _accessibilitySettings.value
        )

        repository.initializeNewVault(pin, recoveryKey, vault)
        lastActivityTimestampMs = System.currentTimeMillis()
        _uiState.value = VaultUiState.Unlocked(vault = vault)
    }

    fun unlockWithPin(pin: String) {
        val unlocked = repository.unlockWithPin(pin)
        if (unlocked != null) {
            _accessibilitySettings.value = unlocked.accessibilitySettings
            lastActivityTimestampMs = System.currentTimeMillis()
            _uiState.value = VaultUiState.Unlocked(vault = unlocked)
        } else {
            val current = _uiState.value
            if (current is VaultUiState.Locked) {
                _uiState.value = current.copy(errorMessage = str(R.string.vm_err_wrong_pin))
            }
        }
    }

    fun prepareBiometricDecryptCipher(): BiometricCipherInitResult =
        repository.prepareBiometricDecryptCipher()

    fun unlockWithBiometric(authenticatedCipher: Cipher) {
        val unlocked = repository.unlockWithBiometricCipher(authenticatedCipher)
        if (unlocked != null) {
            _accessibilitySettings.value = unlocked.accessibilitySettings
            lastActivityTimestampMs = System.currentTimeMillis()
            _uiState.value = VaultUiState.Unlocked(vault = unlocked)
        } else {
            val current = _uiState.value
            if (current is VaultUiState.Locked) {
                _uiState.value = current.copy(errorMessage = str(R.string.vm_err_biometric_decrypt))
            }
        }
    }

    fun unlockWithRecoveryKey(recoveryKey: String, newPin: String): Boolean {
        val unlocked = repository.unlockWithRecoveryKey(recoveryKey, newPin)
        return if (unlocked != null) {
            _accessibilitySettings.value = unlocked.accessibilitySettings
            lastActivityTimestampMs = System.currentTimeMillis()
            _uiState.value = VaultUiState.Unlocked(
                vault = unlocked,
                statusBanner = str(R.string.vm_banner_vault_recovered)
            )
            true
        } else {
            val current = _uiState.value
            if (current is VaultUiState.Locked) {
                _uiState.value = current.copy(errorMessage = str(R.string.vm_err_invalid_recovery))
            }
            false
        }
    }

    fun lockVault() {
        repository.lockVault()
        _chatMessages.value = emptyList()
        val header = repository.loadHeader()
        val emergency = repository.loadEmergencySnapshot()
        _uiState.value = VaultUiState.Locked(
            biometricEnabled = header?.biometricEnabled ?: false,
            emergencyEnabled = emergency.enabled,
            emergencySnapshot = emergency
        )
    }

    fun currentEmergencySnapshot(): EmergencySnapshot = repository.loadEmergencySnapshot()

    fun clearStatusBanner() {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        _uiState.value = current.copy(statusBanner = null)
    }

    fun switchProfile(profileId: String, pinAttempt: String? = null): Boolean {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return false
        val target = current.vault.profiles.firstOrNull { it.id == profileId } ?: return false
        val needsPin = target.optionalPinHash != null && target.id !in current.unlockedProtectedProfileIds

        if (needsPin) {
            if (pinAttempt == null) return false
            val valid = CryptoService.verifySecretHash(
                pinAttempt,
                target.optionalPinSalt.orEmpty(),
                target.optionalPinHash.orEmpty()
            )
            if (!valid) return false
        }

        val updatedUnlockedSet = if (target.optionalPinHash != null) {
            current.unlockedProtectedProfileIds + target.id
        } else {
            current.unlockedProtectedProfileIds
        }

        val updatedVault = current.vault.copy(activeProfileId = target.id)
        persistVault(updatedVault, unlockedSet = updatedUnlockedSet)
        _chatMessages.value = emptyList()
        return true
    }

    fun addFamilyProfile(
        displayName: String,
        relationLabel: String,
        legalBasis: LegalBasisRole,
        birthYear: Int,
        optionalPin: String?
    ) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val salt = if (!optionalPin.isNullOrBlank()) CryptoService.generateRandomBytes(16) else null
        val pinHash = if (salt != null && !optionalPin.isNullOrBlank()) {
            CryptoService.hashSecret(optionalPin, salt)
        } else null
        val saltB64 = salt?.let { bytes -> Base64Codec.encode(bytes) }

        val newProfile = FamilyProfile(
            displayName = displayName.trim(),
            relationLabel = relationLabel.trim(),
            legalBasis = legalBasis,
            birthYear = birthYear,
            optionalPinHash = pinHash,
            optionalPinSalt = saltB64
        )
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "AGGIUNTA_PROFILO_FAMILIARE",
            details = str(R.string.audit_profile_added, newProfile.displayName, str(legalBasis.labelRes))
        )
        val updatedVault = current.vault.copy(
            profiles = current.vault.profiles + newProfile,
            activeProfileId = newProfile.id,
            auditLog = listOf(audit) + current.vault.auditLog
        )
        val newUnlocked = if (pinHash != null) {
            current.unlockedProtectedProfileIds + newProfile.id
        } else {
            current.unlockedProtectedProfileIds
        }
        persistVault(updatedVault, unlockedSet = newUnlocked, banner = str(R.string.vm_banner_profile_created, newProfile.displayName))
    }

    fun updateActiveProfile(transform: (FamilyProfile) -> FamilyProfile, banner: String? = null) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val activeId = current.vault.activeProfileId
        val updatedProfiles = current.vault.profiles.map {
            if (it.id == activeId) transform(it) else it
        }
        persistVault(current.vault.copy(profiles = updatedProfiles), banner = banner)
    }

    fun addAppointmentWithRecurrences(base: AppointmentEntry, recurrenceOccurrences: Int = 4) {
        val seriesId = if (base.recurrence != RecurrenceRule.NONE) UUID.randomUUID().toString() else null
        val first = base.copy(parentSeriesId = seriesId)
        val generated = mutableListOf(first)

        if (base.recurrence != RecurrenceRule.NONE) {
            var currentIso = base.dateTimeIso
            repeat(recurrenceOccurrences - 1) {
                currentIso = advanceIsoDateTime(currentIso, base.recurrence)
                generated += first.copy(
                    id = UUID.randomUUID().toString(),
                    dateTimeIso = currentIso
                )
            }
        }

        updateActiveProfile(
            transform = { p -> p.copy(appointments = p.appointments + generated) },
            banner = if (generated.size > 1) {
                str(R.string.vm_banner_appt_recurring, generated.size)
            } else {
                str(R.string.vm_banner_appt_saved)
            }
        )
    }

    fun toggleAppointmentCompleted(appointmentId: String, profileId: String) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val updatedProfiles = current.vault.profiles.map { prof ->
            if (prof.id != profileId) prof else prof.copy(
                appointments = prof.appointments.map { ap ->
                    if (ap.id == appointmentId) ap.copy(completed = !ap.completed) else ap
                }
            )
        }
        persistVault(current.vault.copy(profiles = updatedProfiles))
    }

    fun deleteAppointment(appointmentId: String, profileId: String) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val updatedProfiles = current.vault.profiles.map { prof ->
            if (prof.id != profileId) prof else prof.copy(
                appointments = prof.appointments.filterNot { it.id == appointmentId }
            )
        }
        persistVault(current.vault.copy(profiles = updatedProfiles), banner = str(R.string.vm_banner_appt_removed))
    }

    fun updateConsentSettings(
        emergencyModeEnabled: Boolean? = null,
        localLlmEnabled: Boolean? = null,
        biometricEnabled: Boolean? = null,
        autoLockMinutes: Int? = null
    ) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val prev = current.vault.consentState
        val next = prev.copy(
            emergencyModeEnabled = emergencyModeEnabled ?: prev.emergencyModeEnabled,
            localLlmEnabled = localLlmEnabled ?: prev.localLlmEnabled,
            biometricEnabled = biometricEnabled ?: prev.biometricEnabled,
            autoLockMinutes = autoLockMinutes ?: prev.autoLockMinutes
        )
        val logs = mutableListOf<ConsentAuditEntry>()
        val now = VaultRepository.nowIso()
        if (emergencyModeEnabled != null && emergencyModeEnabled != prev.emergencyModeEnabled) {
            logs += ConsentAuditEntry(
                timestampIso = now,
                action = if (emergencyModeEnabled) "CONSENSO_EMERGENZA_ATTIVATO" else "REVOCA_EMERGENZA_ART7",
                details = str(if (emergencyModeEnabled) R.string.audit_emergency_enabled else R.string.audit_emergency_revoked)
            )
        }
        if (localLlmEnabled != null && localLlmEnabled != prev.localLlmEnabled) {
            logs += ConsentAuditEntry(
                timestampIso = now,
                action = if (localLlmEnabled) "CONSENSO_LLM_ATTIVATO" else "REVOCA_LLM_ART7",
                details = str(if (localLlmEnabled) R.string.audit_llm_enabled else R.string.audit_llm_revoked)
            )
        }
        if (biometricEnabled != null && biometricEnabled != prev.biometricEnabled) {
            logs += ConsentAuditEntry(
                timestampIso = now,
                action = if (biometricEnabled) "BIOMETRIA_ATTIVATA" else "BIOMETRIA_DISATTIVATA",
                details = str(R.string.audit_bio_updated)
            )
        }
        if (autoLockMinutes != null && autoLockMinutes != prev.autoLockMinutes) {
            logs += ConsentAuditEntry(
                timestampIso = now,
                action = "AUTOLOCK_AGGIORNATO",
                details = if (autoLockMinutes == 0) str(R.string.audit_autolock_bg) else str(R.string.audit_autolock_min, autoLockMinutes)
            )
        }

        val updatedVault = current.vault.copy(
            consentState = next,
            auditLog = logs + current.vault.auditLog
        )
        persistVault(updatedVault, banner = str(R.string.vm_banner_privacy_updated))
    }

    fun setCompilationWizardPromptEnabled(enabled: Boolean) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (current.vault.compilationWizardPromptEnabled == enabled) return
        persistVault(
            current.vault.copy(compilationWizardPromptEnabled = enabled),
            banner = str(if (enabled) R.string.vm_banner_wizard_enabled else R.string.vm_banner_wizard_disabled)
        )
    }

    fun updateAccessibilitySettings(settings: AccessibilitySettings) {
        _accessibilitySettings.value = settings
        repository.saveAccessibilitySettingsCache(settings)
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        persistVault(
            current.vault.copy(accessibilitySettings = settings),
            banner = str(R.string.vm_banner_a11y_applied)
        )
    }

    fun refreshSystemCapabilities() {
        val app = getApplication<Application>()
        _systemCapabilities.value = SystemRequirementsChecker.readDeviceCapabilities(app.applicationContext, app.filesDir)
    }

    fun buildLocalModelItems(vault: VaultData): List<LocalModelItemUi> {
        return modelManager.buildModelItems(
            selectedModelId = vault.selectedLocalModelId,
            importedModels = vault.importedLocalModels,
            capabilities = _systemCapabilities.value,
            context = getApplication()
        )
    }

    fun resolveActiveModelLabel(vault: VaultData): String {
        return modelManager.resolveDisplayName(vault.selectedLocalModelId, vault.importedLocalModels, getApplication())
    }

    fun selectLocalModel(modelId: String) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (!modelManager.isModelAvailableOffline(modelId, current.vault.importedLocalModels)) {
            _uiState.value = current.copy(statusBanner = str(R.string.vm_banner_model_missing))
            return
        }
        val label = modelManager.resolveDisplayName(modelId, current.vault.importedLocalModels, getApplication())
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "SELEZIONE_LLM_OFFLINE",
            details = str(R.string.audit_llm_selected, label)
        )
        persistVault(
            current.vault.copy(
                selectedLocalModelId = modelId,
                auditLog = listOf(audit) + current.vault.auditLog
            ),
            banner = str(R.string.vm_banner_model_active, label)
        )
    }

    fun downloadLocalModel(modelId: String) {
        val spec = LocalModelCatalog.findCatalogSpec(modelId) ?: return
        val app = getApplication<Application>()
        refreshSystemCapabilities()
        val caps = _systemCapabilities.value
        val report = SystemRequirementsChecker.evaluateCompatibility(spec, caps, app)
        val currentBefore = _uiState.value as? VaultUiState.Unlocked
        val specName = spec.nameRes?.let { str(it) } ?: spec.name
        val specQuant = spec.quantizationRes?.let { str(it) } ?: spec.quantization

        if (!report.canDownload) {
            if (currentBefore != null) {
                val audit = ConsentAuditEntry(
                    timestampIso = VaultRepository.nowIso(),
                    action = "VERIFICA_REQUISITI_LLM_BLOCCATA",
                    details = str(R.string.audit_llm_blocked, specName, report.blockingReasonIt.orEmpty())
                )
                persistVault(
                    currentBefore.vault.copy(auditLog = listOf(audit) + currentBefore.vault.auditLog),
                    banner = str(R.string.vm_banner_download_blocked, report.blockingReasonIt ?: str(R.string.vm_err_requirements_unmet))
                )
            }
            return
        }

        val job = viewModelScope.launch {
            val result = modelManager.downloadCatalogModel(spec, caps, app)
            val current = _uiState.value as? VaultUiState.Unlocked ?: return@launch
            result.onSuccess {
                val audit = ConsentAuditEntry(
                    timestampIso = VaultRepository.nowIso(),
                    action = "DOWNLOAD_MODELLO_LOCALE",
                    details = str(R.string.audit_llm_downloaded, specName, specQuant)
                )
                persistVault(
                    current.vault.copy(
                        selectedLocalModelId = spec.id,
                        auditLog = listOf(audit) + current.vault.auditLog
                    ),
                    banner = str(R.string.vm_banner_model_downloaded, specName)
                )
            }.onFailure { err ->
                _uiState.value = current.copy(
                    statusBanner = err.message ?: str(R.string.vm_err_download_failed)
                )
            }
        }
        modelManager.registerJob(modelId, job)
    }

    fun cancelLocalModelDownload(modelId: String) {
        modelManager.cancelDownload(modelId)
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            val result = modelManager.importLocalModelFromUri(getApplication(), uri)
            val current = _uiState.value as? VaultUiState.Unlocked ?: return@launch
            result.onSuccess { meta ->
                val audit = ConsentAuditEntry(
                    timestampIso = VaultRepository.nowIso(),
                    action = "IMPORTAZIONE_MODELLO_LOCALE",
                    details = str(R.string.audit_llm_imported, meta.displayName, meta.fileName)
                )
                persistVault(
                    current.vault.copy(
                        selectedLocalModelId = meta.id,
                        importedLocalModels = current.vault.importedLocalModels + meta,
                        auditLog = listOf(audit) + current.vault.auditLog
                    ),
                    banner = str(R.string.vm_banner_model_imported, meta.displayName)
                )
            }.onFailure { err ->
                _uiState.value = current.copy(
                    statusBanner = err.message ?: str(R.string.vm_err_model_import_failed)
                )
            }
        }
    }

    fun deleteLocalModel(modelId: String) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (modelId == BUILTIN_LOCAL_ENGINE_ID) return
        val label = modelManager.resolveDisplayName(modelId, current.vault.importedLocalModels, getApplication())
        modelManager.deleteModelFiles(modelId, current.vault.importedLocalModels)
        val remainingImported = current.vault.importedLocalModels.filterNot { it.id == modelId }
        val nextSelected = if (current.vault.selectedLocalModelId == modelId) {
            BUILTIN_LOCAL_ENGINE_ID
        } else {
            current.vault.selectedLocalModelId
        }
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "ELIMINAZIONE_MODELLO_LOCALE",
            details = str(R.string.audit_llm_deleted, label)
        )
        persistVault(
            current.vault.copy(
                selectedLocalModelId = nextSelected,
                importedLocalModels = remainingImported,
                auditLog = listOf(audit) + current.vault.auditLog
            ),
            banner = str(R.string.vm_banner_model_deleted, label)
        )
    }

    fun deleteProfile(profileId: String) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (current.vault.profiles.size <= 1) return
        val removed = current.vault.profiles.firstOrNull { it.id == profileId } ?: return
        val remaining = current.vault.profiles.filterNot { it.id == profileId }
        val nextActive = if (current.vault.activeProfileId == profileId) remaining.first().id else current.vault.activeProfileId
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "CANCELLAZIONE_PROFILO_ART17",
            details = str(R.string.audit_profile_deleted, removed.displayName)
        )
        persistVault(
            current.vault.copy(
                profiles = remaining,
                activeProfileId = nextActive,
                auditLog = listOf(audit) + current.vault.auditLog
            ),
            banner = str(R.string.vm_banner_profile_deleted, removed.displayName)
        )
    }

    fun exportEncryptedBackup(
        exportPassword: String,
        explicitRecoveryKey: String? = null
    ): String? {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return null
        return repository.exportPortableEncryptedBackup(
            vault = current.vault,
            exportPassword = exportPassword,
            explicitRecoveryKey = explicitRecoveryKey
        )
    }

    fun importEncryptedBackup(
        encryptedContent: String,
        secretOrRecoveryKey: String,
        isRecoveryKey: Boolean = false
    ): Boolean {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return false
        return try {
            val restored = repository.importPortableEncryptedBackup(
                encryptedContent = encryptedContent,
                secretOrRecoveryKey = secretOrRecoveryKey,
                isRecoveryKey = isRecoveryKey
            )
            val methodLabel = str(if (isRecoveryKey) R.string.vm_method_recovery_key else R.string.vm_method_password)
            val audit = ConsentAuditEntry(
                timestampIso = VaultRepository.nowIso(),
                action = "IMPORTAZIONE_BACKUP_ENC",
                details = str(R.string.audit_backup_imported, methodLabel, restored.profiles.size)
            )
            val merged = restored.copy(auditLog = listOf(audit) + restored.auditLog)
            _accessibilitySettings.value = merged.accessibilitySettings
            persistVault(
                merged,
                banner = str(R.string.vm_banner_backup_imported, methodLabel, merged.profiles.size)
            )
            true
        } catch (_: Exception) {
            _uiState.value = current.copy(
                statusBanner = str(if (isRecoveryKey) R.string.vm_err_backup_recovery else R.string.vm_err_backup_password)
            )
            false
        }
    }

    fun restoreFromEncryptedBackupOnOnboarding(
        encryptedContent: String,
        secretOrRecoveryKey: String,
        isRecoveryKey: Boolean,
        newPin: String,
        newRecoveryKey: String
    ): Result<Int> {
        return try {
            val restored = repository.importPortableEncryptedBackup(
                encryptedContent = encryptedContent,
                secretOrRecoveryKey = secretOrRecoveryKey,
                isRecoveryKey = isRecoveryKey
            )
            val methodLabel = str(if (isRecoveryKey) R.string.vm_method_recovery_key else R.string.vm_method_password)
            val audit = ConsentAuditEntry(
                timestampIso = VaultRepository.nowIso(),
                action = "RIPRISTINO_BACKUP_ENC_INIZIALE",
                details = str(R.string.audit_backup_restored, methodLabel, restored.profiles.size)
            )
            val prepared = restored.copy(
                auditLog = listOf(audit) + restored.auditLog,
                activeProfileId = restored.profiles.firstOrNull()?.id ?: restored.activeProfileId
            )
            repository.initializeNewVault(newPin, newRecoveryKey, prepared)
            _accessibilitySettings.value = prepared.accessibilitySettings
            lastActivityTimestampMs = System.currentTimeMillis()
            _uiState.value = VaultUiState.Unlocked(
                vault = prepared,
                statusBanner = str(R.string.vm_banner_vault_restored, prepared.profiles.size)
            )
            Result.success(prepared.profiles.size)
        } catch (_: Exception) {
            Result.failure(
                IllegalArgumentException(
                    str(if (isRecoveryKey) R.string.vm_err_onboarding_recovery else R.string.vm_err_onboarding_password)
                )
            )
        }
    }

    fun importClinicalProfiles(
        incomingProfiles: List<FamilyProfile>,
        formatLabel: String,
        mergeIntoActive: Boolean
    ) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (incomingProfiles.isEmpty()) {
            _uiState.value = current.copy(statusBanner = str(R.string.vm_err_no_importable_clinical))
            return
        }
        val activeId = current.vault.activeProfileId
        val updatedProfiles: List<FamilyProfile>
        val nextActiveId: String
        val summaryBanner: String

        if (mergeIntoActive) {
            updatedProfiles = current.vault.profiles.map { prof ->
                if (prof.id != activeId) prof else {
                    incomingProfiles.fold(prof) { acc, inc ->
                        DataImporter.mergeProfileIntoExisting(acc, inc)
                    }
                }
            }
            nextActiveId = activeId
            val activeName = updatedProfiles.firstOrNull { it.id == activeId }?.displayName
                ?: str(R.string.vm_fallback_active_profile)
            summaryBanner = str(R.string.vm_banner_clinical_merged, formatLabel, activeName)
        } else {
            val existingIds = current.vault.profiles.map { it.id }.toMutableSet()
            val preparedIncoming = incomingProfiles.map { inc ->
                var freshId = UUID.randomUUID().toString()
                while (!existingIds.add(freshId)) {
                    freshId = UUID.randomUUID().toString()
                }
                val safeBasis = if (inc.legalBasis == LegalBasisRole.TITOLARE) {
                    LegalBasisRole.DELEGATO_CONSENZIENTE
                } else {
                    inc.legalBasis
                }
                inc.copy(
                    id = freshId,
                    legalBasis = safeBasis,
                    appointments = inc.appointments.map { it.copy(profileId = freshId) }
                )
            }
            updatedProfiles = current.vault.profiles + preparedIncoming
            nextActiveId = preparedIncoming.first().id
            summaryBanner = if (preparedIncoming.size == 1) {
                str(R.string.vm_banner_clinical_imported_one, formatLabel)
            } else {
                str(R.string.vm_banner_clinical_imported_many, preparedIncoming.size, formatLabel)
            }
        }

        val modeDesc = str(if (mergeIntoActive) R.string.audit_clinical_merge else R.string.audit_clinical_new)
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "IMPORTAZIONE_DATI_CLINICI",
            details = str(R.string.audit_clinical_imported, formatLabel, modeDesc, incomingProfiles.size)
        )
        persistVault(
            current.vault.copy(
                profiles = updatedProfiles,
                activeProfileId = nextActiveId,
                auditLog = listOf(audit) + current.vault.auditLog
            ),
            banner = summaryBanner
        )
    }

    fun importIcsAppointments(appointments: List<AppointmentEntry>) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        if (appointments.isEmpty()) {
            _uiState.value = current.copy(statusBanner = str(R.string.vm_err_no_valid_ics))
            return
        }
        val activeId = current.vault.activeProfileId
        val active = current.vault.profiles.firstOrNull { it.id == activeId } ?: return
        val existingKeys = active.appointments.map { "${it.title.lowercase(Locale.ITALY)}|${it.dateTimeIso}" }.toSet()
        val newEntries = appointments
            .map { it.copy(profileId = activeId) }
            .filter { "${it.title.lowercase(Locale.ITALY)}|${it.dateTimeIso}" !in existingKeys }

        val updatedProfiles = current.vault.profiles.map { prof ->
            if (prof.id == activeId) prof.copy(appointments = prof.appointments + newEntries) else prof
        }
        val audit = ConsentAuditEntry(
            timestampIso = VaultRepository.nowIso(),
            action = "IMPORTAZIONE_CALENDARIO_ICS",
            details = str(R.string.audit_ics_imported, newEntries.size, active.displayName)
        )
        persistVault(
            current.vault.copy(
                profiles = updatedProfiles,
                auditLog = listOf(audit) + current.vault.auditLog
            ),
            banner = if (newEntries.isEmpty()) {
                str(R.string.vm_banner_ics_already_present)
            } else {
                str(R.string.vm_banner_ics_imported, newEntries.size)
            }
        )
    }

    fun wipeTotalMemory() {
        modelManager.wipeAllModels()
        repository.wipeAllData()
        _accessibilitySettings.value = AccessibilitySettings()
        _chatMessages.value = emptyList()
        _uiState.value = VaultUiState.Onboarding
    }

    fun askAssistant(
        question: String,
        selectedSections: Set<AssistantContextSection>
    ) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val profile = current.vault.profiles.firstOrNull { it.id == current.vault.activeProfileId } ?: return
        if (question.isBlank() || _isAssistantThinking.value) return

        val userMsg = AssistantChatMessage(isUser = true, text = question.trim())
        _chatMessages.value = _chatMessages.value + userMsg
        _isAssistantThinking.value = true

        val app = getApplication<Application>()
        val activeId = current.vault.selectedLocalModelId
        val activeLabel = modelManager.resolveDisplayName(activeId, current.vault.importedLocalModels, app)
        val isInstalled = modelManager.isModelAvailableOffline(activeId, current.vault.importedLocalModels)

        viewModelScope.launch {
            val reply = LocalLlmAssistantService.askAssistant(
                profile = profile,
                userQuestion = question.trim(),
                selectedSections = selectedSections,
                activeModelId = activeId,
                activeModelLabel = activeLabel,
                isSelectedModelInstalled = isInstalled,
                context = app
            )
            _chatMessages.value = _chatMessages.value + AssistantChatMessage(
                isUser = false,
                text = reply.text,
                sourceEngine = reply.sourceEngine,
                note = reply.aiActNotice,
                proposedAction = reply.proposedAction
            )
            _isAssistantThinking.value = false
        }
    }

    fun confirmAssistantAction(messageId: String, action: AssistantActionDraft) {
        val current = _uiState.value as? VaultUiState.Unlocked ?: return
        val activeId = current.vault.activeProfileId
        val activeProfile = current.vault.profiles.firstOrNull { it.id == activeId } ?: return
        if (action is AssistantActionDraft.OpenManualForm) return

        val nowIso = VaultRepository.nowIso()
        var summaryBanner = str(R.string.vm_banner_info_added)
        var auditDetails = str(R.string.audit_assistant_default)

        val updatedProfile = when (action) {
            is AssistantActionDraft.AddAllergy -> {
                summaryBanner = str(R.string.assistant_banner_allergy_added, action.allergen)
                auditDetails = str(R.string.audit_assistant_allergy, action.allergen, str(action.severity.labelRes))
                activeProfile.copy(
                    clinicalData = activeProfile.clinicalData.copy(
                        allergies = activeProfile.clinicalData.allergies + AllergyEntry(
                            allergen = action.allergen,
                            category = action.category,
                            severity = action.severity,
                            reaction = action.reaction
                        )
                    )
                )
            }
            is AssistantActionDraft.AddMedication -> {
                summaryBanner = str(R.string.assistant_banner_med_saved, action.drugName)
                auditDetails = str(R.string.audit_assistant_med, action.drugName)
                activeProfile.copy(
                    medications = activeProfile.medications + MedicationEntry(
                        drugName = action.drugName,
                        activeIngredient = action.activeIngredient,
                        dosage = action.dosage,
                        posologySchedule = action.posologySchedule,
                        startDate = nowIso.take(10),
                        isActive = true,
                        isCriticalForEmergency = action.isCritical
                    )
                )
            }
            is AssistantActionDraft.AddVital -> {
                summaryBanner = str(R.string.assistant_banner_vital_saved)
                auditDetails = str(R.string.audit_assistant_vital)
                activeProfile.copy(
                    vitals = activeProfile.vitals + VitalMeasurement(
                        timestampIso = nowIso.take(16),
                        systolicMmHg = action.systolicMmHg,
                        diastolicMmHg = action.diastolicMmHg,
                        heartRateBpm = action.heartRateBpm,
                        glucoseMgDl = action.glucoseMgDl,
                        weightKg = action.weightKg,
                        temperatureC = action.temperatureC,
                        spo2Percent = action.spo2Percent,
                        symptomNote = action.note
                    )
                )
            }
            is AssistantActionDraft.AddExemption -> {
                summaryBanner = str(R.string.assistant_banner_exemption_added, action.code)
                auditDetails = str(R.string.audit_assistant_exemption, action.code)
                activeProfile.copy(
                    adminData = activeProfile.adminData.copy(
                        exemptions = activeProfile.adminData.exemptions + ExemptionCode(
                            code = action.code,
                            description = action.description,
                            expiryDate = action.expiryDate
                        )
                    )
                )
            }
            is AssistantActionDraft.AddVaccination -> {
                summaryBanner = str(R.string.assistant_banner_vaccine_saved, action.vaccineName)
                auditDetails = str(R.string.audit_assistant_vaccine, action.vaccineName)
                activeProfile.copy(
                    vaccinations = activeProfile.vaccinations + VaccinationEntry(
                        vaccineName = action.vaccineName,
                        isMandatory = action.isMandatory,
                        administrationDate = action.administrationDate
                    )
                )
            }
            is AssistantActionDraft.AddDevice -> {
                summaryBanner = str(R.string.assistant_banner_device_added, action.name)
                auditDetails = str(R.string.audit_assistant_device, action.name)
                activeProfile.copy(
                    clinicalData = activeProfile.clinicalData.copy(
                        implantedDevices = activeProfile.clinicalData.implantedDevices + ImplantedDeviceEntry(
                            name = action.name,
                            modelLot = action.modelLot,
                            mriWarning = action.mriWarning
                        )
                    )
                )
            }
            is AssistantActionDraft.AddAppointment -> {
                summaryBanner = str(R.string.vm_banner_appt_added_assistant, action.title)
                auditDetails = str(R.string.audit_assistant_appt, action.title, action.dateTimeIso)
                activeProfile.copy(
                    appointments = activeProfile.appointments + AppointmentEntry(
                        profileId = activeId,
                        title = action.title,
                        category = action.category,
                        dateTimeIso = action.dateTimeIso
                    )
                )
            }
            is AssistantActionDraft.AddIceContact -> {
                summaryBanner = str(R.string.vm_banner_ice_saved, action.relationLabel)
                auditDetails = str(R.string.audit_assistant_ice, action.relationLabel)
                activeProfile.copy(
                    iceContacts = activeProfile.iceContacts + IceContact(
                        relationLabel = action.relationLabel,
                        phoneNumber = action.phoneNumber
                    )
                )
            }
            is AssistantActionDraft.AddChronicCondition -> {
                summaryBanner = str(R.string.assistant_banner_chronic_saved, action.conditionName)
                auditDetails = str(R.string.audit_assistant_chronic, action.conditionName)
                val merged = (activeProfile.clinicalData.chronicConditions + action.conditionName).distinct()
                activeProfile.copy(
                    clinicalData = activeProfile.clinicalData.copy(chronicConditions = merged)
                )
            }
            is AssistantActionDraft.OpenManualForm -> activeProfile
        }

        val audit = ConsentAuditEntry(
            timestampIso = nowIso,
            action = "INSERIMENTO_ASSISTITO_CONFERMATO",
            details = auditDetails
        )
        val updatedVault = current.vault.copy(
            profiles = current.vault.profiles.map { if (it.id == activeId) updatedProfile else it },
            auditLog = listOf(audit) + current.vault.auditLog
        )
        persistVault(updatedVault, banner = summaryBanner)
        markAssistantMessageActionSaved(messageId)
    }

    fun markAssistantMessageActionSaved(messageId: String) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == messageId) msg.copy(actionSaved = true) else msg
        }
    }

    private fun persistVault(
        vault: VaultData,
        unlockedSet: Set<String>? = null,
        banner: String? = null
    ) {
        val current = _uiState.value as? VaultUiState.Unlocked
        repository.saveEncryptedVault(vault)
        lastActivityTimestampMs = System.currentTimeMillis()
        _uiState.value = VaultUiState.Unlocked(
            vault = vault,
            unlockedProtectedProfileIds = unlockedSet ?: current?.unlockedProtectedProfileIds.orEmpty(),
            statusBanner = banner
        )
    }

    private fun advanceIsoDateTime(iso: String, rule: RecurrenceRule): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ITALY)
            val date = parser.parse(iso.take(16)) ?: return iso
            val cal = Calendar.getInstance().apply {
                time = date
                if (rule.daysStep > 0) add(Calendar.DAY_OF_YEAR, rule.daysStep)
                if (rule.monthsStep > 0) add(Calendar.MONTH, rule.monthsStep)
            }
            parser.format(cal.time)
        } catch (_: Exception) {
            iso
        }
    }
}
