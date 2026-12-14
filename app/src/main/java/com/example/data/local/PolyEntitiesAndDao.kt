package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @androidx.room.PrimaryKey val id: String,
    val name: String,
    val subtitle: String,
    val bpm: Int,
    val trackCount: Int,
    val updatedAtMillis: Long,
    val isDemo: Boolean,
    val projectJson: String
)

@Entity(tableName = "imported_samples")
data class ImportedSampleEntity(
    @androidx.room.PrimaryKey val id: String,
    val name: String,
    val durationMs: Long,
    val sampleRate: Int,
    val filePath: String,
    val peaksCsv: String,
    val isMicRecording: Boolean,
    val createdAtMillis: Long
)

@Dao
interface PolyDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("SELECT * FROM imported_samples ORDER BY createdAtMillis DESC")
    fun observeSamples(): Flow<List<ImportedSampleEntity>>

    @Query("SELECT * FROM imported_samples")
    suspend fun getAllSamples(): List<ImportedSampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSample(entity: ImportedSampleEntity)

    @Query("DELETE FROM imported_samples WHERE id = :id")
    suspend fun deleteSampleById(id: String)
}

@Database(
    entities = [ProjectEntity::class, ImportedSampleEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PolyDatabase : RoomDatabase() {
    abstract fun polyDao(): PolyDao
}
