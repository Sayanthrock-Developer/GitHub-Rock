package com.sayanthrock.githubrock.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recent_repositories")
data class RepositoryEntity(
    @PrimaryKey val id: Long,
    val owner: String,
    val name: String,
    val fullName: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val isPrivate: Boolean,
    val updatedAt: String,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val sourceUrl: String,
    val localPath: String? = null,
    val totalBytes: Long = 0,
    val downloadedBytes: Long = 0,
    val expectedSha256: String? = null,
    val sha256: String? = null,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
    val packageName: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    val permissions: String? = null,
    val certificateSha256: String? = null,
    val signatureSchemes: String? = null,
    val architectures: String? = null,
    val securityRisk: String? = null,
    val securityReasons: String? = null,
    val repositoryFullName: String? = null,
    val releaseName: String? = null,
    val releaseUrl: String? = null,
    val assetId: Long? = null,
    val speedBytesPerSecond: Long = 0,
    val etaSeconds: Long? = null,
    val errorMessage: String? = null,
    val fallbackUrl: String? = null,
    val checksumUrl: String? = null,
    // Premium security (v11): checksum verification + signing drift.
    val checksumVerificationStatus: String = "unavailable",
    val checksumSource: String? = null,
    val checksumVerifiedAt: Long? = null,
    val signingDriftStatus: String = "unavailable",
    val trustedCertificateSha256: String? = null,
    val signingWarning: String? = null,
    val installBlocked: Boolean = false,
    val signingReviewable: Boolean = false,
    /** Human-readable origin/mirror label shown with the download (v11). */
    val downloadSource: String? = null,
    /** True only when queued from the separate, confirmed Downgrade flow (v13). */
    val deliberateDowngrade: Boolean = false,
    /** Exact release body resolved at enqueue time, for offline history (v16). */
    val releaseNotes: String? = null,
    /** Installed version snapshot taken before this download installs (v16). */
    val previousVersionName: String? = null,
    val previousVersionCode: Long? = null
)

