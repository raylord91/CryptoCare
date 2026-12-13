package it.cryptocare.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.ai.AiActCompliance
import it.cryptocare.ai.AssistantActionDraft
import it.cryptocare.ai.AssistantContextSection
import it.cryptocare.ai.AssistantFormKind
import it.cryptocare.model.*
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.ValidatedSupportingText
import it.cryptocare.ui.theme.LocalAccessibilitySettings
import it.cryptocare.viewmodel.AssistantChatMessage

@Composable
fun LocalLlmAssistant(
    activeProfile: FamilyProfile,
    localLlmEnabled: Boolean,
    activeModelLabel: String,
    messages: List<AssistantChatMessage>,
    isThinking: Boolean,
    onAskQuestion: (question: String, sections: Set<AssistantContextSection>) -> Unit,
    onConfirmAction: (messageId: String, action: AssistantActionDraft) -> Unit,
    onMarkActionSaved: (messageId: String) -> Unit,
    onUpdateProfile: ((FamilyProfile) -> FamilyProfile, String?) -> Unit,
    onAddAppointment: (AppointmentEntry) -> Unit,
    onOpenModelSettings: () -> Unit,
    onEnableAssistantConsent: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!localLlmEnabled) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(modifier = Modifier.widthIn(max = 460.dp)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.PsychologyAlt,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(stringResource(R.string.assistant_disabled_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.assistant_disabled_desc),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onEnableAssistantConsent,
                        modifier = Modifier.testTag("enable_local_assistant_button")
                    ) {
                        Text(stringResource(R.string.assistant_enable_btn))
                    }
                }
            }
        }
        return
    }

    var questionInput by remember { mutableStateOf("") }
    var showAiActDialog by remember { mutableStateOf(false) }
    var showContextFilters by remember { mutableStateOf(false) }
    var selectedSections by remember {
        mutableStateOf(AssistantContextSection.entries.toSet())
    }
    var activeEditDraft by remember { mutableStateOf<Pair<String, AssistantActionDraft>?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = listOf(
        stringResource(R.string.assistant_quick_prompt_1),
        stringResource(R.string.assistant_quick_prompt_2),
        stringResource(R.string.assistant_quick_prompt_3),
        stringResource(R.string.assistant_quick_prompt_4),
        stringResource(R.string.assistant_quick_prompt_5),
        stringResource(R.string.assistant_quick_prompt_6)
    )

    val shortModelName = activeModelLabel.substringBefore(" (").trim()

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Compact single-bar header: Offline model status + AI Act info + Model settings + Context filter toggle
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.GppGood,
                    contentDescription = stringResource(R.string.assistant_ai_act_badge_cd),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.assistant_offline_header, shortModelName),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.assistant_ai_act_header_sub),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { showContextFilters = !showContextFilters },
                    modifier = Modifier.testTag("toggle_context_filters_button")
                ) {
                    Icon(
                        imageVector = if (showContextFilters) Icons.Filled.FilterListOff else Icons.Filled.FilterList,
                        contentDescription = stringResource(R.string.assistant_filter_sections_cd, selectedSections.size),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }

                IconButton(
                    onClick = { showAiActDialog = true },
                    modifier = Modifier.testTag("ai_act_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.assistant_ai_act_info_cd),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }

                IconButton(
                    onClick = onOpenModelSettings,
                    modifier = Modifier.testTag("open_model_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.assistant_manage_models_cd),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Collapsible Section Filter Chips (hidden by default so chat has maximum vertical space)
        val a11y = LocalAccessibilitySettings.current
        AnimatedVisibility(
            visible = showContextFilters,
            enter = if (a11y.reduceAnimations) EnterTransition.None else fadeIn() + expandVertically(),
            exit = if (a11y.reduceAnimations) ExitTransition.None else fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        stringResource(
                            R.string.assistant_included_sections,
                            selectedSections.size,
                            AssistantContextSection.entries.size,
                            activeProfile.displayName
                        ),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AssistantContextSection.entries) { sec ->
                            val included = sec in selectedSections
                            FilterChip(
                                selected = included,
                                onClick = {
                                    selectedSections = if (included && selectedSections.size > 1) {
                                        selectedSections - sec
                                    } else {
                                        selectedSections + sec
                                    }
                                },
                                label = { Text(stringResource(sec.labelRes), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Chat Messages + Scrollable Welcome & Quick Prompts
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                stringResource(R.string.assistant_welcome_title, activeProfile.displayName),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                stringResource(R.string.assistant_welcome_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(quickPrompts) { qp ->
                    SuggestionChip(
                        onClick = { onAskQuestion(qp, selectedSections) },
                        label = { Text(qp, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!msg.isUser && msg.sourceEngine != null) {
                                Text(
                                    msg.sourceEngine,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val action = msg.proposedAction
                            if (!msg.isUser && action != null) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                if (msg.actionSaved) {
                                    AssistChip(
                                        onClick = {},
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                stringResource(R.string.assistant_saved_chip, activeProfile.displayName.substringBefore(" ")),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                } else if (action is AssistantActionDraft.OpenManualForm) {
                                    Button(
                                        onClick = { activeEditDraft = msg.id to action },
                                        modifier = Modifier.testTag("assistant_open_form_button")
                                    ) {
                                        Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.assistant_open_form_btn, stringResource(action.formKind.labelRes)))
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onConfirmAction(msg.id, action) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("assistant_confirm_action_button")
                                        ) {
                                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                stringResource(R.string.assistant_confirm_save_btn),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { activeEditDraft = msg.id to action },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("assistant_edit_action_button")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                stringResource(R.string.assistant_edit_btn),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (msg.note != null) {
                                Text(
                                    msg.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }

            if (isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.assistant_thinking), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Always-Visible Chat Input Row
        Surface(tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = questionInput,
                    onValueChange = { questionInput = it },
                    placeholder = {
                        Text(
                            stringResource(
                                R.string.assistant_input_placeholder,
                                activeProfile.displayName.substringBefore(" ")
                            )
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_query_input")
                )
                FilledIconButton(
                    onClick = {
                        val q = questionInput.trim()
                        if (q.isNotEmpty()) {
                            onAskQuestion(q, selectedSections)
                            questionInput = ""
                        }
                    },
                    enabled = questionInput.isNotBlank() && !isThinking,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("assistant_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.assistant_send_cd))
                }
            }
        }
    }

    activeEditDraft?.let { (messageId, draft) ->
        AssistantDraftEditHost(
            activeProfile = activeProfile,
            draft = draft,
            onDismiss = { activeEditDraft = null },
            onSaved = {
                onMarkActionSaved(messageId)
                activeEditDraft = null
            },
            onUpdateProfile = onUpdateProfile,
            onAddAppointment = onAddAppointment
        )
    }

    if (showAiActDialog) {
        AlertDialog(
            onDismissRequest = { showAiActDialog = false },
            title = { Text(stringResource(R.string.assistant_ai_act_dialog_title, stringResource(AiActCompliance.REGULATION_REF_RES))) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(AiActCompliance.RISK_CLASSIFICATION_RES), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(AiActCompliance.TRANSPARENCY_ART50_RES), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(AiActCompliance.HUMAN_OVERSIGHT_ART14_RES), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(AiActCompliance.AIR_GAPPED_GUARANTEE_RES), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { showAiActDialog = false }) { Text(stringResource(R.string.common_understood)) }
            }
        )
    }
}

@Composable
private fun AssistantDraftEditHost(
    activeProfile: FamilyProfile,
    draft: AssistantActionDraft,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onUpdateProfile: ((FamilyProfile) -> FamilyProfile, String?) -> Unit,
    onAddAppointment: (AppointmentEntry) -> Unit
) {
    val context = LocalContext.current
    val formKind = when (draft) {
        is AssistantActionDraft.AddAllergy -> AssistantFormKind.ALLERGY
        is AssistantActionDraft.AddMedication -> AssistantFormKind.MEDICATION
        is AssistantActionDraft.AddVital -> AssistantFormKind.VITAL
        is AssistantActionDraft.AddExemption -> AssistantFormKind.EXEMPTION
        is AssistantActionDraft.AddVaccination -> AssistantFormKind.VACCINATION
        is AssistantActionDraft.AddDevice -> AssistantFormKind.DEVICE
        is AssistantActionDraft.AddAppointment -> AssistantFormKind.APPOINTMENT
        is AssistantActionDraft.AddIceContact -> AssistantFormKind.ICE
        is AssistantActionDraft.AddChronicCondition -> AssistantFormKind.CLINICAL
        is AssistantActionDraft.OpenManualForm -> draft.formKind
    }

    when (formKind) {
        AssistantFormKind.ALLERGY -> {
            val d = draft as? AssistantActionDraft.AddAllergy
            AddAllergyDialog(
                onDismiss = onDismiss,
                initialAllergen = d?.allergen.orEmpty(),
                initialCategory = d?.category.orEmpty(),
                initialSeverity = d?.severity ?: AllergySeverity.CRITICA,
                initialReaction = d?.reaction.orEmpty(),
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(clinicalData = p.clinicalData.copy(allergies = p.clinicalData.allergies + entry)) },
                        context.getString(R.string.assistant_banner_allergy_added, entry.allergen)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.MEDICATION -> {
            val d = draft as? AssistantActionDraft.AddMedication
            AddMedicationDialog(
                onDismiss = onDismiss,
                initialDrugName = d?.drugName.orEmpty(),
                initialActiveIngredient = d?.activeIngredient.orEmpty(),
                initialDosage = d?.dosage.orEmpty(),
                initialSchedule = d?.posologySchedule.orEmpty(),
                initialCritical = d?.isCritical ?: false,
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(medications = p.medications + entry) },
                        context.getString(R.string.assistant_banner_med_saved, entry.drugName)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.VITAL -> {
            val d = draft as? AssistantActionDraft.AddVital
            AddVitalDialog(
                onDismiss = onDismiss,
                initialSys = d?.systolicMmHg?.toString().orEmpty(),
                initialDia = d?.diastolicMmHg?.toString().orEmpty(),
                initialHr = d?.heartRateBpm?.toString().orEmpty(),
                initialGlucose = d?.glucoseMgDl?.toString().orEmpty(),
                initialWeight = d?.weightKg?.toString().orEmpty(),
                initialSpo2 = d?.spo2Percent?.toString().orEmpty(),
                initialTemp = d?.temperatureC?.toString().orEmpty(),
                initialNote = d?.note.orEmpty(),
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(vitals = p.vitals + entry) },
                        context.getString(R.string.assistant_banner_vital_saved)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.EXEMPTION -> {
            val d = draft as? AssistantActionDraft.AddExemption
            AddExemptionDialog(
                onDismiss = onDismiss,
                initialCode = d?.code.orEmpty(),
                initialDescription = d?.description.orEmpty(),
                initialExpiry = d?.expiryDate ?: stringResource(R.string.common_unlimited),
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(adminData = p.adminData.copy(exemptions = p.adminData.exemptions + entry)) },
                        context.getString(R.string.assistant_banner_exemption_added, entry.code)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.VACCINATION -> {
            val d = draft as? AssistantActionDraft.AddVaccination
            AddVaccinationDialog(
                onDismiss = onDismiss,
                initialName = d?.vaccineName.orEmpty(),
                initialDate = d?.administrationDate?.ifBlank { null } ?: "2026-12-06",
                initialMandatory = d?.isMandatory ?: false,
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(vaccinations = p.vaccinations + entry) },
                        context.getString(R.string.assistant_banner_vaccine_saved, entry.vaccineName)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.DEVICE -> {
            val d = draft as? AssistantActionDraft.AddDevice
            AddDeviceDialog(
                onDismiss = onDismiss,
                initialName = d?.name.orEmpty(),
                initialLot = d?.modelLot.orEmpty(),
                initialMriWarning = d?.mriWarning ?: true,
                onAdd = { entry ->
                    onUpdateProfile(
                        { p -> p.copy(clinicalData = p.clinicalData.copy(implantedDevices = p.clinicalData.implantedDevices + entry)) },
                        context.getString(R.string.assistant_banner_device_added, entry.name)
                    )
                    onSaved()
                }
            )
        }
        AssistantFormKind.APPOINTMENT -> {
            val d = draft as? AssistantActionDraft.AddAppointment
            val initialAppt = d?.let {
                AppointmentEntry(
                    profileId = activeProfile.id,
                    title = it.title,
                    category = it.category,
                    dateTimeIso = it.dateTimeIso
                )
            }
            AddAppointmentDialog(
                activeProfileId = activeProfile.id,
                initialDraft = initialAppt,
                onDismiss = onDismiss,
                onSave = { entry ->
                    onAddAppointment(entry)
                    onSaved()
                }
            )
        }
        AssistantFormKind.ICE -> {
            val d = draft as? AssistantActionDraft.AddIceContact
            val iceSuggestions = remember(context) { ClinicalPresets.iceRelationSuggestions(context) }
            var rel by remember { mutableStateOf(d?.relationLabel.orEmpty()) }
            var phone by remember { mutableStateOf(d?.phoneNumber.orEmpty()) }
            val phoneCheck = remember(phone) { FieldValidators.validatePhone(phone, required = true) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.assistant_ice_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClinicalAutocompleteField(
                            label = stringResource(R.string.assistant_ice_relation_input),
                            value = rel,
                            onValueChange = { rel = it },
                            suggestions = iceSuggestions
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(stringResource(R.string.assistant_ice_phone_input)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            isError = !phoneCheck.isValid,
                            supportingText = { ValidatedSupportingText(phoneCheck) },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = rel.isNotBlank() && phoneCheck.isValid && phone.isNotBlank(),
                        onClick = {
                            onUpdateProfile(
                                { p -> p.copy(iceContacts = p.iceContacts + IceContact(relationLabel = rel.trim(), phoneNumber = phone.trim())) },
                                context.getString(R.string.banner_ice_saved)
                            )
                            onSaved()
                        }
                    ) { Text(stringResource(R.string.common_save)) }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
            )
        }
        AssistantFormKind.CLINICAL -> {
            val d = draft as? AssistantActionDraft.AddChronicCondition
            val chronicSuggestions = remember(context) { ClinicalPresets.chronicConditionSuggestions(context) }
            var condition by remember { mutableStateOf(d?.conditionName.orEmpty()) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.assistant_chronic_dialog_title)) },
                text = {
                    ClinicalAutocompleteField(
                        label = stringResource(R.string.assistant_chronic_input_label),
                        value = condition,
                        onValueChange = { condition = it },
                        suggestions = chronicSuggestions
                    )
                },
                confirmButton = {
                    Button(
                        enabled = condition.isNotBlank(),
                        onClick = {
                            onUpdateProfile(
                                { p ->
                                    val updated = (p.clinicalData.chronicConditions + condition.trim()).distinct()
                                    p.copy(clinicalData = p.clinicalData.copy(chronicConditions = updated))
                                },
                                context.getString(R.string.assistant_banner_chronic_saved, condition.trim())
                            )
                            onSaved()
                        }
                    ) { Text(stringResource(R.string.common_save)) }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
            )
        }
    }
}
