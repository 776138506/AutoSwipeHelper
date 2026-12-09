package com.autoswipe.helper.detection

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdTextMatcherTest {

    @Test
    fun `normal drama page never counts as finished ad`() {
        val result = AdTextMatcher.analyze(listOf("短剧", "播放中", "继续观看", "第12集", "上滑查看详情"))
        assertFalse(result.isAdFinished)
        assertFalse(result.hasReadyPrompt)
    }

    @Test
    fun `portrait countdown page from screenshot must wait`() {
        val result = AdTextMatcher.analyze(listOf("广告", "倒计时结束后即可滑动", "2秒后可继续上滑观看短剧"))
        assertTrue(result.hasWaitingPrompt)
        assertFalse(result.isAdFinished)
    }

    @Test
    fun `landscape countdown page from screenshot must wait`() {
        val result = AdTextMatcher.analyze(listOf("广告", "倒计时结束后即可滑动", "2s 后可继续上滑观看"))
        assertTrue(result.hasWaitingPrompt)
        assertFalse(result.isAdFinished)
    }

    @Test
    fun `dynamic countdown values must wait`() {
        val prompts = listOf(
            "1s后可继续上滑观看",
            "2S 后可继续上滑观看",
            "5s后可继续上滑观看",
            "10s 后可继续上滑观看",
            "15秒后可继续上滑观看短剧",
        )
        prompts.forEach { prompt ->
            val result = AdTextMatcher.analyze(listOf("广告", prompt))
            assertTrue(prompt, result.hasWaitingPrompt)
            assertFalse(prompt, result.isAdFinished)
        }
    }

    @Test
    fun `waiting prompt overrides ready prompt`() {
        val result = AdTextMatcher.analyze(listOf("广告", "上滑继续观看短剧", "2秒后可继续上滑观看短剧"))
        assertTrue(result.hasReadyPrompt)
        assertTrue(result.hasWaitingPrompt)
        assertFalse(result.isAdFinished)
    }

    @Test
    fun `portrait ready page from screenshot can swipe`() {
        assertTrue(AdTextMatcher.analyze(listOf("广告", "上滑继续观看短剧")).isAdFinished)
    }

    @Test
    fun `landscape ready page from screenshot can swipe`() {
        val result = AdTextMatcher.analyze(listOf("广告", "︿ 上滑继续观看剧集"))
        assertTrue(result.isAdFinished)
    }

    @Test
    fun `ready prompt with accessibility decoration is tolerated`() {
        val result = AdTextMatcher.analyze(listOf("按钮", "︿ 上滑继续观看剧集，按钮"))
        assertTrue(result.isAdFinished)
    }

    @Test
    fun `portrait ready prompt with trailing arrow can swipe`() {
        val result = AdTextMatcher.analyze(listOf("直播中", "上滑继续看短剧 ⇧"))
        assertTrue(result.isAdFinished)
    }

    @Test
    fun `core ready keyword supports different suffixes`() {
        listOf("上滑继续看", "上滑继续看下一集", "上滑继续看精彩短剧", "上滑继续观看更多内容").forEach { prompt ->
            assertTrue(prompt, AdTextMatcher.analyze(listOf(prompt)).isAdFinished)
        }
    }

    @Test
    fun `landscape prompt belongs to top right area`() {
        assertTrue(AdTextMatcher.isPromptPositionValid(true, 0.75f, 0.10f))
        assertFalse(AdTextMatcher.isPromptPositionValid(true, 0.50f, 0.90f))
        assertFalse(AdTextMatcher.isPromptPositionValid(true, 0.10f, 0.10f))
    }

    @Test
    fun `portrait prompt belongs to bottom area`() {
        assertTrue(AdTextMatcher.isPromptPositionValid(false, 0.50f, 0.90f))
        assertFalse(AdTextMatcher.isPromptPositionValid(false, 0.75f, 0.10f))
    }

    @Test
    fun `generic words and zero countdown do not trigger`() {
        val result = AdTextMatcher.analyze(listOf("广告", "0秒", "上滑", "滑动", "下一集"))
        assertFalse(result.isAdFinished)
    }
}
