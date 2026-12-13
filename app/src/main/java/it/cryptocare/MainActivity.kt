package it.cryptocare

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import it.cryptocare.model.ProfileCompletionEvaluator
import it.cryptocare.ui.components.FamilySwitcherHeader
import it.cryptocare.ui.screens.*
import it.cryptocare.ui.theme.CryptoCareTheme
import it.cryptocare.viewmodel.CryptoCareViewModel
import it.cryptocare.viewmodel.VaultUiState

private enum class MainTab(
    @StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tag: String
) {
    RECORD(R.string.tab_record, Icons.Filled.FolderShared, "tab_record"),
    CALENDAR(R.string.tab_calendar, Icons.Filled.CalendarMonth, "tab_calendar"),
    ASSISTANT(R.string.tab_assistant, Icons.Filled.Psychology, "tab_assistant"),
    PRIVACY(R.string.tab_privacy, Icons.Filled.Settings, "tab_privacy")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CryptoCareRoot()
        }
    }
}

@Composable
fun CryptoCareRoot(viewModel: CryptoCareViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isThinking by viewModel.isAssistantThinking.collectAsStateWithLifecycle()
    val modelProgress by viewModel.modelDownloadProgress.collectAsStateWithLifecycle()
    val systemCapabilities by viewModel.systemCapabilities.collectAsStateWithLifecycle()
    val accessibilitySettings by viewModel.accessibilitySettings.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    var showEmergencyOverlay by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CryptoCareTheme(accessibility = accessibilitySettings) {
        if (showEmergencyOverlay) {
            val snapshot = when (val st = uiState) {
                is VaultUiState.Locked -> st.emergencySnapshot
                is VaultUiState.Unlocked -> viewModel.currentEmergencySnapshot()
                else -> it.cryptocare.model.EmergencySnapshot(enabled = false)
            }
            EmergencyView(
                snapshot = snapshot,
                onClose = { showEmergencyOverlay = false }
            )
            return@CryptoCareTheme
        }

        when (val state = uiState) {
            is VaultUiState.Onboarding -> {
                OnboardingWizard(
                    onComplete = { consents, pin, recKey, name, year, sample, extra ->
                        viewModel.completeOnboarding(
                            consents = consents,
                            pin = pin,
                            recoveryKey = recKey,
                            titolareName = name,
                            titolareBirthYear = year,
                            loadSampleFamily = sample,
                            extraMembers = extra
                        )
                    },
                    onRestoreEncryptedBackup = viewModel::restoreFromEncryptedBackupOnOnboarding
                )
            }

        is VaultUiState.Locked -> {
            LockScreen(
                biometricEnabled = state.biometricEnabled,
                emergencyEnabled = state.emergencyEnabled,
                errorMessage = state.errorMessage,
                onUnlockWithPin = viewModel::unlockWithPin,
                onPrepareBiometricCipher = viewModel::prepareBiometricDecryptCipher,
                onUnlockWithBiometricCipher = viewModel::unlockWithBiometric,
                onUnlockWithRecoveryKey = viewModel::unlockWithRecoveryKey,
                onOpenEmergencyView = { showEmergencyOverlay = true }
            )
        }

        is VaultUiState.Unlocked -> {
            var currentTab by remember { mutableStateOf(MainTab.RECORD) }
            var showCompilationWizard by remember { mutableStateOf(false) }
            val activeProfile = state.vault.profiles.firstOrNull { it.id == state.vault.activeProfileId }
                ?: state.vault.profiles.first()

            BackHandler(enabled = currentTab != MainTab.RECORD) {
                currentTab = MainTab.RECORD
            }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(state.statusBanner) {
                state.statusBanner?.let {
                    snackbarHostState.showSnackbar(it)
                    viewModel.clearStatusBanner()
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent()
                                viewModel.registerUserInteraction()
                            }
                        }
                    }
            ) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        FamilySwitcherHeader(
                            profiles = state.vault.profiles,
                            activeProfile = activeProfile,
                            unlockedProtectedProfileIds = state.unlockedProtectedProfileIds,
                            emergencyEnabled = state.vault.consentState.emergencyModeEnabled,
                            onSelectProfile = { id, pin -> viewModel.switchProfile(id, pin) },
                            onAddFamilyMember = { name, rel, basis, year, pin ->
                                viewModel.addFamilyProfile(name, rel, basis, year, pin)
                            },
                            onOpenEmergency = { showEmergencyOverlay = true },
                            onLockNow = viewModel::lockVault
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                MainTab.entries.forEach { tab ->
                                    val label = stringResource(tab.labelRes)
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = label) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail {
                                MainTab.entries.forEach { tab ->
                                    val label = stringResource(tab.labelRes)
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (currentTab) {
                                MainTab.RECORD -> HealthRecordDashboard(
                                    profile = activeProfile,
                                    wizardPromptEnabled = state.vault.compilationWizardPromptEnabled,
                                    onSetWizardPromptEnabled = viewModel::setCompilationWizardPromptEnabled,
                                    onLaunchCompilationWizard = { showCompilationWizard = true },
                                    onUpdateProfile = { transform, banner ->
                                        viewModel.updateActiveProfile(transform, banner)
                                    }
                                )
                                MainTab.CALENDAR -> AppointmentsCalendar(
                                    profiles = state.vault.profiles,
                                    activeProfile = activeProfile,
                                    onAddAppointment = { appt -> viewModel.addAppointmentWithRecurrences(appt) },
                                    onToggleCompleted = viewModel::toggleAppointmentCompleted,
                                    onDeleteAppointment = viewModel::deleteAppointment,
                                    onImportIcsAppointments = viewModel::importIcsAppointments
                                )
                                MainTab.ASSISTANT -> LocalLlmAssistant(
                                    activeProfile = activeProfile,
                                    localLlmEnabled = state.vault.consentState.localLlmEnabled,
                                    activeModelLabel = viewModel.resolveActiveModelLabel(state.vault),
                                    messages = chatMessages,
                                    isThinking = isThinking,
                                    onAskQuestion = viewModel::askAssistant,
                                    onConfirmAction = viewModel::confirmAssistantAction,
                                    onMarkActionSaved = viewModel::markAssistantMessageActionSaved,
                                    onUpdateProfile = { transform, banner ->
                                        viewModel.updateActiveProfile(transform, banner)
                                    },
                                    onAddAppointment = { appt -> viewModel.addAppointmentWithRecurrences(appt) },
                                    onOpenModelSettings = { currentTab = MainTab.PRIVACY },
                                    onEnableAssistantConsent = {
                                        viewModel.updateConsentSettings(localLlmEnabled = true)
                                    }
                                )
                                MainTab.PRIVACY -> {
                                    // Recompose whenever download progress changes
                                    @Suppress("UNUSED_VARIABLE")
                                    val unusedProgress = modelProgress
                                    val localModels = viewModel.buildLocalModelItems(state.vault)
                                    PrivacyGdprCenter(
                                        profiles = state.vault.profiles,
                                        activeProfile = activeProfile,
                                        consentState = state.vault.consentState,
                                        auditLog = state.vault.auditLog,
                                        accessibilitySettings = accessibilitySettings,
                                        onUpdateAccessibilitySettings = viewModel::updateAccessibilitySettings,
                                        localModels = localModels,
                                        systemCapabilities = systemCapabilities,
                                        onRefreshSystemCapabilities = viewModel::refreshSystemCapabilities,
                                        onSelectLocalModel = viewModel::selectLocalModel,
                                        onDownloadLocalModel = viewModel::downloadLocalModel,
                                        onCancelModelDownload = viewModel::cancelLocalModelDownload,
                                        onImportLocalModel = viewModel::importLocalModel,
                                        onDeleteLocalModel = viewModel::deleteLocalModel,
                                        onUpdateConsents = viewModel::updateConsentSettings,
                                        compilationWizardPromptEnabled = state.vault.compilationWizardPromptEnabled,
                                        onSetCompilationWizardPromptEnabled = viewModel::setCompilationWizardPromptEnabled,
                                        onLaunchCompilationWizard = { showCompilationWizard = true },
                                        onExportEncryptedBackup = viewModel::exportEncryptedBackup,
                                        onImportEncryptedBackup = viewModel::importEncryptedBackup,
                                        onImportClinicalProfiles = viewModel::importClinicalProfiles,
                                        onImportIcsAppointments = viewModel::importIcsAppointments,
                                        onDeleteProfile = viewModel::deleteProfile,
                                        onWipeTotalMemory = viewModel::wipeTotalMemory
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showCompilationWizard) {
                val completion = remember(activeProfile) { ProfileCompletionEvaluator.evaluate(activeProfile) }
                HealthRecordCompilationWizard(
                    profile = activeProfile,
                    initialStep = completion.firstIncompleteStepIndex,
                    onDismiss = { showCompilationWizard = false },
                    onUpdateProfile = viewModel::updateActiveProfile
                )
            }
        }
    }
    }
}
