package com.autoswipe.helper.accessibility

/** 无障碍服务与手势配置。文本广告判断见 AdTextMatcher。 */
object AccessibilityConfig {

    val TARGET_PACKAGES = setOf(
        "com.redfruit.drama",          // 红果短剧旧包名
        "com.phoenix.read",            // 红果免费短剧
        "com.ss.android.ugc.aweme",    // 抖音
        "com.kuaishou.nebula",         // 快手
    )

    const val EVENT_DEBOUNCE_MS = 300L
    const val DEFAULT_SWIPE_INTERVAL_MS = 1000L
    const val DEFAULT_SWIPE_DELAY_MS = 500L
    const val DEFAULT_SWIPE_DURATION_MS = 300L
}
