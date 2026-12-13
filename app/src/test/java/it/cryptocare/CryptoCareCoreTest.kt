package it.cryptocare

import it.cryptocare.ai.AssistantActionDraft
import it.cryptocare.ai.AssistantContextSection
import it.cryptocare.ai.AssistantFormKind
import it.cryptocare.ai.LocalLlmAssistantService
import it.cryptocare.crypto.CryptoService
import it.cryptocare.crypto.EncryptedEnvelope
import it.cryptocare.data.EmergencyCipherProvider
import it.cryptocare.data.SampleFamilySeeder
import it.cryptocare.data.VaultRepository
import java.io.File
import it.cryptocare.export.DataImporter
import it.cryptocare.export.Hl7Exporter
import it.cryptocare.export.IcsGenerator
import it.cryptocare.export.ImportedFormatKind
import it.cryptocare.model.AccessibilitySettings
import it.cryptocare.model.AdminData
import it.cryptocare.model.AllergySeverity
import it.cryptocare.model.AppThemeMode
import it.cryptocare.model.AppointmentCategory
import it.cryptocare.model.ConsentState
import it.cryptocare.model.FamilyProfile
import it.cryptocare.model.FieldValidators
import it.cryptocare.model.LegalBasisRole
import it.cryptocare.model.ProfileCompletionEvaluator
import it.cryptocare.model.VaultData
import it.cryptocare.ui.components.GlossaryCategory
import it.cryptocare.ui.components.MedicalGlossary
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class CryptoCareCoreTest {

    private fun newJvmTestEmergencyCipherProvider(): EmergencyCipherProvider {
        val ephemeralKey = CryptoService.generateMasterKeyBytes()
        return object : EmergencyCipherProvider {
            override fun encrypt(plainBytes: ByteArray): EncryptedEnvelope =
                CryptoService.encryptWithRawKey(plainBytes, ephemeralKey)

            override fun decrypt(envelope: EncryptedEnvelope): ByteArray =
                CryptoService.decryptWithRawKey(envelope, ephemeralKey)
        }
    }

    @Test
    fun aesGcmPasswordEncryptionRoundTrip() {
        val secret = "Dati sanitari riservati DEMO-CF-00000001"
        val encrypted = CryptoService.encryptWithPassword(secret, "PinSegreto2026!")
        assertFalse(encrypted.contains("DEMO-CF-00000001"))
        val decrypted = CryptoService.decryptWithPassword(encrypted, "PinSegreto2026!")
        assertEquals(secret, decrypted)
    }

    @Test
    fun vaultLifecycleRecoveryAndAnonymizedEmergency() {
        val tempDir = Files.createTempDirectory("cryptocare_test").toFile()
        val cacheDir = Files.createTempDirectory("cryptocare_cache").toFile()
        try {
            val repo = VaultRepository(tempDir, cacheDir, newJvmTestEmergencyCipherProvider())
            assertFalse(repo.isVaultInitialized())

            val recoveryKey = CryptoService.generateRecoveryKey()
            val profiles = SampleFamilySeeder.buildSampleFamily("Mario Rossi (Demo)")
            val initialVault = VaultData(
                profiles = profiles,
                activeProfileId = profiles.first().id,
                consentState = ConsentState(
                    clinicalDisclaimerAccepted = true,
                    healthDataConsentAccepted = true,
                    emergencyModeEnabled = true,
                    localLlmEnabled = true,
                    biometricEnabled = true
                )
            )
            repo.initializeNewVault("123456", recoveryKey, initialVault)
            assertTrue(repo.isVaultInitialized())

            // Header must NEVER contain plaintext/raw Base64 master key even when biometricEnabled=true
            val rawHeaderJson = File(tempDir, "cryptocare_header.json").readText()
            assertFalse(rawHeaderJson.contains("biometricRawKeyFallbackBase64"))

            // Emergency file must be encrypted on disk (cryptocare_emergency.enc), never plaintext .json
            assertFalse(File(tempDir, "cryptocare_emergency.json").exists())
            val emergencyEncFile = File(tempDir, "cryptocare_emergency.enc")
            assertTrue(emergencyEncFile.exists())
            val rawEmergencyDisk = emergencyEncFile.readText()
            assertFalse(rawEmergencyDisk.contains("Penicillina"))
            assertFalse(rawEmergencyDisk.contains("000-DEMO-0002"))
            assertFalse(rawEmergencyDisk.contains("Contatto ICE"))

            // Wrong PIN fails
            assertNull(repo.unlockWithPin("000000"))

            // Correct PIN unlocks
            val unlocked = repo.unlockWithPin("123456")
            assertNotNull(unlocked)
            assertEquals(3, unlocked!!.profiles.size)

            // Emergency snapshot is anonymized & strictly minimized
            val emergency = repo.loadEmergencySnapshot()
            assertTrue(emergency.enabled)
            assertTrue(emergency.cards.isNotEmpty())
            val rawCardsStr = emergency.cards.toString()
            assertFalse(rawCardsStr.contains("DEMO-CF-00000001"))
            assertFalse(rawCardsStr.contains("Mario Rossi"))
            assertFalse(rawCardsStr.contains("Lattice")) // Only CRITICA allergies, not MODERATA
            assertFalse(rawCardsStr.contains("Coniuge")) // Relationship PII stripped from ICE labels
            assertTrue(rawCardsStr.contains("Contatto ICE 1"))
            assertTrue(rawCardsStr.contains("A+"))

            // Recovery key resets PIN
            val recovered = repo.unlockWithRecoveryKey(recoveryKey, "654321")
            assertNotNull(recovered)
            assertNull(repo.unlockWithPin("123456"))
            assertNotNull(repo.unlockWithPin("654321"))

            // Portable encrypted backup round-trip
            val backupEnc = repo.exportPortableEncryptedBackup(unlocked, "BackupPwd99!")
            val imported = repo.importPortableEncryptedBackup(backupEnc, "BackupPwd99!")
            assertEquals(3, imported.profiles.size)

            // Total wipe destroys everything
            repo.wipeAllData()
            assertFalse(repo.isVaultInitialized())
            assertFalse(emergencyEncFile.exists())
            assertFalse(repo.loadEmergencySnapshot().enabled)
        } finally {
            tempDir.deleteRecursively()
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun hl7FhirIcsAndOfflineAssistantGenerateValidOutput() {
        val profiles = SampleFamilySeeder.buildSampleFamily("Mario Rossi")
        val fhir = Hl7Exporter.exportFhirR4Bundle(profiles)
        assertTrue(fhir.contains("\"resourceType\": \"Bundle\""))
        assertTrue(fhir.contains("\"resourceType\": \"RelatedPerson\""))
        assertTrue(fhir.contains("\"resourceType\": \"Appointment\""))

        val hl7v2 = Hl7Exporter.exportHl7V2(profiles.first())
        assertTrue(hl7v2.startsWith("MSH|"))
        assertTrue(hl7v2.contains("PID|"))

        val ics = IcsGenerator.generateIcsForAppointment(
            profiles.first().appointments.first(),
            profiles.first().displayName
        )
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VALARM"))
        assertTrue(ics.contains("DEMO-CUP-000001"))

        val summary = LocalLlmAssistantService.analyzeLocally(
            profile = profiles.first(),
            question = "Prepara il riepilogo clinico per la prossima visita",
            sections = AssistantContextSection.entries.toSet()
        )
        assertTrue(summary.contains("Ramipril"))
        assertTrue(summary.contains("Penicillina"))
        assertTrue(summary.contains("[Fonte:"))
        assertTrue(summary.contains("AI Act"))
    }

    @Test
    fun offlineModelCatalogAndAiActComplianceAreValid() {
        val vault = VaultData()
        assertEquals(it.cryptocare.model.BUILTIN_LOCAL_ENGINE_ID, vault.selectedLocalModelId)
        assertTrue(vault.aiActAcknowledged)

        assertTrue(it.cryptocare.ai.LocalModelCatalog.downloadableModels.isNotEmpty())
        assertTrue(it.cryptocare.ai.AiActCompliance.REGULATION_REF.contains("2024/1689"))
        assertTrue(it.cryptocare.ai.AiActCompliance.TRANSPARENCY_ART50.contains("Art. 50"))
        assertTrue(it.cryptocare.ai.AiActCompliance.HUMAN_OVERSIGHT_ART14.contains("Art. 14"))
        assertTrue(it.cryptocare.ai.AiActCompliance.AIR_GAPPED_GUARANTEE.contains("Offline"))

        val tempModelsRoot = Files.createTempDirectory("cryptocare_models_test").toFile()
        try {
            val mgr = it.cryptocare.ai.LocalModelManager(tempModelsRoot)
            assertTrue(mgr.isModelAvailableOffline(it.cryptocare.model.BUILTIN_LOCAL_ENGINE_ID, emptyList()))
            val items = mgr.buildModelItems(it.cryptocare.model.BUILTIN_LOCAL_ENGINE_ID, emptyList())
            assertTrue(items.first().isSelected)
            assertTrue(items.any { !it.spec.isBuiltIn && it.spec.downloadUrl != null })
        } finally {
            tempModelsRoot.deleteRecursively()
        }
    }

    @Test
    fun systemRequirementsCheckerGatesIncompatibleDownloads() {
        val gemma = it.cryptocare.ai.LocalModelCatalog.findCatalogSpec("gemma_2_2b_it_q4")!!
        val llama = it.cryptocare.ai.LocalModelCatalog.findCatalogSpec("llama_3_2_1b_q4")!!

        val flagshipDevice = it.cryptocare.ai.SystemCapabilities(
            totalRamMb = 8192L,
            availableRamMb = 4096L,
            freeStorageMb = 12_000L,
            cpuCores = 8,
            supportedAbis = listOf("arm64-v8a"),
            is64Bit = true,
            androidSdkInt = 34,
            isLowRamDevice = false,
            isNetworkConnected = true,
            isUnmeteredNetwork = true
        )
        val okReport = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(gemma, flagshipDevice)
        assertTrue(okReport.canDownload)
        assertFalse(okReport.hasWarnings)
        assertNull(okReport.blockingReasonIt)

        val lowRamDevice = flagshipDevice.copy(totalRamMb = 2048L, isLowRamDevice = true)
        val ramFail = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(gemma, lowRamDevice)
        assertFalse(ramFail.canDownload)
        assertTrue(ramFail.blockingReasonIt!!.contains("RAM"))

        val lowStorageDevice = flagshipDevice.copy(freeStorageMb = 500L)
        val storageFail = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(llama, lowStorageDevice)
        assertFalse(storageFail.canDownload)
        assertTrue(storageFail.blockingReasonIt!!.contains("Spazio"))

        val arm32Device = flagshipDevice.copy(supportedAbis = listOf("armeabi-v7a"), is64Bit = false)
        val abiFail = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(llama, arm32Device)
        assertFalse(abiFail.canDownload)
        assertTrue(abiFail.blockingReasonIt!!.contains("Processore"))

        val offlineDevice = flagshipDevice.copy(isNetworkConnected = false, isUnmeteredNetwork = false)
        val offlineFail = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(llama, offlineDevice)
        assertFalse(offlineFail.canDownload)
        assertTrue(offlineFail.blockingReasonIt!!.contains("Rete"))

        val meteredDevice = flagshipDevice.copy(isNetworkConnected = true, isUnmeteredNetwork = false)
        val meteredWarn = it.cryptocare.ai.SystemRequirementsChecker.evaluateCompatibility(llama, meteredDevice)
        assertTrue(meteredWarn.canDownload)
        assertTrue(meteredWarn.hasWarnings)
    }

    @Test
    fun medicalGlossaryCoversAllInlineTerms() {
        val keys = listOf(
            "MMG_PLS", "TEAM", "ESENZIONE", "CUP", "NRE", "GRUPPO_RH",
            "ANAFILASSI", "ALERT_RMN", "PRINCIPIO_ATTIVO", "PA",
            "GLICEMIA", "SPO2", "DAT", "ICE", "HL7_FHIR"
        )
        keys.forEach { key ->
            val found = MedicalGlossary.find(key)
            assertNotNull("Missing glossary key: $key", found)
            assertTrue(found!!.plainSummary.isNotBlank())
        }
        assertTrue("Expected expanded glossary with >= 35 clinical terms", MedicalGlossary.terms.size >= 35)
        GlossaryCategory.entries.filter { it != GlossaryCategory.ALL }.forEach { cat ->
            assertTrue("Category $cat must have terms", MedicalGlossary.terms.any { it.category == cat })
        }
    }

    @Test
    fun fieldValidatorsEnforceStandardFormatsAndClinicalRanges() {
        // Codice Fiscale (synthetic non-real code with valid CIN)
        assertTrue(FieldValidators.validateCodiceFiscale("DEMOXX00A01X000O").isValid)
        assertFalse(FieldValidators.validateCodiceFiscale("DEMOXX00").isValid)
        assertFalse(FieldValidators.validateCodiceFiscale("1234567890123456").isValid)

        // Tessera TEAM (20 digits starting with 80380)
        assertTrue(FieldValidators.validateTeamNumber("80380000000000000000").isValid)
        assertFalse(FieldValidators.validateTeamNumber("12345678901234567890").isValid)
        assertFalse(FieldValidators.validateTeamNumber("80380123").isValid)

        // NRE (15 alphanumeric) & CUP & Exemption
        assertTrue(FieldValidators.validateNreCode("000A00000000000").isValid)
        assertFalse(FieldValidators.validateNreCode("000A00").isValid)
        assertTrue(FieldValidators.validateCupCode("CUP-DEMO-000001").isValid)
        assertFalse(FieldValidators.validateCupCode("A").isValid)
        assertTrue(FieldValidators.validateExemptionCode("E01").isValid)
        assertFalse(FieldValidators.validateExemptionCode("").isValid)

        // Phone & ISO dates
        assertTrue(FieldValidators.validatePhone("+39 000 0000000", required = true).isValid)
        assertFalse(FieldValidators.validatePhone("abc", required = true).isValid)
        assertTrue(FieldValidators.validateIsoDate("2026-12-20").isValid)
        assertTrue(FieldValidators.validateIsoDate("Illimitata", allowIllimitata = true).isValid)
        assertFalse(FieldValidators.validateIsoDate("2026-15-99").isValid)

        // Clinical vital ranges and BP pair
        assertTrue(FieldValidators.validateIntRange("120", 50, 260, "PA").isValid)
        assertFalse(FieldValidators.validateIntRange("450", 50, 260, "PA").isValid)
        assertTrue(FieldValidators.validateBloodPressurePair("125", "80").isValid)
        assertFalse(FieldValidators.validateBloodPressurePair("80", "120").isValid)
    }

    @Test
    fun assistantParsesItalianAddCommandsAndQueriesSeparately() {
        // Query must NOT trigger add intent
        assertNull(LocalLlmAssistantService.parseAssistantAction("Verifica allergie, esenzioni e terapie"))

        // Allergy add command
        val allergy = LocalLlmAssistantService.parseAssistantAction("Aggiungi allergia Penicillina grave anafilassi")
        assertTrue(allergy is AssistantActionDraft.AddAllergy)
        allergy as AssistantActionDraft.AddAllergy
        assertTrue(allergy.allergen.contains("Penicillina", ignoreCase = true))
        assertEquals(AllergySeverity.CRITICA, allergy.severity)

        // Medication add command
        val med = LocalLlmAssistantService.parseAssistantAction("Inserisci farmaco Eutirox mattina")
        assertTrue(med is AssistantActionDraft.AddMedication)
        assertTrue((med as AssistantActionDraft.AddMedication).drugName.contains("Eutirox", ignoreCase = true))

        // Vitals add command
        val vitals = LocalLlmAssistantService.parseAssistantAction("Registra pressione 125/80 e glicemia 98")
        assertTrue(vitals is AssistantActionDraft.AddVital)
        vitals as AssistantActionDraft.AddVital
        assertEquals(125, vitals.systolicMmHg)
        assertEquals(80, vitals.diastolicMmHg)
        assertEquals(98, vitals.glucoseMgDl)

        // Exemption add command
        val exemption = LocalLlmAssistantService.parseAssistantAction("Aggiungi esenzione 026")
        assertTrue(exemption is AssistantActionDraft.AddExemption)
        assertEquals("026", (exemption as AssistantActionDraft.AddExemption).code)

        // Appointment add command
        val appt = LocalLlmAssistantService.parseAssistantAction("Aggiungi appuntamento CUP Visita Cardiologica 2026-12-22 10:30")
        assertTrue(appt is AssistantActionDraft.AddAppointment)
        appt as AssistantActionDraft.AddAppointment
        assertEquals(AppointmentCategory.CUP_SSN, appt.category)
        assertEquals("2026-12-22T10:30", appt.dateTimeIso)

        // Bare command without details opens manual guided form
        val bare = LocalLlmAssistantService.parseAssistantAction("Aggiungi allergia")
        assertTrue(bare is AssistantActionDraft.OpenManualForm)
        assertEquals(AssistantFormKind.ALLERGY, (bare as AssistantActionDraft.OpenManualForm).formKind)
    }

    @Test
    fun profileCompletionEvaluatorTracksWizardProgress() {
        val vault = VaultData()
        assertTrue(vault.compilationWizardPromptEnabled)

        val emptyProfile = FamilyProfile(
            displayName = "Test Utente",
            relationLabel = "Titolare",
            legalBasis = LegalBasisRole.TITOLARE,
            birthYear = 1990
        )
        val emptyEval = ProfileCompletionEvaluator.evaluate(emptyProfile)
        assertEquals(0, emptyEval.completedSteps)
        assertEquals(0, emptyEval.firstIncompleteStepIndex)
        assertFalse(emptyEval.isComplete)

        val adminFilled = emptyProfile.copy(adminData = AdminData(codiceFiscale = "DEMOXX00A01X000O"))
        val partialEval = ProfileCompletionEvaluator.evaluate(adminFilled)
        assertEquals(1, partialEval.completedSteps)
        assertTrue(partialEval.adminDone)
        assertEquals(1, partialEval.firstIncompleteStepIndex)

        val sampleAdult = SampleFamilySeeder.buildSampleFamily("Mario Rossi").first()
        val fullEval = ProfileCompletionEvaluator.evaluate(sampleAdult)
        assertEquals(6, fullEval.completedSteps)
        assertTrue(fullEval.isComplete)
    }

    @Test
    fun portableEncBackupSupportsPasswordAndRecoveryKeyCrossDevice() {
        val srcFiles = Files.createTempDirectory("cc_enc_src").toFile()
        val srcCache = Files.createTempDirectory("cc_enc_src_cache").toFile()
        val dstFiles = Files.createTempDirectory("cc_enc_dst").toFile()
        val dstCache = Files.createTempDirectory("cc_enc_dst_cache").toFile()
        try {
            val recoveryKey = CryptoService.generateRecoveryKey()
            val profiles = SampleFamilySeeder.buildSampleFamily("Mario Rossi (Demo)")
            val a11y = AccessibilitySettings(
                fontScale = 1.30f,
                highContrastMode = true,
                largeTouchTargets = true,
                reduceAnimations = true,
                themeMode = AppThemeMode.DARK
            )
            val srcRepo = VaultRepository(srcFiles, srcCache, newJvmTestEmergencyCipherProvider())
            val vault = VaultData(
                profiles = profiles,
                activeProfileId = profiles.first().id,
                consentState = ConsentState(clinicalDisclaimerAccepted = true, healthDataConsentAccepted = true),
                accessibilitySettings = a11y
            )
            srcRepo.initializeNewVault("123456", recoveryKey, vault)

            val encJson = srcRepo.exportPortableEncryptedBackup(vault, "ExportSecret2026!")
            // Confirm plaintext recovery key is NEVER stored inside .enc
            assertFalse(encJson.contains(recoveryKey))
            assertFalse(encJson.contains("Mario Rossi"))

            val dstRepo = VaultRepository(dstFiles, dstCache, newJvmTestEmergencyCipherProvider())
            val fromPassword = dstRepo.importPortableEncryptedBackup(encJson, "ExportSecret2026!", isRecoveryKey = false)
            assertEquals(3, fromPassword.profiles.size)
            assertEquals(a11y, fromPassword.accessibilitySettings)

            val fromRecoveryKey = dstRepo.importPortableEncryptedBackup(encJson, recoveryKey.lowercase(), isRecoveryKey = true)
            assertEquals(3, fromRecoveryKey.profiles.size)
            assertEquals("Mario Rossi (Demo)", fromRecoveryKey.profiles.first().displayName)
            assertTrue(fromRecoveryKey.accessibilitySettings.highContrastMode)

            // Wrong recovery key must fail
            var failed = false
            try {
                dstRepo.importPortableEncryptedBackup(encJson, "AAAA-BBBB-CCCC-DDDD-EEEE-FFFF", isRecoveryKey = true)
            } catch (_: Exception) {
                failed = true
            }
            assertTrue("Wrong recovery key must fail decryption", failed)
        } finally {
            srcFiles.deleteRecursively()
            srcCache.deleteRecursively()
            dstFiles.deleteRecursively()
            dstCache.deleteRecursively()
        }
    }

    @Test
    fun dataImporterRoundTripsAllExportedFormatsAndMergesCleanly() {
        val profiles = SampleFamilySeeder.buildSampleFamily("Mario Rossi")
        val targetId = profiles.first().id

        // 1. Structured JSON
        val json = Hl7Exporter.exportStructuredJson(profiles)
        val parsedJson = DataImporter.detectAndParse(json, targetId)
        assertEquals(ImportedFormatKind.STRUCTURED_JSON, parsedJson.format)
        assertEquals(3, parsedJson.profiles.size)

        // 2. HL7 FHIR R4 Bundle
        val fhir = Hl7Exporter.exportFhirR4Bundle(profiles)
        val parsedFhir = DataImporter.detectAndParse(fhir, targetId)
        assertEquals(ImportedFormatKind.FHIR_R4_BUNDLE, parsedFhir.format)
        assertEquals(3, parsedFhir.profiles.size)
        assertTrue(parsedFhir.profiles.first().clinicalData.allergies.isNotEmpty())
        assertTrue(parsedFhir.profiles.first().medications.isNotEmpty())
        assertTrue(parsedFhir.profiles.first().appointments.isNotEmpty())

        // 3. HL7 v2.x multi-message
        val hl7 = profiles.joinToString("\n\n") { Hl7Exporter.exportHl7V2(it) }
        val parsedHl7 = DataImporter.detectAndParse(hl7, targetId)
        assertEquals(ImportedFormatKind.HL7_V2, parsedHl7.format)
        assertEquals(3, parsedHl7.profiles.size)
        assertTrue(parsedHl7.profiles.first().adminData.codiceFiscale.isNotBlank())

        // 4. ICS Calendar
        val ics = IcsGenerator.generateIcsForAppointments(
            profiles.first().appointments.map { it to profiles.first().displayName }
        )
        val parsedIcs = DataImporter.detectAndParse(ics, targetId)
        assertEquals(ImportedFormatKind.ICS_CALENDAR, parsedIcs.format)
        assertEquals(profiles.first().appointments.size, parsedIcs.appointments.size)

        // 5. Merge deduplication
        val merged = DataImporter.mergeProfileIntoExisting(profiles.first(), parsedFhir.profiles.first())
        assertEquals(profiles.first().clinicalData.allergies.size, merged.clinicalData.allergies.size)
        assertEquals(profiles.first().medications.size, merged.medications.size)
    }

    @Test
    fun accessibilitySettingsCachePersistsAndResetsOnWipe() {
        val files = Files.createTempDirectory("cc_a11y_files").toFile()
        val cache = Files.createTempDirectory("cc_a11y_cache").toFile()
        try {
            val repo = VaultRepository(files, cache)
            assertEquals(AccessibilitySettings(), repo.loadAccessibilitySettings())
            val custom = AccessibilitySettings(
                fontScale = 1.45f,
                highContrastMode = true,
                largeTouchTargets = true,
                reduceAnimations = true,
                themeMode = AppThemeMode.LIGHT
            )
            repo.saveAccessibilitySettingsCache(custom)
            assertEquals(custom, repo.loadAccessibilitySettings())

            repo.wipeAllData()
            assertEquals(AccessibilitySettings(), repo.loadAccessibilitySettings())
        } finally {
            files.deleteRecursively()
            cache.deleteRecursively()
        }
    }
}
