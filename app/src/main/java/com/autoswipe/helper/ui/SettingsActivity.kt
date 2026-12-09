package com.autoswipe.helper.ui

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.autoswipe.helper.accessibility.AutoSwipeService
import com.autoswipe.helper.config.AppConfig
import com.autoswipe.helper.config.PreferencesManager
import com.autoswipe.helper.databinding.ActivitySettingsBinding
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var preferencesManager: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferencesManager = PreferencesManager(this)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        setupPageReviewControls()
        setupLandscapeControls()
        setupTimeControls()
        setupButtons()
    }

    private fun setupPageReviewControls() {
        binding.switchPageReview.isChecked = preferencesManager.isPageReviewEnabled()
        updatePageReviewEnabled(binding.switchPageReview.isChecked)
        binding.switchPageReview.setOnCheckedChangeListener { _, isChecked ->
            preferencesManager.setPageReviewEnabled(isChecked)
            updatePageReviewEnabled(isChecked)
        }
        bindNumberSetting(
            binding.sliderPageReviewInterval, binding.tvPageReviewIntervalValue,
            binding.inputLayoutPageReviewInterval, binding.inputPageReviewInterval,
            preferencesManager.getPageReviewIntervalMs(), 0, 1000, "ms",
        ) { preferencesManager.setPageReviewIntervalMs(it) }
    }

    private fun updatePageReviewEnabled(enabled: Boolean) {
        binding.sliderPageReviewInterval.isEnabled = enabled
        binding.inputLayoutPageReviewInterval.isEnabled = enabled
        binding.inputPageReviewInterval.isEnabled = enabled
        binding.sliderPageReviewInterval.alpha = if (enabled) 1f else 0.45f
        binding.inputLayoutPageReviewInterval.alpha = if (enabled) 1f else 0.45f
    }

    private fun setupLandscapeControls() {
        binding.switchLandscapeRepeat.isChecked = preferencesManager.isLandscapeRepeatEnabled()
        updateLandscapeEnabled(binding.switchLandscapeRepeat.isChecked)
        binding.switchLandscapeRepeat.setOnCheckedChangeListener { _, isChecked ->
            preferencesManager.setLandscapeRepeatEnabled(isChecked)
            updateLandscapeEnabled(isChecked)
        }
        bindNumberSetting(
            binding.sliderLandscapeInterval, binding.tvLandscapeIntervalValue,
            binding.inputLayoutLandscapeInterval, binding.inputLandscapeInterval,
            preferencesManager.getLandscapeRepeatIntervalMs(), 500, 5000, "ms",
        ) { preferencesManager.setLandscapeRepeatIntervalMs(it) }
        bindNumberSetting(
            binding.sliderLandscapeMaxAttempts, binding.tvLandscapeMaxAttemptsValue,
            binding.inputLayoutLandscapeMaxAttempts, binding.inputLandscapeMaxAttempts,
            preferencesManager.getLandscapeMaxAttempts().toLong(), 1, 40, "次",
        ) { preferencesManager.setLandscapeMaxAttempts(it.toInt()) }
        bindNumberSetting(
            binding.sliderLandscapeTimeout, binding.tvLandscapeTimeoutValue,
            binding.inputLayoutLandscapeTimeout, binding.inputLandscapeTimeout,
            preferencesManager.getLandscapeSessionTimeoutMs(), 5000, 60000, "ms",
        ) { preferencesManager.setLandscapeSessionTimeoutMs(it) }
    }

    private fun updateLandscapeEnabled(enabled: Boolean) {
        val controls = listOf(
            binding.sliderLandscapeInterval, binding.sliderLandscapeMaxAttempts,
            binding.sliderLandscapeTimeout,
        )
        val inputs = listOf(
            binding.inputLayoutLandscapeInterval, binding.inputLayoutLandscapeMaxAttempts,
            binding.inputLayoutLandscapeTimeout,
        )
        controls.forEach {
            it.isEnabled = enabled
            it.alpha = if (enabled) 1f else 0.45f
        }
        inputs.forEach {
            it.isEnabled = enabled
            it.alpha = if (enabled) 1f else 0.45f
        }
        binding.inputLandscapeInterval.isEnabled = enabled
        binding.inputLandscapeMaxAttempts.isEnabled = enabled
        binding.inputLandscapeTimeout.isEnabled = enabled
    }

    private fun setupTimeControls() {
        bindNumberSetting(
            binding.sliderSwipeDelay, binding.tvSwipeDelayValue,
            binding.inputLayoutSwipeDelay, binding.inputSwipeDelay,
            preferencesManager.getSwipeDelay(), 0, 3000, "ms",
        ) { preferencesManager.setSwipeDelay(it) }
        bindNumberSetting(
            binding.sliderSwipeDuration, binding.tvSwipeDurationValue,
            binding.inputLayoutSwipeDuration, binding.inputSwipeDuration,
            preferencesManager.getSwipeDuration(), 75, 1000, "ms",
        ) { preferencesManager.setSwipeDuration(it) }
        bindNumberSetting(
            binding.sliderMinInterval, binding.tvMinIntervalValue,
            binding.inputLayoutMinInterval, binding.inputMinInterval,
            preferencesManager.getMinSwipeInterval(), 100, 1000, "ms",
        ) { preferencesManager.setMinSwipeInterval(it) }
    }

    /** 连续滑块与自定义整数输入实时双向同步。 */
    private fun bindNumberSetting(
        slider: Slider,
        valueView: TextView,
        inputLayout: TextInputLayout,
        input: TextInputEditText,
        initialValue: Long,
        minValue: Long,
        maxValue: Long,
        unit: String,
        saveValue: (Long) -> Unit,
    ) {
        var syncing = false
        slider.valueFrom = minValue.toFloat()
        slider.valueTo = maxValue.toFloat()
        slider.value = initialValue.coerceIn(minValue, maxValue).toFloat()
        valueView.text = "$initialValue$unit"
        input.setText(initialValue.toString())

        slider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser || syncing) return@addOnChangeListener
            val v = value.toLong().coerceIn(minValue, maxValue)
            syncing = true
            saveValue(v)
            valueView.text = "$v$unit"
            input.setText(v.toString())
            inputLayout.error = null
            syncing = false
        }

        input.doAfterTextChanged { editable ->
            if (syncing) return@doAfterTextChanged
            val value = editable?.toString()?.toLongOrNull()
            if (value == null || value !in minValue..maxValue) {
                inputLayout.error = "请输入 $minValue–$maxValue 的整数"
                return@doAfterTextChanged
            }
            inputLayout.error = null
            syncing = true
            saveValue(value)
            slider.value = value.toFloat()
            valueView.text = "$value$unit"
            syncing = false
        }
    }

    private fun setupButtons() {
        binding.btnResetDefaults.setOnClickListener {
            preferencesManager.setPageReviewEnabled(AppConfig.Defaults.PAGE_REVIEW_ENABLED)
            preferencesManager.setPageReviewIntervalMs(AppConfig.Defaults.PAGE_REVIEW_INTERVAL_MS)
            preferencesManager.setLandscapeRepeatEnabled(AppConfig.Defaults.LANDSCAPE_REPEAT_ENABLED)
            preferencesManager.setLandscapeRepeatIntervalMs(AppConfig.Defaults.LANDSCAPE_REPEAT_INTERVAL_MS)
            preferencesManager.setLandscapeMaxAttempts(AppConfig.Defaults.LANDSCAPE_MAX_ATTEMPTS)
            preferencesManager.setLandscapeSessionTimeoutMs(AppConfig.Defaults.LANDSCAPE_SESSION_TIMEOUT_MS)
            preferencesManager.setSwipeDelay(AppConfig.Defaults.SWIPE_DELAY_MS)
            preferencesManager.setSwipeDuration(AppConfig.Defaults.SWIPE_DURATION_MS)
            preferencesManager.setMinSwipeInterval(AppConfig.Defaults.MIN_SWIPE_INTERVAL_MS)
            Toast.makeText(this, "已恢复默认设置", Toast.LENGTH_SHORT).show()
            recreate()
        }
        binding.btnCloseExit.setOnClickListener {
            preferencesManager.setPaused(true)
            AutoSwipeService.instance?.pause()
            finishAffinity()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
