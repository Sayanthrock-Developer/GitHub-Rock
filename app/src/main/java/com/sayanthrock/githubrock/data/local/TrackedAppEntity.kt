package com.sayanthrock.githubrock.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A user-tracked third-party Android app and the GitHub release source used to check it.
 * This record never grants permission to install an APK automatically.
 */
@Entity(tableName = "tracked_apps")
data class TrackedAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUrl: String,
    val owner: String,
    val repository: String,
    val packageName: String? = null,
    val installedVersionName: String? = null,
    val installedVersionCode: Long? = null,
    val latestVersionName: String? = null,
    val latestVersionCode: Long? = null,
    val latestReleaseUrl: String? = null,
    val latestReleasePublishedAt: String? = null,
    val latestApkUrl: String? = null,
    val releaseNotes: String? = null,
    val ignoredVersion: String? = null,
    val latestAssetId: Long? = null,
    val latestAssetName: String? = null,
    val latestAssetSize: Long? = null,
    val latestAssetUpdatedAt: String? = null,
    val latestAssetDigest: String? = null,
    val rebuiltUpdateAvailable: Boolean = false,
    val skippedAssetIdentity: String? = null,
    val permanentlyIgnored: Boolean = false,
    val lastCheckedAt: Long? = null,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    // Premium security (v11): trusted signing identity for drift detection.
    // Null on legacy rows until trust is established with evidence/approval.
    val trustedCertificateSha256: String? = null,
    /** Newline-separated past trusted certificates (rotation history). */
    val trustedCertificateHistory: String? = null,
    val trustEstablishedAt: Long? = null,
    /** e.g. installed_app, verified_checksum, user_approved, lineage_rotation. */
    val trustSource: String? = null,
    /** Per-app update channel: when true, prerelease/beta releases count as updates. */
    val includePrereleases: Boolean = false,
    /** True when the currently offered latest release is a beta/prerelease. */
    val latestIsPrerelease: Boolean = false,
    /** Optional APK filename filter (substring or * wildcard), e.g. "arm64" or "*universal*.apk". */
    val assetPattern: String? = null,
    /** Pinned APK variant key (architecture/format/flavour) chosen by the user. */
    val pinnedAssetVariant: String? = null
)

@Dao
interface TrackedAppDao {
    @Query("SELECT * FROM tracked_apps ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TrackedAppEntity>>

    @Query("SELECT * FROM tracked_apps WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): TrackedAppEntity?

    @Query("SELECT * FROM tracked_apps WHERE owner COLLATE NOCASE = :owner COLLATE NOCASE AND repository COLLATE NOCASE = :repository COLLATE NOCASE LIMIT 1")
    suspend fun findBySource(owner: String, repository: String): TrackedAppEntity?

    @Query("SELECT * FROM tracked_apps WHERE owner COLLATE NOCASE = :owner COLLATE NOCASE AND repository COLLATE NOCASE = :repository COLLATE NOCASE")
    suspend fun findAllBySource(owner: String, repository: String): List<TrackedAppEntity>

    @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun findByPackageName(packageName: String): TrackedAppEntity?

    @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName")
    suspend fun findAllByPackageName(packageName: String): List<TrackedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: TrackedAppEntity): Long

    @Query("UPDATE tracked_apps SET latestVersionName = :version, latestReleaseUrl = :releaseUrl, latestReleasePublishedAt = :publishedAt, latestApkUrl = :apkUrl, releaseNotes = :notes, lastCheckedAt = :checkedAt, latestAssetId = :assetId, latestAssetName = :assetName, latestAssetSize = :assetSize, latestAssetUpdatedAt = :assetUpdatedAt, latestAssetDigest = :assetDigest, rebuiltUpdateAvailable = :rebuilt, latestIsPrerelease = :prerelease WHERE id = :id")
    suspend fun updateRelease(id: Long, version: String, releaseUrl: String, publishedAt: String?, apkUrl: String?, notes: String?, checkedAt: Long, assetId: Long? = null, assetName: String? = null, assetSize: Long? = null, assetUpdatedAt: String? = null, assetDigest: String? = null, rebuilt: Boolean = false, prerelease: Boolean = false)

    @Query("UPDATE tracked_apps SET skippedAssetIdentity = :identity, rebuiltUpdateAvailable = 0 WHERE id = :id")
    suspend fun skipRebuiltAsset(id: Long, identity: String?)

    @Query("UPDATE tracked_apps SET installedVersionName = :versionName, installedVersionCode = :versionCode, packageName = :packageName WHERE id = :id")
    suspend fun updateInstalledVersion(id: Long, packageName: String, versionName: String?, versionCode: Long?)

    @Query("UPDATE tracked_apps SET rebuiltUpdateAvailable = 0 WHERE id = :id")
    suspend fun clearRebuiltUpdate(id: Long)

    @Query("UPDATE tracked_apps SET ignoredVersion = :version WHERE id = :id")
    suspend fun ignoreVersion(id: Long, version: String?)

    @Query("UPDATE tracked_apps SET permanentlyIgnored = :ignored WHERE id = :id")
    suspend fun setPermanentlyIgnored(id: Long, ignored: Boolean)

    @Query("UPDATE tracked_apps SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE tracked_apps SET trustedCertificateSha256 = :certificateSha256, trustedCertificateHistory = :history, trustEstablishedAt = :establishedAt, trustSource = :source WHERE id = :id")
    suspend fun updateTrustedCertificate(id: Long, certificateSha256: String?, history: String?, establishedAt: Long?, source: String?)

    @Query("UPDATE tracked_apps SET pinnedAssetVariant = :variant WHERE id = :id")
    suspend fun updatePinnedAssetVariant(id: Long, variant: String?)

    @Query("UPDATE tracked_apps SET includePrereleases = :includePrereleases, assetPattern = :assetPattern WHERE id = :id")
    suspend fun updateUpdateChannel(id: Long, includePrereleases: Boolean, assetPattern: String?)

    @Query("DELETE FROM tracked_apps WHERE id = :id")
    suspend fun delete(id: Long)
}
