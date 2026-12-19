package com.example.domain

import java.util.Locale

object UnitFormatter {

    fun metersToDisplay(meters: Double, unit: MeasurementUnit): Double = when (unit) {
        MeasurementUnit.IMPERIAL -> meters / ProjectionEngine.METERS_PER_FOOT
        MeasurementUnit.METRIC -> meters
    }

    fun displayToMeters(value: Double, unit: MeasurementUnit): Double = when (unit) {
        MeasurementUnit.IMPERIAL -> value * ProjectionEngine.METERS_PER_FOOT
        MeasurementUnit.METRIC -> value
    }

    fun formatLength(meters: Double, unit: MeasurementUnit, decimals: Int = 2): String {
        val converted = metersToDisplay(meters, unit)
        val fmt = "%.${decimals}f %s"
        return String.format(Locale.US, fmt, converted, unit.shortLabel)
    }

    fun formatLengthCompact(meters: Double, unit: MeasurementUnit): String {
        val converted = metersToDisplay(meters, unit)
        return String.format(Locale.US, "%.1f%s", converted, unit.shortLabel)
    }

    fun formatLengthNumber(meters: Double, unit: MeasurementUnit, decimals: Int = 2): String {
        val converted = metersToDisplay(meters, unit)
        return String.format(Locale.US, "%.${decimals}f", converted)
    }

    fun formatRatio(ratio: Double): String = String.format(Locale.US, "%.2f:1", ratio)

    fun formatPercent(pct: Double): String = String.format(Locale.US, "%.1f%%", pct)

    fun formatLumens(lumens: Int): String {
        return if (lumens >= 1000) {
            String.format(Locale.US, "%,d lm", lumens)
        } else {
            "$lumens lm"
        }
    }

    fun formatLuminancePrimary(result: ProjectionResult, unit: MeasurementUnit): String = when (unit) {
        MeasurementUnit.IMPERIAL -> String.format(Locale.US, "%.1f fL", result.luminanceFootLamberts)
        MeasurementUnit.METRIC -> String.format(Locale.US, "%.0f nits", result.luminanceNits)
    }

    fun formatCenterOffset(offsetMeters: Double, unit: MeasurementUnit, decimals: Int = 2): String {
        val absMeters = kotlin.math.abs(offsetMeters)
        if (absMeters < 0.005) {
            return "${formatLength(0.0, unit, decimals)} (CL)"
        }
        val side = if (offsetMeters < 0.0) "Left" else "Right"
        return "${formatLength(absMeters, unit, decimals)} $side"
    }

    fun formatCenterOffsetCompact(offsetMeters: Double, unit: MeasurementUnit): String {
        val absMeters = kotlin.math.abs(offsetMeters)
        if (absMeters < 0.005) {
            return "CL"
        }
        val side = if (offsetMeters < 0.0) "Left" else "Right"
        return "$side ${formatLengthCompact(absMeters, unit)}"
    }

    fun formatLuminanceFull(result: ProjectionResult): String =
        String.format(
            Locale.US,
            "%.1f fL  ·  %.0f nits  ·  %.0f lux",
            result.luminanceFootLamberts,
            result.luminanceNits,
            result.illuminanceLux,
        )

    private const val KG_TO_LBS = 2.20462262
    private const val MM_PER_INCH = 25.4

    fun kgToDisplay(kg: Double, unit: MeasurementUnit): Double = when (unit) {
        MeasurementUnit.IMPERIAL -> kg * KG_TO_LBS
        MeasurementUnit.METRIC -> kg
    }

    fun formatWeight(kg: Double, unit: MeasurementUnit, decimals: Int = 1): String = when (unit) {
        MeasurementUnit.IMPERIAL -> String.format(Locale.US, "%.${decimals}f lbs", kg * KG_TO_LBS)
        MeasurementUnit.METRIC -> String.format(Locale.US, "%.${decimals}f kg", kg)
    }

    fun formatWeightCompact(kg: Double, unit: MeasurementUnit): String = when (unit) {
        MeasurementUnit.IMPERIAL -> String.format(Locale.US, "%.0f lbs", kg * KG_TO_LBS)
        MeasurementUnit.METRIC -> String.format(Locale.US, "%.1f kg", kg)
    }

    fun formatSmallLength(mm: Double, unit: MeasurementUnit, decimals: Int = 1): String = when (unit) {
        MeasurementUnit.IMPERIAL -> String.format(Locale.US, "%.${decimals}f in", mm / MM_PER_INCH)
        MeasurementUnit.METRIC -> String.format(Locale.US, "%.0f mm", mm)
    }

    fun formatChassisDimensions(
        widthMm: Double,
        heightMm: Double,
        depthMm: Double,
        unit: MeasurementUnit,
    ): String = when (unit) {
        MeasurementUnit.IMPERIAL -> String.format(
            Locale.US,
            "%.1f × %.1f × %.1f in",
            widthMm / MM_PER_INCH,
            heightMm / MM_PER_INCH,
            depthMm / MM_PER_INCH,
        )
        MeasurementUnit.METRIC -> String.format(
            Locale.US,
            "%.0f × %.0f × %.0f mm",
            widthMm,
            heightMm,
            depthMm,
        )
    }

    fun formatWatts(watts: Int): String = String.format(Locale.US, "%,d W", watts)

    fun formatPowerWithKw(watts: Int): String = if (watts >= 1000) {
        String.format(Locale.US, "%,d W (%.2f kW)", watts, watts / 1000.0)
    } else {
        "$watts W"
    }

    fun formatAmps(amps: Double): String = String.format(Locale.US, "%.1f A", amps)

    fun formatBtuPerHour(btu: Int): String = String.format(Locale.US, "%,d BTU/hr", btu)
}
