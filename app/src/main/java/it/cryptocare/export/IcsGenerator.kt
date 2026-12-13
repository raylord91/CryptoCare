package it.cryptocare.export

import it.cryptocare.model.AppointmentCategory
import it.cryptocare.model.AppointmentEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object IcsGenerator {

    fun generateIcsForAppointment(appointment: AppointmentEntry, profileName: String): String {
        return generateIcsForAppointments(listOf(appointment to profileName))
    }

    fun generateIcsForAppointments(items: List<Pair<AppointmentEntry, String>>): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//CryptoCare//Local Health Calendar//IT")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("METHOD:PUBLISH")

        val dtStamp = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).format(Date())

        items.forEach { (appt, profileName) ->
            val startDt = toIcsDateTime(appt.dateTimeIso)
            val endDt = addMinutesToIcsDateTime(appt.dateTimeIso, appt.durationMinutes)
            val location = when (appt.category) {
                AppointmentCategory.CUP_SSN, AppointmentCategory.DIAGNOSTIC_VACCINE ->
                    listOf(appt.facility, appt.department).filter { it.isNotBlank() }.joinToString(" - ")
                AppointmentCategory.PRIVATE_SPECIALIST ->
                    listOf(appt.specialistName, appt.clinicAddress).filter { it.isNotBlank() }.joinToString(" - ")
            }

            val descParts = mutableListOf<String>()
            descParts += "Profilo: $profileName"
            descParts += "Tipologia: ${appt.category.labelIt}"
            if (appt.cupCode.isNotBlank()) descParts += "Codice CUP: ${appt.cupCode}"
            if (appt.nreCode.isNotBlank()) descParts += "Ricetta Elettronica (NRE): ${appt.nreCode}"
            if (appt.ticketAmount.isNotBlank()) descParts += "Ticket/Esenzione: ${appt.ticketAmount}"
            if (appt.specialistName.isNotBlank()) descParts += "Specialista: ${appt.specialistName} (${appt.specialty})"
            if (appt.secretaryPhone.isNotBlank()) descParts += "Tel. Segreteria: ${appt.secretaryPhone}"
            if (appt.preparationChecklist.isNotEmpty()) {
                descParts += "Preparazione: ${appt.preparationChecklist.joinToString("; ")}"
            }
            if (appt.notes.isNotBlank()) descParts += "Note: ${appt.notes}"

            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:cryptocare-${appt.id}@local")
            sb.appendLine("DTSTAMP:$dtStamp")
            sb.appendLine("DTSTART:$startDt")
            sb.appendLine("DTEND:$endDt")
            sb.appendLine("SUMMARY:${escapeIcs("${appt.title} ($profileName)")}")
            if (location.isNotBlank()) {
                sb.appendLine("LOCATION:${escapeIcs(location)}")
            }
            sb.appendLine("DESCRIPTION:${escapeIcs(descParts.joinToString("\\n"))}")

            appt.reminderOffsetsMinutes.distinct().forEach { offsetMin ->
                sb.appendLine("BEGIN:VALARM")
                sb.appendLine("ACTION:DISPLAY")
                sb.appendLine("DESCRIPTION:Promemoria CryptoCare: ${escapeIcs(appt.title)}")
                sb.appendLine("TRIGGER:-PT${offsetMin}M")
                sb.appendLine("END:VALARM")
            }

            sb.appendLine("END:VEVENT")
        }

        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    private fun toIcsDateTime(iso: String): String {
        val cleaned = iso.replace("-", "").replace(":", "")
        return if (cleaned.length >= 13) "${cleaned.take(13)}00" else "${cleaned.take(8)}T090000"
    }

    private fun addMinutesToIcsDateTime(iso: String, minutes: Int): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ITALY)
            val date = parser.parse(iso.take(16)) ?: return toIcsDateTime(iso)
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.MINUTE, minutes)
            }
            SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).format(cal.time)
        } catch (_: Exception) {
            toIcsDateTime(iso)
        }
    }

    private fun escapeIcs(text: String): String {
        return text
            .replace(",", "\\,")
            .replace(";", "\\;")
            .replace("\n", "\\n")
    }
}
