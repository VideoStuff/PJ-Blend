package com.example.domain

enum class MeasurementUnit(val shortLabel: String, val areaLabel: String, val luminanceLabel: String) {
    IMPERIAL("ft", "sq ft", "fL"),
    METRIC("m", "m²", "nits"),
}

enum class ProjectorOrientation(val label: String) {
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
}

enum class BlendMode(val label: String) {
    AUTO_FIT("Auto-Fit Exact"),
    TARGET_OVERLAP("Target Overlap %"),
}

enum class ThrowInputMode(val label: String) {
    RATIO("Throw Ratio"),
    DISTANCE("Throw Distance"),
}

enum class StackingMode(
    val label: String,
    val shortLabel: String,
    val projectorsPerZone: Int,
) {
    SINGLE("Single", "1×", 1),
    DOUBLE_STACK("Double Stack", "2× Stack", 2),
    SIDE_CONVERGE("Side Converge", "2× Side", 2),
}

enum class HorizontalOvershootSide(
    val label: String,
    val shortLabel: String,
) {
    BOTH_SIDES("Equal Both Sides", "Equal L/R"),
    LEFT_ONLY("Left Side Only", "Left Only"),
    RIGHT_ONLY("Right Side Only", "Right Only"),
}

enum class BrightnessGrade(val label: String, val detail: String) {
    CRITICAL_LOW("Critical Low (<40 fL)", "Critically low luminance · below 40 fL minimum"),
    LOW("Low (40–50 fL)", "Low luminance · below 50–70 fL ideal range"),
    IDEAL("Ideal (50–70 fL)", "Ideal surface luminance for live events & ambient light"),
    HIGH_OUTPUT("High Output (>70 fL)", "Above 50–70 fL ideal range · strong ambient headroom"),
}

enum class AdvisorySeverity {
    NOMINAL,
    INFO,
    WARNING,
    CRITICAL,
}

data class EngineeringAdvisory(
    val severity: AdvisorySeverity,
    val title: String,
    val detail: String,
)

data class LensSpec(
    val id: String,
    val model: String,
    val category: String,
    val minThrowRatio: Double,
    val maxThrowRatio: Double,
    val vShiftPercent: Double,
    val hShiftPercent: Double,
    val isCustomLens: Boolean = false,
    val weightKg: Double = 5.5,
    val protrusionMm: Double = 180.0,
) {
    val isFixed: Boolean
        get() = !isCustomLens && kotlin.math.abs(maxThrowRatio - minThrowRatio) < 0.005

    val hasPhysicalSpecs: Boolean
        get() = !isCustomLens && weightKg > 0.0 && protrusionMm > 0.0

    val ratioRangeLabel: String
        get() = when {
            isCustomLens -> "Custom Throw Ratio"
            isFixed -> "${UnitFormatter.formatRatio(minThrowRatio)} Fixed"
            else -> "${UnitFormatter.formatRatio(minThrowRatio)}–${UnitFormatter.formatRatio(maxThrowRatio)}"
        }

    fun isNearThrowLimit(throwRatio: Double, edgeFraction: Double = 0.15): Boolean {
        if (isCustomLens || isFixed) return false
        val span = maxThrowRatio - minThrowRatio
        if (span <= 0.0) return false
        val normalized = (throwRatio - minThrowRatio) / span
        return normalized <= edgeFraction || normalized >= (1.0 - edgeFraction)
    }
}

