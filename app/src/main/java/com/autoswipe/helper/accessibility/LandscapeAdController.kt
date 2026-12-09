package com.autoswipe.helper.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import com.autoswipe.helper.config.PreferencesManager
import com.autoswipe.helper.detection.NodeDetector
import com.autoswipe.helper.util.LogUtil

/** 横屏专用：广告标识存在时间隔上滑，标识消失后停止。 */
class LandscapeAdController(
    private val service: AccessibilityService,
    private val prefs: PreferencesManager,
    private val nodeDetector: NodeDetector,
    private val onSwipe: (String) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var sessionActive = false
    private var attempts = 0
    private var missingCount = 0
    private var sessionStartedAt = 0L

    private val swipeRunnable = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            if (!prefs.isLandscapeRepeatEnabled()) {
                stop()
                return
            }

            val rootNode = service.rootInActiveWindow
            if (rootNode == null) {
                handleAdMissing()
                return
            }

            try {
                val packageName = rootNode.packageName?.toString()
                if (packageName == null || !prefs.isTargetApp(packageName) || !isLandscape(rootNode)) {
                    stop()
                    return
                }

                if (!nodeDetector.hasLandscapeAdIndicator(rootNode)) {
                    handleAdMissing()
                    return
                }

                missingCount = 0
                val now = System.currentTimeMillis()
                val timedOut = now - sessionStartedAt >= prefs.getLandscapeSessionTimeoutMs()
                val exhausted = attempts >= prefs.getLandscapeMaxAttempts()
                if (timedOut || exhausted) {
                    LogUtil.d("Landscape session stopped: attempts=$attempts, timedOut=$timedOut")
                    stop()
                    return
                }

                attempts++
                LogUtil.d("Landscape swipe attempt=$attempts")
                onSwipe(METHOD)
                scheduleNext(prefs.getLandscapeRepeatIntervalMs())
            } catch (e: Exception) {
                LogUtil.e("Landscape session error", e)
                stop()
            } finally {
                rootNode.recycle()
            }
        }
    }

    /** 返回 true 表示横屏页面已交给专用模式，竖屏返回 false。 */
    fun onPage(rootNode: AccessibilityNodeInfo): Boolean {
        if (!isLandscape(rootNode)) return false
        if (!prefs.isLandscapeRepeatEnabled()) {
            stop()
            return true
        }
        if (sessionActive) return true

        if (nodeDetector.hasLandscapeAdIndicator(rootNode)) {
            sessionActive = true
            attempts = 0
            missingCount = 0
            sessionStartedAt = System.currentTimeMillis()
            LogUtil.d("Landscape ad session started")
            scheduleNext(prefs.getSwipeDelay())
        }
        return true
    }

    private fun handleAdMissing() {
        missingCount++
        if (missingCount >= MISSING_CONFIRMATIONS) {
            LogUtil.d("Landscape ad disappeared; session stopped")
            stop()
        } else {
            scheduleNext(prefs.getLandscapeRepeatIntervalMs())
        }
    }

    private fun scheduleNext(delayMs: Long) {
        handler.removeCallbacks(swipeRunnable)
        if (sessionActive) handler.postDelayed(swipeRunnable, delayMs.coerceAtLeast(0L))
    }

    fun stop() {
        sessionActive = false
        attempts = 0
        missingCount = 0
        sessionStartedAt = 0L
        handler.removeCallbacks(swipeRunnable)
    }

    private fun isLandscape(rootNode: AccessibilityNodeInfo): Boolean {
        val bounds = Rect()
        rootNode.getBoundsInScreen(bounds)
        return !bounds.isEmpty && bounds.width() > bounds.height()
    }

    companion object {
        private const val MISSING_CONFIRMATIONS = 2
        const val METHOD = "LANDSCAPE_AD_MARKER"
    }
}
