package com.dailyenglish.study.sync

import android.content.Context
import android.util.Log
import com.dailyenglish.study.data.AppDatabase
import com.dailyenglish.study.data.DataRepository
import com.dailyenglish.study.data.StudyItemEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class ContentCrawler(private val context: Context) {

    private val repository = DataRepository.getInstance(context)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val bbcRssUrl = "https://podcasts.files.bbci.co.uk/p02pc9x6.rss"
    private val voaRssUrl = "https://learningenglish.voanews.com/api/zqrbvqrdq"

    companion object {
        private const val TAG = "ContentCrawler"
        private const val MAX_ITEMS_PER_SOURCE = 5
    }

    suspend fun crawlAndSave(): Int {
        var totalSaved = 0

        // Fetch BBC 6 Minute English
        val bbcItems = fetchBbcItems()
        if (bbcItems.isNotEmpty()) {
            val saved = saveItems(bbcItems, "BBC 6 Minute English")
            totalSaved += saved
            Log.d(TAG, "BBC: Saved $saved new items")
        }

        // Fetch VOA Learning English
        val voaItems = fetchVoaItems()
        if (voaItems.isNotEmpty()) {
            val saved = saveItems(voaItems, "VOA Learning English")
            totalSaved += saved
            Log.d(TAG, "VOA: Saved $saved new items")
        }

        return totalSaved
    }

    private suspend fun fetchBbcItems(): List<CrawledItem> {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(bbcRssUrl).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        response.body?.string()?.let { xml ->
                            parseBbcRss(xml)
                        } ?: emptyList()
                    } else {
                        Log.w(TAG, "BBC fetch failed: ${response.code}")
                        emptyList()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "BBC fetch error", e)
                emptyList()
            }
        }
    }

    private suspend fun fetchVoaItems(): List<CrawledItem> {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(voaRssUrl).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        response.body?.string()?.let { xml ->
                            parseVoaRss(xml)
                        } ?: emptyList()
                    } else {
                        Log.w(TAG, "VOA fetch failed: ${response.code}")
                        emptyList()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "VOA fetch error", e)
                emptyList()
            }
        }
    }

    private fun parseBbcRss(xml: String): List<CrawledItem> {
        val items = mutableListOf<CrawledItem>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var currentTitle = ""
            var currentDescription = ""
            var currentLink = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS_PER_SOURCE) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "item" -> inItem = true
                            "title" -> if (inItem) currentTitle = parser.nextText()
                            "description" -> if (inItem) currentDescription = parser.nextText()
                            "link" -> if (inItem) currentLink = parser.nextText()
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && inItem) {
                            val text = "$currentTitle. $currentDescription"
                            val expressions = extractExpressions(text, 3)
                            for (expr in expressions) {
                                expr.source = "BBC 6 Minute English"
                                expr.sourceUrl = currentLink
                                items.add(expr)
                                if (items.size >= MAX_ITEMS_PER_SOURCE) break
                            }
                            currentTitle = ""
                            currentDescription = ""
                            currentLink = ""
                            inItem = false
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.e(TAG, "BBC RSS parse error", e)
        }
        return items
    }

    private fun parseVoaRss(xml: String): List<CrawledItem> {
        val items = mutableListOf<CrawledItem>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var currentTitle = ""
            var currentDescription = ""
            var currentLink = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS_PER_SOURCE) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "item" -> inItem = true
                            "title" -> if (inItem) currentTitle = parser.nextText()
                            "description" -> if (inItem) currentDescription = parser.nextText()
                            "link" -> if (inItem) currentLink = parser.nextText()
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && inItem) {
                            val text = "$currentTitle. $currentDescription"
                            val expressions = extractExpressions(text, 3)
                            for (expr in expressions) {
                                expr.source = "VOA Learning English"
                                expr.sourceUrl = currentLink
                                items.add(expr)
                                if (items.size >= MAX_ITEMS_PER_SOURCE) break
                            }
                            currentTitle = ""
                            currentDescription = ""
                            currentLink = ""
                            inItem = false
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.e(TAG, "VOA RSS parse error", e)
        }
        return items
    }

    private fun cleanHtml(text: String): String {
        return text
            .replace(Pattern.compile("<[^>]+>"), "")
            .replace(Pattern.compile("\\s+"), " ")
            .trim()
    }

    private fun extractExpressions(text: String, maxItems: Int): List<CrawledItem> {
        val cleanText = cleanHtml(text)
        val expressions = mutableListOf<CrawledItem>()
        val sentences = cleanText.split(Pattern.compile("[.!?]+"))

        for (sent in sentences) {
            val trimmed = sent.trim()
            if (trimmed.length in 20..200) {
                val words = Pattern.compile("\\b[a-zA-Z]{4,15}\\b").matcher(trimmed.toLowerCase())
                val wordList = mutableListOf<String>()
                while (words.find()) {
                    wordList.add(words.group())
                }
                if (wordList.isNotEmpty()) {
                    val keyWord = wordList.maxByOrNull { it.length } ?: wordList[0]
                    val meaning = "($keyWord) 핵심 표현"
                    expressions.add(CrawledItem(
                        english = trimmed,
                        korean = "",
                        category = "자동 수집",
                        word = keyWord,
                        meaning = meaning,
                        exampleSentence = trimmed,
                        source = "",
                        sourceUrl = ""
                    ))
                    if (expressions.size >= maxItems) break
                }
            }
        }
        return expressions
    }

    private suspend fun saveItems(items: List<CrawledItem>, sourceName: String): Int {
        return withContext(Dispatchers.IO) {
            var saved = 0
            for (item in items) {
                val exists = checkExists(item.word, item.meaning)
                if (!exists) {
                    val entity = StudyItemEntity(
                        english = item.english,
                        korean = item.korean,
                        category = item.category,
                        word = item.word,
                        meaning = item.meaning,
                        example_sentence = item.exampleSentence,
                        is_saved = false,
                        learned_on = null,
                        reviewed_at = System.currentTimeMillis(),
                        created_at = System.currentTimeMillis(),
                        updated_at = System.currentTimeMillis()
                    )
                    repository.insert(entity)
                    saved++
                }
            }
            saved
        }
    }

    private suspend fun checkExists(word: String, meaning: String): Boolean {
        return withContext(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(context)
            db.studyDao().findByWordAndMeaning(word, meaning) != null
        }
    }

    data class CrawledItem(
        var english: String,
        var korean: String,
        var category: String,
        var word: String,
        var meaning: String,
        var exampleSentence: String,
        var source: String,
        var sourceUrl: String
    )
}