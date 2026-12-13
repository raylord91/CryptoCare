package it.cryptocare.export

import android.content.Context
import androidx.annotation.StringRes
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import it.cryptocare.R
import it.cryptocare.crypto.CryptoService
import it.cryptocare.model.*
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

enum class ImportedFormatKind(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    STRUCTURED_JSON("JSON Strutturato CryptoCare", R.string.import_fmt_json),
    FHIR_R4_BUNDLE("HL7 FHIR R4 Bundle", R.string.import_fmt_fhir),
    HL7_V2("HL7 v2.x", R.string.import_fmt_hl7),
    ICS_CALENDAR("Calendario (.ics)", R.string.import_fmt_ics),
    ENCRYPTED_ENC("Backup Cifrato (.enc)", R.string.import_fmt_enc),
    UNKNOWN("Formato non riconosciuto", R.string.import_fmt_unknown)
}

data class ParsedImportResult(
    val format: ImportedFormatKind,
    val profiles: List<FamilyProfile> = emptyList(),
    val appointments: List<AppointmentEntry> = emptyList(),
    val summaryIt: String = ""
)

object DataImporter {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun detectAndParse(
        rawContent: String,
        targetProfileId: String,
        context: Context? = null
    ): ParsedImportResult {
        val text = rawContent.trim()
        if (text.isEmpty()) {
            return ParsedImportResult(
                ImportedFormatKind.UNKNOWN,
                summaryIt = context?.getString(R.string.import_empty_file) ?: "File vuoto."
            )
        }

        if (CryptoService.portableEnvelopeFromJson(text) != null || CryptoService.envelopeFromJson(text) != null) {
            return ParsedImportResult(
                format = ImportedFormatKind.ENCRYPTED_ENC,
                summaryIt = context?.getString(R.string.import_enc_detected) ?: "Backup cifrato AES-256-GCM rilevato."
            )
        }

        if (text.contains("BEGIN:VCALENDAR", ignoreCase = true) || text.contains("BEGIN:VEVENT", ignoreCase = true)) {
            val appts = parseIcsCalendar(text, targetProfileId)
            val summary = if (context != null) {
                if (appts.size == 1) context.getString(R.string.import_ics_count_one, appts.size)
                else context.getString(R.string.import_ics_count_many, appts.size)
            } else {
                "${appts.size} appuntament${if (appts.size == 1) "o" else "i"} da calendario .ics"
            }
            return ParsedImportResult(
                format = ImportedFormatKind.ICS_CALENDAR,
                appointments = appts,
                summaryIt = summary
            )
        }

        if (text.lines().any { it.trimStart().startsWith("MSH|") }) {
            val profiles = parseHl7V2(text, context)
            return ParsedImportResult(
                format = ImportedFormatKind.HL7_V2,
                profiles = profiles,
                summaryIt = buildProfilesSummary(profiles, context)
            )
        }

        if (text.startsWith("[") || text.startsWith("{")) {
            if (text.contains("\"resourceType\"") && text.contains("\"Bundle\"")) {
                val profiles = parseFhirR4Bundle(text, context)
                return ParsedImportResult(
                    format = ImportedFormatKind.FHIR_R4_BUNDLE,
                    profiles = profiles,
                    summaryIt = buildProfilesSummary(profiles, context)
                )
            }
            val profiles = parseStructuredJson(text)
            if (profiles.isNotEmpty()) {
                return ParsedImportResult(
                    format = ImportedFormatKind.STRUCTURED_JSON,
                    profiles = profiles,
                    summaryIt = buildProfilesSummary(profiles, context)
                )
            }
        }

        return ParsedImportResult(
            format = ImportedFormatKind.UNKNOWN,
            summaryIt = context?.getString(R.string.import_unknown_msg)
                ?: "Formato non riconosciuto. Usa file JSON, FHIR R4, HL7 v2, .ics o .enc esportati da CryptoCare."
        )
    }

