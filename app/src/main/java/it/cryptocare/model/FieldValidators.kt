package it.cryptocare.model

import android.content.Context
import androidx.annotation.StringRes
import it.cryptocare.R

data class FieldCheckResult(
    val isValid: Boolean,
    val messageIt: String? = null,
    val isWarningOnly: Boolean = false,
    @StringRes val messageRes: Int? = null,
    val formatArgs: List<Any> = emptyList()
)

data class DrugPreset(
    val drugName: String,
    val activeIngredient: String,
    val defaultDosage: String,
    val defaultSchedule: String,
    val isCritical: Boolean = false
)

data class ExemptionPreset(
    val code: String,
    val description: String
)

data class VaccinePreset(
    val name: String,
    val isMandatory: Boolean
)

data class DevicePreset(
    val name: String,
    val defaultMriWarning: Boolean
)

object ClinicalPresets {
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "0+", "0-", "Non noto")

    val organDonationStatuses = listOf(
        "Sì - Consenso registrato (CIE / AIDO)",
        "Sì - Dichiarazione scritta / ASL",
        "No - Diniego espresso",
        "Non espressa"
    )

    val allergyCategories = listOf(
        "Farmaco",
        "Alimento",
        "Lattice",
        "Puntura d'insetto",
        "Pollini / Acari",
        "Mezzo di contrasto",
        "Altro"
    )

    val commonAllergens = listOf(
        "Penicillina / Amoxicillina",
        "FANS (Ibuprofene / Aspirina)",
        "Sulfamidici",
        "Mezzo di contrasto iodato",
        "Lattice naturale",
        "Arachidi",
        "Frutta a guscio (Noci / Nocciole)",
        "Crostacei / Pesce",
        "Latte / Lattosio",
        "Uovo",
        "Glutine / Frumento",
        "Veleno di imenotteri (Api / Vespe)",
        "Nichel",
        "Pollini / Graminacee",
        "Acari della polvere"
    )

    val commonAllergyReactions = listOf(
        "Anafilassi / Shock anafilattico",
        "Edema della glottide / Difficoltà respiratoria",
        "Orticaria diffusa / Angioedema",
        "Rash cutaneo / Prurito",
        "Broncospasmo / Asma",
        "Disturbi gastrointestinali"
    )

    val commonDevices = listOf(
        DevicePreset("Pacemaker bicamerale", true),
        DevicePreset("Defibrillatore impiantabile (ICD)", true),
        DevicePreset("Impianto cocleare", true),
        DevicePreset("Neurostimolatore midollare", true),
        DevicePreset("Pompa impiantabile per insulina", true),
        DevicePreset("Stent coronarico medicato", false),
        DevicePreset("Valvola cardiaca meccanica", false),
        DevicePreset("Protesi d'anca / ginocchio in titanio", false),
        DevicePreset("Placche / viti ortopediche", false)
    )

    val commonDrugs = listOf(
        DrugPreset("Tachipirina 1000 mg", "Paracetamolo", "1 compressa", "Al bisogno (max 3/die)"),
        DrugPreset("Cardioaspirin 100 mg", "Acido acetilsalicilico", "1 compressa", "12:30 dopo pranzo", isCritical = true),
        DrugPreset("Ramipril 5 mg", "Ramipril", "1 compressa", "08:00 ogni mattina"),
        DrugPreset("Eutirox 50 mcg", "Levotiroxina", "1 compressa", "07:00 a digiuno"),
        DrugPreset("Metformina 500 mg", "Metformina", "1 compressa", "Durante i pasti"),
        DrugPreset("Eliquis 5 mg", "Apixaban", "1 compressa", "08:00 e 20:00", isCritical = true),
        DrugPreset("Coumadin 5 mg", "Warfarin", "Secondo schema INR", "18:00 ogni sera", isCritical = true),
        DrugPreset("Atorvastatina 20 mg", "Atorvastatina", "1 compressa", "21:00 ogni sera"),
        DrugPreset("Pantoprazolo 20 mg", "Pantoprazolo", "1 compressa", "07:30 prima di colazione"),
        DrugPreset("Lasix 25 mg", "Furosemide", "1 compressa", "08:00 ogni mattina"),
        DrugPreset("Ventolin spray 100 mcg", "Salbutamolo", "2 erogazioni", "Al bisogno per broncospasmo"),
        DrugPreset("Insulina Glargine", "Insulina glargine", "UI prescritte", "22:00 ogni sera", isCritical = true)
    )

    val commonDosages = listOf(
        "1 compressa",
        "1/2 compressa",
        "2 compresse",
        "1 bustina",
        "2 erogazioni (spray)",
        "10 gocce",
        "1 flaconcino",
        "Secondo schema INR"
    )

    val commonPosologies = listOf(
        "08:00 ogni mattina",
        "07:00 a digiuno",
        "21:00 ogni sera",
        "Ogni 12 ore (08:00 - 20:00)",
        "Ogni 8 ore",
        "Dopo i pasti principali",
        "Al bisogno (PRN)"
    )

    val commonExemptions = listOf(
        ExemptionPreset("E01", "Età < 6 anni o > 65 anni con reddito familiare < 36.151,98 €"),
        ExemptionPreset("E02", "Disoccupato e familiari a carico (reddito < soglia)"),
        ExemptionPreset("E03", "Titolare di assegno/pensione sociale"),
        ExemptionPreset("E04", "Titolare di pensione al minimo > 60 anni"),
        ExemptionPreset("013", "Diabete mellito"),
        ExemptionPreset("026", "Ipertensione arteriosa con danno d'organo"),
        ExemptionPreset("031", "Ipertensione arteriosa senza danno d'organo"),
        ExemptionPreset("007", "Asma bronchiale"),
        ExemptionPreset("048", "Soggetti affetti da patologie neoplastiche (oncologia)"),
        ExemptionPreset("059", "Malattia infiammatoria cronica intestinale (Crohn / RCU)"),
        ExemptionPreset("C01", "Invalidità civile al 100% con diritto a indennità")
    )

    val commonVaccines = listOf(
        VaccinePreset("Esavalente (DTPa-IPV-HBV-Hib)", true),
        VaccinePreset("MPRV (Morbillo-Parotite-Rosolia-Varicella)", true),
        VaccinePreset("Antitetanica - Difterite - Pertosse (dTpa)", true),
        VaccinePreset("Anti-Meningococco B", false),
        VaccinePreset("Anti-Pneumococco (PCV20)", false),
        VaccinePreset("Antinfluenzale stagionale", false),
        VaccinePreset("Anti-COVID-19 mRNA", false),
        VaccinePreset("Anti-Herpes Zoster (Fuoco di Sant'Antonio)", false),
        VaccinePreset("Anti-Papillomavirus (HPV)", false),
        VaccinePreset("Anti-Epatite B (HBV)", true)
    )

    val medicalSpecialties = listOf(
        "Medicina Generale",
        "Pediatria",
        "Cardiologia",
        "Endocrinologia / Diabetologia",
        "Ortopedia",
        "Neurologia",
        "Pneumologia",
        "Oculistica",
        "Otorinolaringoiatria",
        "Dermatologia",
        "Ginecologia",
        "Urologia",
        "Radiologia / Diagnostica",
        "Laboratorio Analisi"
    )

    val documentTypes = listOf(
        "Analisi del Sangue",
        "Visita Specialistica",
        "Diagnostica (RMN / TAC / RX)",
        "Ecografia / Ecodoppler",
        "Elettrocardiogramma (ECG)",
        "Lettera di Dimissione",
        "Pronto Soccorso",
        "Certificato Medico",
        "Altro"
    )

    val chronicConditionSuggestions = listOf(
        "Ipertensione arteriosa essenziale",
        "Diabete mellito tipo 2",
        "Asma bronchiale",
        "Ipotiroidismo",
        "Dislipidemia / Ipercolesterolemia",
        "Fibrillazione atriale",
        "Reflusso gastroesofageo (MRGE)",
        "Osteoporosi",
        "BPCO",
        "Celiachia"
    )

    val iceRelationSuggestions = listOf(
        "Coniuge / Partner",
        "Figlio/a",
        "Madre",
        "Padre",
        "Fratello / Sorella",
        "Medico di fiducia",
        "Caregiver / Tutore"
    )

    val familyRelationSuggestions = listOf(
        "Figlio/a",
        "Coniuge / Partner",
        "Madre",
        "Padre",
        "Nonno/a",
        "Familiare / Tutelato"
    )

    val appointmentTitleSuggestions = listOf(
        "Controllo Cardiologico + ECG",
        "Prelievo Ematico (Esami di routine)",
        "Visita Endocrinologica / Diabetologica",
        "Visita Oculistica",
        "Ecografia Addome Completo",
        "Visita Ortopedica",
        "Bilancio di salute Pediatrico",
        "Vaccinazione stagionale / richiamo",
        "Visita Dermatologica (Mappa nei)"
    )

    fun bloodGroups(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_blood_groups).toList()

    fun organDonationStatuses(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_organ_donation_statuses).toList()

    fun allergyCategories(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_allergy_categories).toList()

    fun commonAllergens(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_common_allergens).toList()

    fun commonAllergyReactions(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_allergy_reactions).toList()

    fun commonDosages(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_common_dosages).toList()

    fun commonPosologies(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_common_posologies).toList()

    fun medicalSpecialties(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_medical_specialties).toList()

    fun documentTypes(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_document_types).toList()

    fun chronicConditionSuggestions(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_chronic_conditions).toList()

    fun iceRelationSuggestions(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_ice_relations).toList()

    fun familyRelationSuggestions(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_family_relations).toList()

    fun appointmentTitleSuggestions(context: Context): List<String> =
        context.resources.getStringArray(R.array.preset_appointment_titles).toList()

    fun commonDevices(context: Context): List<DevicePreset> {
        val names = context.resources.getStringArray(R.array.preset_device_names)
        return commonDevices.mapIndexed { idx, preset ->
            preset.copy(name = names.getOrNull(idx) ?: preset.name)
        }
    }

    fun commonExemptions(context: Context): List<ExemptionPreset> {
        val descs = context.resources.getStringArray(R.array.preset_exemption_descriptions)
        return commonExemptions.mapIndexed { idx, preset ->
            preset.copy(description = descs.getOrNull(idx) ?: preset.description)
        }
    }

    fun commonVaccines(context: Context): List<VaccinePreset> {
        val names = context.resources.getStringArray(R.array.preset_vaccine_names)
        return commonVaccines.mapIndexed { idx, preset ->
            preset.copy(name = names.getOrNull(idx) ?: preset.name)
        }
    }

    fun commonDrugs(context: Context): List<DrugPreset> {
        val ings = context.resources.getStringArray(R.array.preset_drug_active_ingredients)
        val dosages = context.resources.getStringArray(R.array.preset_drug_dosages)
        val schedules = context.resources.getStringArray(R.array.preset_drug_schedules)
        return commonDrugs.mapIndexed { idx, preset ->
            preset.copy(
                activeIngredient = ings.getOrNull(idx) ?: preset.activeIngredient,
                defaultDosage = dosages.getOrNull(idx) ?: preset.defaultDosage,
                defaultSchedule = schedules.getOrNull(idx) ?: preset.defaultSchedule
            )
        }
    }
}

