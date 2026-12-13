package it.cryptocare.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.model.*
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.ClinicalDropdownField
import it.cryptocare.ui.components.MedicalGlossaryDialog
import it.cryptocare.ui.components.MedicalTermInfoButton
import it.cryptocare.ui.components.ValidatedSupportingText
import it.cryptocare.ui.theme.EmergencyRed
import it.cryptocare.ui.theme.JetBrainsMono
import it.cryptocare.ui.theme.accessibleMinTouchHeight

private enum class HealthSectionFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    ADMIN(R.string.filter_admin),
    CLINICAL(R.string.filter_clinical),
    THERAPIES(R.string.filter_therapies),
    VACCINES(R.string.filter_vaccines),
    DOCUMENTS(R.string.filter_documents),
    VITALS(R.string.filter_vitals),
    DONATION_ICE(R.string.filter_donation_ice)
}

@Composable
fun HealthRecordDashboard(
    profile: FamilyProfile,
    wizardPromptEnabled: Boolean,
    onSetWizardPromptEnabled: (Boolean) -> Unit,
    onLaunchCompilationWizard: () -> Unit,
    onUpdateProfile: ((FamilyProfile) -> FamilyProfile, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf(HealthSectionFilter.ALL) }

    var showEditAdmin by remember { mutableStateOf(false) }
    var showAddExemption by remember { mutableStateOf(false) }
    var showAddAllergy by remember { mutableStateOf(false) }
    var showAddDevice by remember { mutableStateOf(false) }
    var showAddMed by remember { mutableStateOf(false) }
    var showAddVac by remember { mutableStateOf(false) }
    var showAddDoc by remember { mutableStateOf(false) }
    var showAddVital by remember { mutableStateOf(false) }
    var showAddIce by remember { mutableStateOf(false) }
    var showEditClinicalBasic by remember { mutableStateOf(false) }
    var showEditDonation by remember { mutableStateOf(false) }
    var showGlossary by remember { mutableStateOf(false) }

    val q = searchQuery.trim().lowercase()

    Column(modifier = modifier.fillMaxSize()) {
        // Search + section pills
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.dashboard_search_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.dashboard_clear_search_cd))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("health_search_input")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = onLaunchCompilationWizard,
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AutoFixHigh,
                                contentDescription = stringResource(R.string.dashboard_open_wizard_cd),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        label = { Text(stringResource(R.string.dashboard_wizard_chip), fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("dashboard_wizard_chip")
                    )
                }
                items(HealthSectionFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedSection == filter,
                        onClick = { selectedSection = filter },
                        label = { Text(stringResource(filter.labelRes)) }
                    )
                }
            }
        }

        val completion = remember(profile) { ProfileCompletionEvaluator.evaluate(profile) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (wizardPromptEnabled) {
                item {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compilation_wizard_banner_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.dashboard_wizard_banner_title,
                                            completion.completedSteps,
                                            completion.totalSteps
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                }
                                TextButton(
                                    onClick = { onSetWizardPromptEnabled(false) },
                                    modifier = Modifier.testTag("dismiss_compilation_wizard_banner")
                                ) {
                                    Text(stringResource(R.string.dashboard_wizard_banner_skip))
                                }
                            }
                            LinearProgressIndicator(
                                progress = { completion.completedSteps.toFloat() / completion.totalSteps },
                                modifier = Modifier.fillMaxWidth().height(6.dp)
                            )
                            Text(
                                text = if (completion.isComplete) {
                                    stringResource(R.string.dashboard_wizard_banner_complete, profile.displayName)
                                } else {
                                    stringResource(R.string.dashboard_wizard_banner_incomplete, profile.displayName)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Button(
                                onClick = onLaunchCompilationWizard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = accessibleMinTouchHeight())
                                    .testTag("launch_compilation_wizard_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        completion.completedSteps == 0 -> stringResource(R.string.dashboard_wizard_btn_start)
                                        completion.isComplete -> stringResource(R.string.dashboard_wizard_btn_update)
                                        else -> stringResource(
                                            R.string.dashboard_wizard_btn_resume,
                                            completion.completedSteps,
                                            completion.totalSteps
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { showGlossary = true },
                    modifier = Modifier.fillMaxWidth().testTag("health_glossary_tip_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.dashboard_glossary_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // 1. Dati Amministrativi & Assistenziali
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.ADMIN) {
                val adminMatches = q.isEmpty() ||
                    profile.adminData.codiceFiscale.lowercase().contains(q) ||
                    profile.adminData.mmgPlsName.lowercase().contains(q) ||
                    profile.adminData.asl.lowercase().contains(q) ||
                    profile.adminData.exemptions.any { it.code.lowercase().contains(q) || it.description.lowercase().contains(q) }

                if (adminMatches) {
                    item {
                        SectionCard(
                            title = stringResource(R.string.section_admin_title),
                            icon = Icons.Filled.Badge,
                            actionLabel = stringResource(R.string.common_edit),
                            onAction = { showEditAdmin = true }
                        ) {
                            KeyValueLine(
                                stringResource(R.string.admin_cf_label),
                                profile.adminData.codiceFiscale.ifBlank { stringResource(R.string.common_not_entered) },
                                mono = true
                            )
                            KeyValueLine(
                                stringResource(R.string.admin_team_label),
                                stringResource(
                                    R.string.admin_team_value,
                                    profile.adminData.tesseraSanitariaNumber.ifBlank { stringResource(R.string.common_not_available) },
                                    profile.adminData.tesseraExpiry.ifBlank { "-" }
                                ),
                                mono = true,
                                helpTermKey = "TEAM"
                            )
                            KeyValueLine(
                                stringResource(R.string.admin_asl_label),
                                profile.adminData.asl.ifBlank { stringResource(R.string.common_not_specified_f) }
                            )
                            KeyValueLine(
                                stringResource(R.string.admin_mmg_label),
                                profile.adminData.mmgPlsName.ifBlank { stringResource(R.string.common_not_specified) },
                                helpTermKey = "MMG_PLS"
                            )
                            if (profile.adminData.mmgPlsPhone.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        stringResource(R.string.admin_hours_value, profile.adminData.mmgPlsHours.ifBlank { "-" }),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.adminData.mmgPlsPhone}")))
                                    }) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(profile.adminData.mmgPlsPhone)
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.admin_exemptions_title), style = MaterialTheme.typography.titleSmall)
                                    MedicalTermInfoButton("ESENZIONE")
                                }
                                TextButton(onClick = { showAddExemption = true }) {
                                    Text(stringResource(R.string.admin_add_exemption_btn))
                                }
                            }
                            if (profile.adminData.exemptions.isEmpty()) {
                                Text(
                                    stringResource(R.string.admin_no_exemptions),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                profile.adminData.exemptions.forEach { ex ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.admin_exemption_row,
                                                ex.code,
                                                ex.description,
                                                ex.expiryDate.ifBlank { "-" }
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            onUpdateProfile(
                                                { p -> p.copy(adminData = p.adminData.copy(exemptions = p.adminData.exemptions.filterNot { it.id == ex.id })) },
                                                context.getString(R.string.banner_exemption_removed)
                                            )
                                        }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.admin_delete_exemption_cd),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quadro Clinico & Anamnesi
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.CLINICAL) {
                val clinMatches = q.isEmpty() ||
                    profile.clinicalData.bloodGroupRh.lowercase().contains(q) ||
                    profile.clinicalData.allergies.any { it.allergen.lowercase().contains(q) || it.reaction.lowercase().contains(q) } ||
                    profile.clinicalData.chronicConditions.any { it.lowercase().contains(q) } ||
                    profile.clinicalData.implantedDevices.any { it.name.lowercase().contains(q) }

                if (clinMatches) {
                    item {
                        SectionCard(
                            title = stringResource(R.string.section_clinical_title),
                            icon = Icons.Filled.MedicalInformation,
                            actionLabel = stringResource(R.string.clinical_action_anamnesis),
                            onAction = { showEditClinicalBasic = true }
                        ) {
                            val bloodDisplay = when {
                                profile.clinicalData.bloodGroupRh.isBlank() -> stringResource(R.string.common_not_specified)
                                profile.clinicalData.bloodGroupRh.equals("Non noto", ignoreCase = true) ||
                                    profile.clinicalData.bloodGroupRh.equals("Unknown", ignoreCase = true) -> stringResource(R.string.common_unknown)
                                else -> profile.clinicalData.bloodGroupRh
                            }
                            KeyValueLine(
                                stringResource(R.string.clinical_blood_group_label),
                                bloodDisplay,
                                highlight = true,
                                helpTermKey = "GRUPPO_RH"
                            )
                            KeyValueLine(
                                stringResource(R.string.clinical_chronic_label),
                                profile.clinicalData.chronicConditions.joinToString().ifBlank { stringResource(R.string.common_none_f) }
                            )
                            KeyValueLine(
                                stringResource(R.string.clinical_past_surgeries_label),
                                (profile.clinicalData.pastConditions + profile.clinicalData.surgeriesAndHospitalizations)
                                    .joinToString("; ")
                                    .ifBlank { stringResource(R.string.common_none) }
                            )
                            KeyValueLine(
                                stringResource(R.string.clinical_family_history_label),
                                profile.clinicalData.familyHistory.joinToString("; ").ifBlank { stringResource(R.string.common_not_entered_f) }
                            )

                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.clinical_allergies_title), style = MaterialTheme.typography.titleSmall)
                                    MedicalTermInfoButton("ANAFILASSI")
                                }
                                TextButton(onClick = { showAddAllergy = true }) {
                                    Text(stringResource(R.string.clinical_add_allergy_btn))
                                }
                            }
                            if (profile.clinicalData.allergies.isEmpty()) {
                                Text(
                                    stringResource(R.string.clinical_no_allergies),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                profile.clinicalData.allergies.forEach { al ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        val isCrit = al.severity == AllergySeverity.CRITICA
                                        val sevLabel = stringResource(al.severity.labelRes)
                                        Text(
                                            "• ${al.allergen} ($sevLabel)${if (al.reaction.isNotBlank()) " — ${al.reaction}" else ""}",
                                            color = if (isCrit) EmergencyRed else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isCrit) FontWeight.SemiBold else FontWeight.Normal,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            onUpdateProfile(
                                                { p -> p.copy(clinicalData = p.clinicalData.copy(allergies = p.clinicalData.allergies.filterNot { it.id == al.id })) },
                                                context.getString(R.string.banner_allergy_removed)
                                            )
                                        }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.clinical_delete_allergy_cd),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.clinical_devices_title), style = MaterialTheme.typography.titleSmall)
                                    MedicalTermInfoButton("ALERT_RMN")
                                }
                                TextButton(onClick = { showAddDevice = true }) {
                                    Text(stringResource(R.string.clinical_add_device_btn))
                                }
                            }
                            val mriTag = stringResource(R.string.clinical_device_mri_tag)
                            val naLabel = stringResource(R.string.common_not_available)
                            profile.clinicalData.implantedDevices.forEach { dev ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "• ${dev.name} (${dev.modelLot.ifBlank { naLabel }})${if (dev.mriWarning) mriTag else ""}",
                                        color = if (dev.mriWarning) EmergencyRed else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        onUpdateProfile(
                                            { p -> p.copy(clinicalData = p.clinicalData.copy(implantedDevices = p.clinicalData.implantedDevices.filterNot { it.id == dev.id })) },
                                            context.getString(R.string.banner_device_removed)
                                        )
                                    }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = stringResource(R.string.clinical_delete_device_cd),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Terapie Farmacologiche
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.THERAPIES) {
                val filteredMeds = profile.medications.filter {
                    q.isEmpty() || it.drugName.lowercase().contains(q) || it.activeIngredient.lowercase().contains(q)
                }
                if (q.isEmpty() || filteredMeds.isNotEmpty()) {
                    item {
                        SectionCard(
                            title = stringResource(R.string.section_therapies_title),
                            icon = Icons.Filled.Medication,
                            actionLabel = stringResource(R.string.therapies_add_btn),
                            onAction = { showAddMed = true },
                            helpTermKey = "PRINCIPIO_ATTIVO"
                        ) {
                            if (filteredMeds.isEmpty()) {
                                Text(
                                    stringResource(R.string.therapies_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val lifesavingTag = stringResource(R.string.therapies_lifesaving_tag)
                                filteredMeds.forEach { med ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                    ) {
                                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${med.drugName}${if (med.isCriticalForEmergency) lifesavingTag else ""}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (med.isCriticalForEmergency) EmergencyRed else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${med.activeIngredient} • ${med.dosage} • ${med.posologySchedule}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                if (med.adverseEffectsNotes.isNotBlank()) {
                                                    Text(
                                                        stringResource(R.string.therapies_notes_prefix, med.adverseEffectsNotes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Checkbox(
                                                checked = med.isActive,
                                                onCheckedChange = { active ->
                                                    onUpdateProfile({ p ->
                                                        p.copy(medications = p.medications.map { if (it.id == med.id) it.copy(isActive = active) else it })
                                                    }, null)
                                                }
                                            )
                                            IconButton(onClick = {
                                                onUpdateProfile(
                                                    { p -> p.copy(medications = p.medications.filterNot { it.id == med.id }) },
                                                    context.getString(R.string.banner_therapy_removed)
                                                )
                                            }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.therapies_delete_cd))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Libretto Vaccinale
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.VACCINES) {
                val filteredVac = profile.vaccinations.filter { q.isEmpty() || it.vaccineName.lowercase().contains(q) }
                if (q.isEmpty() || filteredVac.isNotEmpty()) {
                    item {
                        SectionCard(
                            title = stringResource(R.string.section_vaccines_title),
                            icon = Icons.Filled.Vaccines,
                            actionLabel = stringResource(R.string.vaccines_add_btn),
                            onAction = { showAddVac = true }
                        ) {
                            if (filteredVac.isEmpty()) {
                                Text(
                                    stringResource(R.string.vaccines_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                filteredVac.forEach { vac ->
                                    val tag = stringResource(
                                        if (vac.isMandatory) R.string.vaccines_mandatory_tag else R.string.vaccines_optional_tag
                                    )
                                    val boosterSuffix = if (vac.boosterDueDate.isNotBlank()) {
                                        stringResource(R.string.vaccines_booster_suffix, vac.boosterDueDate)
                                    } else ""
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${vac.vaccineName} $tag",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                stringResource(R.string.vaccines_administered, vac.administrationDate) + boosterSuffix,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = {
                                            onUpdateProfile(
                                                { p -> p.copy(vaccinations = p.vaccinations.filterNot { it.id == vac.id }) },
                                                context.getString(R.string.banner_vaccine_removed)
                                            )
                                        }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.vaccines_delete_cd))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Archivio Referti & Documenti
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.DOCUMENTS) {
                val filteredDocs = profile.documents.filter {
                    q.isEmpty() || it.title.lowercase().contains(q) || it.specialtyTag.lowercase().contains(q) || it.summaryText.lowercase().contains(q)
                }
                if (q.isEmpty() || filteredDocs.isNotEmpty()) {
                    item {
                        SectionCard(
                            title = stringResource(R.string.section_documents_title),
                            icon = Icons.Filled.Description,
                            actionLabel = stringResource(R.string.documents_add_btn),
                            onAction = { showAddDoc = true }
                        ) {
                            if (filteredDocs.isEmpty()) {
                                Text(
                                    stringResource(R.string.documents_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                filteredDocs.sortedByDescending { it.dateIso }.forEach { doc ->
                                    OutlinedCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                AssistChip(onClick = {}, label = { Text("${doc.specialtyTag} • ${doc.docType}") })
                                                Text(doc.dateIso, style = MaterialTheme.typography.labelSmall)
                                            }
                                            Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                            if (doc.facilityOrDoctor.isNotBlank()) {
                                                Text(doc.facilityOrDoctor, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Text(doc.summaryText, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Diario Parametri Vitali & Sintomi
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.VITALS) {
                item {
                    SectionCard(
                        title = stringResource(R.string.section_vitals_title),
                        icon = Icons.Filled.MonitorHeart,
                        actionLabel = stringResource(R.string.vitals_add_btn),
                        onAction = { showAddVital = true },
                        helpTermKey = "PA"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.vitals_legend_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.vitals_legend_pa_fc), style = MaterialTheme.typography.labelSmall)
                                MedicalTermInfoButton("PA")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.vitals_legend_glucose), style = MaterialTheme.typography.labelSmall)
                                MedicalTermInfoButton("GLICEMIA")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.vitals_legend_spo2_bmi), style = MaterialTheme.typography.labelSmall)
                                MedicalTermInfoButton("SPO2")
                            }
                        }
                        if (profile.vitals.isEmpty()) {
                            Text(
                                stringResource(R.string.vitals_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            VitalsTrendChart(vitals = profile.vitals)
                            Spacer(Modifier.height(8.dp))
                            profile.vitals.sortedByDescending { it.timestampIso }.take(5).forEach { v ->
                                val bmi = if (v.weightKg != null && v.heightCm != null && v.heightCm > 0) {
                                    val hm = v.heightCm / 100.0
                                    stringResource(R.string.vitals_bmi_fmt, v.weightKg / (hm * hm))
                                } else ""
                                Text(
                                    text = stringResource(
                                        R.string.vitals_row_fmt,
                                        v.timestampIso.replace("T", " "),
                                        v.systolicMmHg?.toString() ?: "-",
                                        v.diastolicMmHg?.toString() ?: "-",
                                        v.heartRateBpm?.toString() ?: "-",
                                        v.glucoseMgDl?.toString() ?: "-",
                                        v.spo2Percent?.toString() ?: "-",
                                        bmi,
                                        if (v.symptomNote.isNotBlank()) " — ${v.symptomNote}" else ""
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 7. Volontà, Donazione & Contatti ICE
            if (selectedSection == HealthSectionFilter.ALL || selectedSection == HealthSectionFilter.DONATION_ICE) {
                item {
                    val donationOptions = remember(context) { ClinicalPresets.organDonationStatuses(context) }
                    val localizedDeclaration = remember(profile.organDonation.declarationStatus, donationOptions) {
                        val raw = profile.organDonation.declarationStatus
                        val presetIdx = ClinicalPresets.organDonationStatuses.indexOf(raw)
                        when {
                            raw in donationOptions -> raw
                            presetIdx in donationOptions.indices -> donationOptions[presetIdx]
                            else -> raw
                        }
                    }
                    SectionCard(
                        title = stringResource(R.string.section_donation_ice_title),
                        icon = Icons.Filled.Favorite,
                        actionLabel = stringResource(R.string.donation_edit_btn),
                        onAction = { showEditDonation = true },
                        helpTermKey = "DAT"
                    ) {
                        KeyValueLine(stringResource(R.string.donation_organs_label), localizedDeclaration)
                        if (profile.organDonation.donorCardRef.isNotBlank()) {
                            KeyValueLine(
                                stringResource(R.string.donation_card_ref_label),
                                profile.organDonation.donorCardRef,
                                mono = true
                            )
                        }
                        if (profile.organDonation.datNotes.isNotBlank()) {
                            KeyValueLine(
                                stringResource(R.string.donation_dat_notes_label),
                                profile.organDonation.datNotes,
                                helpTermKey = "DAT"
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.ice_section_title), style = MaterialTheme.typography.titleSmall)
                                MedicalTermInfoButton("ICE")
                            }
                            TextButton(onClick = { showAddIce = true }) {
                                Text(stringResource(R.string.ice_add_btn))
                            }
                        }
                        profile.iceContacts.forEach { ice ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("• ${ice.relationLabel}: ${ice.phoneNumber}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = {
                                    onUpdateProfile(
                                        { p -> p.copy(iceContacts = p.iceContacts.filterNot { it.id == ice.id }) },
                                        context.getString(R.string.banner_ice_removed)
                                    )
                                }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.ice_delete_cd),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // Dialogs
    if (showEditAdmin) {
        EditAdminDataDialog(
            initial = profile.adminData,
            onDismiss = { showEditAdmin = false },
            onSave = { updated ->
                onUpdateProfile({ it.copy(adminData = updated) }, context.getString(R.string.banner_admin_saved))
                showEditAdmin = false
            }
        )
    }
    if (showAddExemption) {
        AddExemptionDialog(
            onDismiss = { showAddExemption = false },
            onAdd = { ex ->
                onUpdateProfile(
                    { it.copy(adminData = it.adminData.copy(exemptions = it.adminData.exemptions + ex)) },
                    context.getString(R.string.banner_exemption_added)
                )
                showAddExemption = false
            }
        )
    }
    if (showAddAllergy) {
        AddAllergyDialog(
            onDismiss = { showAddAllergy = false },
            onAdd = { al ->
                onUpdateProfile(
                    { it.copy(clinicalData = it.clinicalData.copy(allergies = it.clinicalData.allergies + al)) },
                    context.getString(R.string.banner_allergy_added)
                )
                showAddAllergy = false
            }
        )
    }
    if (showAddDevice) {
        AddDeviceDialog(
            onDismiss = { showAddDevice = false },
            onAdd = { dev ->
                onUpdateProfile(
                    { it.copy(clinicalData = it.clinicalData.copy(implantedDevices = it.clinicalData.implantedDevices + dev)) },
                    context.getString(R.string.banner_device_added)
                )
                showAddDevice = false
            }
        )
    }
    if (showAddMed) {
        AddMedicationDialog(
            onDismiss = { showAddMed = false },
            onAdd = { med ->
                onUpdateProfile(
                    { it.copy(medications = it.medications + med) },
                    context.getString(R.string.banner_therapy_added)
                )
                showAddMed = false
            }
        )
    }
    if (showAddVac) {
        AddVaccinationDialog(
            onDismiss = { showAddVac = false },
            onAdd = { vac ->
                onUpdateProfile(
                    { it.copy(vaccinations = it.vaccinations + vac) },
                    context.getString(R.string.banner_vaccine_added)
                )
                showAddVac = false
            }
        )
    }
    if (showAddDoc) {
        AddDocumentDialog(
            onDismiss = { showAddDoc = false },
            onAdd = { doc ->
                onUpdateProfile(
                    { it.copy(documents = it.documents + doc) },
                    context.getString(R.string.banner_document_archived)
                )
                showAddDoc = false
            }
        )
    }
    if (showAddVital) {
        AddVitalDialog(
            onDismiss = { showAddVital = false },
            onAdd = { vit ->
                onUpdateProfile(
                    { it.copy(vitals = it.vitals + vit) },
                    context.getString(R.string.banner_vital_saved)
                )
                showAddVital = false
            }
        )
    }
    if (showAddIce) {
        val iceSuggestions = remember(context) { ClinicalPresets.iceRelationSuggestions(context) }
        var rel by remember { mutableStateOf(iceSuggestions.first()) }
        var phone by remember { mutableStateOf("") }
        val phoneCheck = remember(phone) { FieldValidators.validatePhone(phone, required = true) }
        AlertDialog(
            onDismissRequest = { showAddIce = false },
            title = { Text(stringResource(R.string.dialog_add_ice_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClinicalAutocompleteField(
                        label = stringResource(R.string.dialog_ice_role_anonymized),
                        value = rel,
                        onValueChange = { rel = it },
                        suggestions = iceSuggestions
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(stringResource(R.string.dialog_ice_phone_hint)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                        ),
                        isError = phone.isNotEmpty() && !phoneCheck.isValid,
                        supportingText = { if (phone.isNotEmpty()) ValidatedSupportingText(phoneCheck) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(
                            { it.copy(iceContacts = it.iceContacts + IceContact(relationLabel = rel.trim(), phoneNumber = phone.trim())) },
                            context.getString(R.string.banner_ice_saved)
                        )
                        showAddIce = false
                    },
                    enabled = rel.isNotBlank() && phoneCheck.isValid
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { showAddIce = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showEditClinicalBasic) {
        val bloodGroups = remember(context) { ClinicalPresets.bloodGroups(context) }
        val chronicSuggestions = remember(context) { ClinicalPresets.chronicConditionSuggestions(context) }
        var blood by remember {
            mutableStateOf(
                if (profile.clinicalData.bloodGroupRh in bloodGroups) {
                    profile.clinicalData.bloodGroupRh
                } else {
                    bloodGroups.last()
                }
            )
        }
        var chronicList by remember { mutableStateOf(profile.clinicalData.chronicConditions) }
        var newChronicInput by remember { mutableStateOf("") }
        var familyHist by remember { mutableStateOf(profile.clinicalData.familyHistory.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { showEditClinicalBasic = false },
            title = { Text(stringResource(R.string.dialog_edit_clinical_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClinicalDropdownField(
                        label = stringResource(R.string.clinical_blood_group_label),
                        selectedValue = blood,
                        options = bloodGroups,
                        onSelected = { blood = it },
                        trailingHelpTermKey = "GRUPPO_RH"
                    )
                    Text(stringResource(R.string.dialog_chronic_list_label), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ClinicalAutocompleteField(
                            label = stringResource(R.string.dialog_add_chronic_label),
                            value = newChronicInput,
                            onValueChange = { newChronicInput = it },
                            suggestions = chronicSuggestions,
                            modifier = Modifier.weight(1f),
                            onSuggestionPicked = { picked ->
                                if (picked.isNotBlank() && picked !in chronicList) {
                                    chronicList = chronicList + picked
                                    newChronicInput = ""
                                }
                            }
                        )
                        FilledTonalButton(
                            onClick = {
                                val trimmed = newChronicInput.trim()
                                if (trimmed.isNotBlank() && trimmed !in chronicList) {
                                    chronicList = chronicList + trimmed
                                    newChronicInput = ""
                                }
                            },
                            enabled = newChronicInput.isNotBlank()
                        ) { Text(stringResource(R.string.common_plus)) }
                    }
                    if (chronicList.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(chronicList) { cond ->
                                InputChip(
                                    selected = true,
                                    onClick = { chronicList = chronicList - cond },
                                    label = { Text(cond, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.common_remove_item, cond),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = familyHist,
                        onValueChange = { familyHist = it },
                        label = { Text(stringResource(R.string.dialog_family_history_input)) }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val pendingExtra = newChronicInput.trim().takeIf { it.isNotBlank() && it !in chronicList }
                    val finalChronic = if (pendingExtra != null) chronicList + pendingExtra else chronicList
                    onUpdateProfile({
                        it.copy(
                            clinicalData = it.clinicalData.copy(
                                bloodGroupRh = if (blood == bloodGroups.last()) "" else blood,
                                chronicConditions = finalChronic,
                                familyHistory = familyHist.split(",").map(String::trim).filter(String::isNotBlank)
                            )
                        )
                    }, context.getString(R.string.banner_clinical_updated))
                    showEditClinicalBasic = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { showEditClinicalBasic = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showEditDonation) {
        val donationOptions = remember(context) { ClinicalPresets.organDonationStatuses(context) }
        var status by remember {
            mutableStateOf(
                when {
                    profile.organDonation.declarationStatus in donationOptions -> profile.organDonation.declarationStatus
                    else -> {
                        val idx = ClinicalPresets.organDonationStatuses.indexOf(profile.organDonation.declarationStatus)
                        if (idx in donationOptions.indices) donationOptions[idx] else donationOptions.last()
                    }
                }
            )
        }
        var cardRef by remember { mutableStateOf(profile.organDonation.donorCardRef) }
        var dat by remember { mutableStateOf(profile.organDonation.datNotes) }
        AlertDialog(
            onDismissRequest = { showEditDonation = false },
            title = { Text(stringResource(R.string.dialog_edit_donation_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClinicalDropdownField(
                        label = stringResource(R.string.dialog_donation_declaration_label),
                        selectedValue = status,
                        options = donationOptions,
                        onSelected = { status = it },
                        trailingHelpTermKey = "DAT"
                    )
                    OutlinedTextField(
                        value = cardRef,
                        onValueChange = { cardRef = it },
                        label = { Text(stringResource(R.string.dialog_donation_card_ref_input)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dat,
                        onValueChange = { dat = it },
                        label = { Text(stringResource(R.string.dialog_dat_notes_input)) },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile({
                        it.copy(organDonation = OrganDonationWishes(status.trim(), cardRef.trim(), dat.trim()))
                    }, context.getString(R.string.banner_donation_saved))
                    showEditDonation = false
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { showEditDonation = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showGlossary) {
        MedicalGlossaryDialog(onDismiss = { showGlossary = false })
    }
}

@Composable
private fun VitalsTrendChart(vitals: List<VitalMeasurement>) {
    val points = vitals.sortedBy { it.timestampIso }.takeLast(8)
    val sysValues = points.mapNotNull { it.systolicMmHg?.toFloat() }
    val diaValues = points.mapNotNull { it.diastolicMmHg?.toFloat() }
    if (sysValues.size < 2) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column {
        Text(stringResource(R.string.vitals_chart_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val minV = 50f
            val maxV = 180f
            val stepX = size.width / (sysValues.size - 1).coerceAtLeast(1)

            // Reference horizontal lines
            listOf(80f, 120f, 140f).forEach { ref ->
                val y = size.height - ((ref - minV) / (maxV - minV)) * size.height
                drawLine(color = gridColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.5f)
            }

            val sysPath = Path()
            sysValues.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - ((v.coerceIn(minV, maxV) - minV) / (maxV - minV)) * size.height
                if (i == 0) sysPath.moveTo(x, y) else sysPath.lineTo(x, y)
                drawCircle(color = primaryColor, radius = 6f, center = Offset(x, y))
            }
            drawPath(path = sysPath, color = primaryColor, style = Stroke(width = 4f))

            if (diaValues.size == sysValues.size) {
                val diaPath = Path()
                diaValues.forEachIndexed { i, v ->
                    val x = i * stepX
                    val y = size.height - ((v.coerceIn(minV, maxV) - minV) / (maxV - minV)) * size.height
                    if (i == 0) diaPath.moveTo(x, y) else diaPath.lineTo(x, y)
                    drawCircle(color = secondaryColor, radius = 5f, center = Offset(x, y))
                }
                drawPath(path = diaPath, color = secondaryColor, style = Stroke(width = 3f))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    actionLabel: String,
    onAction: () -> Unit,
    helpTermKey: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    if (helpTermKey != null) {
                        MedicalTermInfoButton(helpTermKey)
                    }
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
            content()
        }
    }
}

@Composable
private fun KeyValueLine(
    label: String,
    value: String,
    mono: Boolean = false,
    highlight: Boolean = false,
    helpTermKey: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(0.47f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
            if (helpTermKey != null) {
                MedicalTermInfoButton(helpTermKey)
            }
        }
        Text(
            text = value,
            style = if (mono) MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono) else MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.53f)
        )
    }
}