data class ProjectorSpec(
    val id: String,
    val name: String,
    val category: String,
    val resWidth: Int,
    val resHeight: Int,
    val ansiLumens: Int,
    val minThrowRatio: Double,
    val maxThrowRatio: Double,
    val vShiftPercent: Double,
    val hShiftPercent: Double,
    val isBuiltIn: Boolean = false,
    val isGeneric: Boolean = false,
    val compatibleLenses: List<LensSpec> = emptyList(),
    val nativeResWidth: Int = resWidth,
    val nativeResHeight: Int = resHeight,
    val weightKg: Double = 45.0,
    val estimatedCageWeightKg: Double = 20.0,
    val widthMm: Double = 580.0,
    val heightMm: Double = 270.0,
    val depthMm: Double = 700.0,
    val maxPowerWatts: Int = 1500,
    val powerVoltageSpec: String = "200–240V AC (100–120V reduced)",
    val ratedAmps208V: Double = 7.5,
) {
    val nativeAspectLabel: String
        get() {
            val ratio = resWidth.toDouble() / resHeight.toDouble()
            return when {
                kotlin.math.abs(ratio - 16.0 / 10.0) < 0.03 -> "16:10"
                kotlin.math.abs(ratio - 16.0 / 9.0) < 0.03 -> "16:9"
                kotlin.math.abs(ratio - 1.896) < 0.03 -> "17:9 DCI"
                kotlin.math.abs(ratio - 4.0 / 3.0) < 0.03 -> "4:3"
                else -> String.format("%.2f:1", ratio)
            }
        }

    val brand: String
        get() = when {
            isGeneric -> "Custom"
            name.startsWith("Panasonic", ignoreCase = true) -> "Panasonic"
            name.startsWith("Barco", ignoreCase = true) -> "Barco"
            name.startsWith("Christie", ignoreCase = true) -> "Christie"
            name.startsWith("Epson", ignoreCase = true) -> "Epson"
            !isBuiltIn -> "Custom"
            else -> "Other"
        }

    val hasPhysicalSpecs: Boolean
        get() = !isGeneric && weightKg > 0.0 && widthMm > 0.0 && heightMm > 0.0 && depthMm > 0.0

    val hasPowerSpecs: Boolean
        get() = !isGeneric && maxPowerWatts > 0

    val effectiveLenses: List<LensSpec>
        get() = when {
            isGeneric -> emptyList()
            compatibleLenses.isNotEmpty() -> compatibleLenses
            else -> listOf(
                LensSpec(
                    id = "${id}_default_lens",
                    model = "Standard Lens",
                    category = "Built-in / Custom",
                    minThrowRatio = minThrowRatio,
                    maxThrowRatio = maxThrowRatio,
                    vShiftPercent = vShiftPercent,
                    hShiftPercent = hShiftPercent,
                    weightKg = 0.0,
                    protrusionMm = 0.0,
                )
            )
        }
}

data class ScreenPreset(
    val id: String,
    val name: String,
    val widthMeters: Double,
    val heightMeters: Double,
    val screenGain: Double = 1.0,
    val isBuiltIn: Boolean = false,
)

