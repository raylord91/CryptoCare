package it.cryptocare.data

import android.content.Context
import it.cryptocare.crypto.Base64Codec
import it.cryptocare.crypto.BiometricCipherInitResult
import it.cryptocare.crypto.CryptoService
import it.cryptocare.crypto.EncryptedEnvelope
import it.cryptocare.crypto.KeystoreKeyManager
import it.cryptocare.crypto.PortableEncryptedBackupEnvelope
import it.cryptocare.model.*
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher

@JsonClass(generateAdapter = true)
data class VaultMetadataHeader(
    val isInitialized: Boolean = false,
    val pinSaltBase64: String = "",
    val wrappedMasterKeyByPinJson: String = "",
    val recoverySaltBase64: String = "",
    val wrappedMasterKeyByRecoveryJson: String = "",
    val recoveryPublicKeyBase64: String = "",
    val wrappedRecoveryPrivateKeyJson: String = "",
    val biometricEnabled: Boolean = false,
    /**
     * Master Key cifrata asimmetricamente con chiave pubblica RSA-2048 dell'Android Keystore
     * vincolata all'autenticazione biometrica forte (BiometricPrompt.CryptoObject).
     * Nessuna chiave in chiaro o Base64 non cifrato viene mai scritta su disco.
     */
    val biometricWrappedMasterKeyBase64: String = "",
    val autoLockMinutes: Int = 2
)

interface EmergencyCipherProvider {
    fun encrypt(plainBytes: ByteArray): EncryptedEnvelope?
    fun decrypt(envelope: EncryptedEnvelope): ByteArray?
}

object AndroidKeystoreEmergencyCipherProvider : EmergencyCipherProvider {
    override fun encrypt(plainBytes: ByteArray): EncryptedEnvelope? =
        KeystoreKeyManager.encryptEmergencyBytes(plainBytes)

    override fun decrypt(envelope: EncryptedEnvelope): ByteArray? =
        KeystoreKeyManager.decryptEmergencyBytes(envelope)
}

