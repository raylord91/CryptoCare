package it.cryptocare.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.cryptocare.R
import it.cryptocare.data.VaultRepository
import it.cryptocare.model.*
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.ClinicalDropdownField
import it.cryptocare.ui.components.DatePickerField
import it.cryptocare.ui.components.MedicalTermInfoButton
import it.cryptocare.ui.components.ValidatedSupportingText

@StringRes
private val WIZARD_STEP_RES = listOf(
    R.string.wizard_step_admin,
    R.string.wizard_step_clinical,
    R.string.wizard_step_allergies,
    R.string.wizard_step_therapies,
    R.string.wizard_step_vitals,
    R.string.wizard_step_ice
)

@Composable
fun HealthRecordCompilationWizard(
    profile: FamilyProfile,
    initialStep: Int = 0,
    onDismiss: () -> Unit,
    onUpdateProfile: ((FamilyProfile) -> FamilyProfile, String?) -> Unit
) {
    val context = LocalContext.current
    val bloodGroups = remember(context) { ClinicalPresets.bloodGroups(context) }
    val donationOptions = remember(context) { ClinicalPresets.organDonationStatuses(context) }
    val allergyCats = remember(context) { ClinicalPresets.allergyCategories(context) }
    val commonAllergens = remember(context) { ClinicalPresets.commonAllergens(context) }
    val commonReactions = remember(context) { ClinicalPresets.commonAllergyReactions(context) }
    val chronicSuggestions = remember(context) { ClinicalPresets.chronicConditionSuggestions(context) }
    val devicePresets = remember(context) { ClinicalPresets.commonDevices(context) }
    val drugPresets = remember(context) { ClinicalPresets.commonDrugs(context) }
    val dosageSuggestions = remember(context) { ClinicalPresets.commonDosages(context) }
    val posologySuggestions = remember(context) { ClinicalPresets.commonPosologies(context) }
    val vaccinePresets = remember(context) { ClinicalPresets.commonVaccines(context) }
    val iceSuggestions = remember(context) { ClinicalPresets.iceRelationSuggestions(context) }
    val exemptionPresets = remember(context) { ClinicalPresets.commonExemptions(context) }
    val unlimitedLabel = stringResource(R.string.common_unlimited)

    var stepIndex by remember(profile.id) { mutableIntStateOf(initialStep.coerceIn(0, WIZARD_STEP_RES.lastIndex)) }
    val completion = remember(profile) { ProfileCompletionEvaluator.evaluate(profile) }
    val stepDoneFlags = listOf(
        completion.adminDone,
        completion.clinicalBasicDone,
        completion.allergiesOrDevicesDone,
        completion.medicationsDone,
        completion.vitalsOrVaccinesDone,
        completion.emergencyOrDonationDone
    )

    // Step 0 state (Admin)
    var cf by remember(profile.id) { mutableStateOf(profile.adminData.codiceFiscale) }
    var team by remember(profile.id) { mutableStateOf(profile.adminData.tesseraSanitariaNumber) }
    var teamExp by remember(profile.id) { mutableStateOf(profile.adminData.tesseraExpiry) }
    var asl by remember(profile.id) { mutableStateOf(profile.adminData.asl) }
    var mmgName by remember(profile.id) { mutableStateOf(profile.adminData.mmgPlsName) }
    var mmgPhone by remember(profile.id) { mutableStateOf(profile.adminData.mmgPlsPhone) }

    // Step 1 state (Clinical Basic)
    var blood by remember(profile.id, bloodGroups) {
        mutableStateOf(
            if (profile.clinicalData.bloodGroupRh in bloodGroups) profile.clinicalData.bloodGroupRh
            else bloodGroups.last()
        )
    }
    var chronicList by remember(profile.id) { mutableStateOf(profile.clinicalData.chronicConditions) }
    var newChronic by remember { mutableStateOf("") }
    var familyHist by remember(profile.id) { mutableStateOf(profile.clinicalData.familyHistory.joinToString(", ")) }

    // Step 2 state (Allergies & Devices draft)
    var allergen by remember { mutableStateOf("") }
    var allergyCategory by remember(allergyCats) { mutableStateOf(allergyCats.first()) }
    var allergySeverity by remember { mutableStateOf(AllergySeverity.CRITICA) }
    var allergyReaction by remember { mutableStateOf("") }
    var deviceName by remember { mutableStateOf("") }
    var deviceMri by remember { mutableStateOf(true) }

    // Step 3 state (Medication draft)
    var drugName by remember { mutableStateOf("") }
    var activeIngredient by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    var drugCritical by remember { mutableStateOf(false) }

    // Step 4 state (Vitals & Vaccine draft)
    var sys by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf("") }
    var hr by remember { mutableStateOf("") }
    var glucose by remember { mutableStateOf("") }
    var spo2 by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var temp by remember { mutableStateOf("") }
    var vaccineName by remember { mutableStateOf("") }
    var vaccineDate by remember { mutableStateOf(VaultRepository.nowIso().take(10)) }
    var vaccineMandatory by remember { mutableStateOf(false) }

    // Step 5 state (ICE, Donation, Exemption)
    var iceRelation by remember { mutableStateOf("") }
    var icePhone by remember { mutableStateOf("") }
    var donationStatus by remember(profile.id, donationOptions) {
        mutableStateOf(
            if (profile.organDonation.declarationStatus in donationOptions) {
                profile.organDonation.declarationStatus
            } else donationOptions.last()
        )
    }
    var datNotes by remember(profile.id) { mutableStateOf(profile.organDonation.datNotes) }
    var exCode by remember { mutableStateOf("") }
    var exDesc by remember { mutableStateOf("") }
    var exExp by remember(unlimitedLabel) { mutableStateOf(unlimitedLabel) }

    // Validations per step
    val labelSys = stringResource(R.string.validator_label_sys_short)
    val labelDia = stringResource(R.string.validator_label_dia_short)
    val labelHr = stringResource(R.string.validator_label_hr)
    val labelGlucose = stringResource(R.string.validator_label_glucose)
    val labelSpo2 = stringResource(R.string.validator_label_spo2)
    val labelWeight = stringResource(R.string.validator_label_weight)
    val labelTemp = stringResource(R.string.validator_label_temp)

    val cfCheck = remember(cf) { FieldValidators.validateCodiceFiscale(cf) }
    val teamCheck = remember(team) { FieldValidators.validateTeamNumber(team) }
    val teamExpCheck = remember(teamExp) { FieldValidators.validateIsoDate(teamExp) }
    val mmgPhoneCheck = remember(mmgPhone) { FieldValidators.validatePhone(mmgPhone) }

    val sysCheck = remember(sys, labelSys) { FieldValidators.validateIntRange(sys, 50, 260, labelSys) }
    val diaCheck = remember(dia, labelDia) { FieldValidators.validateIntRange(dia, 30, 160, labelDia) }
    val bpPairCheck = remember(sys, dia) { FieldValidators.validateBloodPressurePair(sys, dia) }
    val effectiveSysCheck = if (!sysCheck.isValid) sysCheck else bpPairCheck
    val hrCheck = remember(hr, labelHr) { FieldValidators.validateIntRange(hr, 25, 240, labelHr) }
    val glucoseCheck = remember(glucose, labelGlucose) { FieldValidators.validateIntRange(glucose, 20, 600, labelGlucose) }
    val spo2Check = remember(spo2, labelSpo2) { FieldValidators.validateIntRange(spo2, 50, 100, labelSpo2) }
    val weightCheck = remember(weight, labelWeight) { FieldValidators.validateDoubleRange(weight, 1.5, 350.0, labelWeight) }
    val tempCheck = remember(temp, labelTemp) { FieldValidators.validateDoubleRange(temp, 33.0, 43.0, labelTemp) }
    val vacDateCheck = remember(vaccineDate) { FieldValidators.validateIsoDate(vaccineDate) }

    val icePhoneCheck = remember(icePhone) {
        if (icePhone.isBlank() && iceRelation.isBlank()) FieldCheckResult(true)
        else FieldValidators.validatePhone(icePhone, required = iceRelation.isNotBlank())
    }
    val exCodeCheck = remember(exCode) {
        if (exCode.isBlank()) FieldCheckResult(true) else FieldValidators.validateExemptionCode(exCode)
    }
    val exExpCheck = remember(exExp) { FieldValidators.validateIsoDate(exExp, allowIllimitata = true) }

    val canSaveCurrentStep = when (stepIndex) {
        0 -> cfCheck.isValid && teamCheck.isValid && teamExpCheck.isValid && mmgPhoneCheck.isValid
        4 -> effectiveSysCheck.isValid && diaCheck.isValid && hrCheck.isValid && glucoseCheck.isValid &&
            spo2Check.isValid && weightCheck.isValid && tempCheck.isValid &&
            (vaccineName.isBlank() || vacDateCheck.isValid)
        5 -> icePhoneCheck.isValid && exCodeCheck.isValid && exExpCheck.isValid
        else -> true
    }

    fun saveStepAndAdvance() {
        when (stepIndex) {
            0 -> onUpdateProfile({ p ->
                p.copy(
                    adminData = p.adminData.copy(
                        codiceFiscale = cf.trim(),
                        tesseraSanitariaNumber = team.trim(),
                        tesseraExpiry = teamExp.trim(),
                        asl = asl.trim(),
                        mmgPlsName = mmgName.trim(),
                        mmgPlsPhone = mmgPhone.trim()
                    )
                )
            }, null)
            1 -> {
                val pending = newChronic.trim().takeIf { it.isNotBlank() && it !in chronicList }
                val finalChronic = if (pending != null) chronicList + pending else chronicList
                chronicList = finalChronic
                newChronic = ""
                onUpdateProfile({ p ->
                    p.copy(
                        clinicalData = p.clinicalData.copy(
                            bloodGroupRh = if (blood == bloodGroups.last()) "" else blood,
                            chronicConditions = finalChronic,
                            familyHistory = familyHist.split(",").map(String::trim).filter(String::isNotBlank)
                        )
                    )
                }, null)
            }
            2 -> {
                if (allergen.isNotBlank() || deviceName.isNotBlank()) {
                    val newAllergy = allergen.trim().takeIf { it.isNotBlank() }?.let {
                        AllergyEntry(allergen = it, category = allergyCategory, severity = allergySeverity, reaction = allergyReaction.trim())
                    }
                    val newDevice = deviceName.trim().takeIf { it.isNotBlank() }?.let {
                        ImplantedDeviceEntry(name = it, mriWarning = deviceMri)
                    }
                    onUpdateProfile({ p ->
                        p.copy(
                            clinicalData = p.clinicalData.copy(
                                allergies = if (newAllergy != null) p.clinicalData.allergies + newAllergy else p.clinicalData.allergies,
                                implantedDevices = if (newDevice != null) p.clinicalData.implantedDevices + newDevice else p.clinicalData.implantedDevices
                            )
                        )
                    }, null)
                    allergen = ""; allergyReaction = ""; deviceName = ""
                }
            }
            3 -> {
                if (drugName.isNotBlank()) {
                    onUpdateProfile({ p ->
                        p.copy(
                            medications = p.medications + MedicationEntry(
                                drugName = drugName.trim(),
                                activeIngredient = activeIngredient.trim(),
                                dosage = dosage.trim(),
                                posologySchedule = schedule.trim(),
                                startDate = VaultRepository.nowIso().take(10),
                                isActive = true,
                                isCriticalForEmergency = drugCritical
                            )
                        )
                    }, null)
                    drugName = ""; activeIngredient = ""; dosage = ""; schedule = ""; drugCritical = false
                }
            }
            4 -> {
                val hasVitals = listOf(sys, dia, hr, glucose, spo2, weight, temp).any { it.isNotBlank() }
                val hasVac = vaccineName.isNotBlank()
                if (hasVitals || hasVac) {
                    val now = VaultRepository.nowIso()
                    val vit = if (hasVitals) VitalMeasurement(
                        timestampIso = now.take(16),
                        systolicMmHg = sys.toIntOrNull(),
                        diastolicMmHg = dia.toIntOrNull(),
                        heartRateBpm = hr.toIntOrNull(),
                        glucoseMgDl = glucose.toIntOrNull(),
                        weightKg = weight.replace(",", ".").toDoubleOrNull(),
                        temperatureC = temp.replace(",", ".").toDoubleOrNull(),
                        spo2Percent = spo2.toIntOrNull()
                    ) else null
                    val vac = if (hasVac) VaccinationEntry(
                        vaccineName = vaccineName.trim(),
                        isMandatory = vaccineMandatory,
                        administrationDate = vaccineDate.trim()
                    ) else null
                    onUpdateProfile({ p ->
                        p.copy(
                            vitals = if (vit != null) p.vitals + vit else p.vitals,
                            vaccinations = if (vac != null) p.vaccinations + vac else p.vaccinations
                        )
                    }, null)
                    sys = ""; dia = ""; hr = ""; glucose = ""; spo2 = ""; weight = ""; temp = ""
                    vaccineName = ""
                }
            }
            5 -> {
                val newIce = if (iceRelation.isNotBlank() && icePhone.isNotBlank()) {
                    IceContact(relationLabel = iceRelation.trim(), phoneNumber = icePhone.trim())
                } else null
                val newEx = if (exCode.isNotBlank() && exDesc.isNotBlank()) {
                    ExemptionCode(code = exCode.trim(), description = exDesc.trim(), expiryDate = exExp.trim())
                } else null
                onUpdateProfile({ p ->
                    p.copy(
                        iceContacts = if (newIce != null) p.iceContacts + newIce else p.iceContacts,
                        organDonation = p.organDonation.copy(declarationStatus = donationStatus, datNotes = datNotes.trim()),
                        adminData = if (newEx != null) p.adminData.copy(exemptions = p.adminData.exemptions + newEx) else p.adminData
                    )
                }, context.getString(R.string.wizard_saved_banner, profile.displayName))
                onDismiss()
                return
            }
        }
        if (stepIndex < WIZARD_STEP_RES.lastIndex) {
            stepIndex += 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler {
            if (stepIndex > 0) stepIndex -= 1 else onDismiss()
        }
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.wizard_header_title, profile.displayName), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(
                                        R.string.wizard_header_step,
                                        stepIndex + 1,
                                        WIZARD_STEP_RES.size,
                                        stringResource(WIZARD_STEP_RES[stepIndex])
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("wizard_skip_all_button")
                            ) {
                                Text(stringResource(R.string.wizard_skip_all_btn))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (stepIndex + 1).toFloat() / WIZARD_STEP_RES.size },
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(WIZARD_STEP_RES) { idx, titleRes ->
                                val done = stepDoneFlags[idx]
                                FilterChip(
                                    selected = idx == stepIndex,
                                    onClick = { stepIndex = idx },
                                    leadingIcon = if (done) {
                                        { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text("${idx + 1}. ${stringResource(titleRes)}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (stepIndex > 0) {
                            IconButton(
                                onClick = { stepIndex -= 1 },
                                modifier = Modifier.testTag("wizard_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.wizard_prev_step_cd))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (stepIndex < WIZARD_STEP_RES.lastIndex) stepIndex += 1 else onDismiss()
                            },
                            modifier = Modifier.weight(1f).testTag("wizard_skip_step_button")
                        ) {
                            Text(stringResource(if (stepIndex < WIZARD_STEP_RES.lastIndex) R.string.wizard_skip_step_btn else R.string.common_close))
                        }
                        Button(
                            onClick = { saveStepAndAdvance() },
                            enabled = canSaveCurrentStep,
                            modifier = Modifier.weight(1.25f).testTag("wizard_save_next_button")
                        ) {
                            Text(stringResource(if (stepIndex < WIZARD_STEP_RES.lastIndex) R.string.wizard_save_continue_btn else R.string.wizard_save_finish_btn))
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (stepIndex) {
                        0 -> {
                            Text(stringResource(R.string.wizard_step0_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = cf,
                                onValueChange = { if (it.length <= 16) cf = it.uppercase().filter(Char::isLetterOrDigit) },
                                label = { Text(stringResource(R.string.dialog_cf_input)) },
                                isError = !cfCheck.isValid,
                                supportingText = { ValidatedSupportingText(cfCheck) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = team,
                                onValueChange = { if (it.length <= 20) team = it.filter(Char::isDigit) },
                                label = { Text(stringResource(R.string.wizard_team_20_label)) },
                                trailingIcon = { MedicalTermInfoButton("TEAM") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = !teamCheck.isValid,
                                supportingText = { ValidatedSupportingText(teamCheck) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            DatePickerField(label = stringResource(R.string.dialog_team_exp_input), value = teamExp, onValueSelected = { teamExp = it }, allowClear = true, checkResult = teamExpCheck)
                            OutlinedTextField(value = asl, onValueChange = { asl = it }, label = { Text(stringResource(R.string.dialog_asl_input)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(
                                value = mmgName,
                                onValueChange = { mmgName = it },
                                label = { Text(stringResource(R.string.dialog_mmg_input)) },
                                trailingIcon = { MedicalTermInfoButton("MMG_PLS") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = mmgPhone,
                                onValueChange = { mmgPhone = it },
                                label = { Text(stringResource(R.string.dialog_mmg_phone_input)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                isError = !mmgPhoneCheck.isValid,
                                supportingText = { ValidatedSupportingText(mmgPhoneCheck) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        1 -> {
                            ClinicalDropdownField(
                                label = stringResource(R.string.clinical_blood_group_label),
                                selectedValue = blood,
                                options = bloodGroups,
                                onSelected = { blood = it },
                                trailingHelpTermKey = "GRUPPO_RH"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                ClinicalAutocompleteField(
                                    label = stringResource(R.string.wizard_chronic_add_label),
                                    value = newChronic,
                                    onValueChange = { newChronic = it },
                                    suggestions = chronicSuggestions,
                                    modifier = Modifier.weight(1f),
                                    onSuggestionPicked = { picked ->
                                        if (picked.isNotBlank() && picked !in chronicList) {
                                            chronicList = chronicList + picked
                                            newChronic = ""
                                        }
                                    }
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val trimmed = newChronic.trim()
                                        if (trimmed.isNotBlank() && trimmed !in chronicList) {
                                            chronicList = chronicList + trimmed
                                            newChronic = ""
                                        }
                                    },
                                    enabled = newChronic.isNotBlank()
                                ) { Text(stringResource(R.string.common_plus)) }
                            }
                            if (chronicList.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(chronicList) { cond ->
                                        InputChip(
                                            selected = true,
                                            onClick = { chronicList = chronicList - cond },
                                            label = { Text(cond, style = MaterialTheme.typography.labelSmall) },
                                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_remove_item, cond), modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = familyHist,
                                onValueChange = { familyHist = it },
                                label = { Text(stringResource(R.string.wizard_family_history_hint)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        2 -> {
                            Text(stringResource(R.string.wizard_allergies_registered, profile.clinicalData.allergies.size), style = MaterialTheme.typography.titleSmall)
                            profile.clinicalData.allergies.forEach { al ->
                                Text("• ${al.allergen} (${stringResource(al.severity.labelRes)})", style = MaterialTheme.typography.bodySmall)
                            }
                            ClinicalAutocompleteField(label = stringResource(R.string.wizard_new_allergy_label), value = allergen, onValueChange = { allergen = it }, suggestions = commonAllergens)
                            ClinicalDropdownField(label = stringResource(R.string.wizard_category_label), selectedValue = allergyCategory, options = allergyCats, onSelected = { allergyCategory = it })
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AllergySeverity.entries.forEach { sev ->
                                    FilterChip(selected = allergySeverity == sev, onClick = { allergySeverity = sev }, label = { Text(stringResource(sev.labelRes), style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                            ClinicalAutocompleteField(label = stringResource(R.string.wizard_reaction_label), value = allergyReaction, onValueChange = { allergyReaction = it }, suggestions = commonReactions)
                            if (allergen.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    val entry = AllergyEntry(allergen = allergen.trim(), category = allergyCategory, severity = allergySeverity, reaction = allergyReaction.trim())
                                    onUpdateProfile({ p -> p.copy(clinicalData = p.clinicalData.copy(allergies = p.clinicalData.allergies + entry)) }, context.getString(R.string.banner_allergy_added))
                                    allergen = ""; allergyReaction = ""
                                }) { Text(stringResource(R.string.wizard_add_allergy_to_list)) }
                            }
                            HorizontalDivider()
                            Text(stringResource(R.string.wizard_devices_registered, profile.clinicalData.implantedDevices.size), style = MaterialTheme.typography.titleSmall)
                            ClinicalAutocompleteField(
                                label = stringResource(R.string.wizard_new_device_label),
                                value = deviceName,
                                onValueChange = { input ->
                                    deviceName = input
                                    devicePresets.firstOrNull { it.name.equals(input, ignoreCase = true) }?.let { deviceMri = it.defaultMriWarning }
                                },
                                suggestions = devicePresets.map { it.name }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = deviceMri, onCheckedChange = { deviceMri = it })
                                Text(stringResource(R.string.wizard_mri_alert_emergency), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                MedicalTermInfoButton("ALERT_RMN")
                            }
                        }

                        3 -> {
                            Text(stringResource(R.string.wizard_therapies_registered, profile.medications.size), style = MaterialTheme.typography.titleSmall)
                            profile.medications.forEach { med ->
                                Text("• ${med.drugName} — ${med.dosage}", style = MaterialTheme.typography.bodySmall)
                            }
                            ClinicalAutocompleteField(
                                label = stringResource(R.string.wizard_drug_name_hint),
                                value = drugName,
                                onValueChange = { input ->
                                    drugName = input
                                    drugPresets.firstOrNull { it.drugName.equals(input, ignoreCase = true) }?.let { preset ->
                                        activeIngredient = preset.activeIngredient
                                        if (dosage.isBlank()) dosage = preset.defaultDosage
                                        if (schedule.isBlank()) schedule = preset.defaultSchedule
                                        drugCritical = preset.isCritical
                                    }
                                },
                                suggestions = drugPresets.map { it.drugName }
                            )
                            ClinicalAutocompleteField(
                                label = stringResource(R.string.dialog_medication_ingredient_input),
                                value = activeIngredient,
                                onValueChange = { activeIngredient = it },
                                suggestions = drugPresets.map { it.activeIngredient }.distinct(),
                                trailingHelpTermKey = "PRINCIPIO_ATTIVO"
                            )
                            ClinicalAutocompleteField(label = stringResource(R.string.wizard_dosage_label), value = dosage, onValueChange = { dosage = it }, suggestions = dosageSuggestions)
                            ClinicalAutocompleteField(label = stringResource(R.string.dialog_medication_schedule_input), value = schedule, onValueChange = { schedule = it }, suggestions = posologySuggestions)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = drugCritical, onCheckedChange = { drugCritical = it })
                                Text(stringResource(R.string.wizard_critical_drug), style = MaterialTheme.typography.bodySmall)
                            }
                            if (drugName.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    onUpdateProfile({ p ->
                                        p.copy(medications = p.medications + MedicationEntry(drugName = drugName.trim(), activeIngredient = activeIngredient.trim(), dosage = dosage.trim(), posologySchedule = schedule.trim(), startDate = VaultRepository.nowIso().take(10), isActive = true, isCriticalForEmergency = drugCritical))
                                    }, context.getString(R.string.banner_therapy_added))
                                    drugName = ""; activeIngredient = ""; dosage = ""; schedule = ""; drugCritical = false
                                }) { Text(stringResource(R.string.wizard_add_another_drug)) }
                            }
                        }

                        4 -> {
                            Text(stringResource(R.string.wizard_first_vitals_label), style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = sys, onValueChange = { sys = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.wizard_sys_short)) }, isError = !effectiveSysCheck.isValid, supportingText = { ValidatedSupportingText(effectiveSysCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = dia, onValueChange = { dia = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.wizard_dia_short)) }, isError = !diaCheck.isValid, supportingText = { ValidatedSupportingText(diaCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = hr, onValueChange = { hr = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.wizard_hr_short)) }, isError = !hrCheck.isValid, supportingText = { ValidatedSupportingText(hrCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = glucose, onValueChange = { glucose = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.wizard_glucose_short)) }, isError = !glucoseCheck.isValid, supportingText = { ValidatedSupportingText(glucoseCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = spo2, onValueChange = { spo2 = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.wizard_spo2_short)) }, isError = !spo2Check.isValid, supportingText = { ValidatedSupportingText(spo2Check) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text(stringResource(R.string.wizard_weight_short)) }, isError = !weightCheck.isValid, supportingText = { ValidatedSupportingText(weightCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = temp, onValueChange = { temp = it }, label = { Text(stringResource(R.string.wizard_temp_short)) }, isError = !tempCheck.isValid, supportingText = { ValidatedSupportingText(tempCheck) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                            }
                            HorizontalDivider()
                            Text(stringResource(R.string.wizard_vaccine_optional), style = MaterialTheme.typography.titleSmall)
                            ClinicalAutocompleteField(
                                label = stringResource(R.string.dialog_vaccine_name_input),
                                value = vaccineName,
                                onValueChange = { input ->
                                    vaccineName = input
                                    vaccinePresets.firstOrNull { it.name.equals(input, ignoreCase = true) }?.let { vaccineMandatory = it.isMandatory }
                                },
                                suggestions = vaccinePresets.map { it.name }
                            )
                            DatePickerField(label = stringResource(R.string.dialog_vaccine_date_input), value = vaccineDate, onValueSelected = { vaccineDate = it }, checkResult = vacDateCheck)
                        }

                        5 -> {
                            Text(stringResource(R.string.wizard_ice_section_label), style = MaterialTheme.typography.titleSmall)
                            ClinicalAutocompleteField(label = stringResource(R.string.wizard_ice_role_label), value = iceRelation, onValueChange = { iceRelation = it }, suggestions = iceSuggestions, trailingHelpTermKey = "ICE")
                            OutlinedTextField(
                                value = icePhone,
                                onValueChange = { icePhone = it },
                                label = { Text(stringResource(R.string.wizard_ice_phone_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                isError = !icePhoneCheck.isValid,
                                supportingText = { ValidatedSupportingText(icePhoneCheck) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider()
                            ClinicalDropdownField(label = stringResource(R.string.wizard_organ_donation_label), selectedValue = donationStatus, options = donationOptions, onSelected = { donationStatus = it }, trailingHelpTermKey = "DAT")
                            OutlinedTextField(value = datNotes, onValueChange = { datNotes = it }, label = { Text(stringResource(R.string.wizard_dat_notes_optional)) }, modifier = Modifier.fillMaxWidth())
                            HorizontalDivider()
                            Text(stringResource(R.string.wizard_exemption_optional), style = MaterialTheme.typography.titleSmall)
                            ClinicalAutocompleteField(
                                label = stringResource(R.string.wizard_exemption_code_hint),
                                value = exCode,
                                onValueChange = { input ->
                                    val picked = exemptionPresets.firstOrNull { input.startsWith("${it.code} — ") }
                                    if (picked != null) { exCode = picked.code; exDesc = picked.description }
                                    else exCode = input.uppercase().take(6)
                                },
                                suggestions = exemptionPresets.map { "${it.code} — ${it.description}" },
                                checkResult = exCodeCheck,
                                trailingHelpTermKey = "ESENZIONE"
                            )
                            if (exCode.isNotBlank()) {
                                OutlinedTextField(value = exDesc, onValueChange = { exDesc = it }, label = { Text(stringResource(R.string.wizard_exemption_desc_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                DatePickerField(label = stringResource(R.string.dialog_exemption_exp_input), value = exExp, onValueSelected = { exExp = it }, allowIllimitata = true, allowClear = true, checkResult = exExpCheck)
                            }
                        }
                    }
                }
            }
        }
    }
}