object FieldValidators {

    private val CF_REGEX = Regex("^[A-Z]{6}[0-9LMNPQRSTUV]{2}[ABCDEHLMPRST][0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{3}[A-Z]$")
    private val TEAM_REGEX = Regex("^80380[0-9]{15}$")
    private val NRE_REGEX = Regex("^[0-9A-Z]{15}$")
    private val CUP_REGEX = Regex("^[A-Z0-9\\-_/]{5,24}$")
    private val EXEMPTION_REGEX = Regex("^[A-Z0-9]{3,6}$")
    private val PHONE_REGEX = Regex("^(\\+?[0-9][0-9\\s\\-]{5,17})$")
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val CF_ODD_MAP = mapOf(
        '0' to 1, '1' to 0, '2' to 5, '3' to 7, '4' to 9, '5' to 13, '6' to 15, '7' to 17, '8' to 19, '9' to 21,
        'A' to 1, 'B' to 0, 'C' to 5, 'D' to 7, 'E' to 9, 'F' to 13, 'G' to 15, 'H' to 17, 'I' to 19, 'J' to 21,
        'K' to 2, 'L' to 4, 'M' to 18, 'N' to 20, 'O' to 11, 'P' to 3, 'Q' to 6, 'R' to 8, 'S' to 12, 'T' to 14,
        'U' to 16, 'V' to 10, 'W' to 22, 'X' to 25, 'Y' to 24, 'Z' to 23
    )

