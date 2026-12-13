package it.cryptocare.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.PrivateKey
import java.security.spec.MGF1ParameterSpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

sealed interface BiometricCipherInitResult {
    data class Ready(val cipher: Cipher) : BiometricCipherInitResult
    data object KeyInvalidated : BiometricCipherInitResult
    data object Unavailable : BiometricCipherInitResult
}

object KeystoreKeyManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val ALIAS_BIOMETRIC_RSA = "cryptocare_biometric_rsa_v1"
    private const val ALIAS_EMERGENCY_AES = "cryptocare_emergency_aes_v1"

    private const val RSA_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private val rsaOaepSpec = OAEPParameterSpec(
        "SHA-256",
        "MGF1",
        MGF1ParameterSpec.SHA1,
        PSource.PSpecified.DEFAULT
    )

    fun isAndroidKeyStoreAvailable(): Boolean {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Wraps the raw vault Master Key using an Android Keystore RSA-2048 key pair whose private key
     * strictly requires strong biometric authentication via BiometricPrompt.CryptoObject.
     * Public-key encryption requires no user authentication at setup time; private-key decryption
     * enforces hardware biometric verification.
     */
    fun wrapMasterKeyForBiometric(masterKey: ByteArray): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!ks.containsAlias(ALIAS_BIOMETRIC_RSA)) {
                generateBiometricRsaKeyPair()
            }
            val cert = ks.getCertificate(ALIAS_BIOMETRIC_RSA) ?: return null
            val cipher = Cipher.getInstance(RSA_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, cert.publicKey, rsaOaepSpec)
            val wrapped = cipher.doFinal(masterKey)
            Base64Codec.encode(wrapped)
        } catch (_: Exception) {
            null
        }
    }

    fun initBiometricDecryptCipher(): BiometricCipherInitResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return BiometricCipherInitResult.Unavailable
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val privateKey = ks.getKey(ALIAS_BIOMETRIC_RSA, null) as? PrivateKey
                ?: return BiometricCipherInitResult.Unavailable
            val cipher = Cipher.getInstance(RSA_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, privateKey, rsaOaepSpec)
            BiometricCipherInitResult.Ready(cipher)
        } catch (_: KeyPermanentlyInvalidatedException) {
            deleteAlias(ALIAS_BIOMETRIC_RSA)
            BiometricCipherInitResult.KeyInvalidated
        } catch (_: Exception) {
            BiometricCipherInitResult.Unavailable
        }
    }

    fun deleteBiometricKey() {
        deleteAlias(ALIAS_BIOMETRIC_RSA)
    }

    private fun generateBiometricRsaKeyPair() {
        val generator = java.security.KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_RSA,
            ANDROID_KEYSTORE
        )
        val builder = KeyGenParameterSpec.Builder(
            ALIAS_BIOMETRIC_RSA,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true)
        }
        generator.initialize(builder.build())
        generator.generateKeyPair()
    }

    /**
     * Encrypts emergency snapshot bytes using a dedicated Android Keystore AES-256-GCM key.
     * User authentication is intentionally not required so 1-tap emergency mode works on Lock Screen,
     * while preventing plaintext exposure of health data and ICE phone numbers on disk.
     */
    fun encryptEmergencyBytes(plainBytes: ByteArray): EncryptedEnvelope? {
        return try {
            val key = getOrCreateEmergencyAesKey() ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainBytes)
            EncryptedEnvelope(
                version = 2,
                algorithm = "AndroidKeyStore-AES-256-GCM",
                iterations = 0,
                saltBase64 = "",
                ivBase64 = Base64Codec.encode(iv),
                ciphertextBase64 = Base64Codec.encode(ciphertext)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun decryptEmergencyBytes(envelope: EncryptedEnvelope): ByteArray? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(ALIAS_EMERGENCY_AES, null) as? SecretKey ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = Base64Codec.decode(envelope.ivBase64)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.doFinal(Base64Codec.decode(envelope.ciphertextBase64))
        } catch (_: Exception) {
            null
        }
    }

    fun deleteAllKeys() {
        deleteAlias(ALIAS_BIOMETRIC_RSA)
        deleteAlias(ALIAS_EMERGENCY_AES)
    }

    private fun getOrCreateEmergencyAesKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (ks.getKey(ALIAS_EMERGENCY_AES, null) as? SecretKey)?.let { return it }

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                ALIAS_EMERGENCY_AES,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun deleteAlias(alias: String) {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias)
            }
        } catch (_: Exception) {
            // Keystore unavailable (e.g. non-Android JVM unit test environment)
        }
    }
}
