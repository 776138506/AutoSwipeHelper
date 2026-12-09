package com.autoswipe.helper.ui

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        permissionHelper = PermissionHelper(this)
        preferencesManager = PreferencesManager(this)

        // 精简模式只保留无障碍权限，旧版其它权限项全部隐藏。
        listOf(binding.itemOverlay, binding.itemNotification, binding.itemBattery).forEach {
            it.visibility = View.GONE
        }
        setupClickListeners()
    }

    override fun onResume() {
        super.onResume()
        val accessibilityOn = permissionHelper.isAccessibilityServiceEnabled()
        val paused = preferencesManager.isPaused()
        if (accessibilityOn) {
            if (paused) AutoSwipeService.instance?.pause() else AutoSwipeService.instance?.resume()
        }
        refreshPermissionStatus()
        refreshServiceStatus()
    }

    private fun setupClickListeners() {
        binding.btnToggleService.setOnClickListener {
            permissionHelper.openAccessibilitySettings()
            Toast.makeText(this, "请找到「${AppConfig.APP_NAME}」并开启", Toast.LENGTH_LONG).show()
        }
        binding.itemAccessibility.setOnClickListener { permissionHelper.openAccessibilitySettings() }
        binding.chipAccessibility.setOnClickListener { permissionHelper.openAccessibilitySettings() }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnStartService.setOnClickListener {
            if (!permissionHelper.isAccessibilityServiceEnabled()) {
                Toast.makeText(this, "请先开启无障碍服务", Toast.LENGTH_SHORT).show()
                permissionHelper.openAccessibilitySettings()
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

    private fun refreshPermissionStatus() {
        updateChipStatus(binding.chipAccessibility, permissionHelper.isAccessibilityServiceEnabled())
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

    private fun refreshServiceStatus() {
        val accessibilityOn = permissionHelper.isAccessibilityServiceEnabled()
        val paused = preferencesManager.isPaused()
        val statusIndicator = binding.statusIndicator.background as? GradientDrawable

        when {
            !accessibilityOn -> {
                binding.tvServiceStatus.text = getString(R.string.service_stopped)
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_stopped))
                binding.btnToggleService.text = getString(R.string.open_accessibility)
                binding.btnStartService.text = "先开启无障碍"
            }
            paused -> {
                binding.tvServiceStatus.text = getString(R.string.service_paused)
                statusIndicator?.setColor(ContextCompat.getColor(this, R.color.status_paused))
                binding.btnToggleService.text = "无障碍设置"
                binding.btnStartService.text = "开启自动上滑"
            }
            else -> {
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
}
