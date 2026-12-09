package com.autoswipe.helper.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.autoswipe.helper.config.PreferencesManager
import com.autoswipe.helper.detection.AdDetector
import com.autoswipe.helper.detection.NodeDetector
import com.autoswipe.helper.detection.ScreenState
import com.autoswipe.helper.gesture.GestureController
import com.autoswipe.helper.util.LogUtil

/** 竖屏关键词识别 + 横屏广告标识连滑。 */
class AutoSwipeService : AccessibilityService() {

    private lateinit var adDetector: AdDetector
    private lateinit var gestureController: GestureController
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var landscapeAdController: LandscapeAdController

    private val mainHandler = Handler(Looper.getMainLooper())
    private val delayedSwipeRunnable = object : Runnable {
        override fun run() {
            val method = pendingSwipeMethod ?: return
            if (!isServiceEnabled || isUserPaused) {
                cancelDelayedSwipe()
                return
            }
            if (isCurrentAdStillReady("final")) performSwipeNow(method)
            else {
                LogUtil.d("Final review cancelled swipe")
                cancelDelayedSwipe()
            }
        }
    }
    private val pageReviewRunnable = object : Runnable {
        override fun run() {
            if (pendingSwipeMethod == null || !isServiceEnabled || isUserPaused) return
            if (!isCurrentAdStillReady("periodic")) {
                reviewMisses++
                if (reviewMisses >= MAX_REVIEW_MISSES) {
                    LogUtil.d("Periodic review cancelled swipe after $reviewMisses misses")
                    cancelDelayedSwipe()
                } else scheduleNextPageReview()
                return
            }
            reviewMisses = 0
            scheduleNextPageReview()
        }
    }