    fun parseStructuredJson(json: String): List<FamilyProfile> {
        val trimmed = json.trim()
        return try {
            if (trimmed.startsWith("[")) {
                val listType = Types.newParameterizedType(List::class.java, FamilyProfile::class.java)
                moshi.adapter<List<FamilyProfile>>(listType).fromJson(trimmed).orEmpty()
            } else {
                val vault = try {
                    moshi.adapter(VaultData::class.java).fromJson(trimmed)
                } catch (_: Exception) {
                    null
                }
                if (vault != null && vault.profiles.isNotEmpty()) {
                    vault.profiles
                } else {
                    moshi.adapter(FamilyProfile::class.java).fromJson(trimmed)?.let { listOf(it) }.orEmpty()
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun parseFhirR4Bundle(json: String, context: Context? = null): List<FamilyProfile> {
        return try {
            val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
            val bundle = moshi.adapter<Map<String, Any>>(mapType).fromJson(json) ?: return emptyList()
            val entries = bundle["entry"] as? List<Map<String, Any>> ?: return emptyList()
            val defaultProfileName = context?.getString(R.string.import_default_profile_name) ?: "Profilo Importato"
            val defaultHolder = context?.getString(R.string.import_default_holder) ?: "Titolare"
            val defaultRelative = context?.getString(R.string.import_default_relative) ?: "Familiare"

            class MutableProfileAcc(
                val patientId: String,
                var displayName: String = defaultProfileName,
                var relationLabel: String = defaultRelative,
                var legalBasis: LegalBasisRole = LegalBasisRole.DELEGATO_CONSENZIENTE,
                var birthYear: Int = 1985,
                var codiceFiscale: String = "",
                val allergies: MutableList<AllergyEntry> = mutableListOf(),
                val chronic: MutableList<String> = mutableListOf(),
                val meds: MutableList<MedicationEntry> = mutableListOf(),
                val vacs: MutableList<VaccinationEntry> = mutableListOf(),
                val appts: MutableList<AppointmentEntry> = mutableListOf()
            )

            val byPatientId = linkedMapOf<String, MutableProfileAcc>()

            // Pass 1: Patients
            entries.forEach { entry ->
                val res = entry["resource"] as? Map<String, Any> ?: return@forEach
                if (res["resourceType"] == "Patient") {
                    val pid = res["id"]?.toString() ?: UUID.randomUUID().toString()
                    val names = res["name"] as? List<Map<String, Any>>
                    val fullName = names?.firstOrNull()?.get("text")?.toString().orEmpty().ifBlank { defaultProfileName }
                    val birthYear = res["birthDate"]?.toString()?.take(4)?.toIntOrNull() ?: 1985
                    val identifiers = res["identifier"] as? List<Map<String, Any>>
                    val cf = identifiers?.firstOrNull()?.get("value")?.toString().orEmpty()
                    val isFirst = byPatientId.isEmpty()
                    byPatientId[pid] = MutableProfileAcc(
                        patientId = pid,
                        displayName = fullName,
                        relationLabel = if (isFirst) defaultHolder else defaultRelative,
                        legalBasis = if (isFirst) LegalBasisRole.TITOLARE else LegalBasisRole.DELEGATO_CONSENZIENTE,
                        birthYear = birthYear,
                        codiceFiscale = cf
                    )
                }
            }

            fun resolveAcc(reference: String?): MutableProfileAcc? {
                val id = reference?.substringAfter("Patient/")?.trim()
                if (id != null && byPatientId.containsKey(id)) return byPatientId[id]
                return byPatientId.values.firstOrNull()
            }

            // Pass 2: RelatedPerson + Clinical resources
            entries.forEach { entry ->
                val res = entry["resource"] as? Map<String, Any> ?: return@forEach
                when (res["resourceType"]) {
                    "RelatedPerson" -> {
                        val relNames = res["name"] as? List<Map<String, Any>>
                        val relName = relNames?.firstOrNull()?.get("text")?.toString().orEmpty()
                        val relTexts = res["relationship"] as? List<Map<String, Any>>
                        val relText = relTexts?.firstOrNull()?.get("text")?.toString().orEmpty()
                        val matched = byPatientId.values.firstOrNull { it.displayName.equals(relName, ignoreCase = true) }
                        if (matched != null && relText.isNotBlank()) {
                            matched.relationLabel = relText.substringBefore("(").trim().ifBlank { matched.relationLabel }
                            if ("genitoriale" in relText.lowercase() || "minore" in relText.lowercase()) {
                                matched.legalBasis = LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE
                            } else if ("tutore" in relText.lowercase()) {
                                matched.legalBasis = LegalBasisRole.TUTORE_AMMINISTRATORE
                            }
                        }
                    }

                    "AllergyIntolerance" -> {
                        val acc = resolveAcc((res["patient"] as? Map<String, Any>)?.get("reference")?.toString()) ?: return@forEach
                        val codeMap = res["code"] as? Map<String, Any>
                        val allergen = codeMap?.get("text")?.toString().orEmpty()
                        if (allergen.isNotBlank()) {
                            val sev = when (res["criticality"]?.toString()?.lowercase()) {
                                "high" -> AllergySeverity.CRITICA
                                "low" -> AllergySeverity.MODERATA
                                else -> AllergySeverity.LIEVE
                            }
                            val reactions = res["reaction"] as? List<Map<String, Any>>
                            val reaction = reactions?.firstOrNull()?.get("description")?.toString().orEmpty()
                            acc.allergies += AllergyEntry(allergen = allergen, severity = sev, reaction = reaction)
                        }
                    }

                    "Condition" -> {
                        val acc = resolveAcc((res["subject"] as? Map<String, Any>)?.get("reference")?.toString()) ?: return@forEach
                        val codeMap = res["code"] as? Map<String, Any>
                        val cond = codeMap?.get("text")?.toString().orEmpty()
                        if (cond.isNotBlank()) acc.chronic += cond
                    }

                    "MedicationStatement" -> {
                        val acc = resolveAcc((res["subject"] as? Map<String, Any>)?.get("reference")?.toString()) ?: return@forEach
                        val medMap = res["medicationCodeableConcept"] as? Map<String, Any>
                        val medText = medMap?.get("text")?.toString().orEmpty()
                        val drugName = medText.substringBefore(" (").trim().ifBlank { medText }
                        val activeIng = if ("(" in medText) medText.substringAfter("(").substringBeforeLast(")").trim() else ""
                        val dosages = res["dosage"] as? List<Map<String, Any>>
                        val dosageText = dosages?.firstOrNull()?.get("text")?.toString().orEmpty()
                        val dosagePart = dosageText.substringBefore(" - ").trim()
                        val schedPart = if (" - " in dosageText) dosageText.substringAfter(" - ").trim() else ""
                        if (drugName.isNotBlank()) {
                            acc.meds += MedicationEntry(
                                drugName = drugName,
                                activeIngredient = activeIng,
                                dosage = dosagePart,
                                posologySchedule = schedPart,
                                isActive = res["status"]?.toString() != "completed"
                            )
                        }
                    }

                    "Immunization" -> {
                        val acc = resolveAcc((res["patient"] as? Map<String, Any>)?.get("reference")?.toString()) ?: return@forEach
                        val vacMap = res["vaccineCode"] as? Map<String, Any>
                        val name = vacMap?.get("text")?.toString().orEmpty()
                        val date = res["occurrenceDateTime"]?.toString().orEmpty()
                        if (name.isNotBlank()) {
                            acc.vacs += VaccinationEntry(vaccineName = name, administrationDate = date)
                        }
                    }

                    "Appointment" -> {
                        val parts = res["participant"] as? List<Map<String, Any>>
                        val actorRef = (parts?.firstOrNull()?.get("actor") as? Map<String, Any>)?.get("reference")?.toString()
                        val acc = resolveAcc(actorRef) ?: return@forEach
                        val title = res["description"]?.toString().orEmpty()
                        val start = res["start"]?.toString().orEmpty()
                        val ids = res["identifier"] as? List<Map<String, Any>>
                        val cup = ids?.firstOrNull()?.get("value")?.toString().orEmpty()
                        if (title.isNotBlank()) {
                            acc.appts += AppointmentEntry(
                                profileId = acc.patientId,
                                title = title,
                                category = if (cup.isNotBlank()) AppointmentCategory.CUP_SSN else AppointmentCategory.PRIVATE_SPECIALIST,
                                dateTimeIso = start,
                                cupCode = cup,
                                completed = res["status"]?.toString() == "fulfilled"
                            )
                        }
                    }
                }
            }

            byPatientId.values.map { acc ->
                val freshId = UUID.randomUUID().toString()
                FamilyProfile(
                    id = freshId,
                    displayName = acc.displayName,
                    relationLabel = acc.relationLabel,
                    legalBasis = acc.legalBasis,
                    birthYear = acc.birthYear,
                    adminData = AdminData(codiceFiscale = acc.codiceFiscale),
                    clinicalData = ClinicalData(
                        allergies = acc.allergies,
                        chronicConditions = acc.chronic.distinct()
                    ),
                    medications = acc.meds,
                    vaccinations = acc.vacs,
                    appointments = acc.appts.map { it.copy(profileId = freshId) }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseHl7V2(hl7Text: String, context: Context? = null): List<FamilyProfile> {
        val messages = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        val defaultHolder = context?.getString(R.string.import_default_holder) ?: "Titolare"
        val defaultRelative = context?.getString(R.string.import_default_relative) ?: "Familiare"
        val defaultAllergyCat = context?.getString(R.string.import_default_allergy_cat) ?: "Farmaco"

        hl7Text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            if (line.startsWith("MSH|")) {
                if (current.isNotEmpty()) messages += current
                current = mutableListOf(line)
            } else {
                current += line
            }
        }
        if (current.isNotEmpty()) messages += current

        return messages.mapIndexedNotNull { idx, segments ->
            val fallbackName = context?.getString(R.string.import_default_hl7_name, idx + 1) ?: "Profilo HL7 ${idx + 1}"
            var name = fallbackName
            var cf = ""
            var birthYear = 1985
            var asl = ""
            var team = ""
            val allergies = mutableListOf<AllergyEntry>()
            val chronic = mutableListOf<String>()
            val meds = mutableListOf<MedicationEntry>()
            val vacs = mutableListOf<VaccinationEntry>()
            val appts = mutableListOf<AppointmentEntry>()
            val newProfileId = UUID.randomUUID().toString()

            segments.forEach { seg ->
                val f = seg.split("|")
                when (f.firstOrNull()) {
                    "PID" -> {
                        val rawCf = f.getOrNull(3).orEmpty().substringBefore("^").trim()
                        if (rawCf.isNotBlank() && rawCf != "ND") cf = rawCf
                        val rawName = f.getOrNull(5).orEmpty().replace("^", " ").trim()
                        if (rawName.isNotBlank()) name = rawName
                        f.getOrNull(7)?.take(4)?.toIntOrNull()?.let { birthYear = it }
                        asl = f.getOrNull(11).orEmpty().replace("^", "").trim()
                        team = f.getOrNull(18).orEmpty().trim()
                    }
                    "AL1" -> {
                        val cat = f.getOrNull(2).orEmpty().ifBlank { defaultAllergyCat }
                        val allergen = f.getOrNull(3).orEmpty().trim()
                        val sev = when (f.getOrNull(4)?.uppercase()) {
                            "SV" -> AllergySeverity.CRITICA
                            "MO" -> AllergySeverity.MODERATA
                            else -> AllergySeverity.LIEVE
                        }
                        val reaction = f.getOrNull(5).orEmpty().trim()
                        if (allergen.isNotBlank()) {
                            allergies += AllergyEntry(allergen = allergen, category = cat, severity = sev, reaction = reaction)
                        }
                    }
                    "DG1" -> {
                        val cond = f.getOrNull(4).orEmpty().trim()
                        if (cond.isNotBlank()) chronic += cond
                    }
                    "RXO" -> {
                        val drugPair = f.getOrNull(1).orEmpty()
                        val drugName = drugPair.substringBefore("^").trim()
                        val activeIng = drugPair.substringAfter("^", "").trim()
                        val dosage = f.getOrNull(2).orEmpty().trim()
                        val schedule = f.getOrNull(4).orEmpty().trim()
                        val start = f.getOrNull(5).orEmpty().trim()
                        if (drugName.isNotBlank()) {
                            meds += MedicationEntry(
                                drugName = drugName,
                                activeIngredient = activeIng,
                                dosage = dosage,
                                posologySchedule = schedule,
                                startDate = start,
                                isActive = true
                            )
                        }
                    }
                    "RXA" -> {
                        val rawDate = f.getOrNull(3).orEmpty().trim()
                        val isoDate = if (rawDate.length == 8 && rawDate.all(Char::isDigit)) {
                            "${rawDate.substring(0, 4)}-${rawDate.substring(4, 6)}-${rawDate.substring(6, 8)}"
                        } else rawDate
                        val vacName = f.getOrNull(5).orEmpty().trim()
                        if (vacName.isNotBlank()) {
                            vacs += VaccinationEntry(vaccineName = vacName, administrationDate = isoDate)
                        }
                    }
                    "SCH" -> {
                        val cup = f.getOrNull(1).orEmpty().trim()
                        val nre = f.getOrNull(2).orEmpty().trim()
                        val title = f.getOrNull(6).orEmpty().trim()
                        val cat = runCatching { AppointmentCategory.valueOf(f.getOrNull(7).orEmpty()) }
                            .getOrDefault(AppointmentCategory.CUP_SSN)
                        val dateTime = f.getOrNull(8).orEmpty().trim()
                        val facility = f.getOrNull(9).orEmpty().trim()
                        if (title.isNotBlank()) {
                            appts += AppointmentEntry(
                                profileId = newProfileId,
                                title = title,
                                category = cat,
                                dateTimeIso = dateTime,
                                cupCode = if (cup.length <= 24) cup else "",
                                nreCode = nre,
                                facility = facility
                            )
                        }
                    }
                }
            }

            if (cf.isBlank() && allergies.isEmpty() && chronic.isEmpty() && meds.isEmpty() && vacs.isEmpty() && appts.isEmpty() && name == fallbackName) {
                null
            } else {
                FamilyProfile(
                    id = newProfileId,
                    displayName = name,
                    relationLabel = if (idx == 0) defaultHolder else defaultRelative,
                    legalBasis = if (idx == 0) LegalBasisRole.TITOLARE else LegalBasisRole.DELEGATO_CONSENZIENTE,
                    birthYear = birthYear,
                    adminData = AdminData(codiceFiscale = cf, asl = asl, tesseraSanitariaNumber = team),
                    clinicalData = ClinicalData(allergies = allergies, chronicConditions = chronic.distinct()),
                    medications = meds,
                    vaccinations = vacs,
                    appointments = appts
                )
            }
        }
    }

    fun parseIcsCalendar(icsText: String, targetProfileId: String): List<AppointmentEntry> {
        val unfolded = icsText.replace(Regex("\r?\n[ \t]"), "")
        val events = mutableListOf<AppointmentEntry>()
        val eventBlocks = unfolded.split("BEGIN:VEVENT").drop(1)

        eventBlocks.forEach { block ->
            val body = block.substringBefore("END:VEVENT")
            var summary = ""
            var dtStart = ""
            var dtEnd = ""
            var location = ""
            var description = ""
            val alarms = mutableListOf<Int>()

            body.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                when {
                    line.startsWith("SUMMARY") -> summary = unescapeIcs(line.substringAfter(":"))
                    line.startsWith("DTSTART") -> dtStart = line.substringAfter(":")
                    line.startsWith("DTEND") -> dtEnd = line.substringAfter(":")
                    line.startsWith("LOCATION") -> location = unescapeIcs(line.substringAfter(":"))
                    line.startsWith("DESCRIPTION") -> description = unescapeIcs(line.substringAfter(":"))
                    line.startsWith("TRIGGER") -> {
                        Regex("-PT(\\d+)M", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.toIntOrNull()?.let {
                            alarms += it
                        }
                    }
                }
            }

            if (summary.isNotBlank() && dtStart.isNotBlank()) {
                val startIso = parseIcsDateTimeToIso(dtStart)
                val durationMin = computeMinutesBetweenIcs(dtStart, dtEnd).coerceIn(10, 480)
                val descLines = description.lines()
                val cup = descLines.firstOrNull { it.startsWith("Codice CUP:") }?.substringAfter(":")?.trim().orEmpty()
                val nre = descLines.firstOrNull { it.startsWith("Ricetta Elettronica (NRE):") }?.substringAfter(":")?.trim().orEmpty()
                val ticket = descLines.firstOrNull { it.startsWith("Ticket/Esenzione:") }?.substringAfter(":")?.trim().orEmpty()
                val category = when {
                    descLines.any { "Privata" in it } -> AppointmentCategory.PRIVATE_SPECIALIST
                    descLines.any { "Diagnostico" in it || "Vaccino" in it } -> AppointmentCategory.DIAGNOSTIC_VACCINE
                    else -> AppointmentCategory.CUP_SSN
                }
                val cleanTitle = summary.replace(Regex("\\s*\\([^)]+\\)\\s*$"), "").trim().ifBlank { summary }

                events += AppointmentEntry(
                    profileId = targetProfileId,
                    title = cleanTitle,
                    category = category,
                    dateTimeIso = startIso,
                    durationMinutes = durationMin,
                    cupCode = cup,
                    nreCode = nre,
                    facility = location,
                    ticketAmount = ticket,
                    reminderOffsetsMinutes = alarms.ifEmpty { listOf(1440, 120) }
                )
            }
        }
        return events
    }

    fun mergeProfileIntoExisting(target: FamilyProfile, incoming: FamilyProfile): FamilyProfile {
        val mergedAdmin = target.adminData.copy(
            codiceFiscale = target.adminData.codiceFiscale.ifBlank { incoming.adminData.codiceFiscale },
            tesseraSanitariaNumber = target.adminData.tesseraSanitariaNumber.ifBlank { incoming.adminData.tesseraSanitariaNumber },
            tesseraExpiry = target.adminData.tesseraExpiry.ifBlank { incoming.adminData.tesseraExpiry },
            asl = target.adminData.asl.ifBlank { incoming.adminData.asl },
            mmgPlsName = target.adminData.mmgPlsName.ifBlank { incoming.adminData.mmgPlsName },
            mmgPlsPhone = target.adminData.mmgPlsPhone.ifBlank { incoming.adminData.mmgPlsPhone },
            exemptions = (target.adminData.exemptions + incoming.adminData.exemptions)
                .distinctBy { it.code.uppercase(Locale.ITALY) }
        )

        val mergedAllergies = (target.clinicalData.allergies + incoming.clinicalData.allergies)
            .distinctBy { it.allergen.lowercase(Locale.ITALY) }
        val mergedDevices = (target.clinicalData.implantedDevices + incoming.clinicalData.implantedDevices)
            .distinctBy { it.name.lowercase(Locale.ITALY) }
        val mergedClinical = target.clinicalData.copy(
            bloodGroupRh = target.clinicalData.bloodGroupRh.ifBlank { incoming.clinicalData.bloodGroupRh },
            allergies = mergedAllergies,
            chronicConditions = (target.clinicalData.chronicConditions + incoming.clinicalData.chronicConditions).distinct(),
            pastConditions = (target.clinicalData.pastConditions + incoming.clinicalData.pastConditions).distinct(),
            familyHistory = (target.clinicalData.familyHistory + incoming.clinicalData.familyHistory).distinct(),
            surgeriesAndHospitalizations = (target.clinicalData.surgeriesAndHospitalizations + incoming.clinicalData.surgeriesAndHospitalizations).distinct(),
            implantedDevices = mergedDevices
        )

        val mergedMeds = (target.medications + incoming.medications)
            .distinctBy { "${it.drugName.lowercase(Locale.ITALY)}|${it.dosage.lowercase(Locale.ITALY)}" }
        val mergedVacs = (target.vaccinations + incoming.vaccinations)
            .distinctBy { "${it.vaccineName.lowercase(Locale.ITALY)}|${it.administrationDate}" }
        val mergedDocs = (target.documents + incoming.documents)
            .distinctBy { "${it.title.lowercase(Locale.ITALY)}|${it.dateIso}" }
        val mergedVitals = (target.vitals + incoming.vitals)
            .distinctBy { it.timestampIso }
        val mergedIce = (target.iceContacts + incoming.iceContacts)
            .distinctBy { it.phoneNumber.replace(" ", "") }
        val mergedAppts = (target.appointments + incoming.appointments.map { it.copy(profileId = target.id) })
            .distinctBy { "${it.title.lowercase(Locale.ITALY)}|${it.dateTimeIso}" }

        return target.copy(
            adminData = mergedAdmin,
            clinicalData = mergedClinical,
            medications = mergedMeds,
            vaccinations = mergedVacs,
            documents = mergedDocs,
            vitals = mergedVitals,
            iceContacts = mergedIce,
            appointments = mergedAppts
        )
    }

    private fun buildProfilesSummary(profiles: List<FamilyProfile>, context: Context? = null): String {
        if (profiles.isEmpty()) {
            return context?.getString(R.string.import_no_clinical_data) ?: "Nessun dato clinico rilevato."
        }
        val names = profiles.joinToString { it.displayName }
        val totalAllergies = profiles.sumOf { it.clinicalData.allergies.size }
        val totalMeds = profiles.sumOf { it.medications.size }
        val totalVacs = profiles.sumOf { it.vaccinations.size }
        val totalAppts = profiles.sumOf { it.appointments.size }
        if (context != null) {
            return if (profiles.size == 1) {
                context.getString(
                    R.string.import_profiles_summary_one,
                    profiles.size, names, totalAllergies, totalMeds, totalVacs, totalAppts
                )
            } else {
                context.getString(
                    R.string.import_profiles_summary_many,
                    profiles.size, names, totalAllergies, totalMeds, totalVacs, totalAppts
                )
            }
        }
        return "${profiles.size} profil${if (profiles.size == 1) "o" else "i"} ($names) • $totalAllergies allergie, $totalMeds terapie, $totalVacs vaccini, $totalAppts appuntamenti"
    }

    private fun unescapeIcs(text: String): String {
        return text
            .replace("\\n", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
    }

    private fun parseIcsDateTimeToIso(dt: String): String {
        val clean = dt.trim().replace("Z", "")
        return if (clean.length >= 13 && clean[8] == 'T') {
            "${clean.substring(0, 4)}-${clean.substring(4, 6)}-${clean.substring(6, 8)}T${clean.substring(9, 11)}:${clean.substring(11, 13)}"
        } else if (clean.length >= 8 && clean.take(8).all(Char::isDigit)) {
            "${clean.substring(0, 4)}-${clean.substring(4, 6)}-${clean.substring(6, 8)}T09:30"
        } else {
            "2026-12-20T09:30"
        }
    }

    private fun computeMinutesBetweenIcs(start: String, end: String): Int {
        if (end.isBlank()) return 30
        return try {
            val sdf = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)
            val s = sdf.parse(start.trim().replace("Z", "").take(15)) ?: return 30
            val e = sdf.parse(end.trim().replace("Z", "").take(15)) ?: return 30
            ((e.time - s.time) / 60_000L).toInt().coerceAtLeast(15)
        } catch (_: Exception) {
            30
        }
    }
}
