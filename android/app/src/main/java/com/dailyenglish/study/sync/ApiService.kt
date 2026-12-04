package com.dailyenglish.study.sync

import com.dailyenglish.study.data.StudyItemEntity
import com.squareup.moshi.Json
import kotlinx.coroutines.flow.Flow
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {
    @GET("items")
    suspend fun getItems(): Response<List<StudyItemEntity>>

    @POST("items")
    suspend fun createItem(@Body item: CreateItemRequest): Response<StudyItemEntity>

    @PATCH("items/{id}/save")
    suspend fun saveItem(@Path("id") id: Int): Response<StudyItemEntity>

    @PATCH("items/{id}/learn")
    suspend fun learnItem(@Path("id") id: Int): Response<StudyItemEntity>

    @PATCH("items/refresh")
    suspend fun refreshItems(): Response<List<StudyItemEntity>>

    @GET("curation-sources")
    suspend fun getCurationSources(): Response<List<CurationSource>>
}

data class CreateItemRequest(
    @Json(name = "english") val english: String,
    @Json(name = "korean") val korean: String,
    @Json(name = "category") val category: String,
    @Json(name = "word") val word: String,
    @Json(name = "meaning") val meaning: String,
    @Json(name = "example_sentence") val exampleSentence: String
)

data class CurationSource(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "url") val url: String,
    @Json(name = "enabled") val enabled: Boolean,
    @Json(name = "priority") val priority: Int
)