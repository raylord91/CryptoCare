package it.cryptocare.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.model.FieldCheckResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun FieldCheckResult.resolvedMessage(): String? {
    val resId = messageRes
    return if (resId != null) {
        if (formatArgs.isEmpty()) stringResource(resId)
        else stringResource(resId, *formatArgs.toTypedArray())
    } else {
        messageIt
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    value: String,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowIllimitata: Boolean = false,
    allowClear: Boolean = false,
    checkResult: FieldCheckResult = FieldCheckResult(true)
) {
    var showPicker by remember { mutableStateOf(false) }
    val unlimitedValue = stringResource(R.string.common_unlimited)
    val isUnlimited = value.equals("Illimitata", ignoreCase = true) ||
        value.equals(unlimitedValue, ignoreCase = true)
    val supportingMsg = checkResult.resolvedMessage()

    Column(modifier = modifier) {
        Box {
            OutlinedTextField(
                value = if (isUnlimited && value.isNotBlank()) unlimitedValue else value,
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                placeholder = { Text(stringResource(R.string.common_select_date)) },
                isError = !checkResult.isValid,
                supportingText = supportingMsg?.let { msg ->
                    {
                        Text(
                            text = msg,
                            color = if (!checkResult.isValid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (allowClear && value.isNotBlank()) {
                            IconButton(onClick = { onValueSelected("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.common_clear_date))
                            }
                        }
                        IconButton(onClick = { showPicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = stringResource(R.string.common_open_calendar_for, label))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // Transparent overlay only over text area so trailing icons still respond cleanly
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = if (allowClear && value.isNotBlank()) 92.dp else 48.dp)
                    .clickable { showPicker = true }
            )
        }

        if (allowIllimitata) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                FilterChip(
                    selected = isUnlimited,
                    onClick = {
                        if (isUnlimited) {
                            onValueSelected("")
                        } else {
                            onValueSelected(unlimitedValue)
                        }
                    },
                    label = { Text(stringResource(R.string.common_unlimited_expiry), style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(value) { parseIsoDateToUtcMillis(value) }
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            onValueSelected(formatUtcMillisToIsoDate(millis))
                        }
                        showPicker = false
                    }
                ) { Text(stringResource(R.string.common_select_date_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerField(
    label: String,
    dateTimeIso: String,
    onDateTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentDate = remember(dateTimeIso) { dateTimeIso.take(10).ifBlank { "2026-12-20" } }
    val currentTime = remember(dateTimeIso) {
        if (dateTimeIso.length >= 16 && dateTimeIso[10] == 'T') dateTimeIso.substring(11, 16) else "09:30"
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1.2f)
            ) {
                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(currentDate)
            }
            OutlinedButton(
                onClick = { showTimePicker = true },
                modifier = Modifier.weight(0.8f)
            ) {
                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(currentTime)
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = parseIsoDateToUtcMillis(currentDate))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val picked = dateState.selectedDateMillis?.let { formatUtcMillisToIsoDate(it) } ?: currentDate
                    onDateTimeSelected("${picked}T$currentTime")
                    showDatePicker = false
                }) { Text(stringResource(R.string.common_confirm_date)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val parts = currentTime.split(":")
        val initH = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val initM = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30
        val timeState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.common_select_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val formatted = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                    onDateTimeSelected("${currentDate}T$formatted")
                    showTimePicker = false
                }) { Text(stringResource(R.string.common_confirm_time)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingHelpTermKey: String? = null
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedValue,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (trailingHelpTermKey != null) {
                        MedicalTermInfoButton(trailingHelpTermKey)
                    }
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicalAutocompleteField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    modifier: Modifier = Modifier,
    onSuggestionPicked: ((String) -> Unit)? = null,
    checkResult: FieldCheckResult = FieldCheckResult(true),
    trailingHelpTermKey: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val filtered = remember(value, suggestions) {
        val q = value.trim().lowercase()
        if (q.isEmpty()) suggestions.take(8)
        else suggestions.filter { it.lowercase().contains(q) }.take(8)
    }
    val supportingMsg = checkResult.resolvedMessage()

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(label) },
            isError = !checkResult.isValid,
            supportingText = supportingMsg?.let { msg ->
                {
                    Text(
                        text = msg,
                        color = when {
                            !checkResult.isValid -> MaterialTheme.colorScheme.error
                            checkResult.isWarningOnly -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (trailingHelpTermKey != null) {
                        MedicalTermInfoButton(trailingHelpTermKey)
                    }
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.common_show_suggestions_for, label))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded && filtered.isNotEmpty(),
            onDismissRequest = { expanded = false }
        ) {
            filtered.forEach { suggestion ->
                DropdownMenuItem(
                    text = { Text(suggestion) },
                    onClick = {
                        onValueChange(suggestion)
                        onSuggestionPicked?.invoke(suggestion)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun ValidatedSupportingText(checkResult: FieldCheckResult) {
    val msg = checkResult.resolvedMessage() ?: return
    Text(
        text = msg,
        color = when {
            !checkResult.isValid -> MaterialTheme.colorScheme.error
            checkResult.isWarningOnly -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }
    )
}

private fun parseIsoDateToUtcMillis(iso: String): Long? {
    if (!iso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}.*"))) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(iso.take(10))?.time
    } catch (_: Exception) {
        null
    }
}

private fun formatUtcMillisToIsoDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}