@Dao
interface RepositoryDao {
    @Query("SELECT * FROM recent_repositories ORDER BY openedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 10): Flow<List<RepositoryEntity>>
    @Query("SELECT * FROM recent_repositories ORDER BY openedAt DESC LIMIT :limit")
    suspend fun recent(limit: Int = 100): List<RepositoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(repository: RepositoryEntity)
    @Query("DELETE FROM recent_repositories WHERE fullName = :fullName") suspend fun deleteByFullName(fullName: String)
    @Query("DELETE FROM recent_repositories") suspend fun clear()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(download: DownloadEntity): Long
    @Query("SELECT * FROM downloads WHERE assetId = :assetId ORDER BY createdAt DESC LIMIT 1")
    suspend fun findByAssetId(assetId: Long): DownloadEntity?
    @Query("SELECT * FROM downloads WHERE assetId = :assetId ORDER BY createdAt DESC")
    suspend fun findAllByAssetId(assetId: Long): List<DownloadEntity>
    @Query("SELECT * FROM downloads WHERE sourceUrl = :sourceUrl ORDER BY createdAt DESC LIMIT 1")
    suspend fun findBySourceUrl(sourceUrl: String): DownloadEntity?
    @Query("SELECT * FROM downloads WHERE packageName = :packageName AND status IN ('completed', 'installable') ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestCompletedForPackage(packageName: String): DownloadEntity?
    @Query("UPDATE downloads SET status = :status, downloadedBytes = :downloaded, totalBytes = :total, localPath = :path, sha256 = CASE WHEN :status IN ('completed', 'installable') THEN :sha ELSE sha256 END, speedBytesPerSecond = :speed, etaSeconds = :eta, errorMessage = :error WHERE id = :id")
    suspend fun updateProgress(id: Long, status: String, downloaded: Long, total: Long, path: String?, sha: String?, speed: Long, eta: Long?, error: String?)
    /**
     * Worker progress must never resurrect a download the user paused or cancelled
     * while WorkManager cancellation was still in flight. Returns rows changed.
     */
    @Query("UPDATE downloads SET status = :status, downloadedBytes = :downloaded, totalBytes = :total, localPath = :path, sha256 = CASE WHEN :status IN ('completed', 'installable') THEN :sha ELSE sha256 END, speedBytesPerSecond = :speed, etaSeconds = :eta, errorMessage = :error WHERE id = :id AND status NOT IN ('paused', 'cancelled')")
    suspend fun updateWorkerProgress(id: Long, status: String, downloaded: Long, total: Long, path: String?, sha: String?, speed: Long, eta: Long?, error: String?): Int
    @Query("UPDATE downloads SET packageName = :packageName, versionCode = :versionCode, versionName = :versionName, minSdk = :minSdk, targetSdk = :targetSdk, permissions = :permissions, certificateSha256 = :certificateSha256, signatureSchemes = :signatureSchemes, architectures = :architectures, securityRisk = :securityRisk, securityReasons = :securityReasons WHERE id = :id")
    suspend fun updateSecurity(id: Long, packageName: String, versionCode: Long, versionName: String?, minSdk: Int, targetSdk: Int, permissions: String, certificateSha256: String?, signatureSchemes: String, architectures: String, securityRisk: String, securityReasons: String)
    @Query("UPDATE downloads SET status = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, error: String?)
    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): DownloadEntity?
    @Query("UPDATE downloads SET expectedSha256 = COALESCE(:expectedSha256, expectedSha256), sha256 = COALESCE(:calculatedSha256, sha256), checksumVerificationStatus = :status, checksumSource = :source, checksumVerifiedAt = :verifiedAt WHERE id = :id")
    suspend fun updateChecksumVerification(id: Long, expectedSha256: String?, calculatedSha256: String?, status: String, source: String?, verifiedAt: Long?)
    @Query("UPDATE downloads SET signingDriftStatus = :status, trustedCertificateSha256 = :trustedCertificateSha256, signingWarning = :warning, installBlocked = :installBlocked, signingReviewable = :reviewable WHERE id = :id")
    suspend fun updateSigningDrift(id: Long, status: String, trustedCertificateSha256: String?, warning: String?, installBlocked: Boolean, reviewable: Boolean)
    @Query("DELETE FROM downloads WHERE id = :id") suspend fun delete(id: Long)
}

val MIGRATION_1_4 = object : Migration(1, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE downloads ADD COLUMN expectedSha256 TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN packageName TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN versionCode INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN versionName TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN minSdk INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN targetSdk INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN permissions TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN certificateSha256 TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN signatureSchemes TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN architectures TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN securityRisk TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN securityReasons TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN repositoryFullName TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN releaseName TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN releaseUrl TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN assetId INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN speedBytesPerSecond INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE downloads ADD COLUMN etaSeconds INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN errorMessage TEXT")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE downloads ADD COLUMN fallbackUrl TEXT")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE downloads ADD COLUMN checksumUrl TEXT")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS tracked_apps (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                sourceUrl TEXT NOT NULL,
                owner TEXT NOT NULL,
                repository TEXT NOT NULL,
                packageName TEXT,
                installedVersionName TEXT,
                installedVersionCode INTEGER,
                latestVersionName TEXT,
                latestVersionCode INTEGER,
                latestReleaseUrl TEXT,
                latestApkUrl TEXT,
                releaseNotes TEXT,
                ignoredVersion TEXT,
                lastCheckedAt INTEGER,
                enabled INTEGER NOT NULL,
                createdAt INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestReleasePublishedAt TEXT")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN permanentlyIgnored INTEGER NOT NULL DEFAULT 0")
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS update_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                packageName TEXT NOT NULL,
                appName TEXT NOT NULL,
                repositoryFullName TEXT,
                previousVersionName TEXT,
                newVersionName TEXT NOT NULL,
                releaseNotes TEXT,
                installedAt INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

/** v9 -> v10 (main, #461 rebuilt-release detection): tracked-app asset identity columns. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestAssetId INTEGER")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestAssetName TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestAssetSize INTEGER")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestAssetUpdatedAt TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestAssetDigest TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN rebuiltUpdateAvailable INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN skippedAssetIdentity TEXT")
    }
}

/**
 * v10 -> v11 (Premium security + updates): ONE migration combining checksum
 * verification/signing-drift columns, the downloadSource mirror label, and
 * trusted-certificate columns on tracked_apps. Premium columns only; the
 * #461 rebuilt-release columns arrive in MIGRATION_9_10 above. Additive only:
 * every existing download and tracked app is preserved. Legacy rows are
 * backfilled honestly — a legacy download is "verified" only when a stored
 * expected digest exists and equals the stored calculated digest; legacy
 * certificates are marked legacy_untrusted, never trusted.
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE downloads ADD COLUMN checksumVerificationStatus TEXT NOT NULL DEFAULT 'unavailable'")
        database.execSQL("ALTER TABLE downloads ADD COLUMN checksumSource TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN checksumVerifiedAt INTEGER")
        database.execSQL("ALTER TABLE downloads ADD COLUMN signingDriftStatus TEXT NOT NULL DEFAULT 'unavailable'")
        database.execSQL("ALTER TABLE downloads ADD COLUMN trustedCertificateSha256 TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN signingWarning TEXT")
        database.execSQL("ALTER TABLE downloads ADD COLUMN installBlocked INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE downloads ADD COLUMN signingReviewable INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE downloads ADD COLUMN downloadSource TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN trustedCertificateSha256 TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN trustedCertificateHistory TEXT")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN trustEstablishedAt INTEGER")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN trustSource TEXT")
        // Backfill checksum state from pre-v11 columns without inventing trust.
        database.execSQL(
            "UPDATE downloads SET checksumVerificationStatus = 'verified', checksumSource = 'caller_supplied' " +
                "WHERE expectedSha256 IS NOT NULL AND sha256 IS NOT NULL AND lower(expectedSha256) = lower(sha256)"
        )
        database.execSQL(
            "UPDATE downloads SET checksumVerificationStatus = 'failed', installBlocked = 1, " +
                "signingWarning = 'SHA-256 mismatch recorded before this update. Download the file again.' " +
                "WHERE expectedSha256 IS NOT NULL AND sha256 IS NOT NULL AND lower(expectedSha256) != lower(sha256) " +
                "AND status IN ('completed', 'installable')"
        )
        database.execSQL(
            "UPDATE downloads SET signingDriftStatus = 'legacy_untrusted' WHERE certificateSha256 IS NOT NULL"
        )
    }
}

/** v11 -> v12: per-app prerelease channel + preferred asset-pattern filter. Additive only. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN includePrereleases INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE tracked_apps ADD COLUMN assetPattern TEXT")
    }
}

/** v12 -> v13: deliberate-downgrade intent on downloads. Additive only. */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE downloads ADD COLUMN deliberateDowngrade INTEGER NOT NULL DEFAULT 0")
    }
}

