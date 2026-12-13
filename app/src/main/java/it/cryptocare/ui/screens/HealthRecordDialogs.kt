package it.cryptocare.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.data.VaultRepository
import it.cryptocare.model.*
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.ClinicalDropdownField
import it.cryptocare.ui.components.DatePickerField
import it.cryptocare.ui.components.MedicalTermInfoButton
import it.cryptocare.ui.components.ValidatedSupportingText

@Composable
fun EditAdminDataDialog(
    initial: AdminData,
    onDismiss: () -> Unit,
    onSave: (AdminData) -> Unit
) {
    var cf by remember { mutableStateOf(initial.codiceFiscale) }
    var team by remember { mutableStateOf(initial.tesseraSanitariaNumber) }
    var teamExp by remember { mutableStateOf(initial.tesseraExpiry) }
    var asl by remember { mutableStateOf(initial.asl) }
    var mmgName by remember { mutableStateOf(initial.mmgPlsName) }
    var mmgPhone by remember { mutableStateOf(initial.mmgPlsPhone) }
    var mmgHours by remember { mutableStateOf(initial.mmgPlsHours) }

    val cfCheck = remember(cf) { FieldValidators.validateCodiceFiscale(cf) }
    val teamCheck = remember(team) { FieldValidators.validateTeamNumber(team) }
    val expCheck = remember(teamExp) { FieldValidators.validateIsoDate(teamExp) }
    val phoneCheck = remember(mmgPhone) { FieldValidators.validatePhone(mmgPhone) }
    val canSave = cfCheck.isValid && teamCheck.isValid && expCheck.isValid && phoneCheck.isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_admin_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cf,
                    onValueChange = { if (it.length <= 16) cf = it.uppercase().filter(Char::isLetterOrDigit) },
                    label = { Text(stringResource(R.string.dialog_cf_input)) },
                    isError = !cfCheck.isValid,
                    supportingText = { ValidatedSupportingText(cfCheck) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = team,
                    onValueChange = { if (it.length <= 20) team = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.dialog_team_input)) },
                    trailingIcon = { MedicalTermInfoButton("TEAM") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !teamCheck.isValid,
                    supportingText = { ValidatedSupportingText(teamCheck) },
                    singleLine = true
                )
                DatePickerField(
                    label = stringResource(R.string.dialog_team_exp_input),
                    value = teamExp,
                    onValueSelected = { teamExp = it },
                    allowClear = true,
                    checkResult = expCheck
                )
                OutlinedTextField(
                    value = asl,
                    onValueChange = { asl = it },
                    label = { Text(stringResource(R.string.dialog_asl_input)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mmgName,
                    onValueChange = { mmgName = it },
                    label = { Text(stringResource(R.string.dialog_mmg_input)) },
                    trailingIcon = { MedicalTermInfoButton("MMG_PLS") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mmgPhone,
                    onValueChange = { mmgPhone = it },
                    label = { Text(stringResource(R.string.dialog_mmg_phone_input)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = !phoneCheck.isValid,
                    supportingText = { ValidatedSupportingText(phoneCheck) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mmgHours,
                    onValueChange = { mmgHours = it },
                    label = { Text(stringResource(R.string.dialog_mmg_hours_input)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    onSave(
                        initial.copy(
                            codiceFiscale = cf.trim(),
                            tesseraSanitariaNumber = team.trim(),
                            tesseraExpiry = teamExp.trim(),
                            asl = asl.trim(),
                            mmgPlsName = mmgName.trim(),
                            mmgPlsPhone = mmgPhone.trim(),
                            mmgPlsHours = mmgHours.trim()
                        )
                    )
                }
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddExemptionDialog(
    onDismiss: () -> Unit,
    onAdd: (ExemptionCode) -> Unit,
    initialCode: String = "",
    initialDescription: String = "",
    initialExpiry: String = "Illimitata"
) {
    val context = LocalContext.current
    val unlimitedLabel = stringResource(R.string.common_unlimited)
    val exemptionPresets = remember(context) { ClinicalPresets.commonExemptions(context) }

    var code by remember { mutableStateOf(initialCode) }
    var desc by remember { mutableStateOf(initialDescription) }
    var expiry by remember {
        mutableStateOf(
            if (initialExpiry.equals("Illimitata", ignoreCase = true)) unlimitedLabel else initialExpiry
        )
    }

    val codeOptions = remember(exemptionPresets) { exemptionPresets.map { "${it.code} — ${it.description}" } }
    val codeCheck = remember(code) { FieldValidators.validateExemptionCode(code) }
    val expiryCheck = remember(expiry) { FieldValidators.validateIsoDate(expiry, allowIllimitata = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_exemption_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_exemption_code_input),
                    value = code,
                    onValueChange = { input ->
                        val pickedPreset = exemptionPresets.firstOrNull { input.startsWith("${it.code} — ") }
                        if (pickedPreset != null) {
                            code = pickedPreset.code
                            desc = pickedPreset.description
                        } else {
                            code = input.uppercase().take(6)
                        }
                    },
                    suggestions = codeOptions,
                    checkResult = codeCheck,
                    trailingHelpTermKey = "ESENZIONE"
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(stringResource(R.string.dialog_exemption_desc_input)) },
                    singleLine = true
                )
                DatePickerField(
                    label = stringResource(R.string.dialog_exemption_exp_input),
                    value = expiry,
                    onValueSelected = { expiry = it },
                    allowIllimitata = true,
                    allowClear = true,
                    checkResult = expiryCheck
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(ExemptionCode(code = code.trim(), description = desc.trim(), expiryDate = expiry.trim())) },
                enabled = codeCheck.isValid && code.isNotBlank() && desc.isNotBlank() && expiryCheck.isValid
            ) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddAllergyDialog(
    onDismiss: () -> Unit,
    onAdd: (AllergyEntry) -> Unit,
    initialAllergen: String = "",
    initialCategory: String = "",
    initialSeverity: AllergySeverity = AllergySeverity.CRITICA,
    initialReaction: String = ""
) {
    val context = LocalContext.current
    val allergyCats = remember(context) { ClinicalPresets.allergyCategories(context) }
    val allergenSuggestions = remember(context) { ClinicalPresets.commonAllergens(context) }
    val reactionSuggestions = remember(context) { ClinicalPresets.commonAllergyReactions(context) }

    var allergen by remember { mutableStateOf(initialAllergen) }
    var category by remember {
        mutableStateOf(
            if (initialCategory.isNotBlank() && initialCategory in allergyCats) initialCategory
            else allergyCats.first()
        )
    }
    var severity by remember { mutableStateOf(initialSeverity) }
    var reaction by remember { mutableStateOf(initialReaction) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dialog_allergy_title), modifier = Modifier.weight(1f))
                MedicalTermInfoButton("ANAFILASSI")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_allergy_allergen_input),
                    value = allergen,
                    onValueChange = { allergen = it },
                    suggestions = allergenSuggestions
                )
                ClinicalDropdownField(
                    label = stringResource(R.string.dialog_allergy_cat_input),
                    selectedValue = category,
                    options = allergyCats,
                    onSelected = { category = it }
                )
                Text(stringResource(R.string.dialog_allergy_severity_label), style = MaterialTheme.typography.labelMedium)
                AllergySeverity.entries.forEach { sev ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = severity == sev, onClick = { severity = sev })
                        Text(stringResource(sev.labelRes), style = MaterialTheme.typography.bodySmall)
                    }
                }
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_allergy_reaction_input),
                    value = reaction,
                    onValueChange = { reaction = it },
                    suggestions = reactionSuggestions
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(AllergyEntry(allergen = allergen.trim(), category = category, severity = severity, reaction = reaction.trim())) },
                enabled = allergen.isNotBlank()
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddDeviceDialog(
    onDismiss: () -> Unit,
    onAdd: (ImplantedDeviceEntry) -> Unit,
    initialName: String = "",
    initialLot: String = "",
    initialMriWarning: Boolean = true
) {
    val context = LocalContext.current
    val devicePresets = remember(context) { ClinicalPresets.commonDevices(context) }
    val deviceSuggestions = remember(devicePresets) { devicePresets.map { it.name } }

    var name by remember { mutableStateOf(initialName) }
    var lot by remember { mutableStateOf(initialLot) }
    var mriWarning by remember { mutableStateOf(initialMriWarning) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_device_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_device_name_input),
                    value = name,
                    onValueChange = { input ->
                        name = input
                        devicePresets.firstOrNull { it.name.equals(input, ignoreCase = true) }?.let { preset ->
                            mriWarning = preset.defaultMriWarning
                        }
                    },
                    suggestions = deviceSuggestions
                )
                OutlinedTextField(
                    value = lot,
                    onValueChange = { lot = it },
                    label = { Text(stringResource(R.string.dialog_device_lot_input)) },
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = mriWarning, onCheckedChange = { mriWarning = it })
                    Text(stringResource(R.string.dialog_device_mri_checkbox), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    MedicalTermInfoButton("ALERT_RMN")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(ImplantedDeviceEntry(name = name.trim(), modelLot = lot.trim(), mriWarning = mriWarning)) },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddMedicationDialog(
    onDismiss: () -> Unit,
    onAdd: (MedicationEntry) -> Unit,
    initialDrugName: String = "",
    initialActiveIngredient: String = "",
    initialDosage: String = "",
    initialSchedule: String = "",
    initialCritical: Boolean = false
) {
    val context = LocalContext.current
    val drugPresets = remember(context) { ClinicalPresets.commonDrugs(context) }
    val dosageSuggestions = remember(context) { ClinicalPresets.commonDosages(context) }
    val posologySuggestions = remember(context) { ClinicalPresets.commonPosologies(context) }
    val drugNames = remember(drugPresets) { drugPresets.map { it.drugName } }
    val activeIngredients = remember(drugPresets) { drugPresets.map { it.activeIngredient }.distinct() }

    var drug by remember { mutableStateOf(initialDrugName) }
    var activeIng by remember { mutableStateOf(initialActiveIngredient) }
    var dosage by remember { mutableStateOf(initialDosage) }
    var schedule by remember { mutableStateOf(initialSchedule) }
    var critical by remember { mutableStateOf(initialCritical) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_medication_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_medication_drug_input),
                    value = drug,
                    onValueChange = { input ->
                        drug = input
                        drugPresets.firstOrNull { it.drugName.equals(input, ignoreCase = true) }?.let { preset ->
                            activeIng = preset.activeIngredient
                            if (dosage.isBlank()) dosage = preset.defaultDosage
                            if (schedule.isBlank()) schedule = preset.defaultSchedule
                            critical = preset.isCritical
                        }
                    },
                    suggestions = drugNames
                )
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_medication_ingredient_input),
                    value = activeIng,
                    onValueChange = { activeIng = it },
                    suggestions = activeIngredients,
                    trailingHelpTermKey = "PRINCIPIO_ATTIVO"
                )
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_medication_dosage_input),
                    value = dosage,
                    onValueChange = { dosage = it },
                    suggestions = dosageSuggestions
                )
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_medication_schedule_input),
                    value = schedule,
                    onValueChange = { schedule = it },
                    suggestions = posologySuggestions
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.dialog_medication_notes_input)) },
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = critical, onCheckedChange = { critical = it })
                    Text(stringResource(R.string.dialog_medication_critical_checkbox), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        MedicationEntry(
                            drugName = drug.trim(),
                            activeIngredient = activeIng.trim(),
                            dosage = dosage.trim(),
                            posologySchedule = schedule.trim(),
                            startDate = VaultRepository.nowIso().take(10),
                            isActive = true,
                            isCriticalForEmergency = critical,
                            adverseEffectsNotes = notes.trim()
                        )
                    )
                },
                enabled = drug.isNotBlank()
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddVaccinationDialog(
    onDismiss: () -> Unit,
    onAdd: (VaccinationEntry) -> Unit,
    initialName: String = "",
    initialDate: String = VaultRepository.nowIso().take(10),
    initialMandatory: Boolean = false
) {
    val context = LocalContext.current
    val vaccinePresets = remember(context) { ClinicalPresets.commonVaccines(context) }
    val vaccineSuggestions = remember(vaccinePresets) { vaccinePresets.map { it.name } }

    var name by remember { mutableStateOf(initialName) }
    var date by remember { mutableStateOf(initialDate) }
    var booster by remember { mutableStateOf("") }
    var mandatory by remember { mutableStateOf(initialMandatory) }

    val dateCheck = remember(date) { FieldValidators.validateIsoDate(date, required = true) }
    val boosterCheck = remember(booster) { FieldValidators.validateIsoDate(booster) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_vaccine_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_vaccine_name_input),
                    value = name,
                    onValueChange = { input ->
                        name = input
                        vaccinePresets.firstOrNull { it.name.equals(input, ignoreCase = true) }?.let { preset ->
                            mandatory = preset.isMandatory
                        }
                    },
                    suggestions = vaccineSuggestions
                )
                DatePickerField(
                    label = stringResource(R.string.dialog_vaccine_date_input),
                    value = date,
                    onValueSelected = { date = it },
                    checkResult = dateCheck
                )
                DatePickerField(
                    label = stringResource(R.string.dialog_vaccine_booster_input),
                    value = booster,
                    onValueSelected = { booster = it },
                    allowClear = true,
                    checkResult = boosterCheck
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = mandatory, onCheckedChange = { mandatory = it })
                    Text(stringResource(R.string.dialog_vaccine_mandatory_checkbox), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        VaccinationEntry(
                            vaccineName = name.trim(),
                            isMandatory = mandatory,
                            administrationDate = date.trim(),
                            boosterDueDate = booster.trim()
                        )
                    )
                },
                enabled = name.isNotBlank() && dateCheck.isValid && boosterCheck.isValid
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddDocumentDialog(
    onDismiss: () -> Unit,
    onAdd: (MedicalDocumentEntry) -> Unit
) {
    val context = LocalContext.current
    val docTypes = remember(context) { ClinicalPresets.documentTypes(context) }
    val specialties = remember(context) { ClinicalPresets.medicalSpecialties(context) }
    val defaultSpecialty = stringResource(R.string.dialog_document_default_specialty)

    var title by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf(defaultSpecialty) }
    var docType by remember { mutableStateOf(docTypes.first()) }
    var date by remember { mutableStateOf(VaultRepository.nowIso().take(10)) }
    var facility by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }

    val dateCheck = remember(date) { FieldValidators.validateIsoDate(date, required = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_document_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.dialog_document_title_input)) },
                    singleLine = true
                )
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_document_specialty_input),
                    value = specialty,
                    onValueChange = { specialty = it },
                    suggestions = specialties
                )
                ClinicalDropdownField(
                    label = stringResource(R.string.dialog_document_type_input),
                    selectedValue = docType,
                    options = docTypes,
                    onSelected = { docType = it }
                )
                DatePickerField(
                    label = stringResource(R.string.dialog_document_date_input),
                    value = date,
                    onValueSelected = { date = it },
                    checkResult = dateCheck
                )
                OutlinedTextField(
                    value = facility,
                    onValueChange = { facility = it },
                    label = { Text(stringResource(R.string.dialog_document_facility_input)) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text(stringResource(R.string.dialog_document_summary_input)) },
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        MedicalDocumentEntry(
                            title = title.trim(),
                            specialtyTag = specialty.trim(),
                            docType = docType.trim(),
                            dateIso = date.trim(),
                            facilityOrDoctor = facility.trim(),
                            summaryText = summary.trim()
                        )
                    )
                },
                enabled = title.isNotBlank() && dateCheck.isValid
            ) { Text(stringResource(R.string.dialog_document_archive_btn)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
fun AddVitalDialog(
    onDismiss: () -> Unit,
    onAdd: (VitalMeasurement) -> Unit,
    initialSys: String = "",
    initialDia: String = "",
    initialHr: String = "",
    initialGlucose: String = "",
    initialWeight: String = "",
    initialSpo2: String = "",
    initialTemp: String = "",
    initialNote: String = ""
) {
    val labelSys = stringResource(R.string.validator_label_sys)
    val labelDia = stringResource(R.string.validator_label_dia)
    val labelHr = stringResource(R.string.validator_label_hr)
    val labelGlucose = stringResource(R.string.validator_label_glucose)
    val labelWeight = stringResource(R.string.validator_label_weight)
    val labelHeight = stringResource(R.string.validator_label_height)
    val labelSpo2 = stringResource(R.string.validator_label_spo2)
    val labelTemp = stringResource(R.string.validator_label_temp)

    var sys by remember { mutableStateOf(initialSys) }
    var dia by remember { mutableStateOf(initialDia) }
    var hr by remember { mutableStateOf(initialHr) }
    var glucose by remember { mutableStateOf(initialGlucose) }
    var weight by remember { mutableStateOf(initialWeight) }
    var height by remember { mutableStateOf("") }
    var temp by remember { mutableStateOf(initialTemp) }
    var spo2 by remember { mutableStateOf(initialSpo2) }
    var note by remember { mutableStateOf(initialNote) }

    val sysCheck = remember(sys, labelSys) { FieldValidators.validateIntRange(sys, 50, 260, labelSys) }
    val diaCheck = remember(dia, labelDia) { FieldValidators.validateIntRange(dia, 30, 160, labelDia) }
    val bpPairCheck = remember(sys, dia) { FieldValidators.validateBloodPressurePair(sys, dia) }
    val effectiveSysCheck = if (!sysCheck.isValid) sysCheck else bpPairCheck
    val hrCheck = remember(hr, labelHr) { FieldValidators.validateIntRange(hr, 25, 240, labelHr) }
    val glucoseCheck = remember(glucose, labelGlucose) { FieldValidators.validateIntRange(glucose, 20, 600, labelGlucose) }
    val weightCheck = remember(weight, labelWeight) { FieldValidators.validateDoubleRange(weight, 1.5, 350.0, labelWeight) }
    val heightCheck = remember(height, labelHeight) { FieldValidators.validateIntRange(height, 30, 250, labelHeight) }
    val spo2Check = remember(spo2, labelSpo2) { FieldValidators.validateIntRange(spo2, 50, 100, labelSpo2) }
    val tempCheck = remember(temp, labelTemp) { FieldValidators.validateDoubleRange(temp, 33.0, 43.0, labelTemp) }

    val hasAnyValue = listOf(sys, dia, hr, glucose, weight, height, spo2, temp, note).any { it.isNotBlank() }
    val allValid = effectiveSysCheck.isValid && diaCheck.isValid && hrCheck.isValid &&
        glucoseCheck.isValid && weightCheck.isValid && heightCheck.isValid && spo2Check.isValid && tempCheck.isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_vital_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sys,
                        onValueChange = { sys = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_sys_input)) },
                        trailingIcon = { MedicalTermInfoButton("PA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !effectiveSysCheck.isValid,
                        supportingText = { ValidatedSupportingText(effectiveSysCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dia,
                        onValueChange = { dia = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_dia_input)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !diaCheck.isValid,
                        supportingText = { ValidatedSupportingText(diaCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hr,
                        onValueChange = { hr = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_hr_input)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !hrCheck.isValid,
                        supportingText = { ValidatedSupportingText(hrCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = glucose,
                        onValueChange = { glucose = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_glucose_input)) },
                        trailingIcon = { MedicalTermInfoButton("GLICEMIA") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !glucoseCheck.isValid,
                        supportingText = { ValidatedSupportingText(glucoseCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it },
                        label = { Text(stringResource(R.string.dialog_vital_weight_input)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = !weightCheck.isValid,
                        supportingText = { ValidatedSupportingText(weightCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_height_input)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !heightCheck.isValid,
                        supportingText = { ValidatedSupportingText(heightCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = spo2,
                        onValueChange = { spo2 = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.dialog_vital_spo2_input)) },
                        trailingIcon = { MedicalTermInfoButton("SPO2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !spo2Check.isValid,
                        supportingText = { ValidatedSupportingText(spo2Check) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = temp,
                        onValueChange = { temp = it },
                        label = { Text(stringResource(R.string.dialog_vital_temp_input)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = !tempCheck.isValid,
                        supportingText = { ValidatedSupportingText(tempCheck) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.dialog_vital_notes_input)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = hasAnyValue && allValid,
                onClick = {
                    onAdd(
                        VitalMeasurement(
                            timestampIso = VaultRepository.nowIso().take(16),
                            systolicMmHg = sys.toIntOrNull(),
                            diastolicMmHg = dia.toIntOrNull(),
                            heartRateBpm = hr.toIntOrNull(),
                            glucoseMgDl = glucose.toIntOrNull(),
                            weightKg = weight.replace(",", ".").toDoubleOrNull(),
                            heightCm = height.toIntOrNull(),
                            temperatureC = temp.replace(",", ".").toDoubleOrNull(),
                            spo2Percent = spo2.toIntOrNull(),
                            symptomNote = note.trim()
                        )
                    )
                }
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
