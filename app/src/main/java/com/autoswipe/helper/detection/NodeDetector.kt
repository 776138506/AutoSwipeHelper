package com.autoswipe.helper.detection

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/** 收集窗口文字，并提供横屏广告标识检测。 */
class NodeDetector {

    fun analyze(rootNode: AccessibilityNodeInfo): AdTextAnalysis {
        val rootBounds = Rect()
        rootNode.getBoundsInScreen(rootBounds)
        val texts = mutableListOf<String>()
        collectTextsRecursive(rootNode, rootBounds, texts)
        return AdTextMatcher.analyze(texts)
    }

    fun detectAdFinished(rootNode: AccessibilityNodeInfo): Boolean = analyze(rootNode).isAdFinished

    fun isInAd(rootNode: AccessibilityNodeInfo): Boolean = analyze(rootNode).isInAd

    fun getMatchedTexts(rootNode: AccessibilityNodeInfo): List<String> = analyze(rootNode).matchedTexts

    /** 横屏只要求顶部右侧存在明确的“广告”标识，不依赖倒计时或结束文案。 */
    fun hasLandscapeAdIndicator(rootNode: AccessibilityNodeInfo): Boolean {
        val rootBounds = Rect()
        rootNode.getBoundsInScreen(rootBounds)
        if (rootBounds.isEmpty || rootBounds.width() <= rootBounds.height()) return false
        return hasLandscapeAdIndicatorRecursive(rootNode, rootBounds)
    }

    private fun hasLandscapeAdIndicatorRecursive(
        node: AccessibilityNodeInfo,
        rootBounds: Rect,
    ): Boolean {
        val candidates = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
        for (candidate in candidates) {
            val text = AdTextMatcher.normalize(candidate)
            if (text == "广告" && isTopRight(node, rootBounds)) return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                if (hasLandscapeAdIndicatorRecursive(child, rootBounds)) return true
            } finally {
                child.recycle()
            }
        }
        return false
    }

    private fun isTopRight(node: AccessibilityNodeInfo, rootBounds: Rect): Boolean {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.isEmpty) return false
        val x = (bounds.centerX() - rootBounds.left).toFloat() / rootBounds.width()
        val y = (bounds.centerY() - rootBounds.top).toFloat() / rootBounds.height()
        return x >= 0.65f && y <= 0.35f
    }

    private fun collectTextsRecursive(
        node: AccessibilityNodeInfo,
        rootBounds: Rect,
        results: MutableList<String>,
    ) {
        if (node.isVisibleToUser) {
            val text = node.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) addText(node, rootBounds, text, results)
        }

        val contentDesc = node.contentDescription?.toString()?.trim()
        if (!contentDesc.isNullOrEmpty()) addText(node, rootBounds, contentDesc, results)

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                collectTextsRecursive(child, rootBounds, results)
            } finally {
                child.recycle()
            }
        }
    }

    private fun addText(
        node: AccessibilityNodeInfo,
        rootBounds: Rect,
        text: String,
        results: MutableList<String>,
    ) {
        if (!AdTextMatcher.isAdPrompt(text)) {
            results.add(text)
            return
        }

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.isEmpty || rootBounds.isEmpty) {
            results.add(text)
            return
        }

        val xRatio = (bounds.centerX() - rootBounds.left).toFloat() / rootBounds.width()
        val yRatio = (bounds.centerY() - rootBounds.top).toFloat() / rootBounds.height()
        val isLandscape = rootBounds.width() > rootBounds.height()
        if (AdTextMatcher.isPromptPositionValid(isLandscape, xRatio, yRatio)) {
            results.add(text)
        }
    }
}
