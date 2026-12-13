package it.cryptocare.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cryptocare.R
import it.cryptocare.model.EmergencySnapshot
import it.cryptocare.ui.theme.EmergencyAmber
import it.cryptocare.ui.theme.EmergencyDarkBg
import it.cryptocare.ui.theme.EmergencyDarkCard
import it.cryptocare.ui.theme.EmergencyRedBright
import java.util.Locale

@Composable
fun EmergencyView(
    snapshot: EmergencySnapshot,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    var isEnglish by remember {
        mutableStateOf(Locale.getDefault().language.equals("en", ignoreCase = true))
    }
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val localeContext = remember(context, isEnglish) {
        val cfg = Configuration(context.resources.configuration).apply {
            setLocale(if (isEnglish) Locale.ENGLISH else Locale.ITALIAN)
        }
        context.createConfigurationContext(cfg)
    }

    Scaffold(
        containerColor = EmergencyDarkBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
        ) {
            // Top Emergency Header + IT/EN Language Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("emergency_close_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = localeContext.getString(R.string.emergency_back_cd),
                        tint = Color.White
                    )
                }

                Text(
                    text = localeContext.getString(R.string.emergency_header_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = EmergencyRedBright
                )

                FilledTonalButton(
                    onClick = { isEnglish = !isEnglish },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmergencyDarkCard,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("emergency_lang_switch")
                ) {
                    Text(localeContext.getString(R.string.emergency_lang_switch_btn), fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))

            // GDPR Art. 5.1.c Anonymization Notice
            Surface(
                color = Color(0xFF1F2937),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF374151)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = EmergencyAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = localeContext.getString(R.string.emergency_anonymization_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE5E7EB)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (snapshot.cards.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = localeContext.getString(R.string.emergency_no_data),
                        color = Color.White
                    )
                }
            } else {
                if (snapshot.cards.size > 1) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTabIndex.coerceIn(0, snapshot.cards.lastIndex),
                        containerColor = EmergencyDarkCard,
                        contentColor = Color.White,
                        edgePadding = 4.dp
                    ) {
                        snapshot.cards.forEachIndexed { idx, card ->
                            val localizedTabLabel = when {
                                card.tabLabelIt.contains("Minore", ignoreCase = true) ||
                                    card.tabLabelEn.contains("Minor", ignoreCase = true) ->
                                    localeContext.getString(R.string.emergency_tab_minor)
                                card.tabLabelIt.contains("Titolare", ignoreCase = true) ||
                                    card.tabLabelEn.contains("Holder", ignoreCase = true) ->
                                    localeContext.getString(R.string.emergency_tab_holder)
                                isEnglish -> card.tabLabelEn
                                else -> card.tabLabelIt
                            }
                            Tab(
                                selected = selectedTabIndex == idx,
                                onClick = { selectedTabIndex = idx },
                                text = {
                                    Text(
                                        text = localizedTabLabel,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedTabIndex == idx) EmergencyAmber else Color.White
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                val card = snapshot.cards[selectedTabIndex.coerceIn(0, snapshot.cards.lastIndex)]
                val displayBloodGroup = if (card.bloodGroupRh.equals("Non noto", ignoreCase = true)) {
                    localeContext.getString(R.string.common_unknown)
                } else {
                    card.bloodGroupRh
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Blood Group & Birth Year Hero Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EmergencyMetricTile(
                            label = localeContext.getString(R.string.emergency_blood_group_label),
                            value = displayBloodGroup,
                            highlightColor = EmergencyRedBright,
                            modifier = Modifier.weight(1f)
                        )
                        EmergencyMetricTile(
                            label = localeContext.getString(R.string.emergency_birth_year_label),
                            value = card.birthYear.toString(),
                            highlightColor = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // MRI / Implanted Devices Alert
                    if (card.implantedDevices.isNotEmpty()) {
                        Surface(
                            color = if (card.mriWarningActive) Color(0xFF450A0A) else EmergencyDarkCard,
                            border = BorderStroke(2.dp, if (card.mriWarningActive) EmergencyRedBright else EmergencyAmber),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = EmergencyAmber)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = localeContext.getString(R.string.emergency_implanted_devices_title),
                                        color = EmergencyAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                card.implantedDevices.forEach { dev ->
                                    Text("• $dev", color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    val noneReported = localeContext.getString(R.string.emergency_none_reported)
                    EmergencySectionBox(
                        title = localeContext.getString(R.string.emergency_critical_allergies_title),
                        items = card.criticalAllergies,
                        emptyText = noneReported,
                        accent = EmergencyRedBright
                    )

                    EmergencySectionBox(
                        title = localeContext.getString(R.string.emergency_life_conditions_title),
                        items = card.lifeThreateningConditions,
                        emptyText = noneReported,
                        accent = EmergencyAmber
                    )

                    EmergencySectionBox(
                        title = localeContext.getString(R.string.emergency_critical_meds_title),
                        items = card.criticalMedications,
                        emptyText = localeContext.getString(R.string.emergency_no_critical_meds),
                        accent = Color(0xFF60A5FA)
                    )

                    // Anonymized ICE Contacts + Call 112
                    Surface(
                        color = EmergencyDarkCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF2E3A47)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = localeContext.getString(R.string.emergency_ice_contacts_title),
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.Bold
                            )
                            if (card.anonymizedIceContacts.isEmpty()) {
                                Text(
                                    text = localeContext.getString(R.string.emergency_no_ice_contacts),
                                    color = Color(0xFFD1D5DB)
                                )
                            } else {
                                card.anonymizedIceContacts.forEachIndexed { idx, ice ->
                                    val contactLabel = if (ice.relationLabel.startsWith("Contatto ICE ")) {
                                        val parsedIdx = ice.relationLabel.removePrefix("Contatto ICE ").toIntOrNull() ?: (idx + 1)
                                        localeContext.getString(R.string.emergency_ice_contact_fallback, parsedIdx)
                                    } else {
                                        ice.relationLabel
                                    }
                                    Button(
                                        onClick = {
                                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${ice.phoneNumber}"))
                                            context.startActivity(dial)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF065F46)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("$contactLabel: ${ice.phoneNumber}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRedBright),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("call_112_button")
                            ) {
                                Icon(Icons.Filled.LocalHospital, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    localeContext.getString(R.string.emergency_call_112_btn),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyMetricTile(
    label: String,
    value: String,
    highlightColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EmergencyDarkCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFF374151)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = highlightColor, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmergencySectionBox(
    title: String,
    items: List<String>,
    emptyText: String,
    accent: Color
) {
    Surface(
        color = EmergencyDarkCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            if (items.isEmpty()) {
                Text(emptyText, color = Color(0xFF9CA3AF), style = MaterialTheme.typography.bodyMedium)
            } else {
                items.forEach { item ->
                    Text("• $item", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
