package it.cryptocare.ai

import android.content.Context
import androidx.annotation.StringRes
import it.cryptocare.R
import it.cryptocare.data.VaultRepository
import it.cryptocare.model.AllergySeverity
import it.cryptocare.model.AppointmentCategory
import it.cryptocare.model.BUILTIN_LOCAL_ENGINE_ID
import it.cryptocare.model.ClinicalPresets
import it.cryptocare.model.FamilyProfile
import it.cryptocare.model.FieldValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AssistantContextSection(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    ANAMNESIS("Quadro Clinico & Allergie", R.string.assistant_sec_anamnesis),
    THERAPIES("Terapie Farmacologiche", R.string.assistant_sec_therapies),
    ADMIN_EXEMPTIONS("Esenzioni & MMG/PLS", R.string.assistant_sec_admin),
    DOCUMENTS("Referti & Documenti", R.string.assistant_sec_documents),
    VITALS("Parametri Vitali", R.string.assistant_sec_vitals),
    APPOINTMENTS("Appuntamenti CUP / Specialistici", R.string.assistant_sec_appointments)
}

enum class AssistantFormKind(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    ALLERGY("Nuova Allergia / Intolleranza", R.string.assistant_form_allergy),
    MEDICATION("Nuova Terapia / Farmaco", R.string.assistant_form_medication),
    VITAL("Nuovi Parametri Vitali", R.string.assistant_form_vital),
    EXEMPTION("Nuova Esenzione Ticket", R.string.assistant_form_exemption),
    VACCINATION("Nuova Vaccinazione", R.string.assistant_form_vaccination),
    DEVICE("Nuovo Dispositivo Impiantato", R.string.assistant_form_device),
    APPOINTMENT("Nuovo Appuntamento Sanitario", R.string.assistant_form_appointment),
    ICE("Nuovo Contatto Emergenza ICE", R.string.assistant_form_ice),
    CLINICAL("Patologia Cronica", R.string.assistant_form_clinical)
}

sealed interface AssistantActionDraft {
    data class AddAllergy(
        val allergen: String,
        val category: String,
        val severity: AllergySeverity,
        val reaction: String
    ) : AssistantActionDraft

    data class AddMedication(
        val drugName: String,
        val activeIngredient: String,
        val dosage: String,
        val posologySchedule: String,
        val isCritical: Boolean
    ) : AssistantActionDraft

    data class AddVital(
        val systolicMmHg: Int? = null,
        val diastolicMmHg: Int? = null,
        val heartRateBpm: Int? = null,
        val glucoseMgDl: Int? = null,
        val weightKg: Double? = null,
        val spo2Percent: Int? = null,
        val temperatureC: Double? = null,
        val note: String = ""
    ) : AssistantActionDraft

    data class AddExemption(
        val code: String,
        val description: String,
        val expiryDate: String = "Illimitata"
    ) : AssistantActionDraft

    data class AddVaccination(
        val vaccineName: String,
        val administrationDate: String,
        val isMandatory: Boolean
    ) : AssistantActionDraft

    data class AddDevice(
        val name: String,
        val modelLot: String = "",
        val mriWarning: Boolean = true
    ) : AssistantActionDraft

    data class AddAppointment(
        val title: String,
        val category: AppointmentCategory,
        val dateTimeIso: String
    ) : AssistantActionDraft

    data class AddIceContact(
        val relationLabel: String,
        val phoneNumber: String
    ) : AssistantActionDraft

    data class AddChronicCondition(
        val conditionName: String
    ) : AssistantActionDraft

    data class OpenManualForm(
        val formKind: AssistantFormKind
    ) : AssistantActionDraft
}

object AiActCompliance {
    const val REGULATION_REF = "Regolamento (UE) 2024/1689 (EU AI Act)"
    const val RISK_CLASSIFICATION =
        "Sistema a rischio limitato / supporto organizzativo passivo. NON è un dispositivo medico (MDR UE 2017/745) né un sistema ad alto rischio di diagnosi/triage (Allegato III AI Act)."
    const val TRANSPARENCY_ART50 =
        "Trasparenza (Art. 50 AI Act): stai interagendo con un assistente automatizzato 100% offline. Ogni risposta indica esplicitamente il modello locale attivo e le sezioni della cartella da cui provengono i dati."
    const val HUMAN_OVERSIGHT_ART14 =
        "Sorveglianza Umana (Art. 14 AI Act): i riepiloghi e le proposte di inserimento servono esclusivamente a supportare l'utente; nessuna modifica viene salvata senza tua esplicita conferma umana."
    const val AIR_GAPPED_GUARANTEE =
        "Elaborazione 100% Offline (Air-Gapped): nessuna porta di rete aperta, nessun indirizzo URL/server e 0 byte di dati sanitari inviati all'esterno durante le interrogazioni."

    @StringRes val REGULATION_REF_RES = R.string.ai_act_regulation_ref
    @StringRes val RISK_CLASSIFICATION_RES = R.string.ai_act_risk_classification
    @StringRes val TRANSPARENCY_ART50_RES = R.string.ai_act_transparency_art50
    @StringRes val HUMAN_OVERSIGHT_ART14_RES = R.string.ai_act_human_oversight_art14
    @StringRes val AIR_GAPPED_GUARANTEE_RES = R.string.ai_act_air_gapped
}

data class AssistantReply(
    val text: String,
    val sourceEngine: String,
    val aiActNotice: String,
    val citedSources: List<String>,
    val proposedAction: AssistantActionDraft? = null
)

object LocalLlmAssistantService {

    private val ADD_INTENT_REGEX = Regex(
        "\\b(aggiung\\w*|inserisc\\w*|registr\\w*|salv\\w*|segn\\w*|prenot\\w*|impost\\w*|metti|nuov[aoie]|add|insert|record|save|log|schedule|book|set|new)\\b",
        RegexOption.IGNORE_CASE
    )

    suspend fun askAssistant(
        profile: FamilyProfile,
        userQuestion: String,
        selectedSections: Set<AssistantContextSection>,
        activeModelId: String,
        activeModelLabel: String,
        isSelectedModelInstalled: Boolean,
        context: Context? = null
    ): AssistantReply = withContext(Dispatchers.Default) {
        val effectiveLabel = if (activeModelId == BUILTIN_LOCAL_ENGINE_ID || isSelectedModelInstalled) {
            context?.getString(R.string.llm_engine_offline_label, activeModelLabel)
                ?: "100% Offline • $activeModelLabel"
        } else {
            val builtInName = context?.getString(R.string.model_builtin_name) ?: LocalModelCatalog.builtInEngine.name
            context?.getString(R.string.llm_engine_fallback_label, builtInName)
                ?: "100% Offline • $builtInName (fallback)"
        }

        val proposed = parseAssistantAction(userQuestion, context)
        if (proposed != null) {
            val previewText = buildActionProposalText(profile, proposed, effectiveLabel, context)
            val art14Notice = context?.getString(R.string.llm_notice_art14)
                ?: "Art. 14 AI Act (Sorveglianza Umana): controlla i campi rilevati e premi 'Conferma e Salva' o 'Modifica / Completa'."
            val sourceLabel = context?.getString(R.string.llm_source_assisted_input) ?: "Inserimento Assistito Locale"
            return@withContext AssistantReply(
                text = previewText,
                sourceEngine = effectiveLabel,
                aiActNotice = art14Notice,
                citedSources = listOf(sourceLabel),
                proposedAction = proposed
            )
        }

        val citedSources = selectedSections.map { sec ->
            context?.getString(sec.labelRes) ?: sec.labelIt
        }
        val responseText = analyzeLocally(
            profile = profile,
            question = userQuestion,
            sections = selectedSections,
            activeModelLabel = effectiveLabel,
            context = context
        )
        val art50Notice = context?.getString(R.string.llm_notice_art50)
            ?: "Art. 50 AI Act: Output generato offline sui tuoi dati locali — non costituisce parere medico."

        AssistantReply(
            text = responseText,
            sourceEngine = effectiveLabel,
            aiActNotice = art50Notice,
            citedSources = citedSources,
            proposedAction = null
        )
    }

