package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BuildDao {
    @Query("SELECT * FROM builds ORDER BY createdAt DESC")
    fun observeAllBuilds(): Flow<List<BuildEntity>>

    @Query("SELECT * FROM builds WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeBuildsForProject(projectId: String): Flow<List<BuildEntity>>

    @Query("SELECT * FROM builds WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BuildEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(build: BuildEntity)

    @Query("DELETE FROM builds WHERE id = :id")
    suspend fun deleteById(id: String)
}
