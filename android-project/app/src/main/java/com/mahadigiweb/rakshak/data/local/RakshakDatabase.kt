package com.mahadigiweb.rakshak.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "threat_signatures")
data class ThreatSignatureEntity(
    @PrimaryKey val sha256: String,
    val familyName: String,
    val severity: String, // LOW, MEDIUM, HIGH, CRITICAL
    val category: String,
    val description: String,
    val dbVersion: Int,
    val addedAtEpochMs: Long
)

@Entity(tableName = "phishing_domains")
data class PhishingDomainEntity(
    @PrimaryKey val domain: String,
    val category: String,
    val source: String,
    val severity: String,
    val addedAtEpochMs: Long
)

@Entity(tableName = "scan_reports")
data class ScanReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanType: String, // QUICK, FULL, APK, APPS
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long,
    val filesInspected: Int,
    val appsAnalyzed: Int,
    val threatsDetected: Int,
    val highestSeverity: String,
    val summaryNotes: String,
    val recommendedActions: String
)

@Entity(tableName = "quarantine_items")
data class QuarantineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalFileName: String,
    val originalLocation: String,
    val quarantinedFilePath: String,
    val sha256: String,
    val detectionReason: String,
    val severity: String,
    val quarantinedAtEpochMs: Long,
    val sizeBytes: Long
)

@Entity(tableName = "signature_db_metadata")
data class SignatureDbMetadataEntity(
    @PrimaryKey val id: Int = 1,
    val version: Int,
    val manifestSha256: String,
    val signatureCount: Int,
    val updatedAtEpochMs: Long,
    val sourceLabel: String
)

@Dao
interface ThreatSignatureDao {
    @Query("SELECT * FROM threat_signatures WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): ThreatSignatureEntity?

    @Query("SELECT COUNT(*) FROM threat_signatures")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(signatures: List<ThreatSignatureEntity>)
}

@Dao
interface PhishingDomainDao {
    @Query("SELECT * FROM phishing_domains WHERE domain = :domain LIMIT 1")
    suspend fun findDomain(domain: String): PhishingDomainEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(domains: List<PhishingDomainEntity>)
}

@Dao
interface ScanReportDao {
    @Query("SELECT * FROM scan_reports ORDER BY completedAtEpochMs DESC")
    fun observeAllReports(): Flow<List<ScanReportEntity>>

    @Query("SELECT * FROM scan_reports ORDER BY completedAtEpochMs DESC LIMIT 1")
    fun observeLatestReport(): Flow<ScanReportEntity?>

    @Insert
    suspend fun insertReport(report: ScanReportEntity): Long
}

@Dao
interface QuarantineDao {
    @Query("SELECT * FROM quarantine_items ORDER BY quarantinedAtEpochMs DESC")
    fun observeAll(): Flow<List<QuarantineItemEntity>>

    @Query("SELECT * FROM quarantine_items WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): QuarantineItemEntity?

    @Insert
    suspend fun insert(item: QuarantineItemEntity): Long

    @Query("DELETE FROM quarantine_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SignatureMetadataDao {
    @Query("SELECT * FROM signature_db_metadata WHERE id = 1 LIMIT 1")
    fun observeMetadata(): Flow<SignatureDbMetadataEntity?>

    @Query("SELECT * FROM signature_db_metadata WHERE id = 1 LIMIT 1")
    suspend fun getMetadata(): SignatureDbMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metadata: SignatureDbMetadataEntity)
}

@Database(
    entities = [
        ThreatSignatureEntity::class,
        PhishingDomainEntity::class,
        ScanReportEntity::class,
        QuarantineItemEntity::class,
        SignatureDbMetadataEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class RakshakDatabase : RoomDatabase() {
    abstract fun threatSignatureDao(): ThreatSignatureDao
    abstract fun phishingDomainDao(): PhishingDomainDao
    abstract fun scanReportDao(): ScanReportDao
    abstract fun quarantineDao(): QuarantineDao
    abstract fun signatureMetadataDao(): SignatureMetadataDao

    companion object {
        @Volatile
        private var INSTANCE: RakshakDatabase? = null

        // Standard, harmless EICAR Anti-Malware Test File SHA-256 (used strictly to validate scanner logic)
        const val EICAR_TEST_SHA256 =
            "275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f"

        fun getInstance(context: Context): RakshakDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    RakshakDatabase::class.java,
                    "rakshak_security.db"
                )
                    .addCallback(SeedCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val instance = INSTANCE ?: return@launch
                val now = System.currentTimeMillis()
                // Note: Seed contains only the standardized EICAR test signature; real malware feeds
                // are fetched via signed SignatureUpdateManager updates rather than fabricated hashes.
                instance.threatSignatureDao().insertAll(
                    listOf(
                        ThreatSignatureEntity(
                            sha256 = EICAR_TEST_SHA256,
                            familyName = "EICAR-Standard-AV-Test-File",
                            severity = "MEDIUM",
                            category = "TestIndicator",
                            description = "Standard harmless EICAR test signature for validating detection engine behavior.",
                            dbVersion = 1,
                            addedAtEpochMs = now
                        )
                    )
                )
                instance.phishingDomainDao().insertAll(
                    listOf(
                        PhishingDomainEntity(
                            domain = "testsafebrowsing.appspot.com",
                            category = "VerificationTest",
                            source = "BaselineVerificationList",
                            severity = "HIGH",
                            addedAtEpochMs = now
                        )
                    )
                )
                instance.signatureMetadataDao().upsert(
                    SignatureDbMetadataEntity(
                        id = 1,
                        version = 1,
                        manifestSha256 = "baseline-v1",
                        signatureCount = 1,
                        updatedAtEpochMs = now,
                        sourceLabel = "Local Baseline (Update feed required for full threat coverage)"
                    )
                )
            }
        }
    }
}
