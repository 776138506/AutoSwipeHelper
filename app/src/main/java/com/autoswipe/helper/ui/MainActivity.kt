package com.autoswipe.helper.ui

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.autoswipe.helper.App
import com.autoswipe.helper.R
import com.autoswipe.helper.accessibility.AutoSwipeService
import com.autoswipe.helper.config.AppConfig
import com.autoswipe.helper.config.PreferencesManager
import com.autoswipe.helper.databinding.ActivityMainBinding
import com.autoswipe.helper.permission.PermissionHelper
import com.google.android.material.chip.Chip

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var permissionHelper: PermissionHelper
    private lateinit var preferencesManager: PreferencesManager

    private val healthHandler = Handler(Looper.getMainLooper())
    private val healthRunnable = object : Runnable {
        override fun run() {
            refreshPermissionStatus()
            refreshServiceStatus()
            healthHandler.postDelayed(this, HEALTH_CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        permissionHelper = PermissionHelper(this)
        preferencesManager = PreferencesManager(this)

        binding.itemOverlay.visibility = View.GONE
        binding.chipNotification.text = "去设置"
        binding.chipNotification.setChipIconResource(android.R.drawable.ic_menu_more)
        setupClickListeners()

        if (intent.getBooleanExtra(App.EXTRA_RECOVERED_FROM_CRASH, false)) {
            intent.removeExtra(App.EXTRA_RECOVERED_FROM_CRASH)
            Toast.makeText(this, "应用已重启，正在检查服务状态", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val accessibilityOn = permissionHelper.isAccessibilityServiceEnabled()
        val paused = preferencesManager.isPaused()
        if (accessibilityOn && AutoSwipeService.instance != null) {
            if (paused) AutoSwipeService.instance?.pause() else AutoSwipeService.instance?.resume()
        }
        refreshPermissionStatus()
        refreshServiceStatus()
        healthHandler.removeCallbacks(healthRunnable)
        healthHandler.postDelayed(healthRunnable, HEALTH_CHECK_INTERVAL_MS)
    }

    override fun onPause() {
        healthHandler.removeCallbacks(healthRunnable)
        super.onPause()
    }

    private fun setupClickListeners() {
        binding.btnToggleService.setOnClickListener { openAccessibilityForRecovery() }
        binding.itemAccessibility.setOnClickListener { openAccessibilityForRecovery() }
        binding.chipAccessibility.setOnClickListener { openAccessibilityForRecovery() }
        binding.itemNotification.setOnClickListener { permissionHelper.openAppSettings() }
        binding.chipNotification.setOnClickListener { permissionHelper.openAppSettings() }
        binding.itemBattery.setOnClickListener { permissionHelper.requestIgnoreBatteryOptimizations() }
        binding.chipBattery.setOnClickListener { permissionHelper.requestIgnoreBatteryOptimizations() }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnStartService.setOnClickListener {
            if (!permissionHelper.isAccessibilityServiceEnabled()) {
                Toast.makeText(this, "请先开启无障碍服务", Toast.LENGTH_SHORT).show()
                permissionHelper.openAccessibilitySettings()
                return@setOnClickListener
            }
            if (currentHealth() == ServiceHealth.RECOVERY_REQUIRED) {
                openAccessibilityForRecovery()
                return@setOnClickListener
            }

            val shouldPause = !preferencesManager.isPaused()
            preferencesManager.setPaused(shouldPause)
            if (shouldPause) {
                AutoSwipeService.instance?.pause()
                Toast.makeText(this, "自动上滑已关闭", Toast.LENGTH_SHORT).show()
            } else {
                AutoSwipeService.instance?.resume()
                Toast.makeText(this, "自动上滑已开启", Toast.LENGTH_SHORT).show()
            }
            refreshServiceStatus()
        }
    }

    private fun openAccessibilityForRecovery() {
        val message = if (currentHealth() == ServiceHealth.RECOVERY_REQUIRED) {
            "请关闭再开启「${AppConfig.APP_NAME}」，完成服务恢复"
        } else {
            "请找到「${AppConfig.APP_NAME}」并开启"
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        permissionHelper.openAccessibilitySettings()
    }

    private fun refreshPermissionStatus() {
        updateChipStatus(binding.chipAccessibility, permissionHelper.isAccessibilityServiceEnabled())
        updateChipStatus(binding.chipBattery, permissionHelper.isIgnoringBatteryOptimizations())
        binding.chipNotification.text = "去设置"
    }

    private fun updateChipStatus(chip: Chip, granted: Boolean) {
        if (granted) {
            chip.text = getString(R.string.permission_granted)
            chip.setChipIconResource(android.R.drawable.presence_online)
            chip.chipBackgroundColor = ContextCompat.getColorStateList(this, R.color.status_running)
        } else {
            chip.text = getString(R.string.permission_not_granted)
            chip.setChipIconResource(android.R.drawable.presence_offline)
            chip.chipBackgroundColor = ContextCompat.getColorStateList(this, R.color.status_paused)
        }
    }

    private fun currentHealth(): ServiceHealth {
        return ServiceHealthEvaluator.evaluate(
            accessibilityEnabled = permissionHelper.isAccessibilityServiceEnabled(),
            paused = preferencesManager.isPaused(),
            serviceConnected = AutoSwipeService.instance?.isRunning() == true,
        )
    }

    private fun refreshServiceStatus() {
        val statusIndicator = binding.statusIndicator.background as? GradientDrawable
        when (currentHealth()) {
            ServiceHealth.PERMISSION_REQUIRED -> {
                binding.tvServiceStatus.text = getString(R.string.service_stopped)
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_stopped))
                binding.btnToggleService.text = getString(R.string.open_accessibility)
                binding.btnStartService.text = "先开启无障碍"
            }
            ServiceHealth.PAUSED -> {
                binding.tvServiceStatus.text = getString(R.string.service_paused)
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_paused))
                binding.btnToggleService.text = "无障碍设置"
                binding.btnStartService.text = "开启自动上滑"
            }
            ServiceHealth.RECOVERY_REQUIRED -> {
                binding.tvServiceStatus.text = "服务异常，点击恢复"
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_stopped))
                binding.btnToggleService.text = "恢复服务"
                binding.btnStartService.text = "恢复服务"
            }
            ServiceHealth.RUNNING -> {
                binding.tvServiceStatus.text = getString(R.string.service_running)
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_running))
                binding.btnToggleService.text = "无障碍设置"
                binding.btnStartService.text = "关闭自动上滑"
            }
        }

        val count = preferencesManager.getTotalSwipeCount()
        binding.tvSwipeCount.text = getString(R.string.swipe_count, count)
        binding.tvSwipeCount.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    companion object {
        private const val HEALTH_CHECK_INTERVAL_MS = 1500L
    }
}
