package com.autoswipe.helper.detection

import android.view.accessibility.AccessibilityNodeInfo
import com.autoswipe.helper.util.LogUtil

/** 无额外等待的广告状态判断；总上滑延迟由服务统一调度。 */
class AdDetector {

    private val nodeDetector = NodeDetector()
    private var lastDetectionMethod: DetectionMethod? = null
    private var debugCount = 0
    private var waitForReadyPromptToDisappear = false

    fun detect(rootNode: AccessibilityNodeInfo): ScreenState {
        debugCount++
        val analysis = nodeDetector.analyze(rootNode)
        if (debugCount % 20 == 0 && analysis.isInAd) {
            LogUtil.d("AdDetector: matchedTexts=${analysis.matchedTexts}")
        }

        if (waitForReadyPromptToDisappear) {
            if (analysis.hasReadyPrompt) return ScreenState.AdPlaying()
            waitForReadyPromptToDisappear = false
        }

        if (analysis.hasWaitingPrompt) {
            lastDetectionMethod = null
            return ScreenState.AdPlaying()
        }

        if (analysis.isAdFinished) {
            lastDetectionMethod = DetectionMethod.NODE_TEXT
            return ScreenState.AdFinished(DetectionMethod.NODE_TEXT)
        }

        lastDetectionMethod = null
        return if (analysis.isInAd) ScreenState.AdPlaying() else ScreenState.Normal
    }

    /** 延迟内及执行前的无状态复核。 */
    fun isAdReadyForSwipe(rootNode: AccessibilityNodeInfo): Boolean {
        return nodeDetector.analyze(rootNode).isAdFinished
    }

    fun getDebugInfo(rootNode: AccessibilityNodeInfo): Map<String, Any> {
        val analysis = nodeDetector.analyze(rootNode)
        return mapOf(
            "matchedTexts" to analysis.matchedTexts,
            "isInAd" to analysis.isInAd,
            "hasWaitingPrompt" to analysis.hasWaitingPrompt,
            "hasReadyPrompt" to analysis.hasReadyPrompt,
            "lastDetectionMethod" to (lastDetectionMethod?.name ?: "none"),
        )
    }

    fun reset() {
        waitForReadyPromptToDisappear = true
        lastDetectionMethod = null
    }
}
