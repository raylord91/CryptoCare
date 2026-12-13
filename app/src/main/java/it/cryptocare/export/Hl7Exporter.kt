package it.cryptocare.export

import it.cryptocare.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Hl7Exporter {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun exportStructuredJson(profiles: List<FamilyProfile>): String {
        val listType = Types.newParameterizedType(List::class.java, FamilyProfile::class.java)
        val adapter = moshi.adapter<List<FamilyProfile>>(listType).indent("  ")
        return adapter.toJson(profiles)
    }

    fun exportFhirR4Bundle(profiles: List<FamilyProfile>): String {
        val entries = mutableListOf<Map<String, Any>>()
        val primaryHolder = profiles.firstOrNull { it.legalBasis == LegalBasisRole.TITOLARE }

        profiles.forEach { profile ->
            val patientId = "patient-${profile.id}"
            val patient = linkedMapOf<String, Any>(
                "resourceType" to "Patient",
                "id" to patientId,
                "name" to listOf(mapOf("text" to profile.displayName)),
                "birthDate" to "${profile.birthYear}-01-01"
            )
            if (profile.adminData.codiceFiscale.isNotBlank()) {
                patient["identifier"] = listOf(
                    mapOf(
                        "system" to "urn:oid:2.16.840.1.113883.2.9.4.3.2",
                        "value" to profile.adminData.codiceFiscale
                    )
                )
            }
            entries += mapOf("fullUrl" to "urn:uuid:$patientId", "resource" to patient)

            if (primaryHolder != null && profile.id != primaryHolder.id) {
                val related = mapOf(
                    "resourceType" to "RelatedPerson",
                    "id" to "related-${profile.id}",
                    "patient" to mapOf("reference" to "Patient/${primaryHolder.id}"),
                    "name" to listOf(mapOf("text" to profile.displayName)),
                    "relationship" to listOf(mapOf("text" to "${profile.relationLabel} (${profile.legalBasis.labelIt})"))
                )
                entries += mapOf("fullUrl" to "urn:uuid:related-${profile.id}", "resource" to related)
            }

            profile.clinicalData.allergies.forEach { allergy ->
                val res = linkedMapOf<String, Any>(
                    "resourceType" to "AllergyIntolerance",
                    "id" to "allergy-${allergy.id}",
                    "patient" to mapOf("reference" to "Patient/$patientId"),
                    "criticality" to when (allergy.severity) {
                        AllergySeverity.CRITICA -> "high"
                        AllergySeverity.MODERATA -> "low"
                        AllergySeverity.LIEVE -> "unable-to-assess"
                    },
                    "code" to mapOf("text" to allergy.allergen)
                )
                if (allergy.reaction.isNotBlank()) {
                    res["reaction"] = listOf(mapOf("description" to allergy.reaction))
                }
                entries += mapOf("fullUrl" to "urn:uuid:allergy-${allergy.id}", "resource" to res)
            }

            profile.clinicalData.chronicConditions.forEachIndexed { idx, cond ->
                val res = mapOf(
                    "resourceType" to "Condition",
                    "id" to "condition-${profile.id}-$idx",
                    "subject" to mapOf("reference" to "Patient/$patientId"),
                    "code" to mapOf("text" to cond),
                    "clinicalStatus" to mapOf("text" to "active")
                )
                entries += mapOf("fullUrl" to "urn:uuid:condition-${profile.id}-$idx", "resource" to res)
            }

            profile.medications.forEach { med ->
                val res = mapOf(
                    "resourceType" to "MedicationStatement",
                    "id" to "med-${med.id}",
                    "status" to if (med.isActive) "active" else "completed",
                    "subject" to mapOf("reference" to "Patient/$patientId"),
                    "medicationCodeableConcept" to mapOf("text" to "${med.drugName} (${med.activeIngredient})"),
                    "dosage" to listOf(mapOf("text" to "${med.dosage} - ${med.posologySchedule}".trim()))
                )
                entries += mapOf("fullUrl" to "urn:uuid:med-${med.id}", "resource" to res)
            }

            profile.vaccinations.forEach { vac ->
                val res = mapOf(
                    "resourceType" to "Immunization",
                    "id" to "imm-${vac.id}",
                    "status" to "completed",
                    "patient" to mapOf("reference" to "Patient/$patientId"),
                    "vaccineCode" to mapOf("text" to vac.vaccineName),
                    "occurrenceDateTime" to vac.administrationDate
                )
                entries += mapOf("fullUrl" to "urn:uuid:imm-${vac.id}", "resource" to res)
            }

            profile.appointments.forEach { appt ->
                val res = linkedMapOf<String, Any>(
                    "resourceType" to "Appointment",
                    "id" to "appt-${appt.id}",
                    "status" to if (appt.completed) "fulfilled" else "booked",
                    "description" to appt.title,
                    "start" to appt.dateTimeIso,
                    "participant" to listOf(mapOf("actor" to mapOf("reference" to "Patient/$patientId")))
                )
                if (appt.cupCode.isNotBlank()) {
                    res["identifier"] = listOf(mapOf("system" to "urn:it:cup", "value" to appt.cupCode))
                }
                entries += mapOf("fullUrl" to "urn:uuid:appt-${appt.id}", "resource" to res)
            }
        }

        val bundle = linkedMapOf<String, Any>(
            "resourceType" to "Bundle",
            "id" to "cryptocare-fhir-r4-${System.currentTimeMillis()}",
            "type" to "collection",
            "timestamp" to isoNow(),
            "entry" to entries
        )

        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val adapter = moshi.adapter<Map<String, Any>>(mapType).indent("  ")
        return adapter.toJson(bundle)
    }

    fun exportHl7V2(profile: FamilyProfile): String {
        val ts = SimpleDateFormat("yyyyMMddHHmmss", Locale.ITALY).format(Date())
        val lines = mutableListOf<String>()
        lines += "MSH|^~\\&|CRYPTOCARE|LOCAL_VAULT|FSE_IT|SSN|$ts||ORU^R01|MV$ts|P|2.5.1|||AL|NE"
        val cf = profile.adminData.codiceFiscale.ifBlank { "ND" }
        lines += "PID|1||$cf^^^IT_MEF^NNITA||${profile.displayName.replace(" ", "^")}||${profile.birthYear}0101|U|||^^${profile.adminData.asl}|||||||${profile.adminData.tesseraSanitariaNumber}"

        profile.clinicalData.allergies.forEachIndexed { idx, a ->
            val sev = when (a.severity) {
                AllergySeverity.CRITICA -> "SV"
                AllergySeverity.MODERATA -> "MO"
                AllergySeverity.LIEVE -> "MI"
            }
            lines += "AL1|${idx + 1}|${a.category}|${a.allergen}|$sev|${a.reaction}"
        }

        profile.clinicalData.chronicConditions.forEachIndexed { idx, c ->
            lines += "DG1|${idx + 1}|||$c||A"
        }

        profile.medications.filter { it.isActive }.forEach { m ->
            lines += "RXO|${m.drugName}^${m.activeIngredient}|${m.dosage}||${m.posologySchedule}|${m.startDate}"
        }

        profile.vaccinations.forEachIndexed { idx, v ->
            lines += "RXA|0|${idx + 1}|${v.administrationDate.replace("-", "")}||${v.vaccineName}|1|DOSE"
        }

        profile.appointments.forEach { ap ->
            lines += "SCH|${ap.cupCode.ifBlank { ap.id }}|${ap.nreCode}||||${ap.title}|${ap.category.name}|${ap.dateTimeIso}|${ap.facility}"
        }

        return lines.joinToString("\n")
    }

    private fun isoNow(): String {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
    }
}
