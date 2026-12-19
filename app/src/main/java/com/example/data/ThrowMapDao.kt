package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ThrowMapDao {

    @Query("SELECT * FROM custom_projectors ORDER BY id DESC")
    fun observeCustomProjectors(): Flow<List<CustomProjectorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomProjector(entity: CustomProjectorEntity): Long

    @Query("DELETE FROM custom_projectors WHERE id = :id")
    suspend fun deleteCustomProjector(id: Long)

    @Query("SELECT * FROM custom_screens ORDER BY id DESC")
    fun observeCustomScreens(): Flow<List<CustomScreenEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomScreen(entity: CustomScreenEntity): Long

    @Query("DELETE FROM custom_screens WHERE id = :id")
    suspend fun deleteCustomScreen(id: Long)

    @Query("SELECT * FROM saved_projects ORDER BY updatedAtMillis DESC")
    fun observeSavedProjects(): Flow<List<SavedProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedProject(entity: SavedProjectEntity): Long

    @Query("DELETE FROM saved_projects WHERE id = :id")
    suspend fun deleteSavedProject(id: Long)
}
