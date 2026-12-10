package com.mahadigiweb.rakshak.security

import android.util.Base64
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

sealed class ActivationResult {
    data class Activated(val state: LicenseState) : ActivationResult()
    data class Invalid(val reason: String) : ActivationResult()
}

/**
 * Verifies offline-capable ECDSA-signed Activation Keys (format: RKSH1.<payloadB64Url>.<sigB64Url>)
 * against a configured public verification key without embedding any private signing secrets.
 */
class ActivationKeyManager(
    private val keystoreManager: KeystoreManager
) {
    fun activateWithSignedKey(
        activationKey: String,
        trustedPublicKeyDerBase64: String
    ): ActivationResult {
        val trimmed = activationKey.trim()
        val parts = trimmed.split('.')
        if (parts.size != 3 || parts[0] != "RKSH1") {
            return ActivationResult.Invalid("Invalid activation key format. Expected RKSH1.<payload>.<signature>.")
        }

        val payloadBytes = runCatching {
            Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrNull() ?: return ActivationResult.Invalid("Malformed activation payload encoding.")

        val sigBytes = runCatching {
            Base64.decode(parts[2], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrNull() ?: return ActivationResult.Invalid("Malformed signature encoding.")

        val verified = runCatching {
            val keyBytes = Base64.decode(trustedPublicKeyDerBase64, Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
            val signature = Signature.getInstance("SHA256withECDSA")
            signature.initVerify(publicKey)
            signature.update(payloadBytes)
            signature.verify(sigBytes)
        }.getOrDefault(false)

        if (!verified) {
            return ActivationResult.Invalid("Activation key signature verification failed.")
        }

        return runCatching {
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            val tierName = json.optString("tier", "PREMIUM")
            val tier = runCatching { LicenseTier.valueOf(tierName) }.getOrDefault(LicenseTier.PREMIUM)
            val holder = json.optString("holder", "Licensed User")
            val expiryMs = if (json.has("expMs") && !json.isNull("expMs")) json.getLong("expMs") else null

            if (expiryMs != null && expiryMs <= System.currentTimeMillis()) {
                return ActivationResult.Invalid("This activation key has expired.")
            }

            keystoreManager.storeVerifiedLicense(trimmed, tier, expiryMs)
            ActivationResult.Activated(
                LicenseState(
                    tier = tier,
                    holderName = holder,
                    expiresAtEpochMs = expiryMs,
                    isVerified = true
                )
            )
        }.getOrElse {
            ActivationResult.Invalid("Failed to parse activation key metadata.")
        }
    }

    fun deactivate() {
        keystoreManager.clearLicense()
    }
}