/** v13 -> v14: whether the tracked app's latest release is a prerelease. Additive only. */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tracked_apps ADD COLUMN latestIsPrerelease INTEGER NOT NULL DEFAULT 0")
    }
}

/** v14 -> v15: pinned APK variant per tracked app. Additive only. */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tracked_apps ADD COLUMN pinnedAssetVariant TEXT")
    }
}

/** v15 -> v16: update-history action/version codes/release link + download snapshots. Additive only. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE update_history ADD COLUMN action TEXT NOT NULL DEFAULT 'unknown'")
        db.execSQL("ALTER TABLE update_history ADD COLUMN previousVersionCode INTEGER")
        db.execSQL("ALTER TABLE update_history ADD COLUMN newVersionCode INTEGER")
        db.execSQL("ALTER TABLE update_history ADD COLUMN releaseTag TEXT")
        db.execSQL("ALTER TABLE update_history ADD COLUMN releaseUrl TEXT")
        db.execSQL("ALTER TABLE downloads ADD COLUMN releaseNotes TEXT")
        db.execSQL("ALTER TABLE downloads ADD COLUMN previousVersionName TEXT")
        db.execSQL("ALTER TABLE downloads ADD COLUMN previousVersionCode INTEGER")
    }
}

@Database(entities = [RepositoryEntity::class, DownloadEntity::class, TrackedAppEntity::class, UpdateHistoryEntity::class], version = 16, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun repositoryDao(): RepositoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun trackedAppDao(): TrackedAppDao
    abstract fun updateHistoryDao(): UpdateHistoryDao
}
