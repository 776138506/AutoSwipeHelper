package com.autoswipe.helper.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceHealthEvaluatorTest {

    @Test
    fun `permission is required when accessibility is disabled`() {
        assertEquals(
            ServiceHealth.PERMISSION_REQUIRED,
            ServiceHealthEvaluator.evaluate(false, false, false),
        )
    }

    @Test
    fun `paused state takes priority over disconnected service`() {
        assertEquals(
            ServiceHealth.PAUSED,
            ServiceHealthEvaluator.evaluate(true, true, false),
        )
    }

    @Test
    fun `enabled but disconnected service requires recovery`() {
        assertEquals(
            ServiceHealth.RECOVERY_REQUIRED,
            ServiceHealthEvaluator.evaluate(true, false, false),
        )
    }

    @Test
    fun `enabled connected and unpaused service is running`() {
        assertEquals(
            ServiceHealth.RUNNING,
            ServiceHealthEvaluator.evaluate(true, false, true),
        )
    }
}
