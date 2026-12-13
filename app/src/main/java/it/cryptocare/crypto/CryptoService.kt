package it.cryptocare.crypto

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class EncryptedEnvelope(
    val version: Int = 1,
    val algorithm: String = "PBKDF2WithHmacSHA256+AES-256-GCM",
    val iterations: Int = CryptoService.PBKDF2_ITERATIONS,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String
)

@JsonClass(generateAdapter = true)
data class PortableEncryptedBackupEnvelope(
    val format: String = "CRYPTOCARE_BACKUP_V2",
    val payloadEnvelope: EncryptedEnvelope,
    val passwordWrappedDek: EncryptedEnvelope,
    val recoveryPublicKeyBase64: String = "",
    val recoverySaltBase64: String = "",
    val wrappedRecoveryPrivateKey: EncryptedEnvelope? = null,
    val recoveryWrappedDekBase64: String = ""
)

object Base64Codec {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(256) { -1 }.apply {
        ALPHABET.forEachIndexed { idx, c -> this[c.code] = idx }
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i++].toInt() and 0xFF
            val hasB1 = i < data.size
            val b1 = if (hasB1) data[i++].toInt() and 0xFF else 0
            val hasB2 = i < data.size
            val b2 = if (hasB2) data[i++].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(ALPHABET[(triple shr 18) and 0x3F])
            out.append(ALPHABET[(triple shr 12) and 0x3F])
            out.append(if (hasB1) ALPHABET[(triple shr 6) and 0x3F] else '=')
            out.append(if (hasB2) ALPHABET[triple and 0x3F] else '=')
        }
        return out.toString()
    }

    fun decode(input: String): ByteArray {
        val clean = input.trim().filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val padding = clean.takeLastWhile { it == '=' }.length
        val out = ByteArray((clean.length * 3) / 4 - padding)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = DECODE_TABLE[clean[i++].code]
            val c1 = DECODE_TABLE[clean[i++].code]
            val c2Char = clean[i++]
            val c3Char = clean[i++]
            val c2 = if (c2Char == '=') 0 else DECODE_TABLE[c2Char.code]
            val c3 = if (c3Char == '=') 0 else DECODE_TABLE[c3Char.code]
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
        }
        return out
    }
}

object CryptoService {
    const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val envelopeAdapter = moshi.adapter(EncryptedEnvelope::class.java)
    private val portableEnvelopeAdapter = moshi.adapter(PortableEncryptedBackupEnvelope::class.java)

    private val rsaOaepSpec = OAEPParameterSpec(
        "SHA-256",
        "MGF1",
        MGF1ParameterSpec.SHA256,
        PSource.PSpecified.DEFAULT
    )

    fun generateRandomBytes(length: Int): ByteArray {
        val bytes = ByteArray(length)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    fun generateMasterKeyBytes(): ByteArray = generateRandomBytes(32)

    fun generateRecoveryKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val groups = (1..6).map {
            (1..4).map { alphabet[secureRandom.nextInt(alphabet.length)] }.joinToString("")
        }
        return groups.joinToString("-")
    }

    fun generateRsaKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("RSA")
        gen.initialize(2048, secureRandom)
        return gen.generateKeyPair()
    }

    fun encryptRsaOaep(plaintextBytes: ByteArray, publicKeyBase64: String): String {
        val pubBytes = Base64Codec.decode(publicKeyBase64)
        val pubKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(pubBytes))
        val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
        cipher.init(Cipher.ENCRYPT_MODE, pubKey, rsaOaepSpec)
        return Base64Codec.encode(cipher.doFinal(plaintextBytes))
    }

    fun decryptRsaOaep(ciphertextBase64: String, privateKeyPkcs8Bytes: ByteArray): ByteArray {
        val privKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(privateKeyPkcs8Bytes))
        val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
        cipher.init(Cipher.DECRYPT_MODE, privKey, rsaOaepSpec)
        return cipher.doFinal(Base64Codec.decode(ciphertextBase64))
    }

    fun deriveKeyFromSecret(secret: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(derived, "AES")
    }

    fun hashSecret(secret: String, salt: ByteArray): String {
        val key = deriveKeyFromSecret(secret, salt, 60_000)
        return Base64Codec.encode(key.encoded)
    }

    fun verifySecretHash(secret: String, saltBase64: String, expectedHash: String): Boolean {
        return try {
            val salt = Base64Codec.decode(saltBase64)
            val computed = hashSecret(secret, salt)
            constantTimeEquals(computed, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    fun wrapBytesWithPassword(secretBytes: ByteArray, password: String): EncryptedEnvelope {
        val salt = generateRandomBytes(SALT_BYTES)
        val key = deriveKeyFromSecret(password, salt)
        val iv = generateRandomBytes(IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(secretBytes)
        return EncryptedEnvelope(
            saltBase64 = Base64Codec.encode(salt),
            ivBase64 = Base64Codec.encode(iv),
            ciphertextBase64 = Base64Codec.encode(ciphertext)
        )
    }

    fun unwrapBytesWithPassword(envelope: EncryptedEnvelope, password: String): ByteArray {
        val salt = Base64Codec.decode(envelope.saltBase64)
        val iv = Base64Codec.decode(envelope.ivBase64)
        val ciphertext = Base64Codec.decode(envelope.ciphertextBase64)
        val key = deriveKeyFromSecret(password, salt, envelope.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptWithPassword(plaintext: String, password: String): String {
        val envelope = wrapBytesWithPassword(plaintext.toByteArray(StandardCharsets.UTF_8), password)
        return envelopeAdapter.toJson(envelope)
    }

    fun decryptWithPassword(envelopeJson: String, password: String): String {
        val envelope = envelopeAdapter.fromJson(envelopeJson)
            ?: throw IllegalArgumentException("Formato busta cifrata non valido")
        val plain = unwrapBytesWithPassword(envelope, password)
        return String(plain, StandardCharsets.UTF_8)
    }

    fun encryptWithRawKey(plaintextBytes: ByteArray, rawKeyBytes: ByteArray): EncryptedEnvelope {
        val key = SecretKeySpec(rawKeyBytes, "AES")
        val iv = generateRandomBytes(IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintextBytes)
        return EncryptedEnvelope(
            iterations = 0,
            saltBase64 = "",
            ivBase64 = Base64Codec.encode(iv),
            ciphertextBase64 = Base64Codec.encode(ciphertext)
        )
    }

    fun decryptWithRawKey(envelope: EncryptedEnvelope, rawKeyBytes: ByteArray): ByteArray {
        val key = SecretKeySpec(rawKeyBytes, "AES")
        val iv = Base64Codec.decode(envelope.ivBase64)
        val ciphertext = Base64Codec.decode(envelope.ciphertextBase64)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun envelopeToJson(envelope: EncryptedEnvelope): String = envelopeAdapter.toJson(envelope)

    fun envelopeFromJson(json: String): EncryptedEnvelope? = try {
        envelopeAdapter.fromJson(json)
    } catch (_: Exception) {
        null
    }

    fun portableEnvelopeToJson(envelope: PortableEncryptedBackupEnvelope): String =
        portableEnvelopeAdapter.toJson(envelope)

    fun portableEnvelopeFromJson(json: String): PortableEncryptedBackupEnvelope? = try {
        val parsed = portableEnvelopeAdapter.fromJson(json)
        if (parsed != null && parsed.format == "CRYPTOCARE_BACKUP_V2") parsed else null
    } catch (_: Exception) {
        null
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
