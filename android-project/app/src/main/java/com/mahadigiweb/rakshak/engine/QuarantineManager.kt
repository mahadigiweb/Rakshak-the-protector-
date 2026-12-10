package com.mahadigiweb.rakshak.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.mahadigiweb.rakshak.data.local.QuarantineDao
import com.mahadigiweb.rakshak.data.local.QuarantineItemEntity
import com.mahadigiweb.rakshak.security.KeystoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/**
 * Isolates user-accessible files into encrypted app-private quarantine storage using Keystore AES-256-GCM.
 * Never modifies Android system files or silently uninstalls third-party applications.
 */
class QuarantineManager(
    private val context: Context,
    private val quarantineDao: QuarantineDao,
    private val keystoreManager: KeystoreManager
) {
    private val quarantineDir: File
        get() = File(context.filesDir, "quarantine").apply { if (!exists()) mkdirs() }

    suspend fun quarantineFile(
        sourceUri: Uri?,
        sourceFile: File?,
        originalName: String,
        originalLocation: String,
        sha256: String,
        reason: String,
        severity: String
    ): Result<QuarantineItemEntity> = withContext(Dispatchers.IO) {
        return@withContext runCatching {
            val rawBytes = when {
                sourceFile != null && sourceFile.exists() && sourceFile.canRead() -> sourceFile.readBytes()
                sourceUri != null -> context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                    ?: error("Cannot read source URI for quarantine.")
                else -> error("No readable file source provided.")
            }

            val (iv, encrypted) = keystoreManager.encryptQuarantineBytes(rawBytes)
            val vaultFile = File(quarantineDir, "${UUID.randomUUID()}.rkq")
            vaultFile.outputStream().use { out ->
                out.write(ByteBuffer.allocate(4).putInt(iv.size).array())
                out.write(iv)
                out.write(encrypted)
            }

            // Delete original only if user-accessible and permitted
            if (sourceFile != null && sourceFile.canWrite()) {
                sourceFile.delete()
            } else if (sourceUri != null) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, sourceUri) }
            }

            val entity = QuarantineItemEntity(
                originalFileName = originalName,
                originalLocation = originalLocation,
                quarantinedFilePath = vaultFile.absolutePath,
                sha256 = sha256,
                detectionReason = reason,
                severity = severity,
                quarantinedAtEpochMs = System.currentTimeMillis(),
                sizeBytes = rawBytes.size.toLong()
            )
            val id = quarantineDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun restoreToExports(item: QuarantineItemEntity): Result<File> = withContext(Dispatchers.IO) {
        return@withContext runCatching {
            val vaultFile = File(item.quarantinedFilePath)
            require(vaultFile.exists()) { "Quarantined payload missing." }

            val allBytes = vaultFile.readBytes()
            val ivLen = ByteBuffer.wrap(allBytes, 0, 4).int
            val iv = allBytes.copyOfRange(4, 4 + ivLen)
            val cipher = allBytes.copyOfRange(4 + ivLen, allBytes.size)
            val plain = keystoreManager.decryptQuarantineBytes(iv, cipher)

            val restoredDir = File(context.filesDir, "restored").apply { if (!exists()) mkdirs() }
            val restoredFile = File(restoredDir, item.originalFileName)
            restoredFile.writeBytes(plain)

            vaultFile.delete()
            quarantineDao.deleteById(item.id)
            restoredFile
        }
    }

    suspend fun permanentlyDelete(item: QuarantineItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext runCatching {
            File(item.quarantinedFilePath).delete()
            quarantineDao.deleteById(item.id)
        }
    }
}