data class SavedProjectSetup(
    val id: Long = 0L,
    val name: String,
    val venue: String,
    val notes: String,
    val screenWidthMeters: Double,
    val screenHeightMeters: Double,
    val screenGain: Double,
    val projectorId: String,
    val projectorName: String,
    val orientation: ProjectorOrientation,
    val cols: Int,
    val rows: Int,
    val blendMode: BlendMode,
    val targetHOverlapPercent: Double,
    val targetVOverlapPercent: Double,
    val activeThrowRatio: Double,
    val useCustomThrowOverride: Boolean,
    val customThrowInputMode: ThrowInputMode,
    val customThrowRatio: Double,
    val customThrowDistanceMeters: Double,
    val mountHeightMeters: Double,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class ProjectionConfig(
    val projectName: String = "Main Stage Panorama",
    val venueName: String = "Ballroom A — General Session",
    val preparedBy: String = "AV Engineering",
    val engineeringNotes: String = "Verify truss trim height, sightlines, and power drops prior to load-in.",
    val screenWidthMeters: Double = 9.144, // 30.0 ft
    val screenHeightMeters: Double = 3.048, // 10.0 ft
    val screenGain: Double = 1.0,
    val projector: ProjectorSpec = DefaultCatalog.genericProjector,
    val selectedLens: LensSpec? = null,
    val orientation: ProjectorOrientation = ProjectorOrientation.LANDSCAPE,
    val cols: Int = 2,
    val rows: Int = 1,
    val stackingMode: StackingMode = StackingMode.SINGLE,
    val doubleStackLumens: Boolean = false,
    val blendMode: BlendMode = BlendMode.AUTO_FIT,
    val targetHOverlapPercent: Double = 30.0,
    val targetVOverlapPercent: Double = 30.0,
    val horizontalOvershootEnabled: Boolean = false,
    val horizontalOvershootSide: HorizontalOvershootSide = HorizontalOvershootSide.BOTH_SIDES,
    val maxBlendPercent: Double = 35.0,
    val activeThrowRatio: Double = 1.50,
    val useCustomThrowOverride: Boolean = true,
    val customThrowInputMode: ThrowInputMode = ThrowInputMode.RATIO,
    val customThrowRatio: Double = 1.50,
    val customThrowDistanceMeters: Double = 7.3152,
    val mountHeightMeters: Double = 4.2672,
    val screenBottomElevationMeters: Double = 1.2192,
) {
    val isCustomThrowMode: Boolean
        get() = projector.isGeneric || selectedLens == null || selectedLens.isCustomLens
}

data class ProjectorRigPoint(
    val index: Int,
    val row: Int,
    val col: Int,
    val label: String,
    val gridCode: String,
    val leftMeters: Double,
    val rightMeters: Double,
    val topFromBottomMeters: Double,
    val bottomFromBottomMeters: Double,
    val centerXMeters: Double,
    val centerYMeters: Double,
    val offsetFromCenterXMeters: Double,
    val distanceFromNearestEndMeters: Double,
    val blendLeft: Boolean,
    val blendRight: Boolean,
    val blendTop: Boolean,
    val blendBottom: Boolean,
)

data class ProjectionResult(
    val effResWidth: Int,
    val effResHeight: Int,
    val totalProjectors: Int,
    val recommendedCols: Int,
    val screenAspectRatio: Double,
    val projImageWidthMeters: Double,
    val projImageHeightMeters: Double,
    val projectedTotalWidthMeters: Double,
    val projectedTotalHeightMeters: Double,
    val horizontalOvershootMeters: Double,
    val horizontalOvershootLeftMeters: Double,
    val horizontalOvershootRightMeters: Double,
    val verticalOverscanMeters: Double,
    val hBlendSeams: Int,
    val vBlendSeams: Int,
    val hBlendPercent: Double,
    val vBlendPercent: Double,
    val hBlendWidthMeters: Double,
    val vBlendHeightMeters: Double,
    val hBlendPixels: Int,
    val vBlendPixels: Int,
    val compositeResWidth: Int,
    val compositeResHeight: Int,
    val totalMegapixels: Double,
    val pixelPitchMm: Double,
    val pixelsPerInch: Double,
    val minThrowMeters: Double,
    val maxThrowMeters: Double,
    val activeThrowMeters: Double,
    val activeThrowRatio: Double,
    val isThrowWithinLensRange: Boolean,
    val hFovDegrees: Double,
    val vFovDegrees: Double,
    val vShiftTravelMeters: Double,
    val hShiftTravelMeters: Double,
    val effectiveHShiftPercent: Double = 0.0,
    val hasSideConvergeShiftEstimate: Boolean = false,
    val sideConvergePairSpacingMeters: Double = 0.0,
    val sideConvergeRequiredHShiftMeters: Double = 0.0,
    val sideConvergeRequiredHShiftPercent: Double = 0.0,
    val isSideConvergeHShiftWithinLens: Boolean = true,
    val centerSpacingXMeters: Double,
    val centerSpacingYMeters: Double,
    val endToClosestLensXMeters: Double,
    val leftOuterLensToEdgeMeters: Double,
    val rightOuterLensToEdgeMeters: Double,
    val closestLensToCenterXMeters: Double,
    val closestLensToCenterSignedXMeters: Double,
    val nearestOffCenterLensXMeters: Double,
    val hasProjectorSpecs: Boolean = true,
    val hasLensSpecs: Boolean = true,
    val hasPowerSpecs: Boolean = true,
    val projectorWeightKg: Double,
    val lensWeightKg: Double,
    val estimatedCageWeightKg: Double,
    val singleUnitRiggedWeightKg: Double,
    val perZoneRiggedWeightKg: Double,
    val totalArrayRiggedWeightKg: Double,
    val projectorWidthMm: Double,
    val projectorHeightMm: Double,
    val projectorDepthMm: Double,
    val lensProtrusionMm: Double,
    val totalDepthWithLensMm: Double,
    val singleUnitPowerWatts: Int,
    val perZonePowerWatts: Int,
    val totalArrayPowerWatts: Int,
    val singleUnitAmps208V: Double,
    val totalArrayAmps208V: Double,
    val totalThermalBtuPerHour: Int,
    val illuminanceLux: Double,
    val luminanceNits: Double,
    val luminanceFootLamberts: Double,
    val brightnessGrade: BrightnessGrade,
    val rigPoints: List<ProjectorRigPoint>,
    val advisories: List<EngineeringAdvisory>,
) {
    val hasCompleteRiggedWeight: Boolean
        get() = hasProjectorSpecs && hasLensSpecs

    val hasTotalDepthWithLens: Boolean
        get() = hasProjectorSpecs && hasLensSpecs
}
