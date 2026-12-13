package it.cryptocare.model

import androidx.annotation.StringRes
import com.squareup.moshi.JsonClass
import it.cryptocare.R
import java.util.UUID

enum class LegalBasisRole(
    val labelIt: String,
    val legalNoteIt: String,
    @StringRes val labelRes: Int,
    @StringRes val legalNoteRes: Int
) {
    TITOLARE(
        "Titolare (Io)",
        "Gestione diretta dei propri dati sanitari ex Art. 9, par. 2, lett. a) GDPR.",
        R.string.legal_basis_titolare_label,
        R.string.legal_basis_titolare_note
    ),
    MINORE_RESPONSABILITA_GENITORIALE(
        "Figlio/a minore",
        "Inserimento effettuato nell'esercizio della responsabilità genitoriale (Art. 8 GDPR & Art. 2-quinquies Codice Privacy).",
        R.string.legal_basis_minor_label,
        R.string.legal_basis_minor_note
    ),
    DELEGATO_CONSENZIENTE(
        "Familiare / Coniuge consenziente",
        "Gestione su delega e consenso esplicito dell'interessato adulto (Art. 9 GDPR).",
        R.string.legal_basis_delegated_label,
        R.string.legal_basis_delegated_note
    ),
    TUTORE_AMMINISTRATORE(
        "Tutore / Amministratore di sostegno",
        "Gestione in qualità di tutore o amministratore di sostegno legalmente nominato.",
        R.string.legal_basis_guardian_label,
        R.string.legal_basis_guardian_note
    )
}

enum class AllergySeverity(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    CRITICA("Critica / Anafilassi", R.string.severity_critical),
    MODERATA("Moderata", R.string.severity_moderate),
    LIEVE("Lieve / Intolleranza", R.string.severity_mild)
}

enum class AppointmentCategory(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    CUP_SSN("Prenotazione CUP / SSN", R.string.appt_cat_cup_ssn),
    PRIVATE_SPECIALIST("Visita Specialistica Privata", R.string.appt_cat_private),
    DIAGNOSTIC_VACCINE("Esame Diagnostico / Prelievo / Vaccino", R.string.appt_cat_diagnostic)
}

enum class RecurrenceRule(
    val labelIt: String,
    val monthsStep: Int,
    val daysStep: Int,
    @StringRes val labelRes: Int
) {
    NONE("Nessuna ricorrenza", 0, 0, R.string.recurrence_none),
    WEEKLY("Ogni settimana", 0, 7, R.string.recurrence_weekly),
    MONTHLY("Ogni mese", 1, 0, R.string.recurrence_monthly),
    EVERY_3_MONTHS("Ogni 3 mesi", 3, 0, R.string.recurrence_every_3_months),
    EVERY_6_MONTHS("Ogni 6 mesi", 6, 0, R.string.recurrence_every_6_months),
    YEARLY("Ogni anno", 12, 0, R.string.recurrence_yearly)
}

@JsonClass(generateAdapter = true)
data class ConsentState(
    val clinicalDisclaimerAccepted: Boolean = false,
    val healthDataConsentAccepted: Boolean = false,
    val emergencyModeEnabled: Boolean = false,
    val localLlmEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 2
)

@JsonClass(generateAdapter = true)
data class ConsentAuditEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampIso: String,
    val action: String,
    val details: String
)

@JsonClass(generateAdapter = true)
data class ExemptionCode(
    val id: String = UUID.randomUUID().toString(),
    val code: String,
    val description: String,
    val expiryDate: String = ""
)