    fun parseAssistantAction(rawQuestion: String, context: Context? = null): AssistantActionDraft? {
        val trimmed = rawQuestion.trim()
        if (trimmed.isEmpty() || !ADD_INTENT_REGEX.containsMatchIn(trimmed)) return null
        val q = trimmed.lowercase(Locale.ITALY)

        return when {
            "allergi" in q || "allerg" in q || "intolleran" in q || "intoleran" in q -> parseAllergyAction(trimmed, q, context)
            "esenzion" in q || "exempt" in q || ("ticket" in q && "visita" !in q && "visit" !in q && "appuntament" !in q) -> parseExemptionAction(trimmed, q, context)
            "vaccin" in q -> parseVaccinationAction(trimmed, q, context)
            "dispositiv" in q || "device" in q || "implant" in q || "pacemaker" in q || "protes" in q || "stent" in q || "defibrillator" in q -> parseDeviceAction(trimmed, q, context)
            "pression" in q || "pressure" in q || "bp" in q || "glicem" in q || "glucose" in q || "spo2" in q || "saturaz" in q ||
                "battit" in q || "frequenza" in q || "heart" in q || "pulse" in q || Regex("\\bfc\\b").containsMatchIn(q) ||
                "febbr" in q || "fever" in q || "temperat" in q || "peso" in q || "weight" in q || "parametr" in q || "vital" in q -> parseVitalAction(trimmed, q)
            "farmac" in q || "terap" in q || "medicin" in q || "pillol" in q || "drug" in q || "medication" in q || "therap" in q ||
                ClinicalPresets.commonDrugs.any { preset ->
                    val token = preset.drugName.substringBefore(" ").lowercase(Locale.ITALY)
                    token.length >= 4 && token in q
                } -> parseMedicationAction(trimmed, q, context)
            "ice" in q || "contatto" in q || "contact" in q -> parseIceAction(trimmed, q, context)
            "patologi" in q || "malatti" in q || "cronic" in q || "chronic" in q || "condition" in q -> parseChronicConditionAction(trimmed, q, context)
            "appuntament" in q || "appointment" in q || "visita" in q || "visit" in q || "cup" in q || "esam" in q || "exam" in q || "prenot" in q -> parseAppointmentAction(trimmed, q)
            else -> null
        }
    }

    private fun parseAllergyAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val severity = when {
            "grav" in q || "critic" in q || "anafilass" in q || "anaphylax" in q || "sever" in q -> AllergySeverity.CRITICA
            "liev" in q || "legger" in q || "mild" in q || "intolleran" in q || "intoleran" in q -> AllergySeverity.LIEVE
            else -> AllergySeverity.MODERATA
        }
        val reactions = context?.let { ClinicalPresets.commonAllergyReactions(it) } ?: ClinicalPresets.commonAllergyReactions
        val reaction = when {
            "anafilass" in q || "anaphylax" in q -> reactions.getOrElse(0) { "Anafilassi / Shock anafilattico" }
            "edema" in q || "glottide" in q -> reactions.getOrElse(1) { "Edema della glottide / Difficoltà respiratoria" }
            "orticari" in q || "hives" in q -> reactions.getOrElse(2) { "Orticaria diffusa / Angioedema" }
            "rash" in q || "prurito" in q || "itch" in q -> reactions.getOrElse(3) { "Rash cutaneo / Prurito" }
            "broncospasm" in q || "asma" in q || "asthma" in q -> reactions.getOrElse(4) { "Broncospasmo / Asma" }
            else -> ""
        }

        val allergens = context?.let { ClinicalPresets.commonAllergens(it) } ?: ClinicalPresets.commonAllergens
        val matchedPreset = allergens.firstOrNull { preset ->
            preset.lowercase(Locale.ITALY)
                .split("/", "(", ")", " ")
                .map { it.trim() }
                .filter { it.length >= 4 }
                .any { token -> token in q }
        } ?: if ("penicillin" in q) allergens.firstOrNull() else null

        val allergenName = matchedPreset ?: extractAfterKeywords(
            raw,
            listOf(
                "allergia alle", "allergia alla", "allergia ai", "allergia al", "allergia a", "allergia",
                "intolleranza alle", "intolleranza alla", "intolleranza ai", "intolleranza al", "intolleranza a", "intolleranza",
                "allergy to", "allergy", "intolerance to", "intolerance"
            )
        ).replace(
            Regex("\\b(grave|critica|moderata|lieve|leggera|severe|critical|moderate|mild|con|with|reazione|reaction|anafilassi|anaphylaxis|orticaria|rash|prurito)\\b", RegexOption.IGNORE_CASE),
            ""
        ).replace(Regex("\\s{2,}"), " ").trim()

        val categories = context?.let { ClinicalPresets.allergyCategories(it) } ?: ClinicalPresets.allergyCategories
        val category = when {
            "aliment" in q || "food" in q || "cib" in q || listOf("arachid", "peanut", "noci", "nut", "nocciol", "crostac", "pesce", "latte", "lattosi", "uov", "glutin", "frument").any { it in q } ->
                categories.getOrElse(1) { "Alimento" }
            "lattic" in q || "lattice" in q || "latex" in q -> categories.getOrElse(2) { "Lattice" }
            "puntur" in q || "sting" in q || "api" in q || "vesp" in q || "imenotter" in q -> categories.getOrElse(3) { "Puntura d'insetto" }
            "pollin" in q || "acari" in q || "graminace" in q || "dust" in q -> categories.getOrElse(4) { "Pollini / Acari" }
            "contrasto" in q || "contrast" in q || "iodat" in q -> categories.getOrElse(5) { "Mezzo di contrasto" }
            else -> categories.getOrElse(0) { "Farmaco" }
        }

