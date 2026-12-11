package com.example.snaptask.data.local.ai

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IndexedPhotoDao {

    @Query("SELECT * FROM indexed_photos ORDER BY capturedAtMs DESC")
    fun observeAll(): Flow<List<IndexedPhotoEntity>>

    @Query("SELECT * FROM indexed_photos ORDER BY capturedAtMs DESC")
    suspend fun getAllSnapshot(): List<IndexedPhotoEntity>

    @Query("SELECT * FROM indexed_photos WHERE indexingStatus = 'INDEXED' ORDER BY capturedAtMs DESC")
    suspend fun getIndexedSnapshot(): List<IndexedPhotoEntity>

    @Query("SELECT * FROM indexed_photos WHERE imageId = :imageId LIMIT 1")
    suspend fun getById(imageId: Long): IndexedPhotoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: IndexedPhotoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<IndexedPhotoEntity>)

    @Query(
        "UPDATE indexed_photos SET indexingStatus = :status, errorMessage = :errorMessage, lastIndexedAtMs = :updatedAtMs WHERE imageId = :imageId"
    )
    suspend fun updateStatus(
        imageId: Long,
        status: String,
        errorMessage: String? = null,
        updatedAtMs: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM indexed_photos WHERE imageId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM indexed_photos")
    suspend fun clearAll()
}
