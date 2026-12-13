package it.cryptocare.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.model.ClinicalPresets
import it.cryptocare.model.FamilyProfile
import it.cryptocare.model.FieldValidators
import it.cryptocare.model.LegalBasisRole
import it.cryptocare.ui.theme.EmergencyRed

@Composable
fun FamilySwitcherHeader(
    profiles: List<FamilyProfile>,
    activeProfile: FamilyProfile,
    unlockedProtectedProfileIds: Set<String>,
    emergencyEnabled: Boolean,
    onSelectProfile: (profileId: String, pinAttempt: String?) -> Boolean,
    onAddFamilyMember: (name: String, relation: String, legalBasis: LegalBasisRole, birthYear: Int, optionalPin: String?) -> Unit,
    onOpenEmergency: () -> Unit,
    onLockNow: () -> Unit
) {
    var pinPromptTarget by remember { mutableStateOf<FamilyProfile?>(null) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showGlossaryDialog by remember { mutableStateOf(false) }
    val appName = stringResource(R.string.app_name)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = appName,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeProfile.displayName} • ${stringResource(activeProfile.legalBasis.labelRes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { showGlossaryDialog = true },
                        modifier = Modifier.testTag("header_glossary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = stringResource(R.string.family_open_glossary),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (emergencyEnabled) {
                        IconButton(
                            onClick = onOpenEmergency,
                            modifier = Modifier.testTag("header_emergency_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MedicalServices,
                                contentDescription = stringResource(R.string.family_open_emergency),
                                tint = EmergencyRed
                            )
                        }
                    }
                    IconButton(
                        onClick = onLockNow,
                        modifier = Modifier.testTag("header_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.family_lock_vault),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Horizontal quick-switch profile pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(profiles, key = { it.id }) { profile ->
                    val isSelected = profile.id == activeProfile.id
                    val isPinProtected = profile.optionalPinHash != null &&
                        profile.id !in unlockedProtectedProfileIds

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (profile.id != activeProfile.id) {
                                if (isPinProtected) {
                                    pinPromptTarget = profile
                                } else {
                                    onSelectProfile(profile.id, null)
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isPinProtected) Icons.Filled.Lock else Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "${profile.relationLabel}: ${profile.displayName.substringBefore(" ")}",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("profile_chip_${profile.id}")
                    )
                }

                item {
                    AssistChip(
                        onClick = { showAddMemberDialog = true },
                        leadingIcon = {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.family_add_member_chip)) },
                        modifier = Modifier.testTag("add_family_member_chip")
                    )
                }
            }
        }
    }

    pinPromptTarget?.let { target ->
        var pinAttempt by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { pinPromptTarget = null },
            title = { Text(stringResource(R.string.family_protected_profile_title, target.displayName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.family_protected_profile_prompt), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pinAttempt,
                        onValueChange = {
                            pinAttempt = it
                            pinError = false
                        },
                        label = { Text(stringResource(R.string.family_profile_pin_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError,
                        supportingText = { if (pinError) Text(stringResource(R.string.family_pin_wrong)) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onSelectProfile(target.id, pinAttempt)) {
                        pinPromptTarget = null
                    } else {
                        pinError = true
                    }
                }) { Text(stringResource(R.string.common_unlock)) }
            },
            dismissButton = {
                TextButton(onClick = { pinPromptTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showAddMemberDialog) {
        AddFamilyProfileDialog(
            onDismiss = { showAddMemberDialog = false },
            onSave = { name, relation, basis, year, optPin ->
                onAddFamilyMember(name, relation, basis, year, optPin)
                showAddMemberDialog = false
            }
        )
    }

    if (showGlossaryDialog) {
        MedicalGlossaryDialog(onDismiss = { showGlossaryDialog = false })
    }
}

@Composable
private fun AddFamilyProfileDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, LegalBasisRole, Int, String?) -> Unit
) {
    val context = LocalContext.current
    val defaultRelation = stringResource(R.string.family_default_relation_spouse)
    val relationSuggestions = remember(context) { ClinicalPresets.familyRelationSuggestions(context) }
    val yearFieldLabel = stringResource(R.string.family_birth_year_validator_label)

    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf(defaultRelation) }
    var birthYear by remember { mutableStateOf("1984") }
    var basis by remember { mutableStateOf(LegalBasisRole.DELEGATO_CONSENZIENTE) }
    var protectWithPin by remember { mutableStateOf(false) }
    var optionalPin by remember { mutableStateOf("") }

    val yearCheck = remember(birthYear, yearFieldLabel) {
        FieldValidators.validateIntRange(birthYear, 1900, 2026, yearFieldLabel)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.family_new_record_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.family_full_name_label)) },
                    singleLine = true
                )
                ClinicalAutocompleteField(
                    label = stringResource(R.string.family_relation_label),
                    value = relation,
                    onValueChange = { relation = it },
                    suggestions = relationSuggestions
                )
                OutlinedTextField(
                    value = birthYear,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) birthYear = it },
                    label = { Text(stringResource(R.string.family_birth_year_range_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = birthYear.isNotEmpty() && !yearCheck.isValid,
                    supportingText = { if (birthYear.isNotEmpty()) ValidatedSupportingText(yearCheck) },
                    singleLine = true
                )
                Text(stringResource(R.string.family_legal_basis_title), style = MaterialTheme.typography.labelMedium)
                LegalBasisRole.entries.filter { it != LegalBasisRole.TITOLARE }.forEach { role ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { basis = role }
                    ) {
                        RadioButton(selected = basis == role, onClick = { basis = role })
                        Column {
                            Text(stringResource(role.labelRes), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(role.legalNoteRes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (basis != LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = protectWithPin, onCheckedChange = { protectWithPin = it })
                        Text(stringResource(R.string.family_protect_adult_pin), style = MaterialTheme.typography.bodySmall)
                    }
                    if (protectWithPin) {
                        OutlinedTextField(
                            value = optionalPin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) optionalPin = it },
                            label = { Text(stringResource(R.string.family_optional_pin_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        relation,
                        basis,
                        birthYear.toIntOrNull() ?: 1990,
                        if (protectWithPin && optionalPin.length >= 4) optionalPin else null
                    )
                },
                enabled = name.isNotBlank() && relation.isNotBlank() && birthYear.length == 4 && yearCheck.isValid && (!protectWithPin || optionalPin.length >= 4)
            ) { Text(stringResource(R.string.family_create_record_btn)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
