package com.dailyenglish.study.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_items")
data class StudyItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val english: String,
    val korean: String,
    val category: String,
    val word: String,
    val meaning: String,
    val example_sentence: String,
    val is_saved: Boolean = false,
    val learned_on: Long? = null,
    val reviewed_at: Long? = null,
    val created_at: Long = System.currentTimeMillis(),
    val updated_at: Long = System.currentTimeMillis()
)