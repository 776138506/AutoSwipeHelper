package com.autoswipe.helper.detection

/** 纯文本广告状态判断，同时覆盖竖屏与横屏提示。 */
data class AdTextAnalysis(
    val isInAd: Boolean,
    val isAdFinished: Boolean,
    val hasReadyPrompt: Boolean,
    val hasWaitingPrompt: Boolean,
    val matchedTexts: List<String>,
)

object AdTextMatcher {

    private val WHITESPACE = Regex("\\s+")

    private val READY_PROMPTS = setOf(
        "上滑继续观看短剧",
        "上滑继续看短剧",
        "上滑继续观看剧集",
        "上滑继续看剧集",
        "上滑继续观看下一集",
        "上滑观看下一集",
        "上滑继续观看",
        "向上滑动继续观看",
        "滑动继续观看短剧",
        "滑动继续观看剧集",
    )

    private val WAITING_PHRASES = listOf(
        "倒计时结束后即可滑动",
        "倒计时结束后可滑动",
        "广告结束后即可滑动",
        "广告结束后可滑动",
        "请等待广告结束",
    )

    private val COUNTDOWN_WAITING = Regex(
        "^\\d+(?:\\.\\d+)?(?:秒|s)(?:后|内).*(?:上滑|滑动|观看).*$",
        RegexOption.IGNORE_CASE,
    )

    fun normalize(text: CharSequence?): String {
        return text?.toString()?.replace(WHITESPACE, "")?.trim().orEmpty()
    }

    private fun normalizePrompt(text: String): String {
        return text.trimStart('↑', '⇧', '⌃', '︿', '∧', '^')
    }

    private fun isReadyPrompt(text: String): Boolean {
        val prompt = normalizePrompt(text)
        // 核心关键词兼容“短剧／剧集／下一集”等不同后缀及控件附加文字。
        val coreKeywords = listOf("上滑继续看", "上滑继续观看")
        return prompt.length <= 40 &&
            (coreKeywords.any(prompt::contains) || READY_PROMPTS.any(prompt::contains))
    }

    private fun isWaitingPrompt(text: String): Boolean {
        val prompt = normalizePrompt(text)
        if (prompt in READY_PROMPTS) return false
        if (WAITING_PHRASES.any(prompt::contains)) return true
        if (COUNTDOWN_WAITING.matches(prompt)) return true

        val hasCountdownPrefix = prompt.contains("秒后") || prompt.contains("s后", ignoreCase = true)
        return hasCountdownPrefix && (prompt.contains("上滑") || prompt.contains("滑动"))
    }

    private fun isAdIndicator(text: String): Boolean {
        if (text == "广告" || text == "推广" || text == "赞助") return true
        return text.length <= 12 &&
            (text.startsWith("广告|") || text.startsWith("广告｜") || text.endsWith("|广告"))
    }

    /** 判断文字是否属于需要校验位置的广告提示。 */
    fun isAdPrompt(text: CharSequence?): Boolean {
        val normalized = normalize(text)
        return isReadyPrompt(normalized) || isWaitingPrompt(normalized)
    }

    /** 竖屏提示应在下半屏，横屏提示应在右上半屏。 */
    fun isPromptPositionValid(isLandscape: Boolean, xRatio: Float, yRatio: Float): Boolean {
        return if (isLandscape) {
            xRatio >= 0.4f && yRatio <= 0.5f
        } else {
            yRatio >= 0.5f
        }
    }

    fun analyze(rawTexts: List<String>): AdTextAnalysis {
        val texts = rawTexts.map(::normalize).filter(String::isNotEmpty)
        val hasWaitingPrompt = texts.any(::isWaitingPrompt)
        val hasReadyPrompt = texts.any(::isReadyPrompt)
        val hasAdIndicator = texts.any(::isAdIndicator)
        val matchedTexts = texts.filter {
            isReadyPrompt(it) || isWaitingPrompt(it) || isAdIndicator(it)
        }.distinct()

        return AdTextAnalysis(
            isInAd = hasAdIndicator || hasReadyPrompt || hasWaitingPrompt,
            isAdFinished = hasReadyPrompt && !hasWaitingPrompt,
            hasReadyPrompt = hasReadyPrompt,
            hasWaitingPrompt = hasWaitingPrompt,
            matchedTexts = matchedTexts,
        )
    }
}