        return if (allergenName.isBlank()) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.ALLERGY)
        } else {
            AssistantActionDraft.AddAllergy(
                allergen = allergenName.replaceFirstChar { it.titlecase(Locale.ITALY) },
                category = category,
                severity = severity,
                reaction = reaction
            )
        }
    }

    private fun parseMedicationAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val drugs = context?.let { ClinicalPresets.commonDrugs(it) } ?: ClinicalPresets.commonDrugs
        val matchedDrug = drugs.firstOrNull { preset ->
            val drugToken = preset.drugName.substringBefore(" ").lowercase(Locale.ITALY)
            val activeToken = preset.activeIngredient.substringBefore(" ").lowercase(Locale.ITALY)
            (drugToken.length >= 4 && drugToken in q) || (activeToken.length >= 5 && activeToken in q)
        }

        val dosageMatch = Regex("(\\d+(?:[.,]\\d+)?\\s*(?:mg|mcg|g|ml|ui|iu|compresse?|tablets?|bustin[ae]|gocce|drops|erogazioni|puffs))", RegexOption.IGNORE_CASE)
            .find(raw)?.value?.trim()
        val posologies = context?.let { ClinicalPresets.commonPosologies(it) } ?: ClinicalPresets.commonPosologies
        val schedule = when {
            "digiuno" in q || "fasting" in q -> posologies.getOrElse(1) { "07:00 a digiuno" }
            "mattina" in q || "morning" in q -> posologies.getOrElse(0) { "08:00 ogni mattina" }
            "sera" in q || "evening" in q -> posologies.getOrElse(2) { "21:00 ogni sera" }
            "pranzo" in q || "lunch" in q -> posologies.getOrElse(5) { "Dopo i pasti principali" }
            "ogni 12" in q || "every 12" in q -> posologies.getOrElse(3) { "Ogni 12 ore (08:00 - 20:00)" }
            "ogni 8" in q || "every 8" in q -> posologies.getOrElse(4) { "Ogni 8 ore" }
            "bisogno" in q || "prn" in q || "needed" in q -> posologies.getOrElse(6) { "Al bisogno (PRN)" }
            else -> matchedDrug?.defaultSchedule.orEmpty()
        }

        if (matchedDrug != null) {
            return AssistantActionDraft.AddMedication(
                drugName = matchedDrug.drugName,
                activeIngredient = matchedDrug.activeIngredient,
                dosage = dosageMatch ?: matchedDrug.defaultDosage,
                posologySchedule = schedule,
                isCritical = matchedDrug.isCritical || "salvavita" in q || "critic" in q || "life-saving" in q
            )
        }

        val extractedName = extractAfterKeywords(
            raw,
            listOf("farmaco", "terapia con", "terapia", "medicinale", "pillola", "medication", "drug", "therapy")
        ).replace(
            Regex("\\b(salvavita|critico|critical|ogni mattina|ogni sera|a digiuno|al bisogno|mattina|sera|morning|evening|fasting)\\b", RegexOption.IGNORE_CASE),
            ""
        ).replace(Regex("\\s{2,}"), " ").trim()

        val defaultDosage = context?.getString(R.string.llm_default_dosage) ?: "1 compressa"
        return if (extractedName.isBlank()) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.MEDICATION)
        } else {
            AssistantActionDraft.AddMedication(
                drugName = extractedName.replaceFirstChar { it.titlecase(Locale.ITALY) },
                activeIngredient = "",
                dosage = dosageMatch ?: defaultDosage,
                posologySchedule = schedule,
                isCritical = "salvavita" in q || "critic" in q || "life-saving" in q
            )
        }
    }

    private fun parseVitalAction(raw: String, q: String): AssistantActionDraft {
        var sys: Int? = null
        var dia: Int? = null
        val bpMatch = Regex("\\b(\\d{2,3})\\s*/\\s*(\\d{2,3})\\b").find(raw)
        if (bpMatch != null) {
            val s = bpMatch.groupValues[1]
            val d = bpMatch.groupValues[2]
            if (FieldValidators.validateIntRange(s, 50, 260, "PA").isValid &&
                FieldValidators.validateIntRange(d, 30, 160, "PA").isValid &&
                FieldValidators.validateBloodPressurePair(s, d).isValid
            ) {
                sys = s.toInt()
                dia = d.toInt()
            }
        }

        val glucoseStr = Regex("(?:glicemia|glucosio|glucose)\\D{0,12}(\\d{2,3})", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val glucose = glucoseStr?.takeIf { FieldValidators.validateIntRange(it, 20, 600, "Glicemia").isValid }?.toIntOrNull()

        val hrStr = Regex("(?:battiti|frequenza(?: cardiaca)?|fc|heart\\s*rate|pulse)\\D{0,10}(\\d{2,3})", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val hr = hrStr?.takeIf { FieldValidators.validateIntRange(it, 25, 240, "FC").isValid }?.toIntOrNull()

        val spo2Str = Regex("(?:spo2|saturazione|saturation)\\D{0,10}(\\d{2,3})", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val spo2 = spo2Str?.takeIf { FieldValidators.validateIntRange(it, 50, 100, "SpO2").isValid }?.toIntOrNull()

        val tempStr = Regex("(?:temperatura|febbre|temp)\\D{0,10}(\\d{2}(?:[.,]\\d)?)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val temp = tempStr?.takeIf { FieldValidators.validateDoubleRange(it, 33.0, 43.0, "Temp").isValid }
            ?.replace(",", ".")?.toDoubleOrNull()

        val weightStr = Regex("(?:peso|weight)\\D{0,10}(\\d{1,3}(?:[.,]\\d)?)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)
        val weight = weightStr?.takeIf { FieldValidators.validateDoubleRange(it, 1.5, 350.0, "Peso").isValid }
            ?.replace(",", ".")?.toDoubleOrNull()

        val hasAny = listOf(sys, dia, glucose, hr, spo2, temp, weight).any { it != null }
        return if (!hasAny) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.VITAL)
        } else {
            AssistantActionDraft.AddVital(
                systolicMmHg = sys,
                diastolicMmHg = dia,
                heartRateBpm = hr,
                glucoseMgDl = glucose,
                weightKg = weight,
                spo2Percent = spo2,
                temperatureC = temp
            )
        }
    }

    private fun parseExemptionAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val codeMatch = Regex("\\b([ECec]\\d{2}|0\\d{2}|\\d{3})\\b").find(raw)?.value?.uppercase(Locale.ITALY)
        val exemptions = context?.let { ClinicalPresets.commonExemptions(it) } ?: ClinicalPresets.commonExemptions
        val matchedPreset = if (codeMatch != null) {
            exemptions.firstOrNull { it.code.equals(codeMatch, ignoreCase = true) }
        } else {
            exemptions.firstOrNull { ex ->
                ex.description.lowercase(Locale.ITALY).split(" ").any { it.length >= 6 && it in q }
            }
        }
        val code = matchedPreset?.code ?: codeMatch.orEmpty()
        val unlimited = context?.getString(R.string.common_unlimited) ?: "Illimitata"
        return if (code.isNotBlank() && FieldValidators.validateExemptionCode(code).isValid) {
            AssistantActionDraft.AddExemption(
                code = code,
                description = matchedPreset?.description
                    ?: context?.getString(R.string.llm_exemption_default_desc, code)
                    ?: "Esenzione codice $code",
                expiryDate = unlimited
            )
        } else {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.EXEMPTION)
        }
    }

    private fun parseVaccinationAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val vaccines = context?.let { ClinicalPresets.commonVaccines(it) } ?: ClinicalPresets.commonVaccines
        val preset = vaccines.firstOrNull { v ->
            v.name.lowercase(Locale.ITALY)
                .split(" ", "-", "(", ")")
                .filter { it.length >= 5 }
                .any { it in q }
        }
        val dateIso = extractDateIso(raw) ?: VaultRepository.nowIso().take(10)
        val extracted = preset?.name ?: extractAfterKeywords(
            raw,
            listOf("vaccinazione contro", "vaccinazione", "vaccino contro", "vaccino", "vaccination against", "vaccination", "vaccine")
        ).replace(Regex("\\d{4}-\\d{2}-\\d{2}|\\d{2}/\\d{2}/\\d{4}"), "").trim()

        return if (extracted.isBlank()) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.VACCINATION)
        } else {
            AssistantActionDraft.AddVaccination(
                vaccineName = extracted.replaceFirstChar { it.titlecase(Locale.ITALY) },
                administrationDate = dateIso,
                isMandatory = preset?.isMandatory ?: false
            )
        }
    }

    private fun parseDeviceAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val devices = context?.let { ClinicalPresets.commonDevices(it) } ?: ClinicalPresets.commonDevices
        val preset = devices.firstOrNull { d ->
            d.name.lowercase(Locale.ITALY).split(" ").filter { it.length >= 5 }.any { it in q }
        }
        val extracted = preset?.name ?: extractAfterKeywords(
            raw,
            listOf("dispositivo impiantato", "dispositivo", "protesi", "impianto", "implanted device", "device")
        )
        return if (extracted.isBlank()) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.DEVICE)
        } else {
            AssistantActionDraft.AddDevice(
                name = extracted.replaceFirstChar { it.titlecase(Locale.ITALY) },
                mriWarning = preset?.defaultMriWarning ?: ("rmn" in q || "mri" in q || "pacemaker" in q || "defibrillator" in q)
            )
        }
    }

    private fun parseIceAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val phone = Regex("(\\+?[0-9][0-9\\s\\-]{5,17})").find(raw)?.value?.trim().orEmpty()
        val phoneValid = FieldValidators.validatePhone(phone, required = true).isValid
        if (!phoneValid) {
            return AssistantActionDraft.OpenManualForm(AssistantFormKind.ICE)
        }
        val iceRels = context?.let { ClinicalPresets.iceRelationSuggestions(it) } ?: ClinicalPresets.iceRelationSuggestions
        val defaultRel = context?.getString(R.string.llm_ice_default_rel) ?: "Familiare ICE"
        val matchedRel = iceRels.firstOrNull { rel ->
            rel.lowercase(Locale.ITALY).split("/", " ").filter { it.length >= 4 }.any { it in q }
        } ?: extractAfterKeywords(raw, listOf("contatto ice", "contatto di emergenza", "contatto", "ice contact", "ice", "contact"))
            .replace(phone, "")
            .trim()
            .ifBlank { defaultRel }
        return AssistantActionDraft.AddIceContact(relationLabel = matchedRel, phoneNumber = phone)
    }

    private fun parseChronicConditionAction(raw: String, q: String, context: Context? = null): AssistantActionDraft {
        val conditions = context?.let { ClinicalPresets.chronicConditionSuggestions(it) } ?: ClinicalPresets.chronicConditionSuggestions
        val preset = conditions.firstOrNull { c ->
            c.lowercase(Locale.ITALY).split(" ").filter { it.length >= 5 }.any { it in q }
        }
        val extracted = preset ?: extractAfterKeywords(
            raw,
            listOf("patologia cronica", "patologia", "malattia cronica", "malattia", "condizione", "chronic condition", "condition")
        )
        return if (extracted.isBlank()) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.CLINICAL)
        } else {
            AssistantActionDraft.AddChronicCondition(extracted.replaceFirstChar { it.titlecase(Locale.ITALY) })
        }
    }

    private fun parseAppointmentAction(raw: String, q: String): AssistantActionDraft {
        val category = when {
            "privat" in q -> AppointmentCategory.PRIVATE_SPECIALIST
            "esam" in q || "exam" in q || "preliev" in q || "ecograf" in q || "vaccin" in q || "analisi" in q ->
                AppointmentCategory.DIAGNOSTIC_VACCINE
            else -> AppointmentCategory.CUP_SSN
        }
        val dateIso = extractDateIso(raw) ?: "2026-12-20"
        val timeStr = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(raw)?.let { m ->
            String.format(Locale.US, "%02d:%02d", m.groupValues[1].toInt(), m.groupValues[2].toInt())
        } ?: "09:30"

        val cleanedTitle = raw
            .replace(ADD_INTENT_REGEX, "")
            .replace(Regex("\\b(appuntamento|appointment|cup|ssn|visita privata|privata|private|alle ore|alle|ore|per il|il giorno|giorno)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\d{4}-\\d{2}-\\d{2}|\\d{2}/\\d{2}/\\d{4}"), "")
            .replace(Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        return if (cleanedTitle.length < 3) {
            AssistantActionDraft.OpenManualForm(AssistantFormKind.APPOINTMENT)
        } else {
            AssistantActionDraft.AddAppointment(
                title = cleanedTitle.replaceFirstChar { it.titlecase(Locale.ITALY) },
                category = category,
                dateTimeIso = "${dateIso}T$timeStr"
            )
        }
    }

    private fun extractAfterKeywords(raw: String, keywords: List<String>): String {
        val lower = raw.lowercase(Locale.ITALY)
        for (kw in keywords) {
            val idx = lower.indexOf(kw)
            if (idx >= 0) {
                return raw.substring(idx + kw.length).trim()
            }
        }
        return raw.replace(ADD_INTENT_REGEX, "").trim()
    }

    private fun extractDateIso(raw: String): String? {
        Regex("\\b(\\d{4}-\\d{2}-\\d{2})\\b").find(raw)?.let { m ->
            if (FieldValidators.validateIsoDate(m.groupValues[1], required = true).isValid) {
                return m.groupValues[1]
            }
        }
        Regex("\\b(\\d{2})/(\\d{2})/(\\d{4})\\b").find(raw)?.let { m ->
            val iso = "${m.groupValues[3]}-${m.groupValues[2]}-${m.groupValues[1]}"
            if (FieldValidators.validateIsoDate(iso, required = true).isValid) {
                return iso
            }
        }
        return null
    }

    private fun buildActionProposalText(
        profile: FamilyProfile,
        action: AssistantActionDraft,
        effectiveLabel: String,
        context: Context? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            context?.getString(R.string.llm_action_header, profile.displayName)
                ?: "INSERIMENTO ASSISTITO OFFLINE — ${profile.displayName}"
        )
        sb.appendLine(
            context?.getString(R.string.llm_action_source_line)
                ?: "[Fonte: Inserimento Assistito Locale]"
        )
        sb.appendLine()
        when (action) {
            is AssistantActionDraft.AddAllergy -> {
                val sevLabel = context?.getString(action.severity.labelRes) ?: action.severity.labelIt
                sb.appendLine(context?.getString(R.string.llm_action_allergy_intro) ?: "Ho preparato la nuova allergia da aggiungere alla cartella:")
                sb.appendLine(context?.getString(R.string.llm_action_allergy_allergen, action.allergen) ?: "• Allergene: ${action.allergen}")
                sb.appendLine(context?.getString(R.string.llm_action_allergy_cat, action.category) ?: "• Categoria: ${action.category}")
                sb.appendLine(context?.getString(R.string.llm_action_allergy_sev, sevLabel) ?: "• Gravità: $sevLabel")
                if (action.reaction.isNotBlank()) {
                    sb.appendLine(context?.getString(R.string.llm_action_allergy_react, action.reaction) ?: "• Reazione: ${action.reaction}")
                }
            }
            is AssistantActionDraft.AddMedication -> {
                sb.appendLine(context?.getString(R.string.llm_action_med_intro) ?: "Ho preparato la nuova terapia farmacologica:")
                sb.appendLine(context?.getString(R.string.llm_action_med_drug, action.drugName) ?: "• Farmaco: ${action.drugName}")
                if (action.activeIngredient.isNotBlank()) {
                    sb.appendLine(context?.getString(R.string.llm_action_med_ing, action.activeIngredient) ?: "• Principio attivo: ${action.activeIngredient}")
                }
                if (action.dosage.isNotBlank()) {
                    sb.appendLine(context?.getString(R.string.llm_action_med_dosage, action.dosage) ?: "• Dosaggio: ${action.dosage}")
                }
                if (action.posologySchedule.isNotBlank()) {
                    sb.appendLine(context?.getString(R.string.llm_action_med_sched, action.posologySchedule) ?: "• Posologia: ${action.posologySchedule}")
                }
                if (action.isCritical) {
                    sb.appendLine(context?.getString(R.string.llm_action_med_crit) ?: "• Classificazione: Farmaco salvavita / critico")
                }
            }
            is AssistantActionDraft.AddVital -> {
                sb.appendLine(context?.getString(R.string.llm_action_vital_intro) ?: "Ho rilevato questi parametri vitali:")
                if (action.systolicMmHg != null || action.diastolicMmHg != null) {
                    val sys = action.systolicMmHg?.toString() ?: "-"
                    val dia = action.diastolicMmHg?.toString() ?: "-"
                    sb.appendLine(context?.getString(R.string.llm_action_vital_bp, sys, dia) ?: "• Pressione Arteriosa: $sys/$dia mmHg")
                }
                action.heartRateBpm?.let {
                    sb.appendLine(context?.getString(R.string.llm_action_vital_hr, it) ?: "• Frequenza Cardiaca: $it bpm")
                }
                action.glucoseMgDl?.let {
                    sb.appendLine(context?.getString(R.string.llm_action_vital_glucose, it) ?: "• Glicemia: $it mg/dL")
                }
                action.spo2Percent?.let {
                    sb.appendLine(context?.getString(R.string.llm_action_vital_spo2, it) ?: "• Saturazione SpO2: $it %")
                }
                action.temperatureC?.let {
                    sb.appendLine(context?.getString(R.string.llm_action_vital_temp, it.toString()) ?: "• Temperatura: $it °C")
                }
                action.weightKg?.let {
                    sb.appendLine(context?.getString(R.string.llm_action_vital_weight, it.toString()) ?: "• Peso: $it kg")
                }
            }
            is AssistantActionDraft.AddExemption -> {
                sb.appendLine(context?.getString(R.string.llm_action_exemption_intro) ?: "Ho preparato il codice di esenzione ticket:")
                sb.appendLine(context?.getString(R.string.llm_action_exemption_code, action.code) ?: "• Codice: ${action.code}")
                sb.appendLine(context?.getString(R.string.llm_action_exemption_desc, action.description) ?: "• Descrizione: ${action.description}")
                sb.appendLine(context?.getString(R.string.llm_action_exemption_exp, action.expiryDate) ?: "• Scadenza: ${action.expiryDate}")
            }
            is AssistantActionDraft.AddVaccination -> {
                val yesNo = if (action.isMandatory) {
                    context?.getString(R.string.common_yes) ?: "Sì"
                } else {
                    context?.getString(R.string.common_no) ?: "No"
                }
                sb.appendLine(context?.getString(R.string.llm_action_vac_intro) ?: "Ho preparato la nuova vaccinazione:")
                sb.appendLine(context?.getString(R.string.llm_action_vac_name, action.vaccineName) ?: "• Vaccino: ${action.vaccineName}")
                sb.appendLine(context?.getString(R.string.llm_action_vac_date, action.administrationDate) ?: "• Data somministrazione: ${action.administrationDate}")
                sb.appendLine(context?.getString(R.string.llm_action_vac_mandatory, yesNo) ?: "• Obbligatorio PNPV: $yesNo")
            }
            is AssistantActionDraft.AddDevice -> {
                val activeStr = if (action.mriWarning) {
                    context?.getString(R.string.common_active_f) ?: "Attiva"
                } else {
                    context?.getString(R.string.common_inactive) ?: "Non attiva"
                }
                sb.appendLine(context?.getString(R.string.llm_action_dev_intro) ?: "Ho preparato il dispositivo impiantato:")
                sb.appendLine(context?.getString(R.string.llm_action_dev_name, action.name) ?: "• Dispositivo: ${action.name}")
                sb.appendLine(context?.getString(R.string.llm_action_dev_mri, activeStr) ?: "• Allerta RMN: $activeStr")
            }
            is AssistantActionDraft.AddAppointment -> {
                val catLabel = context?.getString(action.category.labelRes) ?: action.category.labelIt
                val hourSep = context?.getString(R.string.common_hour_sep) ?: "ore"
                val dt = action.dateTimeIso.replace("T", " $hourSep ")
                sb.appendLine(context?.getString(R.string.llm_action_appt_intro) ?: "Ho preparato il nuovo appuntamento sanitario:")
                sb.appendLine(context?.getString(R.string.llm_action_appt_title, action.title) ?: "• Prestazione: ${action.title}")
                sb.appendLine(context?.getString(R.string.llm_action_appt_type, catLabel) ?: "• Tipologia: $catLabel")
                sb.appendLine(context?.getString(R.string.llm_action_appt_dt, dt) ?: "• Data e ora: $dt")
            }
            is AssistantActionDraft.AddIceContact -> {
                sb.appendLine(context?.getString(R.string.llm_action_ice_intro) ?: "Ho preparato il nuovo contatto ICE:")
                sb.appendLine(context?.getString(R.string.llm_action_ice_rel, action.relationLabel) ?: "• Relazione: ${action.relationLabel}")
                sb.appendLine(context?.getString(R.string.llm_action_ice_phone, action.phoneNumber) ?: "• Telefono: ${action.phoneNumber}")
            }
            is AssistantActionDraft.AddChronicCondition -> {
                sb.appendLine(context?.getString(R.string.llm_action_chronic_intro) ?: "Ho preparato la patologia cronica:")
                sb.appendLine(context?.getString(R.string.llm_action_chronic_name, action.conditionName) ?: "• Patologia: ${action.conditionName}")
            }
            is AssistantActionDraft.OpenManualForm -> {
                val formLabel = context?.getString(action.formKind.labelRes) ?: action.formKind.labelIt
                sb.appendLine(
                    context?.getString(R.string.llm_action_open_form_hint, formLabel)
                        ?: "Per inserire '$formLabel' con tutti i controlli di validazione e i selettori guidati (date/menu a tendina), apri il modulo guidato qui sotto oppure scrivi i dettagli direttamente in chat (es. \"Aggiungi allergia Penicillina grave\" o \"Aggiungi pressione 125/80\")."
                )
            }
        }
        sb.appendLine()
        sb.append(
            context?.getString(R.string.llm_action_footer, effectiveLabel)
                ?: "— Elaborato localmente ($effectiveLabel) • Conferma sotto per salvare nella cartella cifrata."
        )
        return sb.toString().trim()
    }

    fun buildStructuredContext(
        profile: FamilyProfile,
        sections: Set<AssistantContextSection>,
        context: Context? = null
    ): String {
        val sb = StringBuilder()
        val notSpecified = context?.getString(R.string.common_not_specified) ?: "Non indicato"
        val nd = context?.getString(R.string.common_not_available) ?: "N/D"
        val noneF = context?.getString(R.string.common_none_f) ?: "Nessuna"
        val noneM = context?.getString(R.string.common_none) ?: "Nessuno"
        val mriTag = context?.getString(R.string.clinical_device_mri_tag) ?: " [ALERT RMN]"

        sb.appendLine(
            context?.getString(R.string.llm_ctx_profile, profile.displayName, profile.relationLabel, profile.birthYear)
                ?: "Profilo: ${profile.displayName} (${profile.relationLabel}, anno nascita ${profile.birthYear})"
        )

        if (AssistantContextSection.ADMIN_EXEMPTIONS in sections) {
            val mmg = profile.adminData.mmgPlsName.ifBlank { notSpecified }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_mmg, mmg, profile.adminData.mmgPlsPhone)
                    ?: "- MMG/PLS: $mmg ${profile.adminData.mmgPlsPhone}"
            )
            val ex = profile.adminData.exemptions.joinToString { item ->
                val exp = item.expiryDate.ifBlank { nd }
                context?.getString(R.string.llm_ctx_exemption_item, item.code, item.description, exp)
                    ?: "${item.code} (${item.description}, scad: $exp)"
            }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_exemptions, ex.ifBlank { noneF })
                    ?: "- Esenzioni ticket: ${ex.ifBlank { noneF }}"
            )
        }

        if (AssistantContextSection.ANAMNESIS in sections) {
            sb.appendLine(
                context?.getString(R.string.llm_ctx_blood, profile.clinicalData.bloodGroupRh.ifBlank { nd })
                    ?: "- Gruppo sanguigno: ${profile.clinicalData.bloodGroupRh.ifBlank { nd }}"
            )
            val allergies = profile.clinicalData.allergies.joinToString {
                val sev = context?.getString(it.severity.labelRes) ?: it.severity.labelIt
                "${it.allergen} [$sev: ${it.reaction}]"
            }
            val noAllergies = context?.getString(R.string.llm_ctx_allergies_none) ?: "Nessuna registrata"
            sb.appendLine(
                context?.getString(R.string.llm_ctx_allergies, allergies.ifBlank { noAllergies })
                    ?: "- Allergie: ${allergies.ifBlank { noAllergies }}"
            )
            sb.appendLine(
                context?.getString(R.string.llm_ctx_chronic, profile.clinicalData.chronicConditions.joinToString().ifBlank { noneF })
                    ?: "- Patologie croniche: ${profile.clinicalData.chronicConditions.joinToString().ifBlank { noneF }}"
            )
            val dev = profile.clinicalData.implantedDevices.joinToString { "${it.name}${if (it.mriWarning) mriTag else ""}" }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_devices, dev.ifBlank { noneM })
                    ?: "- Dispositivi impiantati: ${dev.ifBlank { noneM }}"
            )
        }

        if (AssistantContextSection.THERAPIES in sections) {
            val activeMeds = profile.medications.filter { it.isActive }
                .joinToString("; ") { "${it.drugName} (${it.dosage}, ${it.posologySchedule})" }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_therapies, activeMeds.ifBlank { noneF })
                    ?: "- Terapie attive: ${activeMeds.ifBlank { noneF }}"
            )
        }

        if (AssistantContextSection.DOCUMENTS in sections) {
            val docs = profile.documents.take(5).joinToString("; ") { "${it.dateIso} ${it.title}: ${it.summaryText}" }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_docs, docs.ifBlank { noneM })
                    ?: "- Ultimi referti: ${docs.ifBlank { noneM }}"
            )
        }

        if (AssistantContextSection.VITALS in sections) {
            val latest = profile.vitals.maxByOrNull { it.timestampIso }
            if (latest != null) {
                sb.appendLine(
                    context?.getString(
                        R.string.llm_ctx_vitals,
                        latest.timestampIso,
                        latest.systolicMmHg?.toString() ?: "-",
                        latest.diastolicMmHg?.toString() ?: "-",
                        latest.heartRateBpm?.toString() ?: "-",
                        latest.glucoseMgDl?.toString() ?: "-",
                        latest.spo2Percent?.toString() ?: "-"
                    ) ?: "- Ultimi parametri (${latest.timestampIso}): PA ${latest.systolicMmHg ?: "-"}/${latest.diastolicMmHg ?: "-"} mmHg, FC ${latest.heartRateBpm ?: "-"} bpm, Glicemia ${latest.glucoseMgDl ?: "-"} mg/dL, SpO2 ${latest.spo2Percent ?: "-"}%"
                )
            }
        }

        if (AssistantContextSection.APPOINTMENTS in sections) {
            val appts = profile.appointments.filter { !it.completed }.sortedBy { it.dateTimeIso }
                .joinToString("; ") {
                    val cat = context?.getString(it.category.labelRes) ?: it.category.labelIt
                    "${it.dateTimeIso} ${it.title} ($cat, CUP:${it.cupCode.ifBlank { "-" }}, NRE:${it.nreCode.ifBlank { "-" }})"
                }
            sb.appendLine(
                context?.getString(R.string.llm_ctx_appts, appts.ifBlank { noneM })
                    ?: "- Prossimi appuntamenti: ${appts.ifBlank { noneM }}"
            )
        }

        return sb.toString()
    }

    fun analyzeLocally(
        profile: FamilyProfile,
        question: String,
        sections: Set<AssistantContextSection>,
        activeModelLabel: String = "100% Offline • ${LocalModelCatalog.builtInEngine.name}",
        context: Context? = null
    ): String {
        val q = question.lowercase()
        val sb = StringBuilder()

        fun secName(sec: AssistantContextSection): String = context?.getString(sec.labelRes) ?: sec.labelIt
        fun sourceTag(sec: AssistantContextSection): String {
            val name = secName(sec)
            return context?.getString(R.string.llm_source_fmt, name) ?: "[Fonte: $name]"
        }
        val noneF = context?.getString(R.string.common_none_f) ?: "Nessuna"
        val nd = context?.getString(R.string.common_not_available) ?: "N/D"
        val notReg = context?.getString(R.string.common_not_registered) ?: "Non registrato"

        when {
            "visita" in q || "riepilogo" in q || "clinico" in q || "visit" in q || "summary" in q || "clinical" in q -> {
                sb.appendLine(
                    context?.getString(R.string.llm_summary_title, profile.displayName, profile.birthYear)
                        ?: "RIEPILOGO CLINICO PER LA PROSSIMA VISITA — ${profile.displayName} (${profile.birthYear})"
                )
                sb.appendLine()
                if (AssistantContextSection.ANAMNESIS in sections) {
                    sb.appendLine(sourceTag(AssistantContextSection.ANAMNESIS))
                    val blood = profile.clinicalData.bloodGroupRh.ifBlank { notReg }
                    sb.appendLine(context?.getString(R.string.llm_summary_blood, blood) ?: "• Gruppo Sanguigno: $blood")
                    val allergiesStr = profile.clinicalData.allergies.joinToString {
                        val sev = context?.getString(it.severity.labelRes) ?: it.severity.labelIt
                        "${it.allergen} ($sev)"
                    }.ifBlank { noneF }
                    sb.appendLine(context?.getString(R.string.llm_summary_allergies, allergiesStr) ?: "• Allergie critiche/note: $allergiesStr")
                    val chronicStr = profile.clinicalData.chronicConditions.joinToString().ifBlank { noneF }
                    sb.appendLine(context?.getString(R.string.llm_summary_chronic, chronicStr) ?: "• Patologie croniche: $chronicStr")
                    val mriAlerts = profile.clinicalData.implantedDevices.filter { it.mriWarning }
                    if (mriAlerts.isNotEmpty()) {
                        val devs = mriAlerts.joinToString { it.name }
                        sb.appendLine(context?.getString(R.string.llm_summary_mri_alerts, devs) ?: "• AVVISO RMN / DISPOSITIVI: $devs")
                    }
                }
                if (AssistantContextSection.THERAPIES in sections) {
                    sb.appendLine("\n${sourceTag(AssistantContextSection.THERAPIES)}")
                    val meds = profile.medications.filter { it.isActive }
                    sb.appendLine(context?.getString(R.string.llm_summary_active_meds, meds.size) ?: "• Terapie attive (${meds.size}):")
                    if (meds.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_summary_no_active_meds) ?: "  - Nessuna terapia attiva")
                    }
                    meds.forEach { sb.appendLine("  - ${it.drugName} (${it.activeIngredient}) — ${it.dosage}, ${it.posologySchedule}") }
                }
                if (AssistantContextSection.VITALS in sections && profile.vitals.isNotEmpty()) {
                    sb.appendLine("\n${sourceTag(AssistantContextSection.VITALS)}")
                    val v = profile.vitals.maxByOrNull { it.timestampIso }!!
                    sb.appendLine(
                        context?.getString(
                            R.string.llm_summary_latest_vitals,
                            v.timestampIso.take(10),
                            v.systolicMmHg?.toString() ?: "-",
                            v.diastolicMmHg?.toString() ?: "-",
                            v.heartRateBpm?.toString() ?: "-",
                            v.glucoseMgDl?.toString() ?: "-"
                        ) ?: "• Ultimi parametri (${v.timestampIso.take(10)}): PA ${v.systolicMmHg ?: "-"}/${v.diastolicMmHg ?: "-"} mmHg | FC ${v.heartRateBpm ?: "-"} bpm | Glicemia ${v.glucoseMgDl ?: "-"} mg/dL"
                    )
                }
                if (AssistantContextSection.DOCUMENTS in sections && profile.documents.isNotEmpty()) {
                    sb.appendLine("\n${sourceTag(AssistantContextSection.DOCUMENTS)}")
                    sb.appendLine(context?.getString(R.string.llm_summary_recent_docs) ?: "• Referti recenti da portare:")
                    profile.documents.sortedByDescending { it.dateIso }.take(3).forEach {
                        sb.appendLine("  - [${it.dateIso}] ${it.title}: ${it.summaryText.take(120)}")
                    }
                }
            }

            "appuntament" in q || "appointment" in q || "cup" in q || "mese" in q || "month" in q || "visite" in q || "calendario" in q || "calendar" in q -> {
                sb.appendLine(
                    context?.getString(R.string.llm_appts_title, profile.displayName)
                        ?: "AGENDA APPUNTAMENTI CUP & SPECIALISTICI — ${profile.displayName}"
                )
                sb.appendLine("${sourceTag(AssistantContextSection.APPOINTMENTS)}\n")
                if (AssistantContextSection.APPOINTMENTS !in sections) {
                    sb.appendLine(
                        context?.getString(R.string.llm_appts_excluded)
                            ?: "La sezione 'Appuntamenti' è attualmente esclusa dal contesto selezionato. Attivala sopra per consultarla."
                    )
                } else {
                    val pending = profile.appointments.filter { !it.completed }.sortedBy { it.dateTimeIso }
                    if (pending.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_appts_none) ?: "Nessun appuntamento futuro registrato per questo profilo.")
                    } else {
                        val hourSep = context?.getString(R.string.common_hour_sep) ?: "ore"
                        pending.forEach { ap ->
                            val catLabel = context?.getString(ap.category.labelRes) ?: ap.category.labelIt
                            sb.appendLine("• ${ap.dateTimeIso.replace("T", " $hourSep ")} — ${ap.title}")
                            sb.appendLine(context?.getString(R.string.llm_appts_type, catLabel) ?: "  Tipo: $catLabel")
                            if (ap.cupCode.isNotBlank() || ap.nreCode.isNotBlank()) {
                                sb.appendLine(
                                    context?.getString(
                                        R.string.llm_appts_codes,
                                        ap.cupCode.ifBlank { "-" },
                                        ap.nreCode.ifBlank { "-" },
                                        ap.ticketAmount.ifBlank { "-" }
                                    ) ?: "  CUP: ${ap.cupCode.ifBlank { "-" }} | NRE: ${ap.nreCode.ifBlank { "-" }} | Ticket: ${ap.ticketAmount.ifBlank { "-" }}"
                                )
                            }
                            if (ap.facility.isNotBlank()) {
                                sb.appendLine(context?.getString(R.string.llm_appts_facility, ap.facility, ap.department) ?: "  Sede: ${ap.facility} (${ap.department})")
                            }
                            if (ap.specialistName.isNotBlank()) {
                                sb.appendLine(context?.getString(R.string.llm_appts_specialist, ap.specialistName, ap.clinicAddress) ?: "  Specialista: ${ap.specialistName} - ${ap.clinicAddress}")
                            }
                            if (ap.preparationChecklist.isNotEmpty()) {
                                val prep = ap.preparationChecklist.joinToString("; ")
                                sb.appendLine(context?.getString(R.string.llm_appts_prep, prep) ?: "  Preparazione: $prep")
                            }
                        }
                    }
                }
            }

            "allerg" in q || "esenzion" in q || "exempt" in q || "terap" in q || "therap" in q || "farmac" in q || "drug" in q || "medicat" in q -> {
                sb.appendLine(
                    context?.getString(R.string.llm_check_title, profile.displayName)
                        ?: "VERIFICA ALLERGIE, ESENZIONI E TERAPIE — ${profile.displayName}"
                )
                sb.appendLine()
                if (AssistantContextSection.ANAMNESIS in sections) {
                    sb.appendLine(sourceTag(AssistantContextSection.ANAMNESIS))
                    if (profile.clinicalData.allergies.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_check_no_allergies) ?: "• Nessuna allergia registrata.")
                    }
                    profile.clinicalData.allergies.forEach {
                        val sev = context?.getString(it.severity.labelRes) ?: it.severity.labelIt
                        sb.appendLine("• ${it.allergen} (${it.category} - $sev)${if (it.reaction.isNotBlank()) ": ${it.reaction}" else ""}")
                    }
                }
                if (AssistantContextSection.ADMIN_EXEMPTIONS in sections) {
                    sb.appendLine("\n${sourceTag(AssistantContextSection.ADMIN_EXEMPTIONS)}")
                    if (profile.adminData.exemptions.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_check_no_exemptions) ?: "• Nessun codice di esenzione registrato.")
                    }
                    profile.adminData.exemptions.forEach {
                        val exp = it.expiryDate.ifBlank { nd }
                        sb.appendLine(
                            context?.getString(R.string.llm_check_exemption_item, it.code, it.description, exp)
                                ?: "• Cod. ${it.code}: ${it.description} (Scadenza: $exp)"
                        )
                    }
                }
                if (AssistantContextSection.THERAPIES in sections) {
                    sb.appendLine("\n${sourceTag(AssistantContextSection.THERAPIES)}")
                    val active = profile.medications.filter { it.isActive }
                    if (active.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_check_no_meds) ?: "• Nessuna terapia attiva.")
                    }
                    active.forEach {
                        val critTag = context?.getString(R.string.llm_check_med_crit) ?: " [SALVAVITA/CRITICA]"
                        val crit = if (it.isCriticalForEmergency) critTag else ""
                        sb.appendLine("• ${it.drugName}$crit — ${it.dosage}, ${it.posologySchedule}")
                    }
                }
            }

            "parametr" in q || "vital" in q || "pression" in q || "pressure" in q || "glicem" in q || "glucose" in q || "spo2" in q || "peso" in q || "weight" in q -> {
                sb.appendLine(
                    context?.getString(R.string.llm_vitals_title, profile.displayName)
                        ?: "ANDAMENTO PARAMETRI VITALI — ${profile.displayName}"
                )
                sb.appendLine("${sourceTag(AssistantContextSection.VITALS)}\n")
                if (AssistantContextSection.VITALS !in sections) {
                    sb.appendLine(context?.getString(R.string.llm_vitals_excluded) ?: "La sezione 'Parametri Vitali' è esclusa dal contesto selezionato.")
                } else if (profile.vitals.isEmpty()) {
                    sb.appendLine(context?.getString(R.string.llm_vitals_none) ?: "Nessun parametro vitale registrato per questo profilo.")
                } else {
                    val ordered = profile.vitals.sortedByDescending { it.timestampIso }
                    val latest = ordered.first()
                    sb.appendLine(
                        context?.getString(
                            R.string.llm_vitals_latest,
                            latest.timestampIso.replace("T", " "),
                            latest.systolicMmHg?.toString() ?: "-",
                            latest.diastolicMmHg?.toString() ?: "-",
                            latest.heartRateBpm?.toString() ?: "-",
                            latest.glucoseMgDl?.toString() ?: "-",
                            latest.spo2Percent?.toString() ?: "-"
                        ) ?: "• Ultima rilevazione (${latest.timestampIso.replace("T", " ")}): PA ${latest.systolicMmHg ?: "-"}/${latest.diastolicMmHg ?: "-"} mmHg | FC ${latest.heartRateBpm ?: "-"} bpm | Glicemia ${latest.glucoseMgDl ?: "-"} mg/dL | SpO2 ${latest.spo2Percent ?: "-"}%"
                    )
                    val sysList = ordered.mapNotNull { it.systolicMmHg }
                    val diaList = ordered.mapNotNull { it.diastolicMmHg }
                    val gluList = ordered.mapNotNull { it.glucoseMgDl }
                    if (sysList.isNotEmpty() && diaList.isNotEmpty()) {
                        sb.appendLine(
                            context?.getString(R.string.llm_vitals_avg_bp, sysList.size, sysList.average().toInt(), diaList.average().toInt())
                                ?: "• Media pressione (${sysList.size} misurazioni): ${sysList.average().toInt()}/${diaList.average().toInt()} mmHg"
                        )
                    }
                    if (gluList.isNotEmpty()) {
                        sb.appendLine(
                            context?.getString(R.string.llm_vitals_avg_glu, gluList.size, gluList.average().toInt())
                                ?: "• Media glicemia (${gluList.size} misurazioni): ${gluList.average().toInt()} mg/dL"
                        )
                    }
                }
            }

            "refert" in q || "report" in q || "document" in q || "esam" in q || "exam" in q || "vaccin" in q -> {
                sb.appendLine(
                    context?.getString(R.string.llm_docs_title, profile.displayName)
                        ?: "RICERCA REFERTI & VACCINI — ${profile.displayName}"
                )
                sb.appendLine("${sourceTag(AssistantContextSection.DOCUMENTS)}\n")
                if (AssistantContextSection.DOCUMENTS !in sections) {
                    sb.appendLine(context?.getString(R.string.llm_docs_excluded) ?: "La sezione 'Referti & Documenti' è esclusa dal contesto selezionato.")
                } else {
                    if (profile.documents.isEmpty()) {
                        sb.appendLine(context?.getString(R.string.llm_docs_none) ?: "Nessun referto salvato.")
                    } else {
                        profile.documents.sortedByDescending { it.dateIso }.forEach { d ->
                            sb.appendLine("• [${d.dateIso}] ${d.title} (${d.specialtyTag}) — ${d.summaryText}")
                        }
                    }
                    if (profile.vaccinations.isNotEmpty()) {
                        sb.appendLine("\n${context?.getString(R.string.llm_docs_vacs_header) ?: "Vaccinazioni registrate:"}")
                        profile.vaccinations.forEach { v ->
                            val booster = if (v.boosterDueDate.isNotBlank()) {
                                context?.getString(R.string.llm_docs_vac_booster, v.boosterDueDate) ?: " — Richiamo: ${v.boosterDueDate}"
                            } else ""
                            sb.appendLine("• ${v.vaccineName} (${v.administrationDate})$booster")
                        }
                    }
                }
            }

            else -> {
                val secList = sections.joinToString { secName(it) }
                sb.appendLine(
                    context?.getString(R.string.llm_default_title, profile.displayName, profile.relationLabel)
                        ?: "SCHEDA SINTETICA LOCALE — ${profile.displayName} (${profile.relationLabel})"
                )
                sb.appendLine(
                    (context?.getString(R.string.llm_default_source, secList)
                        ?: "[Fonte: Sezioni selezionate: $secList]") + "\n"
                )
                sb.appendLine(buildStructuredContext(profile, sections, context))
                sb.appendLine(
                    "\n" + (context?.getString(R.string.llm_default_tip)
                        ?: "Suggerimento: puoi chiedere riepiloghi o inserire dati scrivendo es. 'Aggiungi allergia Penicillina grave', 'Aggiungi pressione 125/80' o 'Aggiungi farmaco Eutirox'.")
                )
            }
        }

        sb.appendLine()
        sb.append(
            context?.getString(R.string.llm_analyze_footer, activeModelLabel)
                ?: "— Elaborato localmente ($activeModelLabel) • Nota AI Act: verifica sempre i dati originali con il medico."
        )
        return sb.toString().trim()
    }
}