    fun validateCodiceFiscale(raw: String, required: Boolean = false): FieldCheckResult {
        val v = raw.trim().uppercase()
        if (v.isEmpty()) {
            return if (required) FieldCheckResult(false, "Codice Fiscale obbligatorio", messageRes = R.string.val_cf_required)
            else FieldCheckResult(true, null)
        }
        if (v.length != 16) {
            return FieldCheckResult(
                isValid = false,
                messageIt = "Il Codice Fiscale deve avere 16 caratteri (${v.length}/16)",
                messageRes = R.string.val_cf_length,
                formatArgs = listOf(v.length)
            )
        }
        if (!CF_REGEX.matches(v)) {
            return FieldCheckResult(
                isValid = false,
                messageIt = "Formato Codice Fiscale non valido (16 caratteri alfanumerici)",
                messageRes = R.string.val_cf_format
            )
        }
        val expectedCin = computeCfCheckDigit(v.substring(0, 15))
        return if (v[15] == expectedCin) {
            FieldCheckResult(
                isValid = true,
                messageIt = "Codice Fiscale formalmente valido",
                messageRes = R.string.val_cf_valid
            )
        } else {
            FieldCheckResult(
                isValid = true,
                messageIt = "Struttura valida (CIN atteso: $expectedCin — verifica eventuali refusi)",
                isWarningOnly = true,
                messageRes = R.string.val_cf_cin_warn,
                formatArgs = listOf(expectedCin.toString())
            )
        }
    }

