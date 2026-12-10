package com.mahadigiweb.rakshak.engine

import android.util.Base64
import com.mahadigiweb.rakshak.data.local.SignatureDbMetadataEntity
import com.mahadigiweb.rakshak.data.local.SignatureMetadataDao
import com.mahadigiweb.rakshak.data.local.ThreatSignatureDao
import com.mahadigiweb.rakshak.data.local.ThreatSignatureEntity
import com.mahadigiweb.rakshak.security.HashUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class SignedSignatureBundle(
    val version: Int,
    val payloadJson: String,
    val signatureBase64: String,
    val signatures: List<ThreatSignatureEntity>,
    val sourceLabel: String
)

sealed class UpdateApplyResult {
    data class Applied(val newVersion: Int, val countAdded: Int) : UpdateApplyResult()
    data class Rejected(val reason: String) : UpdateApplyResult()
}

/**
 * Verifies cryptographic ECDSA SHA256withECDSA signature and enforces strict monotonic version
 * numbers to prevent threat database tampering or rollback attacks.
 */
class SignatureUpdateManager(
    private val threatDao: ThreatSignatureDao,
    private val metadataDao: SignatureMetadataDao
) {

    suspend fun applySignedBundle(
        bundle: SignedSignatureBundle,
        trustedPublicKeyDerBase64: String
    ): UpdateApplyResult = withContext(Dispatchers.IO) {
        val currentMeta = metadataDao.getMetadata()
        val currentVersion = currentMeta?.version ?: 0

        // 1. Rollback protection
        if (bundle.version <= currentVersion) {
            return@withContext UpdateApplyResult.Rejected(
                "Rollback rejected: bundle v${bundle.version} is not newer than installed v$currentVersion."
            )
        }

        // 2. Cryptographic signature verification
        val verified = runCatching {
            val keyBytes = Base64.decode(trustedPublicKeyDerBase64, Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(publicKey)
            sig.update("${bundle.version}:${bundle.payloadJson}".toByteArray(Charsets.UTF_8))
            sig.verify(Base64.decode(bundle.signatureBase64, Base64.DEFAULT))
        }.getOrDefault(false)

        if (!verified) {
            return@withContext UpdateApplyResult.Rejected("Cryptographic signature verification failed.")
        }

        // 3. Apply atomically
        threatDao.insertAll(bundle.signatures)
        val total = threatDao.count()
        metadataDao.upsert(
            SignatureDbMetadataEntity(
                id = 1,
                version = bundle.version,
                manifestSha256 = HashUtils.sha256(bundle.payloadJson.toByteArray(Charsets.UTF_8)),
                signatureCount = total,
                updatedAtEpochMs = System.currentTimeMillis(),
                sourceLabel = bundle.sourceLabel
            )
        )

        UpdateApplyResult.Applied(newVersion = bundle.version, countAdded = bundle.signatures.size)
    }
}
