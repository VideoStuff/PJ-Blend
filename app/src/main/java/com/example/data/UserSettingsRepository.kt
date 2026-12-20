package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.HorizontalOvershootSide
import com.example.domain.MeasurementUnit

data class AppSettings(
    val defaultResWidth: Int = DEFAULT_RES_WIDTH,
    val defaultResHeight: Int = DEFAULT_RES_HEIGHT,
    val minOverlapPercent: Double = DEFAULT_MIN_OVERLAP_PERCENT,
    val horizontalOvershootEnabled: Boolean = DEFAULT_HORIZONTAL_OVERSHOOT_ENABLED,
    val horizontalOvershootSide: HorizontalOvershootSide = HorizontalOvershootSide.BOTH_SIDES,
    val maxBlendPercent: Double = DEFAULT_MAX_BLEND_PERCENT,
    val doubleStackLumens: Boolean = DEFAULT_DOUBLE_STACK_LUMENS,
    val unit: MeasurementUnit = MeasurementUnit.IMPERIAL,
    val darkTheme: Boolean = true,
) {
    companion object {
        const val DEFAULT_RES_WIDTH = 1920
        const val DEFAULT_RES_HEIGHT = 1080
        const val DEFAULT_MIN_OVERLAP_PERCENT = 30.0
        const val DEFAULT_HORIZONTAL_OVERSHOOT_ENABLED = false
        const val DEFAULT_MAX_BLEND_PERCENT = 35.0
        const val DEFAULT_DOUBLE_STACK_LUMENS = false
    }
}

class UserSettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val resW = prefs.getInt(KEY_DEFAULT_RES_WIDTH, AppSettings.DEFAULT_RES_WIDTH)
            .coerceIn(320, 16384)
        val resH = prefs.getInt(KEY_DEFAULT_RES_HEIGHT, AppSettings.DEFAULT_RES_HEIGHT)
            .coerceIn(240, 16384)
        val minOverlap = prefs.getFloat(
            KEY_MIN_OVERLAP_PERCENT,
            AppSettings.DEFAULT_MIN_OVERLAP_PERCENT.toFloat(),
        ).toDouble().coerceIn(0.0, 45.0)
        val overshootEnabled = prefs.getBoolean(
            KEY_HORIZONTAL_OVERSHOOT_ENABLED,
            AppSettings.DEFAULT_HORIZONTAL_OVERSHOOT_ENABLED,
        )
        val overshootSideName = prefs.getString(
            KEY_HORIZONTAL_OVERSHOOT_SIDE,
            HorizontalOvershootSide.BOTH_SIDES.name,
        )
        val overshootSide = HorizontalOvershootSide.entries.firstOrNull { it.name == overshootSideName }
            ?: HorizontalOvershootSide.BOTH_SIDES
        val maxBlend = prefs.getFloat(
            KEY_MAX_BLEND_PERCENT,
            AppSettings.DEFAULT_MAX_BLEND_PERCENT.toFloat(),
        ).toDouble().coerceIn(minOverlap, 45.0)
        val doubleStackLumens = prefs.getBoolean(
            KEY_DOUBLE_STACK_LUMENS,
            AppSettings.DEFAULT_DOUBLE_STACK_LUMENS,
        )
        val unitName = prefs.getString(KEY_UNIT, MeasurementUnit.IMPERIAL.name)
        val unit = MeasurementUnit.entries.firstOrNull { it.name == unitName }
            ?: MeasurementUnit.IMPERIAL
        val darkTheme = prefs.getBoolean(KEY_DARK_THEME, true)

        return AppSettings(
            defaultResWidth = resW,
            defaultResHeight = resH,
            minOverlapPercent = minOverlap,
            horizontalOvershootEnabled = overshootEnabled,
            horizontalOvershootSide = overshootSide,
            maxBlendPercent = maxBlend,
            doubleStackLumens = doubleStackLumens,
            unit = unit,
            darkTheme = darkTheme,
        )
    }

    fun saveDefaultResolution(width: Int, height: Int) {
        prefs.edit()
            .putInt(KEY_DEFAULT_RES_WIDTH, width.coerceIn(320, 16384))
            .putInt(KEY_DEFAULT_RES_HEIGHT, height.coerceIn(240, 16384))
            .apply()
    }

    fun saveMinOverlapPercent(percent: Double) {
        prefs.edit()
            .putFloat(KEY_MIN_OVERLAP_PERCENT, percent.coerceIn(0.0, 45.0).toFloat())
            .apply()
    }

    fun saveHorizontalOvershootEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_HORIZONTAL_OVERSHOOT_ENABLED, enabled)
            .apply()
    }

    fun saveHorizontalOvershootSide(side: HorizontalOvershootSide) {
        prefs.edit()
            .putString(KEY_HORIZONTAL_OVERSHOOT_SIDE, side.name)
            .apply()
    }

    fun saveMaxBlendPercent(percent: Double) {
        prefs.edit()
            .putFloat(KEY_MAX_BLEND_PERCENT, percent.coerceIn(0.0, 45.0).toFloat())
            .apply()
    }

    fun saveDoubleStackLumens(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_DOUBLE_STACK_LUMENS, enabled)
            .apply()
    }

    fun saveUnit(unit: MeasurementUnit) {
        prefs.edit()
            .putString(KEY_UNIT, unit.name)
            .apply()
    }

    fun saveDarkTheme(darkTheme: Boolean) {
        prefs.edit()
            .putBoolean(KEY_DARK_THEME, darkTheme)
            .apply()
    }

    fun resetDefaults(): AppSettings {
        val current = load()
        val reset = AppSettings(
            defaultResWidth = AppSettings.DEFAULT_RES_WIDTH,
            defaultResHeight = AppSettings.DEFAULT_RES_HEIGHT,
            minOverlapPercent = AppSettings.DEFAULT_MIN_OVERLAP_PERCENT,
            horizontalOvershootEnabled = AppSettings.DEFAULT_HORIZONTAL_OVERSHOOT_ENABLED,
            horizontalOvershootSide = HorizontalOvershootSide.BOTH_SIDES,
            maxBlendPercent = AppSettings.DEFAULT_MAX_BLEND_PERCENT,
            doubleStackLumens = AppSettings.DEFAULT_DOUBLE_STACK_LUMENS,
            unit = current.unit,
            darkTheme = current.darkTheme,
        )
        prefs.edit()
            .putInt(KEY_DEFAULT_RES_WIDTH, reset.defaultResWidth)
            .putInt(KEY_DEFAULT_RES_HEIGHT, reset.defaultResHeight)
            .putFloat(KEY_MIN_OVERLAP_PERCENT, reset.minOverlapPercent.toFloat())
            .putBoolean(KEY_HORIZONTAL_OVERSHOOT_ENABLED, reset.horizontalOvershootEnabled)
            .putString(KEY_HORIZONTAL_OVERSHOOT_SIDE, reset.horizontalOvershootSide.name)
            .putFloat(KEY_MAX_BLEND_PERCENT, reset.maxBlendPercent.toFloat())
            .putBoolean(KEY_DOUBLE_STACK_LUMENS, reset.doubleStackLumens)
            .apply()
        return reset
    }

    companion object {
        private const val PREFS_NAME = "throwmap_user_settings"
        private const val KEY_DEFAULT_RES_WIDTH = "default_res_width"
        private const val KEY_DEFAULT_RES_HEIGHT = "default_res_height"
        private const val KEY_MIN_OVERLAP_PERCENT = "min_overlap_percent"
        private const val KEY_HORIZONTAL_OVERSHOOT_ENABLED = "horizontal_overshoot_enabled"
        private const val KEY_HORIZONTAL_OVERSHOOT_SIDE = "horizontal_overshoot_side"
        private const val KEY_MAX_BLEND_PERCENT = "max_blend_percent"
        private const val KEY_DOUBLE_STACK_LUMENS = "double_stack_lumens"
        private const val KEY_UNIT = "measurement_unit"
        private const val KEY_DARK_THEME = "dark_theme"
    }
}
