package com.sayanthrock.githubrock.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** What actually happened to the package, recorded at install time. */
object UpdateHistoryAction {
    const val INSTALL = "install"
    const val UPDATE = "update"
    const val DOWNGRADE = "downgrade"
    const val REINSTALL = "reinstall"
    /** Legacy rows recorded before the action was stored; never guessed. */
    const val UNKNOWN = "unknown"
}

/**
 * Persisted log of app installs, updates and downgrades completed through
 * GitHub Rock. [releaseNotes] is the exact release body saved at download
 * time, so it stays viewable offline for that version.
 */
@Entity(tableName = "update_history")
data class UpdateHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val repositoryFullName: String? = null,
    val previousVersionName: String? = null,
    val newVersionName: String,
    val releaseNotes: String? = null,
    val installedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'unknown'")
    val action: String = UpdateHistoryAction.UNKNOWN,
    val previousVersionCode: Long? = null,
    val newVersionCode: Long? = null,
    val releaseTag: String? = null,
    val releaseUrl: String? = null
)

@Dao
interface UpdateHistoryDao {
    @Query("SELECT * FROM update_history ORDER BY installedAt DESC")
    fun observeAll(): Flow<List<UpdateHistoryEntity>>

    @Query("SELECT * FROM update_history WHERE packageName = :packageName ORDER BY installedAt DESC LIMIT 1")
    suspend fun latestForPackage(packageName: String): UpdateHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UpdateHistoryEntity): Long

    @Query("DELETE FROM update_history")
    suspend fun clear()
}
