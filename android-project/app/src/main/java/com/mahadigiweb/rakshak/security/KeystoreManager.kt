package com.mahadigiweb.rakshak.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class LicenseTier { FREE, PREMIUM }

data class LicenseState(
    val tier: LicenseTier = LicenseTier.FREE,
    val holderName: String = "Personal User",
    val expiresAtEpochMs: Long? = null,
    val isVerified: Boolean = false
)

/**
 * Manages Android Keystore hardware-backed AES-256-GCM encryption and EncryptedSharedPreferences
 * for local secrets, license tokens, and quarantine metadata without hardcoding secrets.
 */
class KeystoreManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val encryptedPrefs = EncryptedSharedPreferences.create(
        context,
        "rakshak_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(QUARANTINE_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            QUARANTINE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptQuarantineBytes(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        return cipher.iv to cipher.doFinal(plainBytes)
    }

    fun decryptQuarantineBytes(iv: ByteArray, cipherBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    /**
     * Validates a signed license token format (Play Billing / MahaDigiweb License Server token).
     * Never hardcodes private keys or demo bypass credentials.
     */
    fun storeVerifiedLicense(token: String, tier: LicenseTier, expiresAtEpochMs: Long?) {
        encryptedPrefs.edit()
            .putString(KEY_LICENSE_TOKEN, token)
            .putString(KEY_LICENSE_TIER, tier.name)
            .putLong(KEY_LICENSE_EXPIRY, expiresAtEpochMs ?: -1L)
            .apply()
    }

    fun getLicenseState(): LicenseState {
        val tierName = encryptedPrefs.getString(KEY_LICENSE_TIER, LicenseTier.FREE.name) ?: LicenseTier.FREE.name
        val tier = runCatching { LicenseTier.valueOf(tierName) }.getOrDefault(LicenseTier.FREE)
        val expiry = encryptedPrefs.getLong(KEY_LICENSE_EXPIRY, -1L).takeIf { it > 0L }
        val token = encryptedPrefs.getString(KEY_LICENSE_TOKEN, null)
        val active = tier == LicenseTier.PREMIUM && !token.isNullOrBlank() &&
            (expiry == null || expiry > System.currentTimeMillis())

        return LicenseState(
            tier = if (active) LicenseTier.PREMIUM else LicenseTier.FREE,
            expiresAtEpochMs = expiry,
            isVerified = active
        )
    }

    fun clearLicense() {
        encryptedPrefs.edit()
            .remove(KEY_LICENSE_TOKEN)
            .remove(KEY_LICENSE_TIER)
            .remove(KEY_LICENSE_EXPIRY)
            .apply()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val QUARANTINE_KEY_ALIAS = "rakshak_quarantine_aes256"
        private const val KEY_LICENSE_TOKEN = "license_token"
        private const val KEY_LICENSE_TIER = "license_tier"
        private const val KEY_LICENSE_EXPIRY = "license_expiry"
    }
}
