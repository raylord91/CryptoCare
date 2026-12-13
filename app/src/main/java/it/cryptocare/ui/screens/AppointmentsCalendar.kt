package it.cryptocare.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.export.DataImporter
import it.cryptocare.export.FileShareHelper
import it.cryptocare.export.IcsGenerator
import it.cryptocare.model.*
import it.cryptocare.notifications.ReminderNotificationHelper
import it.cryptocare.ui.components.ClinicalAutocompleteField
import it.cryptocare.ui.components.DateTimePickerField
import it.cryptocare.ui.components.MedicalTermInfoButton
import it.cryptocare.ui.components.ValidatedSupportingText
import it.cryptocare.ui.theme.JetBrainsMono
import it.cryptocare.ui.theme.accessibleMinTouchHeight

@Composable
fun AppointmentsCalendar(
    profiles: List<FamilyProfile>,
    activeProfile: FamilyProfile,
    onAddAppointment: (AppointmentEntry) -> Unit,
    onToggleCompleted: (appointmentId: String, profileId: String) -> Unit,
    onDeleteAppointment: (appointmentId: String, profileId: String) -> Unit,
    onImportIcsAppointments: (List<AppointmentEntry>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var unifiedFamilyView by remember { mutableStateOf(false) }
    var categoryFilter by remember { mutableStateOf<AppointmentCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var notificationFeedback by remember { mutableStateOf<String?>(null) }

    val importIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val parsed = DataImporter.parseIcsCalendar(raw, activeProfile.id)
            if (parsed.isNotEmpty()) {
                onImportIcsAppointments(parsed)
                notificationFeedback = context.getString(R.string.calendar_import_ics_success, parsed.size)
            } else {
                notificationFeedback = context.getString(R.string.calendar_import_ics_empty)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationFeedback = context.getString(
            if (granted) R.string.calendar_notif_perm_granted else R.string.calendar_notif_perm_denied
        )
    }

    val displayedItems: List<Pair<AppointmentEntry, FamilyProfile>> = remember(
        profiles, activeProfile, unifiedFamilyView, categoryFilter
    ) {
        val raw = if (unifiedFamilyView) {
            profiles.flatMap { p -> p.appointments.map { it to p } }
        } else {
            activeProfile.appointments.map { it to activeProfile }
        }
        raw.filter { (ap, _) -> categoryFilter == null || ap.category == categoryFilter }
            .sortedBy { it.first.dateTimeIso }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.EventAvailable, contentDescription = null) },
                text = { Text(stringResource(R.string.calendar_fab_new)) },
                modifier = Modifier.testTag("add_appointment_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Top controls: Family unified toggle + Import/Export .ics
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Switch(
                        checked = unifiedFamilyView,
                        onCheckedChange = { unifiedFamilyView = it },
                        modifier = Modifier.testTag("unified_family_calendar_switch")
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (unifiedFamilyView) {
                            stringResource(R.string.calendar_family_unified)
                        } else {
                            stringResource(R.string.calendar_only_profile, activeProfile.displayName.substringBefore(" "))
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { importIcsLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .heightIn(min = accessibleMinTouchHeight())
                            .testTag("import_ics_button")
                    ) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.calendar_import_ics_btn))
                    }
                    if (displayedItems.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                val ics = IcsGenerator.generateIcsForAppointments(displayedItems.map { it.first to it.second.displayName })
                                FileShareHelper.openCalendarIcs(context, "cryptocare_agenda.ics", ics)
                            },
                            modifier = Modifier.heightIn(min = accessibleMinTouchHeight())
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.calendar_export_btn))
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                item {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text(stringResource(R.string.calendar_all_count, displayedItems.size)) }
                    )
                }
                items(AppointmentCategory.entries) { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text(stringResource(cat.labelRes)) }
                    )
                }
            }

            if (notificationFeedback != null) {
                AssistChip(
                    onClick = { notificationFeedback = null },
                    label = { Text(notificationFeedback!!) },
                    leadingIcon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null) },
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (displayedItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.EventNote, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.calendar_empty_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.calendar_empty_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(displayedItems, key = { it.first.id }) { (appt, owner) ->
                        AppointmentCard(
                            appointment = appt,
                            ownerName = owner.displayName,
                            showOwnerBadge = unifiedFamilyView,
                            onToggleCompleted = { onToggleCompleted(appt.id, owner.id) },
                            onDelete = { onDeleteAppointment(appt.id, owner.id) },
                            onExportIcs = {
                                val ics = IcsGenerator.generateIcsForAppointment(appt, owner.displayName)
                                FileShareHelper.openCalendarIcs(context, "visita_${appt.id.take(6)}.ics", ics)
                            },
                            onTestLocalNotification = {
                                if (!ReminderNotificationHelper.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val hourSep = context.getString(R.string.common_hour_sep)
                                    val dtFormatted = appt.dateTimeIso.replace("T", " $hourSep ")
                                    val body = buildString {
                                        append(context.getString(R.string.calendar_notif_body_dt, dtFormatted, owner.displayName))
                                        if (appt.cupCode.isNotBlank()) {
                                            append(context.getString(R.string.calendar_notif_body_cup, appt.cupCode))
                                        }
                                        if (appt.preparationChecklist.isNotEmpty()) {
                                            append(context.getString(R.string.calendar_notif_body_prep, appt.preparationChecklist.first()))
                                        }
                                    }
                                    val sent = ReminderNotificationHelper.showAppointmentReminder(
                                        context,
                                        context.getString(R.string.calendar_notif_reminder_title, appt.title),
                                        body
                                    )
                                    notificationFeedback = context.getString(
                                        if (sent) R.string.calendar_notif_sent else R.string.calendar_notif_check_perm
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddAppointmentDialog(
            activeProfileId = activeProfile.id,
            onDismiss = { showAddDialog = false },
            onSave = { entry ->
                onAddAppointment(entry)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AppointmentCard(
    appointment: AppointmentEntry,
    ownerName: String,
    showOwnerBadge: Boolean,
    onToggleCompleted: () -> Unit,
    onDelete: () -> Unit,
    onExportIcs: () -> Unit,
    onTestLocalNotification: () -> Unit
) {
    val hourSep = stringResource(R.string.common_hour_sep)
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(appointment.category.labelRes), style = MaterialTheme.typography.labelSmall) }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showOwnerBadge) {
                        AssistChip(onClick = {}, label = { Text(ownerName.substringBefore(" "), style = MaterialTheme.typography.labelSmall) })
                        Spacer(Modifier.width(4.dp))
                    }
                    Checkbox(checked = appointment.completed, onCheckedChange = { onToggleCompleted() })
                }
            }

            Text(appointment.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = stringResource(
                    R.string.calendar_date_time_line,
                    appointment.dateTimeIso.replace("T", " $hourSep "),
                    stringResource(appointment.recurrence.labelRes)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            if (appointment.category != AppointmentCategory.PRIVATE_SPECIALIST) {
                if (appointment.cupCode.isNotBlank() || appointment.nreCode.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(
                                R.string.calendar_cup_nre_line,
                                appointment.cupCode.ifBlank { "-" },
                                appointment.nreCode.ifBlank { "-" }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        MedicalTermInfoButton("CUP")
                        MedicalTermInfoButton("NRE")
                    }
                }
                if (appointment.facility.isNotBlank()) {
                    Text(
                        stringResource(R.string.calendar_facility_line, appointment.facility, appointment.department),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (appointment.ticketAmount.isNotBlank()) {
                    Text(
                        stringResource(R.string.calendar_ticket_line, appointment.ticketAmount),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                if (appointment.specialistName.isNotBlank()) {
                    Text(
                        stringResource(R.string.calendar_specialist_line, appointment.specialistName, appointment.specialty),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (appointment.clinicAddress.isNotBlank()) {
                    Text(
                        stringResource(R.string.calendar_clinic_line, appointment.clinicAddress, appointment.secretaryPhone),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (appointment.estimatedCost.isNotBlank()) {
                    Text(
                        stringResource(R.string.calendar_cost_line, appointment.estimatedCost),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (appointment.preparationChecklist.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.calendar_prep_checklist_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        appointment.preparationChecklist.forEach { step ->
                            Text("✓ $step", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportIcs,
                    modifier = Modifier.weight(1f).testTag("export_ics_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.calendar_export_ics_btn), style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onTestLocalNotification,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.calendar_notify_btn), style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.calendar_delete_cd))
                }
            }
        }
    }
}

@Composable
fun AddAppointmentDialog(
    activeProfileId: String,
    onDismiss: () -> Unit,
    onSave: (AppointmentEntry) -> Unit,
    initialDraft: AppointmentEntry? = null
) {
    val context = LocalContext.current
    val defaultPrep = stringResource(R.string.dialog_appt_default_prep)
    val titleSuggestions = remember(context) { ClinicalPresets.appointmentTitleSuggestions(context) }
    val specialtySuggestions = remember(context) { ClinicalPresets.medicalSpecialties(context) }

    var title by remember { mutableStateOf(initialDraft?.title.orEmpty()) }
    var category by remember { mutableStateOf(initialDraft?.category ?: AppointmentCategory.CUP_SSN) }
    var dateTimeIso by remember { mutableStateOf(initialDraft?.dateTimeIso?.ifBlank { "2026-12-20T09:30" } ?: "2026-12-20T09:30") }
    var cupCode by remember { mutableStateOf(initialDraft?.cupCode.orEmpty()) }
    var nreCode by remember { mutableStateOf(initialDraft?.nreCode.orEmpty()) }
    var facility by remember { mutableStateOf(initialDraft?.facility.orEmpty()) }
    var department by remember { mutableStateOf(initialDraft?.department.orEmpty()) }
    var ticket by remember { mutableStateOf(initialDraft?.ticketAmount.orEmpty()) }
    var specialist by remember { mutableStateOf(initialDraft?.specialistName.orEmpty()) }
    var specialty by remember { mutableStateOf(initialDraft?.specialty.orEmpty()) }
    var address by remember { mutableStateOf(initialDraft?.clinicAddress.orEmpty()) }
    var secPhone by remember { mutableStateOf(initialDraft?.secretaryPhone.orEmpty()) }
    var cost by remember { mutableStateOf(initialDraft?.estimatedCost.orEmpty()) }
    var prepNotes by remember {
        mutableStateOf(
            initialDraft?.preparationChecklist?.joinToString("; ")?.ifBlank { null } ?: defaultPrep
        )
    }
    var recurrence by remember { mutableStateOf(initialDraft?.recurrence ?: RecurrenceRule.NONE) }
    var rem7d by remember { mutableStateOf(true) }
    var rem24h by remember { mutableStateOf(true) }
    var rem2h by remember { mutableStateOf(true) }

    val cupCheck = remember(cupCode) { FieldValidators.validateCupCode(cupCode) }
    val nreCheck = remember(nreCode) { FieldValidators.validateNreCode(nreCode) }
    val secPhoneCheck = remember(secPhone) { FieldValidators.validatePhone(secPhone) }
    val codesValid = if (category != AppointmentCategory.PRIVATE_SPECIALIST) {
        cupCheck.isValid && nreCheck.isValid
    } else {
        secPhoneCheck.isValid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_appt_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClinicalAutocompleteField(
                    label = stringResource(R.string.dialog_appt_visit_title),
                    value = title,
                    onValueChange = { title = it },
                    suggestions = titleSuggestions
                )
                DateTimePickerField(
                    label = stringResource(R.string.dialog_appt_datetime_label),
                    dateTimeIso = dateTimeIso,
                    onDateTimeSelected = { dateTimeIso = it }
                )

                Text(stringResource(R.string.dialog_appt_category_label), style = MaterialTheme.typography.labelMedium)
                AppointmentCategory.entries.forEach { cat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = category == cat, onClick = { category = cat })
                        Text(stringResource(cat.labelRes), style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (category != AppointmentCategory.PRIVATE_SPECIALIST) {
                    OutlinedTextField(
                        value = cupCode,
                        onValueChange = { cupCode = it.uppercase().replace(" ", "") },
                        label = { Text(stringResource(R.string.dialog_appt_cup_code)) },
                        trailingIcon = { MedicalTermInfoButton("CUP") },
                        isError = !cupCheck.isValid,
                        supportingText = { ValidatedSupportingText(cupCheck) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = nreCode,
                        onValueChange = { if (it.length <= 15) nreCode = it.uppercase().filter(Char::isLetterOrDigit) },
                        label = { Text(stringResource(R.string.dialog_appt_nre_code)) },
                        trailingIcon = { MedicalTermInfoButton("NRE") },
                        isError = !nreCheck.isValid,
                        supportingText = { ValidatedSupportingText(nreCheck) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = facility,
                        onValueChange = { facility = it },
                        label = { Text(stringResource(R.string.dialog_appt_facility)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text(stringResource(R.string.dialog_appt_department)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = ticket,
                        onValueChange = { ticket = it },
                        label = { Text(stringResource(R.string.dialog_appt_ticket)) },
                        singleLine = true
                    )
                } else {
                    OutlinedTextField(
                        value = specialist,
                        onValueChange = { specialist = it },
                        label = { Text(stringResource(R.string.dialog_appt_specialist)) },
                        singleLine = true
                    )
                    ClinicalAutocompleteField(
                        label = stringResource(R.string.dialog_appt_specialty),
                        value = specialty,
                        onValueChange = { specialty = it },
                        suggestions = specialtySuggestions
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(stringResource(R.string.dialog_appt_address)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = secPhone,
                        onValueChange = { secPhone = it },
                        label = { Text(stringResource(R.string.dialog_appt_sec_phone)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                        ),
                        isError = !secPhoneCheck.isValid,
                        supportingText = { ValidatedSupportingText(secPhoneCheck) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = it },
                        label = { Text(stringResource(R.string.dialog_appt_cost)) },
                        singleLine = true
                    )
                }

                Text(stringResource(R.string.dialog_appt_recurrence), style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(RecurrenceRule.NONE, RecurrenceRule.MONTHLY, RecurrenceRule.EVERY_6_MONTHS, RecurrenceRule.YEARLY)) { r ->
                        FilterChip(
                            selected = recurrence == r,
                            onClick = { recurrence = r },
                            label = {
                                Text(
                                    if (r == RecurrenceRule.NONE) stringResource(R.string.recurrence_single)
                                    else stringResource(r.labelRes)
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = prepNotes,
                    onValueChange = { prepNotes = it },
                    label = { Text(stringResource(R.string.dialog_appt_prep_label)) }
                )

                Text(stringResource(R.string.dialog_appt_reminders_label), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = rem7d, onClick = { rem7d = !rem7d }, label = { Text(stringResource(R.string.dialog_appt_rem_7d)) })
                    FilterChip(selected = rem24h, onClick = { rem24h = !rem24h }, label = { Text(stringResource(R.string.dialog_appt_rem_24h)) })
                    FilterChip(selected = rem2h, onClick = { rem2h = !rem2h }, label = { Text(stringResource(R.string.dialog_appt_rem_2h)) })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val reminders = buildList {
                        if (rem7d) add(10080)
                        if (rem24h) add(1440)
                        if (rem2h) add(120)
                    }
                    onSave(
                        AppointmentEntry(
                            profileId = activeProfileId,
                            title = title.trim(),
                            category = category,
                            dateTimeIso = dateTimeIso.trim(),
                            cupCode = cupCode.trim(),
                            nreCode = nreCode.trim(),
                            facility = facility.trim(),
                            department = department.trim(),
                            ticketAmount = ticket.trim(),
                            specialistName = specialist.trim(),
                            specialty = specialty.trim(),
                            clinicAddress = address.trim(),
                            secretaryPhone = secPhone.trim(),
                            estimatedCost = cost.trim(),
                            recurrence = recurrence,
                            preparationChecklist = prepNotes.split(";").map(String::trim).filter(String::isNotBlank),
                            reminderOffsetsMinutes = reminders
                        )
                    )
                },
                enabled = title.isNotBlank() && codesValid
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
