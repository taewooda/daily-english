package com.dailyenglish.study.wallpaper

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.dailyenglish.study.data.DataRepository
import com.dailyenglish.study.data.StudyItemEntity
import com.dailyenglish.study.sync.ContentCrawler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max

class DailyEnglishWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine {
        return DailyEnglishEngine()
    }

    inner class DailyEnglishEngine : WallpaperService.Engine() {

        private var repository: DataRepository? = null
        private var currentItem: StudyItemEntity? = null
        private val handler = Handler(Looper.getMainLooper())
        private val rotationRunnable = Runnable { rotateItem() }
        private val paint = Paint().apply { isAntiAlias = true }
        private val textPaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
        private var surfaceWidth = 0
        private var surfaceHeight = 0
        private var visible = false
        private var isLoading = false
        private var lastTapTime = 0L
        private val coroutineJob = Job()
        private val coroutineScope = CoroutineScope(Dispatchers.IO + coroutineJob)

        private val ROTATION_INTERVAL_MS = 30 * 60 * 1000L // 30 minutes
        private val DOUBLE_TAP_TIMEOUT_MS = 300L

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            repository = DataRepository.getInstance(this@DailyEnglishWallpaperService)
            loadRandomItem()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                loadRandomItem()
                scheduleRotation()
            } else {
                handler.removeCallbacks(rotationRunnable)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            handler.removeCallbacks(rotationRunnable)
            coroutineJob.cancel()
            visible = false
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            if (event.action == MotionEvent.ACTION_DOWN) {
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastTapTime < DOUBLE_TAP_TIMEOUT_MS) {
                    openApp()
                } else {
                    rotateItem()
                }
                lastTapTime = currentTime
            }
        }

        private fun loadRandomItem() {
            coroutineScope.launch {
                val item = repository?.getRandomItem()
                if (item == null && !isLoading) {
                    // Database is empty, trigger initial crawl
                    isLoading = true
                    mainHandler { drawFrame() }
                    val crawler = ContentCrawler(this@DailyEnglishWallpaperService)
                    val saved = crawler.crawlAndSave()
                    isLoading = false
                    val newItem = repository?.getRandomItem()
                    currentItem = newItem
                } else {
                    currentItem = item
                }
                mainHandler { drawFrame() }
            }
        }

        private fun rotateItem() {
            loadRandomItem()
            scheduleRotation()
        }

        private fun scheduleRotation() {
            handler.removeCallbacks(rotationRunnable)
            handler.postDelayed(rotationRunnable, ROTATION_INTERVAL_MS)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas()
            canvas?.let {
                drawBackground(it)
                drawContent(it)
                holder.unlockCanvasAndPost(it)
            }
        }

        private fun drawBackground(canvas: Canvas) {
            // Gradient background similar to Cashwalk style
            val rect = Rect(0, 0, surfaceWidth, surfaceHeight)
            paint.shader = android.graphics.LinearGradient(
                0f, 0f, 0f, surfaceHeight.toFloat(),
                intArrayOf(
                    Color.parseColor("#1a1a2e"),
                    Color.parseColor("#16213e"),
                    Color.parseColor("#0f0f23")
                ),
                null,
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawRect(rect, paint)
            paint.shader = null

            // Subtle pattern overlay
            drawPattern(canvas)
        }

        private fun drawPattern(canvas: Canvas) {
            paint.color = Color.WHITE
            paint.alpha = 15
            paint.style = Paint.Style.FILL
            val spacing = max(surfaceWidth, surfaceHeight) / 20
            for (x in 0..surfaceWidth step spacing) {
                for (y in 0..surfaceHeight step spacing) {
                    canvas.drawCircle(x.toFloat(), y.toFloat(), 2f, paint)
                }
            }
            paint.alpha = 255
        }

        private fun drawContent(canvas: Canvas) {
            // Check if we're on lock screen - KeyguardManager confirms secure lock screen
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            val isLockScreen = keyguardManager.isKeyguardLocked || keyguardManager.isDeviceSecure

            // Only draw content if visible OR on lock screen (for lock screen display)
            if (!visible && !isLockScreen) {
                return
            }

            if (isLoading) {
                drawLoadingState(canvas)
                return
            }
            currentItem?.let { item ->
                val centerX = surfaceWidth / 2f
                val centerY = surfaceHeight / 2f

                // Word - large, prominent
                textPaint.textSize = (surfaceWidth * 0.12f).coerceAtMost(120f).coerceAtLeast(48f)
                textPaint.typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
                textPaint.color = Color.WHITE
                textPaint.setShadowLayer(4f, 0f, 0f, Color.BLACK)
                canvas.drawText(item.word, centerX, centerY - surfaceHeight * 0.15f, textPaint)
                textPaint.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)

                // Meaning
                textPaint.textSize = (surfaceWidth * 0.05f).coerceAtMost(36f).coerceAtLeast(18f)
                textPaint.color = Color.parseColor("#b0c4de")
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val meaning = item.meaning ?: ""
                canvas.drawText(meaning, centerX, centerY + surfaceHeight * 0.02f, textPaint)

                // Example sentence
                textPaint.textSize = (surfaceWidth * 0.04f).coerceAtMost(28f).coerceAtLeast(16f)
                textPaint.color = Color.parseColor("#87ceeb")
                val sentence = item.example_sentence ?: ""
                drawWrappedText(canvas, sentence, centerX, centerY + surfaceHeight * 0.12f, surfaceWidth * 0.85f)

                // Hint text at bottom
                textPaint.textSize = (surfaceWidth * 0.03f).coerceAtMost(20f).coerceAtLeast(12f)
                textPaint.color = Color.parseColor("#666666")
                canvas.drawText("탭: 다음 문장  ·  두 번 탭하여 앱 열기", centerX, surfaceHeight * 0.92f, textPaint)

                // Date badge
                drawDateBadge(canvas)
            } ?: run {
                // Empty state - no data available
                textPaint.textSize = 48f
                textPaint.color = Color.WHITE
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("데이터가 없습니다", surfaceWidth / 2f, surfaceHeight / 2f - 40f, textPaint)
                textPaint.textSize = 28f
                textPaint.color = Color.parseColor("#87ceeb")
                canvas.drawText("앱을 열어서 새로고침하세요", surfaceWidth / 2f, surfaceHeight / 2f + 20f, textPaint)
            }
        }

        private fun drawLoadingState(canvas: Canvas) {
            textPaint.textSize = 48f
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("데이터 불러오는 중...", surfaceWidth / 2f, surfaceHeight / 2f - 40f, textPaint)
            textPaint.textSize = 28f
            textPaint.color = Color.parseColor("#87ceeb")
            canvas.drawText("잠시만 기다려 주세요", surfaceWidth / 2f, surfaceHeight / 2f + 20f, textPaint)
        }

        private fun drawWrappedText(canvas: Canvas, text: String, x: Float, y: Float, maxWidth: Float) {
            val words = text.split(" ")
            var line = ""
            var currentY = y
            val lineHeight = textPaint.textSize * 1.4f

            for (word in words) {
                val testLine = if (line.isEmpty()) word else "$line $word"
                val bounds = Rect()
                textPaint.getTextBounds(testLine, 0, testLine.length, bounds)
                if (bounds.width() > maxWidth && line.isNotEmpty()) {
                    canvas.drawText(line, x, currentY, textPaint)
                    line = word
                    currentY += lineHeight
                } else {
                    line = testLine
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line, x, currentY, textPaint)
            }
        }

        private fun drawDateBadge(canvas: Canvas) {
            val dateText = android.text.format.DateFormat.format("MM월 dd일 E", System.currentTimeMillis()).toString()
            textPaint.textSize = (surfaceWidth * 0.025f).coerceAtMost(18f).coerceAtLeast(10f)
            textPaint.color = Color.parseColor("#888888")
            textPaint.textAlign = Paint.Align.LEFT
            val padding = surfaceWidth * 0.04f
            canvas.drawText(dateText, padding, surfaceHeight - padding, textPaint)
            textPaint.textAlign = Paint.Align.CENTER
        }

        private fun openApp() {
            val intent = android.content.Intent(this@DailyEnglishWallpaperService, com.dailyenglish.study.MainActivity::class.java)
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            this@DailyEnglishWallpaperService.startActivity(intent)
        }

        private fun mainHandler(action: () -> Unit) {
            Handler(Looper.getMainLooper()).post(action)
        }
    }
}