@JsonClass(generateAdapter = true)
data class AdminData(
    val codiceFiscale: String = "",
    val tesseraSanitariaNumber: String = "",
    val tesseraExpiry: String = "",
    val asl: String = "",
    val mmgPlsName: String = "",
    val mmgPlsPhone: String = "",
    val mmgPlsHours: String = "",
    val exemptions: List<ExemptionCode> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AllergyEntry(
    val id: String = UUID.randomUUID().toString(),
    val allergen: String,
    val category: String = "Farmaco",
    val severity: AllergySeverity = AllergySeverity.MODERATA,
    val reaction: String = ""
)

@JsonClass(generateAdapter = true)
data class ImplantedDeviceEntry(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val modelLot: String = "",
    val mriWarning: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ClinicalData(
    val bloodGroupRh: String = "",
    val allergies: List<AllergyEntry> = emptyList(),
    val chronicConditions: List<String> = emptyList(),
    val pastConditions: List<String> = emptyList(),
    val familyHistory: List<String> = emptyList(),
    val surgeriesAndHospitalizations: List<String> = emptyList(),
    val implantedDevices: List<ImplantedDeviceEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MedicationEntry(
    val id: String = UUID.randomUUID().toString(),
    val drugName: String,
    val activeIngredient: String = "",
    val dosage: String = "",
    val posologySchedule: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val isActive: Boolean = true,
    val isCriticalForEmergency: Boolean = false,
    val adverseEffectsNotes: String = ""
)

@JsonClass(generateAdapter = true)
data class VaccinationEntry(
    val id: String = UUID.randomUUID().toString(),
    val vaccineName: String,
    val isMandatory: Boolean = false,
    val administrationDate: String,
    val boosterDueDate: String = "",
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
data class MedicalDocumentEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val specialtyTag: String,
    val docType: String,
    val dateIso: String,
    val facilityOrDoctor: String = "",
    val summaryText: String = "",
    val attachmentRef: String = ""
)

@JsonClass(generateAdapter = true)
data class VitalMeasurement(
    val id: String = UUID.randomUUID().toString(),
    val timestampIso: String,
    val systolicMmHg: Int? = null,
    val diastolicMmHg: Int? = null,
    val heartRateBpm: Int? = null,
    val glucoseMgDl: Int? = null,
    val weightKg: Double? = null,
    val heightCm: Int? = null,
    val temperatureC: Double? = null,
    val spo2Percent: Int? = null,
    val symptomNote: String = ""
)

@JsonClass(generateAdapter = true)
data class OrganDonationWishes(
    val declarationStatus: String = "Non espressa",
    val donorCardRef: String = "",
    val datNotes: String = ""
)

@JsonClass(generateAdapter = true)
data class IceContact(
    val id: String = UUID.randomUUID().toString(),
    val relationLabel: String,
    val phoneNumber: String
)

@JsonClass(generateAdapter = true)
data class AppointmentEntry(
    val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val title: String,
    val category: AppointmentCategory,
    val dateTimeIso: String,
    val durationMinutes: Int = 30,
    val cupCode: String = "",
    val nreCode: String = "",
    val facility: String = "",
    val department: String = "",
    val ticketAmount: String = "",
    val specialistName: String = "",
    val specialty: String = "",
    val clinicAddress: String = "",
    val secretaryPhone: String = "",
    val estimatedCost: String = "",
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val parentSeriesId: String? = null,
    val preparationChecklist: List<String> = emptyList(),
    val reminderOffsetsMinutes: List<Int> = listOf(1440, 120),
    val notes: String = "",
    val completed: Boolean = false
)

@JsonClass(generateAdapter = true)
data class FamilyProfile(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val relationLabel: String,
    val legalBasis: LegalBasisRole,
    val birthYear: Int,
    val optionalPinHash: String? = null,
    val optionalPinSalt: String? = null,
    val adminData: AdminData = AdminData(),
    val clinicalData: ClinicalData = ClinicalData(),
    val medications: List<MedicationEntry> = emptyList(),
    val vaccinations: List<VaccinationEntry> = emptyList(),
    val documents: List<MedicalDocumentEntry> = emptyList(),
    val vitals: List<VitalMeasurement> = emptyList(),
    val organDonation: OrganDonationWishes = OrganDonationWishes(),
    val iceContacts: List<IceContact> = emptyList(),
    val appointments: List<AppointmentEntry> = emptyList()
)

const val BUILTIN_LOCAL_ENGINE_ID = "builtin_clinical_offline"

@JsonClass(generateAdapter = true)
data class ImportedLocalModelMeta(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long
)

enum class AppThemeMode(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    SYSTEM("Sistema", R.string.theme_system),
    LIGHT("Chiaro", R.string.theme_light),
    DARK("Scuro", R.string.theme_dark)
}

@JsonClass(generateAdapter = true)
data class AccessibilitySettings(
    val fontScale: Float = 1.0f,
    val highContrastMode: Boolean = false,
    val largeTouchTargets: Boolean = false,
    val reduceAnimations: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)

@JsonClass(generateAdapter = true)
data class VaultData(
    val profiles: List<FamilyProfile> = emptyList(),
    val activeProfileId: String = "",
    val consentState: ConsentState = ConsentState(),
    val auditLog: List<ConsentAuditEntry> = emptyList(),
    val selectedLocalModelId: String = BUILTIN_LOCAL_ENGINE_ID,
    val importedLocalModels: List<ImportedLocalModelMeta> = emptyList(),
    val aiActAcknowledged: Boolean = true,
    val compilationWizardPromptEnabled: Boolean = true,
    val accessibilitySettings: AccessibilitySettings = AccessibilitySettings()
)

@JsonClass(generateAdapter = true)
data class EmergencyProfileCard(
    val profileId: String,
    val tabLabelIt: String,
    val tabLabelEn: String,
    val birthYear: Int,
    val bloodGroupRh: String,
    val criticalAllergies: List<String>,
    val lifeThreateningConditions: List<String>,
    val criticalMedications: List<String>,
    val implantedDevices: List<String>,
    val mriWarningActive: Boolean,
    val anonymizedIceContacts: List<IceContact>
)

@JsonClass(generateAdapter = true)
data class EmergencySnapshot(
    val enabled: Boolean = false,
    val updatedAtIso: String = "",
    val cards: List<EmergencyProfileCard> = emptyList()
)

data class ProfileCompletionSummary(
    val completedSteps: Int,
    val totalSteps: Int = 6,
    val adminDone: Boolean,
    val clinicalBasicDone: Boolean,
    val allergiesOrDevicesDone: Boolean,
    val medicationsDone: Boolean,
    val vitalsOrVaccinesDone: Boolean,
    val emergencyOrDonationDone: Boolean
) {
    val isComplete: Boolean get() = completedSteps >= totalSteps
    val firstIncompleteStepIndex: Int
        get() = when {
            !adminDone -> 0
            !clinicalBasicDone -> 1
            !allergiesOrDevicesDone -> 2
            !medicationsDone -> 3
            !vitalsOrVaccinesDone -> 4
            !emergencyOrDonationDone -> 5
            else -> 0
        }
}

object ProfileCompletionEvaluator {
    fun evaluate(profile: FamilyProfile): ProfileCompletionSummary {
        val adminDone = profile.adminData.codiceFiscale.isNotBlank() ||
            profile.adminData.mmgPlsName.isNotBlank() ||
            profile.adminData.tesseraSanitariaNumber.isNotBlank()
        val clinicalBasicDone = profile.clinicalData.bloodGroupRh.isNotBlank() ||
            profile.clinicalData.chronicConditions.isNotEmpty() ||
            profile.clinicalData.familyHistory.isNotEmpty()
        val allergiesOrDevicesDone = profile.clinicalData.allergies.isNotEmpty() ||
            profile.clinicalData.implantedDevices.isNotEmpty()
        val medicationsDone = profile.medications.isNotEmpty()
        val vitalsOrVaccinesDone = profile.vitals.isNotEmpty() || profile.vaccinations.isNotEmpty()
        val emergencyOrDonationDone = profile.iceContacts.isNotEmpty() ||
            (profile.organDonation.declarationStatus.isNotBlank() &&
                profile.organDonation.declarationStatus != "Non espressa" &&
                profile.organDonation.declarationStatus != "Not expressed") ||
            profile.adminData.exemptions.isNotEmpty()

        val doneCount = listOf(
            adminDone,
            clinicalBasicDone,
            allergiesOrDevicesDone,
            medicationsDone,
            vitalsOrVaccinesDone,
            emergencyOrDonationDone
        ).count { it }

        return ProfileCompletionSummary(
            completedSteps = doneCount,
            adminDone = adminDone,
            clinicalBasicDone = clinicalBasicDone,
            allergiesOrDevicesDone = allergiesOrDevicesDone,
            medicationsDone = medicationsDone,
            vitalsOrVaccinesDone = vitalsOrVaccinesDone,
            emergencyOrDonationDone = emergencyOrDonationDone
        )
    }
}
