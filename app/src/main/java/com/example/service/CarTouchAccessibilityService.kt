package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.CarCastStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * AccessibilityService enabling two-way touch control from the Toyota Yaris Cross Android Auto
 * touchscreen to apps running on Samsung S24 Ultra during full-screen mirroring, plus targeted
 * VietMap Live HUD bubble reading (strictly limited to packages containing "vietmap").
 */
class CarTouchAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var pendingScrollDx = 0f
    private var pendingScrollDy = 0f
    private var lastCarWidth = 1280
    private var lastCarHeight = 720
    private var lastVietMapReadMs = 0L

    private val flushScrollRunnable = Runnable {
        flushAccumulatedScroll()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()?.lowercase(Locale.ROOT) ?: return
        if (!pkg.contains("vietmap")) return

        val now = System.currentTimeMillis()
        if (now - lastVietMapReadMs < 400L) return
        lastVietMapReadMs = now

        val sourceNode = event.source ?: rootInActiveWindow ?: return
        val tokens = mutableListOf<String>()
        collectNodeTexts(sourceNode, tokens, maxDepth = 6)

        val cleaned = tokens.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleaned.isEmpty()) return

        val combined = cleaned.joinToString(" · ")
        val parsed = VietMapNotificationParser.parse(
            title = cleaned.firstOrNull().orEmpty(),
            body = cleaned.drop(1).take(3).joinToString(" · "),
            combined = combined,
            tokens = cleaned
        )
        // Publish if we extracted meaningful speed/alert telemetry from VietMap Live's bubble or window
        if (parsed.speedLimitKmh != null || parsed.currentSpeedKmh != null || parsed.alertText != null) {
            CarCastStateHolder.updateVietMapHud(parsed)
        }
    }

    private fun collectNodeTexts(node: AccessibilityNodeInfo?, out: MutableList<String>, maxDepth: Int) {
        if (node == null || maxDepth <= 0 || out.size >= 24) return
        node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        val count = node.childCount
        for (i in 0 until count) {
            collectNodeTexts(node.getChild(i), out, maxDepth - 1)
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacks(flushScrollRunnable)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        mainHandler.removeCallbacks(flushScrollRunnable)
        instance = null
        _isRunning.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(flushScrollRunnable)
        instance = null
        _isRunning.value = false
        super.onDestroy()
    }

    private fun getLivePhoneDisplaySize(): Pair<Float, Float> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            Pair(bounds.width().coerceAtLeast(1).toFloat(), bounds.height().coerceAtLeast(1).toFloat())
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            Pair(metrics.widthPixels.coerceAtLeast(1).toFloat(), metrics.heightPixels.coerceAtLeast(1).toFloat())
        }
    }

    /**
     * Maps a touch coordinate on the car display surface (carW x carH) into the exact pixel
     * coordinate on the phone display, accounting for VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR centering
     * (letterboxing in landscape or pillarboxing in portrait).
     */
    private fun mapCarToPhone(
        carX: Float,
        carY: Float,
        carW: Int,
        carH: Int
    ): Pair<Float, Float>? {
        val cw = carW.coerceAtLeast(1).toFloat()
        val ch = carH.coerceAtLeast(1).toFloat()
        val (phoneW, phoneH) = getLivePhoneDisplaySize()

        val scale = min(cw / phoneW, ch / phoneH)
        val renderedW = phoneW * scale
        val renderedH = phoneH * scale
        val offsetX = (cw - renderedW) / 2f
        val offsetY = (ch - renderedH) / 2f

        val margin = 24f
        if (carX < offsetX - margin || carX > offsetX + renderedW + margin ||
            carY < offsetY - margin || carY > offsetY + renderedH + margin
        ) {
            return null
        }

        val normX = ((carX - offsetX) / renderedW).coerceIn(0.005f, 0.995f)
        val normY = ((carY - offsetY) / renderedH).coerceIn(0.005f, 0.995f)
        return Pair(normX * phoneW, normY * phoneH)
    }

    private fun dispatchTapInternal(carX: Float, carY: Float, carW: Int, carH: Int) {
        val (px, py) = mapCarToPhone(carX, carY, carW, carH) ?: return
        val path = Path().apply {
            moveTo(px, py)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 55L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun enqueueScrollInternal(dx: Float, dy: Float, carW: Int, carH: Int) {
        pendingScrollDx += dx
        pendingScrollDy += dy
        lastCarWidth = carW.coerceAtLeast(1)
        lastCarHeight = carH.coerceAtLeast(1)

        mainHandler.removeCallbacks(flushScrollRunnable)
        if (hypot(pendingScrollDx.toDouble(), pendingScrollDy.toDouble()) >= 140.0) {
            flushAccumulatedScroll()
        } else {
            mainHandler.postDelayed(flushScrollRunnable, 130L)
        }
    }

    private fun dispatchFlingInternal(velocityX: Float, velocityY: Float, carW: Int, carH: Int) {
        mainHandler.removeCallbacks(flushScrollRunnable)
        pendingScrollDx = 0f
        pendingScrollDy = 0f

        val (phoneW, phoneH) = getLivePhoneDisplaySize()
        val cx = phoneW * 0.5f
        val cy = phoneH * 0.5f

        // Translate fling velocity into a decisive swipe on the phone screen
        val swipeDx = (velocityX * 0.14f).coerceIn(-phoneW * 0.38f, phoneW * 0.38f)
        val swipeDy = (velocityY * 0.14f).coerceIn(-phoneH * 0.38f, phoneH * 0.38f)
        if (abs(swipeDx) < 25f && abs(swipeDy) < 25f) return

        val startX = (cx - swipeDx * 0.5f).coerceIn(20f, phoneW - 20f)
        val startY = (cy - swipeDy * 0.5f).coerceIn(20f, phoneH - 20f)
        val endX = (cx + swipeDx * 0.5f).coerceIn(20f, phoneW - 20f)
        val endY = (cy + swipeDy * 0.5f).coerceIn(20f, phoneH - 20f)

        dispatchSwipePath(startX, startY, endX, endY, durationMs = 160L)
    }

    private fun flushAccumulatedScroll() {
        val dx = pendingScrollDx
        val dy = pendingScrollDy
        pendingScrollDx = 0f
        pendingScrollDy = 0f

        if (abs(dx) < 8f && abs(dy) < 8f) return

        val (phoneW, phoneH) = getLivePhoneDisplaySize()
        val scale = min(lastCarWidth.toFloat() / phoneW, lastCarHeight.toFloat() / phoneH)
            .coerceAtLeast(0.15f)

        // Android Auto's onScroll distanceX/Y is positive when scrolling down/right (content moves up/left),
        // so finger drag goes in the opposite direction (-dx, -dy).
        val phoneDx = (-dx / scale).coerceIn(-phoneW * 0.42f, phoneW * 0.42f)
        val phoneDy = (-dy / scale).coerceIn(-phoneH * 0.42f, phoneH * 0.42f)

        val cx = phoneW * 0.5f
        val cy = phoneH * 0.5f
        val startX = (cx - phoneDx * 0.5f).coerceIn(20f, phoneW - 20f)
        val startY = (cy - phoneDy * 0.5f).coerceIn(20f, phoneH - 20f)
        val endX = (cx + phoneDx * 0.5f).coerceIn(20f, phoneW - 20f)
        val endY = (cy + phoneDy * 0.5f).coerceIn(20f, phoneH - 20f)

        dispatchSwipePath(startX, startY, endX, endY, durationMs = 210L)
    }

    private fun dispatchSwipePath(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ) {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        private var instance: CarTouchAccessibilityService? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun isEnabled(): Boolean = instance != null

        fun performCarTap(carX: Float, carY: Float, carW: Int, carH: Int): Boolean {
            val svc = instance ?: return false
            svc.mainHandler.post {
                svc.dispatchTapInternal(carX, carY, carW, carH)
            }
            return true
        }

        fun enqueueCarScroll(dx: Float, dy: Float, carW: Int, carH: Int): Boolean {
            val svc = instance ?: return false
            svc.mainHandler.post {
                svc.enqueueScrollInternal(dx, dy, carW, carH)
            }
            return true
        }

        fun enqueueCarFling(velocityX: Float, velocityY: Float, carW: Int, carH: Int): Boolean {
            val svc = instance ?: return false
            svc.mainHandler.post {
                svc.dispatchFlingInternal(velocityX, velocityY, carW, carH)
            }
            return true
        }

        fun performBack(): Boolean {
            val svc = instance ?: return false
            svc.mainHandler.post {
                svc.performGlobalAction(GLOBAL_ACTION_BACK)
            }
            return true
        }

        fun performHome(): Boolean {
            val svc = instance ?: return false
            svc.mainHandler.post {
                svc.performGlobalAction(GLOBAL_ACTION_HOME)
            }
            return true
        }
    }
}
