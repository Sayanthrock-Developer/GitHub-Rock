package com.sayanthrock.githubrock.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Persisted log of app installs and updates completed through GitHub Rock.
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
    val installedAt: Long = System.currentTimeMillis()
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