class VaultRepository(
    private val filesDir: File,
    private val cacheDir: File,
    private val emergencyCipherProvider: EmergencyCipherProvider = AndroidKeystoreEmergencyCipherProvider
) {
    constructor(context: Context) : this(
        filesDir = context.filesDir,
        cacheDir = context.cacheDir,
        emergencyCipherProvider = AndroidKeystoreEmergencyCipherProvider
    )

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val vaultAdapter = moshi.adapter(VaultData::class.java)
    private val headerAdapter = moshi.adapter(VaultMetadataHeader::class.java)
    private val emergencyAdapter = moshi.adapter(EmergencySnapshot::class.java)
    private val accessibilityAdapter = moshi.adapter(AccessibilitySettings::class.java)

    private val headerFile = File(filesDir, "cryptocare_header.json")
    private val vaultFile = File(filesDir, "cryptocare_data.enc")
    private val emergencyEncryptedFile = File(filesDir, "cryptocare_emergency.enc")
    private val legacyEmergencyPlainFile = File(filesDir, "cryptocare_emergency.json")
    private val accessibilityFile = File(filesDir, "cryptocare_a11y.json")

    private var activeMasterKey: ByteArray? = null

    fun isVaultInitialized(): Boolean = headerFile.exists() && vaultFile.exists()

    fun loadHeader(): VaultMetadataHeader? {
        if (!headerFile.exists()) return null
        return try {
            headerAdapter.fromJson(headerFile.readText())
        } catch (_: Exception) {
            null
        }
    }

    fun loadAccessibilitySettings(): AccessibilitySettings {
        if (!accessibilityFile.exists()) return AccessibilitySettings()
        return try {
            accessibilityAdapter.fromJson(accessibilityFile.readText()) ?: AccessibilitySettings()
        } catch (_: Exception) {
            AccessibilitySettings()
        }
    }

    fun saveAccessibilitySettingsCache(settings: AccessibilitySettings) {
        accessibilityFile.writeText(accessibilityAdapter.toJson(settings))
    }

    fun initializeNewVault(
        pin: String,
        recoveryKey: String,
        initialVault: VaultData
    ) {
        val normalizedRecovery = recoveryKey.trim().uppercase()
        val masterKey = CryptoService.generateMasterKeyBytes()
        val pinSalt = CryptoService.generateRandomBytes(16)
        val pinKey = CryptoService.deriveKeyFromSecret(pin, pinSalt)
        val wrappedByPin = CryptoService.encryptWithRawKey(masterKey, pinKey.encoded)

        val recoverySalt = CryptoService.generateRandomBytes(16)
        val recoveryKeyDerived = CryptoService.deriveKeyFromSecret(normalizedRecovery, recoverySalt)
        val wrappedByRecovery = CryptoService.encryptWithRawKey(masterKey, recoveryKeyDerived.encoded)

        // Asymmetric recovery wrapper allows any later .enc export to be decrypted with Recovery Key offline
        val rsaPair = CryptoService.generateRsaKeyPair()
        val recoveryPublicB64 = Base64Codec.encode(rsaPair.public.encoded)
        val wrappedRecoveryPriv = CryptoService.encryptWithRawKey(rsaPair.private.encoded, recoveryKeyDerived.encoded)

        // Biometric unlock only wraps the Master Key inside Android Keystore RSA-2048 OAEP (never raw Base64)
        val biometricWrapped = if (initialVault.consentState.biometricEnabled) {
            KeystoreKeyManager.wrapMasterKeyForBiometric(masterKey).orEmpty()
        } else {
            KeystoreKeyManager.deleteBiometricKey()
            ""
        }

        val header = VaultMetadataHeader(
            isInitialized = true,
            pinSaltBase64 = Base64Codec.encode(pinSalt),
            wrappedMasterKeyByPinJson = CryptoService.envelopeToJson(wrappedByPin),
            recoverySaltBase64 = Base64Codec.encode(recoverySalt),
            wrappedMasterKeyByRecoveryJson = CryptoService.envelopeToJson(wrappedByRecovery),
            recoveryPublicKeyBase64 = recoveryPublicB64,
            wrappedRecoveryPrivateKeyJson = CryptoService.envelopeToJson(wrappedRecoveryPriv),
            biometricEnabled = initialVault.consentState.biometricEnabled && biometricWrapped.isNotBlank(),
            biometricWrappedMasterKeyBase64 = biometricWrapped,
            autoLockMinutes = initialVault.consentState.autoLockMinutes
        )

        activeMasterKey = masterKey
        headerFile.writeText(headerAdapter.toJson(header))
        saveEncryptedVault(initialVault)
        syncEmergencySnapshot(initialVault)
        saveAccessibilitySettingsCache(initialVault.accessibilitySettings)
    }

    fun unlockWithPin(pin: String): VaultData? {
        val header = loadHeader() ?: return null
        return try {
            val pinSalt = Base64Codec.decode(header.pinSaltBase64)
            val pinKey = CryptoService.deriveKeyFromSecret(pin, pinSalt)
            val wrapped = CryptoService.envelopeFromJson(header.wrappedMasterKeyByPinJson) ?: return null
            val masterKey = CryptoService.decryptWithRawKey(wrapped, pinKey.encoded)
            activeMasterKey = masterKey
            val vault = readEncryptedVault(masterKey) ?: return null

            // If user enabled biometrics and Keystore wrapper needs provisioning/re-provisioning, wrap safely now
            if (vault.consentState.biometricEnabled && header.biometricWrappedMasterKeyBase64.isBlank()) {
                val wrappedBio = KeystoreKeyManager.wrapMasterKeyForBiometric(masterKey).orEmpty()
                if (wrappedBio.isNotBlank()) {
                    headerFile.writeText(
                        headerAdapter.toJson(
                            header.copy(
                                biometricEnabled = true,
                                biometricWrappedMasterKeyBase64 = wrappedBio
                            )
                        )
                    )
                }
            }

            saveAccessibilitySettingsCache(vault.accessibilitySettings)
            vault
        } catch (_: Exception) {
            null
        }
    }

    fun unlockWithRecoveryKey(recoveryKey: String, newPin: String): VaultData? {
        val header = loadHeader() ?: return null
        return try {
            val recoverySalt = Base64Codec.decode(header.recoverySaltBase64)
            val recoveryKeyDerived = CryptoService.deriveKeyFromSecret(recoveryKey.trim().uppercase(), recoverySalt)
            val wrapped = CryptoService.envelopeFromJson(header.wrappedMasterKeyByRecoveryJson) ?: return null
            val masterKey = CryptoService.decryptWithRawKey(wrapped, recoveryKeyDerived.encoded)
            activeMasterKey = masterKey

            val newPinSalt = CryptoService.generateRandomBytes(16)
            val newPinKey = CryptoService.deriveKeyFromSecret(newPin, newPinSalt)
            val newWrappedByPin = CryptoService.encryptWithRawKey(masterKey, newPinKey.encoded)
            val updatedHeader = header.copy(
                pinSaltBase64 = Base64Codec.encode(newPinSalt),
                wrappedMasterKeyByPinJson = CryptoService.envelopeToJson(newWrappedByPin)
            )
            headerFile.writeText(headerAdapter.toJson(updatedHeader))
            readEncryptedVault(masterKey)?.also { saveAccessibilitySettingsCache(it.accessibilitySettings) }
        } catch (_: Exception) {
            null
        }
    }

    fun prepareBiometricDecryptCipher(): BiometricCipherInitResult {
        val header = loadHeader() ?: return BiometricCipherInitResult.Unavailable
        if (!header.biometricEnabled || header.biometricWrappedMasterKeyBase64.isBlank()) {
            return BiometricCipherInitResult.Unavailable
        }
        val result = KeystoreKeyManager.initBiometricDecryptCipher()
        if (result is BiometricCipherInitResult.KeyInvalidated) {
            headerFile.writeText(
                headerAdapter.toJson(
                    header.copy(biometricWrappedMasterKeyBase64 = "")
                )
            )
        }
        return result
    }

    fun unlockWithBiometricCipher(authenticatedCipher: Cipher): VaultData? {
        val header = loadHeader() ?: return null
        if (!header.biometricEnabled || header.biometricWrappedMasterKeyBase64.isBlank()) return null
        return try {
            val wrappedBytes = Base64Codec.decode(header.biometricWrappedMasterKeyBase64)
            val masterKey = authenticatedCipher.doFinal(wrappedBytes)
            activeMasterKey = masterKey
            readEncryptedVault(masterKey)?.also { saveAccessibilitySettingsCache(it.accessibilitySettings) }
        } catch (_: Exception) {
            null
        }
    }

    fun lockVault() {
        activeMasterKey?.fill(0)
        activeMasterKey = null
    }

    fun saveEncryptedVault(vault: VaultData) {
        val masterKey = activeMasterKey ?: return
        val json = vaultAdapter.toJson(vault)
        val envelope = CryptoService.encryptWithRawKey(json.toByteArray(StandardCharsets.UTF_8), masterKey)
        vaultFile.writeText(CryptoService.envelopeToJson(envelope))

        val header = loadHeader()
        if (header != null) {
            val wrappedBio = if (vault.consentState.biometricEnabled) {
                header.biometricWrappedMasterKeyBase64.ifBlank {
                    KeystoreKeyManager.wrapMasterKeyForBiometric(masterKey).orEmpty()
                }
            } else {
                KeystoreKeyManager.deleteBiometricKey()
                ""
            }
            val updatedHeader = header.copy(
                biometricEnabled = vault.consentState.biometricEnabled && wrappedBio.isNotBlank(),
                biometricWrappedMasterKeyBase64 = wrappedBio,
                autoLockMinutes = vault.consentState.autoLockMinutes
            )
            headerFile.writeText(headerAdapter.toJson(updatedHeader))
        }
        syncEmergencySnapshot(vault)
        saveAccessibilitySettingsCache(vault.accessibilitySettings)
    }

    private fun readEncryptedVault(masterKey: ByteArray): VaultData? {
        if (!vaultFile.exists()) return null
        val envelope = CryptoService.envelopeFromJson(vaultFile.readText()) ?: return null
        val plainBytes = CryptoService.decryptWithRawKey(envelope, masterKey)
        return vaultAdapter.fromJson(String(plainBytes, StandardCharsets.UTF_8))
    }

    fun syncEmergencySnapshot(vault: VaultData) {
        // Always purge any legacy unencrypted emergency JSON file from older installs
        if (legacyEmergencyPlainFile.exists()) {
            legacyEmergencyPlainFile.writeBytes(ByteArray(legacyEmergencyPlainFile.length().toInt().coerceAtLeast(32)))
            legacyEmergencyPlainFile.delete()
        }

        if (!vault.consentState.emergencyModeEnabled) {
            if (emergencyEncryptedFile.exists()) {
                emergencyEncryptedFile.writeBytes(ByteArray(emergencyEncryptedFile.length().toInt().coerceAtLeast(32)))
                emergencyEncryptedFile.delete()
            }
            return
        }

        val cards = vault.profiles.filter {
            it.legalBasis == LegalBasisRole.TITOLARE || it.legalBasis == LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE
        }.map { p ->
            val isMinor = p.legalBasis == LegalBasisRole.MINORE_RESPONSABILITA_GENITORIALE
            EmergencyProfileCard(
                profileId = p.id,
                tabLabelIt = if (isMinor) "Emergenza Minore a carico" else "Emergenza Titolare",
                tabLabelEn = if (isMinor) "Minor Dependent Emergency" else "Primary Holder Emergency",
                birthYear = p.birthYear,
                bloodGroupRh = p.clinicalData.bloodGroupRh.ifBlank { "Non indicato / Not specified" },
                // Strict Art. 5.1.c GDPR minimization: only CRITICA life-threatening allergies, without verbose notes
                criticalAllergies = p.clinicalData.allergies
                    .filter { it.severity == AllergySeverity.CRITICA }
                    .map { "${it.allergen} (${it.severity.labelIt})" },
                // Only life-threatening / urgent chronic conditions relevant to acute emergency care
                lifeThreateningConditions = p.clinicalData.chronicConditions
                    .filter(::isEmergencyRelevantCondition)
                    .take(4),
                // Only active emergency-flagged medications (drug + active ingredient, no schedule notes)
                criticalMedications = p.medications
                    .filter { it.isActive && it.isCriticalForEmergency }
                    .map { "${it.drugName} (${it.activeIngredient})" },
                // Device name + MRI flag only (never serial/lot numbers)
                implantedDevices = p.clinicalData.implantedDevices.map {
                    "${it.name}${if (it.mriWarning) " [ATTENZIONE RMN / MRI ALERT]" else ""}"
                },
                mriWarningActive = p.clinicalData.implantedDevices.any { it.mriWarning },
                // Max 2 ICE contacts with anonymized labels (no family relationship PII exposed)
                anonymizedIceContacts = p.iceContacts.take(2).mapIndexed { contactIndex, ice ->
                    IceContact(
                        id = ice.id,
                        relationLabel = "Contatto ICE ${contactIndex + 1}",
                        phoneNumber = ice.phoneNumber
                    )
                }
            )
        }
        val snapshot = EmergencySnapshot(
            enabled = true,
            updatedAtIso = nowIso(),
            cards = cards
        )
        val plainBytes = emergencyAdapter.toJson(snapshot).toByteArray(StandardCharsets.UTF_8)
        val encryptedEnvelope = emergencyCipherProvider.encrypt(plainBytes)
        if (encryptedEnvelope != null) {
            emergencyEncryptedFile.writeText(CryptoService.envelopeToJson(encryptedEnvelope))
        } else {
            // Never fall back to plaintext emergency storage on disk
            if (emergencyEncryptedFile.exists()) {
                emergencyEncryptedFile.delete()
            }
        }
    }

    fun loadEmergencySnapshot(): EmergencySnapshot {
        // Never trust or read legacy plaintext emergency JSON
        if (legacyEmergencyPlainFile.exists()) {
            legacyEmergencyPlainFile.delete()
        }
        if (!emergencyEncryptedFile.exists()) return EmergencySnapshot(enabled = false)
        return try {
            val envelope = CryptoService.envelopeFromJson(emergencyEncryptedFile.readText())
                ?: return EmergencySnapshot(enabled = false)
            val plainBytes = emergencyCipherProvider.decrypt(envelope)
                ?: return EmergencySnapshot(enabled = false)
            emergencyAdapter.fromJson(String(plainBytes, StandardCharsets.UTF_8))
                ?: EmergencySnapshot(enabled = false)
        } catch (_: Exception) {
            EmergencySnapshot(enabled = false)
        }
    }

    private fun isEmergencyRelevantCondition(condition: String): Boolean {
        val lower = condition.lowercase()
        return EMERGENCY_CONDITION_KEYWORDS.any { kw -> lower.contains(kw) }
    }

    fun exportPortableEncryptedBackup(
        vault: VaultData,
        exportPassword: String,
        explicitRecoveryKey: String? = null
    ): String {
        val json = vaultAdapter.toJson(vault)
        val jsonBytes = json.toByteArray(StandardCharsets.UTF_8)
        val dek = CryptoService.generateMasterKeyBytes()
        val payloadEnvelope = CryptoService.encryptWithRawKey(jsonBytes, dek)
        val passwordWrappedDek = CryptoService.wrapBytesWithPassword(dek, exportPassword)

        val header = loadHeader()
        var recPublicB64 = header?.recoveryPublicKeyBase64.orEmpty()
        var recSaltB64 = header?.recoverySaltBase64.orEmpty()
        var wrappedPriv = header?.wrappedRecoveryPrivateKeyJson
            ?.takeIf { it.isNotBlank() }
            ?.let { CryptoService.envelopeFromJson(it) }

        if ((recPublicB64.isBlank() || wrappedPriv == null) && !explicitRecoveryKey.isNullOrBlank()) {
            val rsaPair = CryptoService.generateRsaKeyPair()
            val salt = CryptoService.generateRandomBytes(16)
            val recKey = CryptoService.deriveKeyFromSecret(explicitRecoveryKey.trim().uppercase(), salt)
            recPublicB64 = Base64Codec.encode(rsaPair.public.encoded)
            recSaltB64 = Base64Codec.encode(salt)
            wrappedPriv = CryptoService.encryptWithRawKey(rsaPair.private.encoded, recKey.encoded)
        }

        val recoveryWrappedDek = if (recPublicB64.isNotBlank() && wrappedPriv != null) {
            CryptoService.encryptRsaOaep(dek, recPublicB64)
        } else ""

        dek.fill(0)

        val bundle = PortableEncryptedBackupEnvelope(
            payloadEnvelope = payloadEnvelope,
            passwordWrappedDek = passwordWrappedDek,
            recoveryPublicKeyBase64 = recPublicB64,
            recoverySaltBase64 = recSaltB64,
            wrappedRecoveryPrivateKey = wrappedPriv,
            recoveryWrappedDekBase64 = recoveryWrappedDek
        )
        return CryptoService.portableEnvelopeToJson(bundle)
    }

    fun importPortableEncryptedBackup(
        encryptedContent: String,
        secretOrRecoveryKey: String,
        isRecoveryKey: Boolean = false
    ): VaultData {
        val v2 = CryptoService.portableEnvelopeFromJson(encryptedContent)
        if (v2 != null) {
            val dek: ByteArray = if (isRecoveryKey) {
                val normalized = secretOrRecoveryKey.trim().uppercase()
                val wrappedPriv = v2.wrappedRecoveryPrivateKey
                if (wrappedPriv != null && v2.recoveryWrappedDekBase64.isNotBlank() && v2.recoverySaltBase64.isNotBlank()) {
                    val recSalt = Base64Codec.decode(v2.recoverySaltBase64)
                    val recDerived = CryptoService.deriveKeyFromSecret(normalized, recSalt)
                    val privBytes = CryptoService.decryptWithRawKey(wrappedPriv, recDerived.encoded)
                    CryptoService.decryptRsaOaep(v2.recoveryWrappedDekBase64, privBytes)
                } else {
                    try {
                        CryptoService.unwrapBytesWithPassword(v2.passwordWrappedDek, normalized)
                    } catch (_: Exception) {
                        CryptoService.unwrapBytesWithPassword(v2.passwordWrappedDek, secretOrRecoveryKey)
                    }
                }
            } else {
                try {
                    CryptoService.unwrapBytesWithPassword(v2.passwordWrappedDek, secretOrRecoveryKey)
                } catch (pwdErr: Exception) {
                    val normalized = secretOrRecoveryKey.trim().uppercase()
                    val wrappedPriv = v2.wrappedRecoveryPrivateKey
                    if (wrappedPriv != null && v2.recoveryWrappedDekBase64.isNotBlank() && v2.recoverySaltBase64.isNotBlank()) {
                        val recSalt = Base64Codec.decode(v2.recoverySaltBase64)
                        val recDerived = CryptoService.deriveKeyFromSecret(normalized, recSalt)
                        val privBytes = CryptoService.decryptWithRawKey(wrappedPriv, recDerived.encoded)
                        CryptoService.decryptRsaOaep(v2.recoveryWrappedDekBase64, privBytes)
                    } else {
                        throw pwdErr
                    }
                }
            }
            val plainBytes = CryptoService.decryptWithRawKey(v2.payloadEnvelope, dek)
            dek.fill(0)
            val json = String(plainBytes, StandardCharsets.UTF_8)
            return vaultAdapter.fromJson(json)
                ?: throw IllegalArgumentException("Dati del backup cifrato non validi")
        }

        val secret = if (isRecoveryKey) secretOrRecoveryKey.trim().uppercase() else secretOrRecoveryKey
        val json = CryptoService.decryptWithPassword(encryptedContent, secret)
        return vaultAdapter.fromJson(json)
            ?: throw IllegalArgumentException("Dati del backup cifrato non validi")
    }

    fun wipeAllData() {
        lockVault()
        KeystoreKeyManager.deleteAllKeys()
        listOf(
            headerFile,
            vaultFile,
            emergencyEncryptedFile,
            legacyEmergencyPlainFile,
            accessibilityFile
        ).forEach { f ->
            if (f.exists()) {
                f.writeBytes(ByteArray(f.length().toInt().coerceAtLeast(32)))
                f.delete()
            }
        }
        File(cacheDir, "exports").deleteRecursively()
    }

    companion object {
        private val EMERGENCY_CONDITION_KEYWORDS = listOf(
            "anafilassi", "allergia alimentare severa", "cardiopat", "fibrillaz",
            "aritmia", "diabet", "epiless", "asma", "emofil", "insufficienza",
            "pacemaker", "defibrillat", "anticoag", "ictus", "ischemi", "ipertensione severa"
        )

        fun nowIso(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ITALY)
            return sdf.format(Date())
        }
    }
}
