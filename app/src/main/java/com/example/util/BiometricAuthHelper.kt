package com.example.util

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.activity.result.ActivityResultLauncher
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BiometricCapability {
    READY,
    NONE_ENROLLED,
    UNAVAILABLE
}

object BiometricAuthHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "smartlink_biometric_cred_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val AUTH_FLAGS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    private val CANDIDATE_FLAG_SETS = intArrayOf(
        AUTH_FLAGS,
        BiometricManager.Authenticators.BIOMETRIC_STRONG,
        BiometricManager.Authenticators.BIOMETRIC_WEAK
    )

    fun getCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        var sawNoneEnrolled = false
        for (flags in CANDIDATE_FLAG_SETS) {
            when (manager.canAuthenticate(flags)) {
                BiometricManager.BIOMETRIC_SUCCESS -> return BiometricCapability.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> sawNoneEnrolled = true
            }
        }
        return if (sawNoneEnrolled) BiometricCapability.NONE_ENROLLED else BiometricCapability.UNAVAILABLE
    }

    private fun workingAuthFlags(context: Context): Int {
        val manager = BiometricManager.from(context)
        for (flags in CANDIDATE_FLAG_SETS) {
            if (manager.canAuthenticate(flags) == BiometricManager.BIOMETRIC_SUCCESS) {
                return flags
            }
        }
        return AUTH_FLAGS
    }

    fun isDeviceFingerprintCompatible(context: Context): Boolean {
        return getCapability(context) != BiometricCapability.UNAVAILABLE ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    }

    private fun candidateEnrollIntents(): List<Intent> {
        val list = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            list.add(
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(
                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                        BiometricManager.Authenticators.BIOMETRIC_STRONG
                    )
                }
            )
            list.add(
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, AUTH_FLAGS)
                }
            )
            list.add(Intent(Settings.ACTION_BIOMETRIC_ENROLL))
        }
        @Suppress("DEPRECATION")
        list.add(Intent(Settings.ACTION_FINGERPRINT_ENROLL))
        list.add(Intent(Settings.ACTION_SECURITY_SETTINGS))
        list.add(Intent(Settings.ACTION_SETTINGS))
        return list
    }

    fun launchBiometricEnrollment(launcher: ActivityResultLauncher<Intent>): Boolean {
        for (intent in candidateEnrollIntents()) {
            if (runCatching { launcher.launch(intent) }.isSuccess) {
                return true
            }
        }
        return false
    }

    fun buildBiometricEnrollIntent(): Intent = candidateEnrollIntents().first()

    fun openBiometricEnrollSettings(context: Context): Boolean {
        for (intent in candidateEnrollIntents()) {
            val withFlag = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(withFlag) }.isSuccess) {
                return true
            }
        }
        return false
    }

    tailrec fun findFragmentActivity(context: Context): FragmentActivity? = when (context) {
        is FragmentActivity -> context
        is ContextWrapper -> findFragmentActivity(context.baseContext)
        else -> null
    }

    fun showFingerprintPrompt(
        activity: FragmentActivity,
        title: String = "Fingerprint Sign-In",
        subtitle: String = "Touch the fingerprint sensor to verify your identity",
        negativeButtonText: String = "Cancel",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // System prompt keeps listening and shows a visual retry hint
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(workingAuthFlags(activity))
            .build()

        runCatching {
            BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
        }.onFailure { ex ->
            onError(ex.localizedMessage ?: "Unable to open fingerprint scanner on this device.")
        }
    }

    fun encryptSecret(plainText: String): Pair<String, String>? = runCatching {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val cipherB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        cipherB64 to ivB64
    }.getOrNull()

    fun decryptSecret(cipherB64: String, ivB64: String): String? = runCatching {
        val secretKey = getOrCreateSecretKey()
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val encrypted = Base64.decode(cipherB64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val decoded = cipher.doFinal(encrypted)
        String(decoded, StandardCharsets.UTF_8)
    }.getOrNull()

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
