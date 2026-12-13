package it.cryptocare.data

import it.cryptocare.model.*

object SampleFamilySeeder {
    fun buildSampleFamily(titolareName: String = "Mario Rossi (Demo)"): List<FamilyProfile> {
        val titolareId = "prof-titolare-01"
        val figliaId = "prof-minore-02"
        val genitoreId = "prof-genitore-03"

        val titolare = FamilyProfile(
            id = titolareId,
            displayName = titolareName.ifBlank { "Mario Rossi (Demo)" },
            relationLabel = "Titolare",
            legalBasis = LegalBasisRole.TITOLARE,
            birthYear = 1982,
            adminData = AdminData(
                codiceFiscale = "DEMO-CF-00000001",
                tesseraSanitariaNumber = "DEMO-TEAM-0000000001",
                tesseraExpiry = "2029-06-30",
                asl = "ASL Demo Territoriale 1",
                mmgPlsName = "Dott.ssa Elena Conti (MMG Demo)",
                mmgPlsPhone = "000-DEMO-0001",
                mmgPlsHours = "Lun-Ven 09:00-12:30 | Mar-Gio 16:00-18:30",
                exemptions = listOf(
                    ExemptionCode(code = "026", description = "Ipertensione arteriosa con danno d'organo", expiryDate = "Illimitata")
                )
            ),
            clinicalData = ClinicalData(
                bloodGroupRh = "A+",
                allergies = listOf(
                    AllergyEntry(allergen = "Penicillina / Amoxicillina", category = "Farmaco", severity = AllergySeverity.CRITICA, reaction = "Orticaria diffusa ed edema glottide"),
                    AllergyEntry(allergen = "Lattice", category = "Lattice", severity = AllergySeverity.MODERATA, reaction = "Dermatite da contatto")
                ),
                chronicConditions = listOf("Ipertensione arteriosa essenziale", "Asma lieve stagionale"),
                pastConditions = listOf("Appendicectomia (2004)"),
                familyHistory = listOf("Padre: ipertensione arteriosa", "Madre: diabete mellito tipo 2"),
                surgeriesAndHospitalizations = listOf("2004 - Appendicectomia laparoscopica (Struttura Demo)"),
                implantedDevices = listOf(
                    ImplantedDeviceEntry(name = "Placche in titanio clavicola dx", modelLot = "DEMO-LOT-0001", mriWarning = false)
                )
            ),
            medications = listOf(
                MedicationEntry(
                    drugName = "Ramipril 5 mg",
                    activeIngredient = "Ramipril",
                    dosage = "1 compressa",
                    posologySchedule = "08:00 ogni mattina",
                    startDate = "2023-03-10",
                    isActive = true,
                    isCriticalForEmergency = false,
                    adverseEffectsNotes = "Nessun effetto avverso segnalato"
                ),
                MedicationEntry(
                    drugName = "Salbutamolo spray 100 mcg",
                    activeIngredient = "Salbutamolo",
                    dosage = "2 erogazioni al bisogno",
                    posologySchedule = "Solo in caso di broncospasmo",
                    startDate = "2024-04-01",
                    isActive = true,
                    isCriticalForEmergency = false
                )
            ),
            vaccinations = listOf(
                VaccinationEntry(vaccineName = "Antitetanica - dTpa", isMandatory = true, administrationDate = "2021-05-12", boosterDueDate = "2031-05-12"),
                VaccinationEntry(vaccineName = "Antinfluenzale stagionale", isMandatory = false, administrationDate = "2026-10-20", boosterDueDate = "2027-10-20")
            ),
            documents = listOf(
                MedicalDocumentEntry(
                    title = "Esami ematochimici completi e profilo lipidico",
                    specialtyTag = "Medicina Generale",
                    docType = "Analisi del Sangue",
                    dateIso = "2026-11-18",
                    facilityOrDoctor = "Laboratorio Analisi Demo",
                    summaryText = "Emocromo nella norma. Colesterolo tot 188 mg/dL, LDL 108 mg/dL, Glicemia a digiuno 91 mg/dL, Creatinina 0.92 mg/dL."
                ),
                MedicalDocumentEntry(
                    title = "Visita Cardiologica + ECG + Ecocardiogramma",
                    specialtyTag = "Cardiologia",
                    docType = "Visita Specialistica",
                    dateIso = "2026-09-05",
                    facilityOrDoctor = "Dott. M. Ferretti - Ospedale Demo",
                    summaryText = "Ritmo sinusale 68 bpm. FE 62%. Pressione ben compensata con Ramipril 5 mg. Controllo tra 6 mesi."
                )
            ),
            vitals = listOf(
                VitalMeasurement(timestampIso = "2026-11-10T08:15", systolicMmHg = 128, diastolicMmHg = 82, heartRateBpm = 70, glucoseMgDl = 92, weightKg = 76.4, heightCm = 178, spo2Percent = 98, symptomNote = "Benessere generale"),
                VitalMeasurement(timestampIso = "2026-11-22T08:10", systolicMmHg = 124, diastolicMmHg = 79, heartRateBpm = 68, glucoseMgDl = 90, weightKg = 76.0, heightCm = 178, spo2Percent = 99),
                VitalMeasurement(timestampIso = "2026-12-04T08:20", systolicMmHg = 122, diastolicMmHg = 78, heartRateBpm = 67, glucoseMgDl = 89, weightKg = 75.8, heightCm = 178, spo2Percent = 99)
            ),
            organDonation = OrganDonationWishes(
                declarationStatus = "Sì - Consenso registrato (CIE / AIDO)",
                donorCardRef = "DEMO-AIDO-0000",
                datNotes = "DAT di esempio depositate presso Comune Demo in data 14/02/2024."
            ),
            iceContacts = listOf(
                IceContact(relationLabel = "Coniuge / Partner (ICE 1)", phoneNumber = "000-DEMO-0002"),
                IceContact(relationLabel = "Fratello / Familiare (ICE 2)", phoneNumber = "000-DEMO-0003")
            ),
            appointments = listOf(
                AppointmentEntry(
                    profileId = titolareId,
                    title = "Controllo Cardiologico + ECG",
                    category = AppointmentCategory.CUP_SSN,
                    dateTimeIso = "2026-12-18T10:30",
                    cupCode = "DEMO-CUP-000001",
                    nreCode = "DEMO-NRE-000001",
                    facility = "Ambulatorio Demo",
                    department = "Cardiologia Pad. B",
                    ticketAmount = "Esente Cod. 026",
                    recurrence = RecurrenceRule.EVERY_6_MONTHS,
                    preparationChecklist = listOf("Portare impegnativa NRE", "Portare referto ECG precedente", "Assumere terapia mattutina regolare"),
                    reminderOffsetsMinutes = listOf(10080, 1440, 120)
                ),
                AppointmentEntry(
                    profileId = titolareId,
                    title = "Prelievo Ematico (Profilo Lipidico & Creatinina)",
                    category = AppointmentCategory.DIAGNOSTIC_VACCINE,
                    dateTimeIso = "2026-12-12T07:45",
                    cupCode = "DEMO-CUP-000002",
                    nreCode = "DEMO-NRE-000002",
                    facility = "Centro Prelievi Demo",
                    department = "Sala Prelievi Piano Terra",
                    ticketAmount = "€ 18,40",
                    preparationChecklist = listOf("Digiuno da almeno 12 ore (solo acqua)", "Portare Tessera Sanitaria TEAM e impegnativa"),
                    reminderOffsetsMinutes = listOf(1440, 120)
                )
            )
        )

        val figlia = FamilyProfile(
            id = figliaId,
            displayName = "Sofia Rossi (Demo)",
            relationLabel = "Figlia minore",
            legalBasis = LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE,
            birthYear = 2018,
            adminData = AdminData(
                codiceFiscale = "DEMO-CF-00000002",
                tesseraSanitariaNumber = "DEMO-TEAM-0000000002",
                tesseraExpiry = "2028-07-12",
                asl = "ASL Demo Territoriale 1",
                mmgPlsName = "Dott.ssa Chiara Verdi (PLS Demo)",
                mmgPlsPhone = "000-DEMO-0004",
                mmgPlsHours = "Lun-Mer-Ven 09:30-13:00 | Mar-Gio 15:00-18:00"
            ),
            clinicalData = ClinicalData(
                bloodGroupRh = "O+",
                allergies = listOf(
                    AllergyEntry(allergen = "Arachidi e frutta a guscio", category = "Alimento", severity = AllergySeverity.CRITICA, reaction = "Anafilassi / broncospasmo - Adrenalina auto-iniettore")
                ),
                chronicConditions = listOf("Allergia alimentare severa (piano emergenza scolastico attivo)")
            ),
            medications = listOf(
                MedicationEntry(
                    drugName = "Adrenalina autoiniettore 150 mcg",
                    activeIngredient = "Epinefrina",
                    dosage = "1 iniezione IM su coscia esterna",
                    posologySchedule = "SOLO EMERGENZA anafilassi",
                    startDate = "2026-01-15",
                    endDate = "2027-01-15",
                    isActive = true,
                    isCriticalForEmergency = true
                )
            ),
            vaccinations = listOf(
                VaccinationEntry(vaccineName = "Esavalente + MPRV", isMandatory = true, administrationDate = "2024-06-10", boosterDueDate = "2030-06-10")
            ),
            iceContacts = listOf(
                IceContact(relationLabel = "Genitore / Tutore (ICE 1)", phoneNumber = "000-DEMO-0002"),
                IceContact(relationLabel = "Pediatra PLS (ICE 2)", phoneNumber = "000-DEMO-0004")
            ),
            appointments = listOf(
                AppointmentEntry(
                    profileId = figliaId,
                    title = "Bilancio di salute pediatrico 8 anni",
                    category = AppointmentCategory.CUP_SSN,
                    dateTimeIso = "2026-12-22T15:30",
                    facility = "Ambulatorio Pediatrico Demo",
                    department = "Pediatria di Libera Scelta",
                    ticketAmount = "Gratuito SSN",
                    recurrence = RecurrenceRule.YEARLY,
                    preparationChecklist = listOf("Portare libretto pediatrico e certificato vaccinale")
                )
            )
        )

        val papa = FamilyProfile(
            id = genitoreId,
            displayName = "Antonio Rossi (Demo)",
            relationLabel = "Papà (Anziano)",
            legalBasis = LegalBasisRole.DELEGATO_CONSENZIENTE,
            birthYear = 1951,
            adminData = AdminData(
                codiceFiscale = "DEMO-CF-00000003",
                tesseraSanitariaNumber = "DEMO-TEAM-0000000003",
                tesseraExpiry = "2029-01-10",
                asl = "ASL Demo Territoriale 1",
                mmgPlsName = "Dott.ssa Elena Conti (MMG Demo)",
                mmgPlsPhone = "000-DEMO-0001",
                exemptions = listOf(
                    ExemptionCode(code = "E01", description = "Esenzione per età (>65 anni) e reddito", expiryDate = "2027-03-31"),
                    ExemptionCode(code = "048", description = "Patologia cronica (Cardiopatia)", expiryDate = "Illimitata")
                )
            ),
            clinicalData = ClinicalData(
                bloodGroupRh = "A+",
                allergies = listOf(
                    AllergyEntry(allergen = "Mezzo di contrasto iodato", category = "Farmaco", severity = AllergySeverity.CRITICA, reaction = "Reazione anafilattoide")
                ),
                chronicConditions = listOf("Fibrillazione atriale cronica", "Diabete mellito tipo 2"),
                implantedDevices = listOf(
                    ImplantedDeviceEntry(name = "Pacemaker bicamerale (Demo)", modelLot = "DEMO-LOT-0002", mriWarning = true)
                )
            ),
            medications = listOf(
                MedicationEntry(
                    drugName = "Apixaban 5 mg",
                    activeIngredient = "Apixaban (Anticoagulante NAO)",
                    dosage = "1 compressa x 2/die",
                    posologySchedule = "08:00 e 20:00",
                    startDate = "2022-11-01",
                    isActive = true,
                    isCriticalForEmergency = true
                ),
                MedicationEntry(
                    drugName = "Metformina 1000 mg",
                    activeIngredient = "Metformina",
                    dosage = "1 compressa",
                    posologySchedule = "Dopo cena",
                    startDate = "2020-05-01",
                    isActive = true,
                    isCriticalForEmergency = false
                )
            ),
            vitals = listOf(
                VitalMeasurement(timestampIso = "2026-11-28T09:00", systolicMmHg = 135, diastolicMmHg = 84, heartRateBpm = 72, glucoseMgDl = 128, weightKg = 81.2, spo2Percent = 96),
                VitalMeasurement(timestampIso = "2026-12-05T09:00", systolicMmHg = 132, diastolicMmHg = 80, heartRateBpm = 70, glucoseMgDl = 122, weightKg = 80.9, spo2Percent = 97)
            ),
            iceContacts = listOf(
                IceContact(relationLabel = "Figlio / Delegato (ICE 1)", phoneNumber = "000-DEMO-0002")
            ),
            appointments = listOf(
                AppointmentEntry(
                    profileId = genitoreId,
                    title = "Controllo Pacemaker & Aritmologia",
                    category = AppointmentCategory.PRIVATE_SPECIALIST,
                    dateTimeIso = "2026-12-28T11:00",
                    specialistName = "Prof. L. Bianchi (Demo)",
                    specialty = "Cardiologia - Elettrostimolazione",
                    clinicAddress = "Via Esempio 10, Città Demo",
                    secretaryPhone = "000-DEMO-0005",
                    estimatedCost = "€ 140,00",
                    recurrence = RecurrenceRule.EVERY_6_MONTHS,
                    preparationChecklist = listOf("Portare tesserino identificativo Pacemaker", "Portare elenco farmaci aggiornato")
                )
            )
        )

        return listOf(titolare, figlia, papa)
    }
}