    private var pendingSwipeMethod: String? = null
    private var pendingSwipeExecuteAt = 0L
    private var reviewMisses = 0
    private var isServiceEnabled = false
    private var isUserPaused = false
    private var lastSwipeTime = 0L
    private var swipeCount = 0
    private var eventCount = 0
    private var adDetectedCount = 0

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferencesManager = PreferencesManager(this)
        adDetector = AdDetector()
        gestureController = GestureController(this, preferencesManager)
        landscapeAdController = LandscapeAdController(
            this,
            preferencesManager,
            NodeDetector(),
        ) { method -> performSwipeNow(method) }
        isUserPaused = preferencesManager.isPaused()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 50
        }
        serviceInfo = info
        isUserPaused = preferencesManager.isPaused()
        isServiceEnabled = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!isServiceEnabled || isUserPaused) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
        ) return

        val packageName = event.packageName?.toString() ?: return
        if (!preferencesManager.isTargetApp(packageName)) return

        // 横屏完全交给广告标识连滑模式，竖屏继续使用原关键词逻辑。
        val rootNode = rootInActiveWindow ?: return
        val landscapeHandled = try {
            landscapeAdController.onPage(rootNode)
        } catch (e: Exception) {
            LogUtil.e("Landscape page handling error", e)
            false
        } finally {
            rootNode.recycle()
        }
        if (landscapeHandled) return

        // 已存在的延迟任务只由复核取消。视频事件既不取消，也不重置计时。
        if (pendingSwipeMethod != null) return
        val now = System.currentTimeMillis()
        if (now - lastSwipeTime < preferencesManager.getMinSwipeInterval()) return
        checkAndScheduleSwipe()
    }

    private fun checkAndScheduleSwipe() {
        val rootNode = rootInActiveWindow ?: return
        try {
            val currentPackage = rootNode.packageName?.toString()
            if (currentPackage == null || !preferencesManager.isTargetApp(currentPackage)) {
                cancelDelayedSwipe()
                return
            }

            eventCount++
            when (val screenState = adDetector.detect(rootNode)) {
                is ScreenState.AdFinished -> scheduleDelayedSwipe(screenState.method.name)
                is ScreenState.AdPlaying, is ScreenState.Normal, is ScreenState.Unknown -> Unit
            }
        } catch (e: Exception) {
            cancelDelayedSwipe()
            LogUtil.e("checkAndScheduleSwipe error", e)
        } finally {
            rootNode.recycle()
        }
    }

    private fun isCurrentAdStillReady(source: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        return try {
            val currentPackage = rootNode.packageName?.toString()
            val ready = currentPackage != null &&
                preferencesManager.isTargetApp(currentPackage) &&
                adDetector.isAdReadyForSwipe(rootNode)
            if (!ready) {
                LogUtil.d("Review($source) not ready: package=$currentPackage, debug=${adDetector.getDebugInfo(rootNode)}")
            }
            ready
        } catch (e: Exception) {
            LogUtil.e("Failed to review page before swipe", e)
            false
        } finally {
            rootNode.recycle()
        }
    }

    private fun scheduleDelayedSwipe(method: String) {
        cancelDelayedSwipe()
        val delayMs = preferencesManager.getSwipeDelay()
        if (delayMs <= 0L) {
            if (isCurrentAdStillReady("immediate")) performSwipeNow(method)
            return
        }

        pendingSwipeMethod = method
        pendingSwipeExecuteAt = System.currentTimeMillis() + delayMs
        reviewMisses = 0
        mainHandler.postDelayed(delayedSwipeRunnable, delayMs)
        scheduleNextPageReview()
        LogUtil.d("Swipe scheduled in ${delayMs}ms")
    }

    private fun scheduleNextPageReview() {
        mainHandler.removeCallbacks(pageReviewRunnable)
        if (!preferencesManager.isPageReviewEnabled()) return
        val intervalMs = preferencesManager.getPageReviewIntervalMs()
        if (intervalMs <= 0L || pendingSwipeMethod == null) return

        val remainingMs = pendingSwipeExecuteAt - System.currentTimeMillis()
        if (remainingMs <= 0L) return
        mainHandler.postDelayed(pageReviewRunnable, minOf(intervalMs, remainingMs))
    }

    private fun cancelDelayedSwipe() {
        pendingSwipeMethod = null
        pendingSwipeExecuteAt = 0L
        reviewMisses = 0
        mainHandler.removeCallbacks(delayedSwipeRunnable)
        mainHandler.removeCallbacks(pageReviewRunnable)
    }

    private fun performSwipeNow(method: String) {
        cancelDelayedSwipe()
        adDetectedCount++
        lastSwipeTime = System.currentTimeMillis()
        gestureController.performSwipeUp { success ->
            if (success) {
                swipeCount++
                preferencesManager.incrementSwipeCount()
                LogUtil.d("Swipe #$swipeCount completed successfully (method: $method)")
                adDetector.reset()
            } else {
                LogUtil.w("Swipe #${swipeCount + 1} failed or cancelled (method: $method)")
            }
        }
    }

    fun pause() {
        isUserPaused = true
        preferencesManager.setPaused(true)
        cancelDelayedSwipe()
        landscapeAdController.stop()
    }

    fun resume() {
        isUserPaused = false
        preferencesManager.setPaused(false)
        cancelDelayedSwipe()
        landscapeAdController.stop()
        adDetector.reset()
    }

    fun isRunning(): Boolean = isServiceEnabled && !isUserPaused

    fun getSwipeCount(): Int = swipeCount

    fun manualSwipe(callback: ((Boolean) -> Unit)? = null) {
        gestureController.performSwipeUp { success ->
            if (success) swipeCount++
            callback?.invoke(success)
        }
    }

    override fun onInterrupt() {
        isServiceEnabled = false
        cancelDelayedSwipe()
        landscapeAdController.stop()
    }

    override fun onDestroy() {
        isServiceEnabled = false
        instance = null
        cancelDelayedSwipe()
        landscapeAdController.stop()
        super.onDestroy()
    }

    companion object {
        private const val MAX_REVIEW_MISSES = 2

        @Volatile
        var instance: AutoSwipeService? = null
            private set
    }
}