    private fun computeCfCheckDigit(first15: String): Char {
        var sum = 0
        for (i in first15.indices) {
            val ch = first15[i]
            val isOddPos = (i % 2 == 0) // 1-indexed odd -> 0-indexed even
            sum += if (isOddPos) {
                CF_ODD_MAP[ch] ?: 0
            } else {
                if (ch.isDigit()) ch - '0' else ch - 'A'
            }
        }
        return ('A' + (sum % 26))
    }

    fun validateTeamNumber(raw: String): FieldCheckResult {
        val v = raw.trim().replace(" ", "")
        if (v.isEmpty()) return FieldCheckResult(true)
        if (!v.all(Char::isDigit)) return FieldCheckResult(false, "Inserire solo cifre numeriche", messageRes = R.string.val_team_digits)
        if (v.length != 20) return FieldCheckResult(false, "La Tessera TEAM richiede 20 cifre (${v.length}/20)", messageRes = R.string.val_team_length, formatArgs = listOf(v.length))
        if (!TEAM_REGEX.matches(v)) return FieldCheckResult(false, "Le tessere italiane TEAM iniziano con 80380", messageRes = R.string.val_team_prefix)
        return FieldCheckResult(true, "Numero TEAM valido (20 cifre)", messageRes = R.string.val_team_valid)
    }

    fun validateNreCode(raw: String): FieldCheckResult {
        val v = raw.trim().uppercase().replace(" ", "")
        if (v.isEmpty()) return FieldCheckResult(true)
        if (!NRE_REGEX.matches(v)) {
            return FieldCheckResult(
                isValid = false,
                messageIt = "L'NRE deve contenere esattamente 15 caratteri alfanumerici (${v.length}/15)",
                messageRes = R.string.val_nre_format,
                formatArgs = listOf(v.length)
            )
        }
        return FieldCheckResult(true, "Codice NRE valido", messageRes = R.string.val_nre_valid)
    }

    fun validateCupCode(raw: String): FieldCheckResult {
        val v = raw.trim().uppercase()
        if (v.isEmpty()) return FieldCheckResult(true)
        if (!CUP_REGEX.matches(v)) {
            return FieldCheckResult(false, "Codice CUP non valido (min. 5 caratteri alfanumerici, senza spazi)", messageRes = R.string.val_cup_format)
        }
        return FieldCheckResult(true)
    }

