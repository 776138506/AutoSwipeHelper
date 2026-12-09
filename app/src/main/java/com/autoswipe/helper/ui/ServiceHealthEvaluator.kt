package com.autoswipe.helper.ui

enum class ServiceHealth {
    PERMISSION_REQUIRED,
    PAUSED,
    RECOVERY_REQUIRED,
    RUNNING,
}

object ServiceHealthEvaluator {
    fun evaluate(
        accessibilityEnabled: Boolean,
        paused: Boolean,
        serviceConnected: Boolean,
    ): ServiceHealth {
        return when {
            !accessibilityEnabled -> ServiceHealth.PERMISSION_REQUIRED
            paused -> ServiceHealth.PAUSED
            !serviceConnected -> ServiceHealth.RECOVERY_REQUIRED
            else -> ServiceHealth.RUNNING
        }
    }
}
