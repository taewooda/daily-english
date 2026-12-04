package com.dailyenglish.study.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataRepository(private val dao: StudyDao) {

    companion object {
        @Volatile
        private var INSTANCE: DataRepository? = null

        fun getInstance(context: Context): DataRepository {
            val database = AppDatabase.getDatabase(context)
            return INSTANCE ?: synchronized(this) {
                val instance = DataRepository(database.studyDao())
                INSTANCE = instance
                instance
            }
        }
    }

    val allItems: Flow<List<StudyItemEntity>> = dao.getAll()
    val savedItems: Flow<List<StudyItemEntity>> = dao.getSaved()
    val learnedItems: Flow<List<StudyItemEntity>> = dao.getLearned()
    val randomItem: Flow<StudyItemEntity?> = dao.getRandomItemFlow()

    suspend fun insertAll(items: List<StudyItemEntity>) = dao.insertAll(items)

    suspend fun insert(item: StudyItemEntity) = dao.insert(item)

    suspend fun update(item: StudyItemEntity) = dao.update(item)

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun getById(id: Int) = dao.getById(id)

    suspend fun getRandomItem() = dao.getRandomItem()

    suspend fun setSaved(id: Int, saved: Boolean) {
        dao.setSaved(id, saved, System.currentTimeMillis())
    }

    suspend fun setLearned(id: Int) {
        dao.setLearned(id, System.currentTimeMillis(), System.currentTimeMillis())
    }

    suspend fun setReviewedAt(id: Int) {
        dao.setReviewedAt(id, System.currentTimeMillis(), System.currentTimeMillis())
    }

    suspend fun getLearnedCount() = dao.getLearnedCount()
}