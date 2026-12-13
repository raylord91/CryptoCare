package it.cryptocare.crypto

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import it.cryptocare.R
import javax.crypto.Cipher

object BiometricHelper {

    fun isHardwareBiometricAvailable(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val bm = context.getSystemService(BiometricManager::class.java)
                bm?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                    BiometricManager.BIOMETRIC_SUCCESS
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                @Suppress("DEPRECATION")
                val bm = context.getSystemService(BiometricManager::class.java)
                @Suppress("DEPRECATION")
                bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
            }
            else -> false
        }
    }

    fun authenticateWithCrypto(
        context: Context,
        decryptCipher: Cipher,
        title: String = context.getString(R.string.biometric_prompt_title),
        subtitle: String = context.getString(R.string.biometric_prompt_subtitle),
        onSuccess: (Cipher) -> Unit,
        onErrorOrFallback: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isHardwareBiometricAvailable(context)) {
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(context.getString(R.string.biometric_prompt_negative), executor) { _, _ ->
                    onErrorOrFallback(context.getString(R.string.biometric_fallback_pin_msg))
                }
                .build()

            val cryptoObject = BiometricPrompt.CryptoObject(decryptCipher)
            prompt.authenticate(
                cryptoObject,
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        val authedCipher = result?.cryptoObject?.cipher
                        if (authedCipher != null) {
                            onSuccess(authedCipher)
                        } else {
                            onErrorOrFallback(context.getString(R.string.biometric_cipher_null_msg))
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onErrorOrFallback(errString?.toString() ?: context.getString(R.string.biometric_cancelled_msg))
                    }

                    override fun onAuthenticationFailed() {
                        // Prompt remains active for retry
                    }
                }
            )
        } else {
            onErrorOrFallback(context.getString(R.string.biometric_strong_unavailable_msg))
        }
    }
}
