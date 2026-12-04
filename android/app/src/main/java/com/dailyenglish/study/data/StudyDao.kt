package com.dailyenglish.study.data

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<StudyItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: StudyItemEntity): Long

    @Update
    suspend fun update(item: StudyItemEntity)

    @Query("DELETE FROM study_items")
    suspend fun deleteAll()

    @Query("SELECT * FROM study_items ORDER BY created_at DESC")
    fun getAll(): Flow<List<StudyItemEntity>>

    @Query("SELECT * FROM study_items WHERE id = :id")
    suspend fun getById(id: Int): StudyItemEntity?

    @Query("SELECT * FROM study_items WHERE is_saved = 1 ORDER BY created_at DESC")
    fun getSaved(): Flow<List<StudyItemEntity>>

    @Query("SELECT * FROM study_items WHERE learned_on IS NOT NULL ORDER BY learned_on DESC")
    fun getLearned(): Flow<List<StudyItemEntity>>

    @Query("SELECT COUNT(*) FROM study_items WHERE learned_on IS NOT NULL")
    suspend fun getLearnedCount(): Int

    @Query("SELECT * FROM study_items ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomItem(): StudyItemEntity?

    @Query("SELECT * FROM study_items ORDER BY RANDOM() LIMIT 1")
    fun getRandomItemFlow(): Flow<StudyItemEntity?>

    @Query("UPDATE study_items SET is_saved = :saved, updated_at = :updatedAt WHERE id = :id")
    suspend fun setSaved(id: Int, saved: Boolean, updatedAt: Long)

    @Query("UPDATE study_items SET learned_on = :learnedOn, updated_at = :updatedAt WHERE id = :id")
    suspend fun setLearned(id: Int, learnedOn: Long, updatedAt: Long)

    @Query("UPDATE study_items SET reviewed_at = :reviewedAt, updated_at = :updatedAt WHERE id = :id")
    suspend fun setReviewedAt(id: Int, reviewedAt: Long, updatedAt: Long)

    @Query("SELECT * FROM study_items WHERE word = :word AND meaning = :meaning LIMIT 1")
    suspend fun findByWordAndMeaning(word: String, meaning: String): StudyItemEntity?
}