    fun validateExemptionCode(raw: String): FieldCheckResult {
        val v = raw.trim().uppercase()
        if (v.isEmpty()) return FieldCheckResult(false, "Codice esenzione obbligatorio", messageRes = R.string.val_exemption_required)
        if (!EXEMPTION_REGEX.matches(v)) {
            return FieldCheckResult(false, "Usa 3-6 caratteri alfanumerici (es. E01, 026, 048, C01)", messageRes = R.string.val_exemption_format)
        }
        return FieldCheckResult(true)
    }

    fun validatePhone(raw: String, required: Boolean = false): FieldCheckResult {
        val v = raw.trim()
        if (v.isEmpty()) {
            return if (required) FieldCheckResult(false, "Numero di telefono obbligatorio", messageRes = R.string.val_phone_required)
            else FieldCheckResult(true)
        }
        if (!PHONE_REGEX.matches(v)) {
            return FieldCheckResult(false, "Formato telefono non valido (es. +39 000 0000000)", messageRes = R.string.val_phone_format)
        }
        return FieldCheckResult(true)
    }

    fun validateIsoDate(raw: String, allowIllimitata: Boolean = false, required: Boolean = false): FieldCheckResult {
        val v = raw.trim()
        if (v.isEmpty()) {
            return if (required) FieldCheckResult(false, "Seleziona una data", messageRes = R.string.val_date_required) else FieldCheckResult(true)
        }
        if (allowIllimitata && (v.equals("Illimitata", ignoreCase = true) || v.equals("Unlimited", ignoreCase = true))) {
            return FieldCheckResult(true)
        }
        if (!ISO_DATE_REGEX.matches(v)) {
            return FieldCheckResult(false, "Seleziona una data valida (YYYY-MM-DD)", messageRes = R.string.val_date_format)
        }
        val month = v.substring(5, 7).toIntOrNull() ?: return FieldCheckResult(false, "Mese non valido", messageRes = R.string.val_date_month)
        val day = v.substring(8, 10).toIntOrNull() ?: return FieldCheckResult(false, "Giorno non valido", messageRes = R.string.val_date_day)
        if (month !in 1..12 || day !in 1..31) {
            return FieldCheckResult(false, "Data calendario non valida", messageRes = R.string.val_date_calendar)
        }
        return FieldCheckResult(true)
    }

    fun validateIntRange(raw: String, min: Int, max: Int, label: String): FieldCheckResult {
        val v = raw.trim()
        if (v.isEmpty()) return FieldCheckResult(true)
        val num = v.toIntOrNull() ?: return FieldCheckResult(
            isValid = false,
            messageIt = "$label: inserisci un numero intero",
            messageRes = R.string.val_int_invalid,
            formatArgs = listOf(label)
        )
        if (num !in min..max) {
            return FieldCheckResult(
                isValid = false,
                messageIt = "$label fuori intervallo plausibile ($min–$max)",
                messageRes = R.string.val_int_range,
                formatArgs = listOf(label, min, max)
            )
        }
        return FieldCheckResult(true)
    }

    fun validateDoubleRange(raw: String, min: Double, max: Double, label: String): FieldCheckResult {
        val v = raw.trim().replace(",", ".")
        if (v.isEmpty()) return FieldCheckResult(true)
        val num = v.toDoubleOrNull() ?: return FieldCheckResult(
            isValid = false,
            messageIt = "$label: inserisci un valore numerico",
            messageRes = R.string.val_double_invalid,
            formatArgs = listOf(label)
        )
        if (num < min || num > max) {
            return FieldCheckResult(
                isValid = false,
                messageIt = "$label fuori intervallo plausibile ($min–$max)",
                messageRes = R.string.val_double_range,
                formatArgs = listOf(label, min.toString(), max.toString())
            )
        }
        return FieldCheckResult(true)
    }

    fun validateBloodPressurePair(sysRaw: String, diaRaw: String): FieldCheckResult {
        val sys = sysRaw.trim().toIntOrNull()
        val dia = diaRaw.trim().toIntOrNull()
        if (sys != null && dia != null && sys <= dia) {
            return FieldCheckResult(false, "La PA Sistolica deve essere maggiore della Diastolica", messageRes = R.string.val_bp_pair)
        }
        return FieldCheckResult(true)
    }
}
