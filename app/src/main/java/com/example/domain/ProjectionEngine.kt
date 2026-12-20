package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Pure optical & projection mapping engineering calculator.
 * All physical calculations are performed in canonical SI units (meters, lumens, degrees).
 */
object ProjectionEngine {

    const val METERS_PER_FOOT = 0.3048
    const val INCHES_PER_METER = 39.37007874
    const val NITS_PER_FOOT_LAMBERT = 1.0 / (METERS_PER_FOOT * METERS_PER_FOOT * PI)
    const val SIDE_CONVERGE_CAGE_CLEARANCE_MM = 150.0
    const val CRITICAL_LUMINANCE_FL = 40.0
    const val RECOMMENDED_LUMINANCE_FL = 50.0
    const val IDEAL_MAX_LUMINANCE_FL = 70.0

    /**
     * Returns the minimum number of horizontal projector columns required to cover
     * the screen width at full screen height while achieving at least
     * [minHOverlapPercent] horizontal blend overlap on every seam.
     */
    fun recommendedCols(config: ProjectionConfig): Int = recommendedCols(
        screenWidthMeters = config.screenWidthMeters,
        screenHeightMeters = config.screenHeightMeters,
        projector = config.projector,
        orientation = config.orientation,
        rows = config.rows,
        targetVOverlapPercent = config.targetVOverlapPercent,
        minHOverlapPercent = config.targetHOverlapPercent,
    )

    fun recommendedCols(
        screenWidthMeters: Double,
        screenHeightMeters: Double,
        projector: ProjectorSpec,
        orientation: ProjectorOrientation,
        rows: Int,
        targetVOverlapPercent: Double,
        minHOverlapPercent: Double,
    ): Int {
        val safeW = screenWidthMeters.coerceIn(0.5, 200.0)
        val safeH = screenHeightMeters.coerceIn(0.5, 100.0)
        val safeRows = rows.coerceIn(1, 4)
        val effResW = if (orientation == ProjectorOrientation.LANDSCAPE) projector.resWidth else projector.resHeight
        val effResH = if (orientation == ProjectorOrientation.LANDSCAPE) projector.resHeight else projector.resWidth
        val projAspect = effResW.toDouble() / effResH.toDouble()

        val vSeams = (safeRows - 1).coerceAtLeast(0)
        val vBlend = if (safeRows > 1) (targetVOverlapPercent / 100.0).coerceIn(0.0, 0.45) else 0.0
        val singleProjH = safeH / (safeRows - vSeams * vBlend)
        val singleProjW = singleProjH * projAspect

        if (safeW <= singleProjW + 1e-6) return 1

        val minOverlap = (minHOverlapPercent / 100.0).coerceIn(0.0, 0.45)
        val required = ((safeW / singleProjW) - minOverlap) / (1.0 - minOverlap)
        return ceil(required - 1e-6).toInt().coerceIn(1, 8)
    }

    fun calculate(config: ProjectionConfig): ProjectionResult {
        val cols = config.cols.coerceIn(1, 8)
        val rows = config.rows.coerceIn(1, 4)
        val screenW = config.screenWidthMeters.coerceIn(0.5, 200.0)
        val screenH = config.screenHeightMeters.coerceIn(0.5, 100.0)
        val gain = config.screenGain.coerceIn(0.2, 4.0)
        val projector = config.projector

        val effResW = if (config.orientation == ProjectorOrientation.LANDSCAPE) {
            projector.resWidth
        } else {
            projector.resHeight
        }
        val effResH = if (config.orientation == ProjectorOrientation.LANDSCAPE) {
            projector.resHeight
        } else {
            projector.resWidth
        }
        val projAspect = effResW.toDouble() / effResH.toDouble()

        val hSeams = (cols - 1).coerceAtLeast(0)
        val vSeams = (rows - 1).coerceAtLeast(0)

        val projImgW: Double
        val projImgH: Double
        val hBlendFraction: Double
        val vBlendFraction: Double
        val projectedTotalW: Double
        val projectedTotalH: Double

        when {
            config.blendMode == BlendMode.TARGET_OVERLAP && !config.horizontalOvershootEnabled -> {
                hBlendFraction = if (cols > 1) {
                    (config.targetHOverlapPercent / 100.0).coerceIn(0.0, 0.45)
                } else {
                    0.0
                }
                vBlendFraction = if (rows > 1) {
                    (config.targetVOverlapPercent / 100.0).coerceIn(0.0, 0.45)
                } else {
                    0.0
                }
                projImgW = screenW / (cols - hSeams * hBlendFraction)
                projImgH = projImgW / projAspect
                projectedTotalW = screenW
                projectedTotalH = projImgH * (rows - vSeams * vBlendFraction)
            }

            else -> {
                vBlendFraction = if (rows > 1) {
                    (config.targetVOverlapPercent / 100.0).coerceIn(0.0, 0.45)
                } else {
                    0.0
                }
                projImgH = screenH / (rows - vSeams * vBlendFraction)
                projImgW = projImgH * projAspect

                if (cols == 1) {
                    hBlendFraction = 0.0
                    projectedTotalW = projImgW
                } else {
                    val totalOverlapW = cols * projImgW - screenW
                    val exactFitHBlend = totalOverlapW / (hSeams * projImgW)
                    val minHBlend = (config.targetHOverlapPercent / 100.0).coerceIn(0.0, 0.45)
                    val maxHBlend = kotlin.math.max(
                        minHBlend,
                        (config.maxBlendPercent / 100.0).coerceIn(0.0, 0.45),
                    )

                    if (config.horizontalOvershootEnabled && exactFitHBlend > maxHBlend) {
                        // Cap blend at maxBlendPercent to minimize blend regions; spill excess horizontally
                        hBlendFraction = maxHBlend
                        projectedTotalW = projImgW * (cols - hSeams * hBlendFraction)
                    } else {
                        hBlendFraction = exactFitHBlend
                        projectedTotalW = screenW
                    }
                }
                projectedTotalH = screenH
            }
        }

        val hBlendPercent = hBlendFraction * 100.0
        val vBlendPercent = vBlendFraction * 100.0
        val hBlendWidthMeters = projImgW * hBlendFraction
        val vBlendHeightMeters = projImgH * vBlendFraction
        val hBlendPixels = (effResW * hBlendFraction).roundToInt()
        val vBlendPixels = (effResH * vBlendFraction).roundToInt()

        val effectiveHBlendPxForCanvas = hBlendPixels.coerceIn(0, effResW - 1)
        val effectiveVBlendPxForCanvas = vBlendPixels.coerceIn(0, effResH - 1)
        val rawCompositeResW = (cols * effResW - hSeams * effectiveHBlendPxForCanvas).coerceAtLeast(effResW)
        val hasHorizontalOvershoot = projectedTotalW > screenW + 1e-6
        val compositeResW = if (hasHorizontalOvershoot) {
            ((screenW / projImgW) * effResW).roundToInt().coerceAtLeast(1)
        } else {
            rawCompositeResW
        }
        val compositeResH = (rows * effResH - vSeams * effectiveVBlendPxForCanvas).coerceAtLeast(effResH)
        val totalMegapixels = (compositeResW.toDouble() * compositeResH.toDouble()) / 1_000_000.0

        val activeSpanW = when {
            hasHorizontalOvershoot -> screenW
            projectedTotalW > 0.0 -> projectedTotalW
            else -> screenW
        }
        val pixelPitchMm = (activeSpanW * 1000.0) / compositeResW
        val pixelsPerInch = compositeResW / (activeSpanW * INCHES_PER_METER)

        val lensRefWidthMeters = if (config.orientation == ProjectorOrientation.LANDSCAPE) {
            projImgW
        } else {
            projImgH
        }
        val activeLens = if (!projector.isGeneric) config.selectedLens else null
        val isCustomThrow = config.isCustomThrowMode
        val lensMinTr = activeLens?.minThrowRatio ?: projector.minThrowRatio
        val lensMaxTr = activeLens?.maxThrowRatio ?: projector.maxThrowRatio
        val lensVShiftPct = activeLens?.vShiftPercent ?: projector.vShiftPercent
        val lensHShiftPct = activeLens?.hShiftPercent ?: projector.hShiftPercent

        val activeThrowRatio: Double
        val activeThrowMeters: Double
        if (isCustomThrow || config.useCustomThrowOverride) {
            when (config.customThrowInputMode) {
                ThrowInputMode.RATIO -> {
                    activeThrowRatio = config.customThrowRatio.coerceIn(0.15, 20.0)
                    activeThrowMeters = lensRefWidthMeters * activeThrowRatio
                }
                ThrowInputMode.DISTANCE -> {
                    activeThrowMeters = config.customThrowDistanceMeters.coerceIn(0.3, 500.0)
                    activeThrowRatio = activeThrowMeters / lensRefWidthMeters
                }
            }
        } else {
            activeThrowRatio = config.activeThrowRatio.coerceIn(lensMinTr, lensMaxTr)
            activeThrowMeters = lensRefWidthMeters * activeThrowRatio
        }

        val minThrowMeters = if (isCustomThrow) activeThrowMeters else lensRefWidthMeters * lensMinTr
        val maxThrowMeters = if (isCustomThrow) activeThrowMeters else lensRefWidthMeters * lensMaxTr
        val isThrowWithinLensRange = if (isCustomThrow) {
            true
        } else {
            activeThrowRatio >= lensMinTr - 0.005 &&
                activeThrowRatio <= lensMaxTr + 0.005
        }

        val hFovDegrees = Math.toDegrees(2.0 * atan((projImgW / 2.0) / activeThrowMeters))
        val vFovDegrees = Math.toDegrees(2.0 * atan((projImgH / 2.0) / activeThrowMeters))

        val effVShiftPct = if (config.orientation == ProjectorOrientation.LANDSCAPE) {
            lensVShiftPct
        } else {
            lensHShiftPct
        }
        val effHShiftPct = if (config.orientation == ProjectorOrientation.LANDSCAPE) {
            lensHShiftPct
        } else {
            lensVShiftPct
        }
        val vShiftTravelMeters = projImgH * (effVShiftPct / 100.0)
        val hShiftTravelMeters = projImgW * (effHShiftPct / 100.0)

        val stackMultiplier = config.stackingMode.projectorsPerZone
        val luminanceMultiplier = if (config.doubleStackLumens) stackMultiplier else 1
        val singleImageAreaSqM = (projImgW * projImgH).coerceAtLeast(0.01)
        val illuminanceLux = (projector.ansiLumens.toDouble() * luminanceMultiplier) / singleImageAreaSqM
        val luminanceNits = (illuminanceLux * gain) / PI
        val luminanceFootLamberts = luminanceNits / NITS_PER_FOOT_LAMBERT
        val displayedLuminanceFl = (luminanceFootLamberts * 10.0).roundToInt() / 10.0

        val brightnessGrade = when {
            displayedLuminanceFl < CRITICAL_LUMINANCE_FL -> BrightnessGrade.CRITICAL_LOW
            displayedLuminanceFl < RECOMMENDED_LUMINANCE_FL -> BrightnessGrade.LOW
            displayedLuminanceFl <= IDEAL_MAX_LUMINANCE_FL -> BrightnessGrade.IDEAL
            else -> BrightnessGrade.HIGH_OUTPUT
        }

        val centerSpacingX = projImgW - hBlendWidthMeters
        val centerSpacingY = projImgH - vBlendHeightMeters
        val horizontalOvershootMeters = (projectedTotalW - screenW).coerceAtLeast(0.0)
        val horizontalOvershootLeftMeters: Double
        val horizontalOvershootRightMeters: Double
        val xOrigin: Double
        if (horizontalOvershootMeters > 1e-6) {
            val effectiveSide = if (config.horizontalOvershootEnabled) {
                config.horizontalOvershootSide
            } else {
                HorizontalOvershootSide.BOTH_SIDES
            }
            when (effectiveSide) {
                HorizontalOvershootSide.BOTH_SIDES -> {
                    horizontalOvershootLeftMeters = horizontalOvershootMeters / 2.0
                    horizontalOvershootRightMeters = horizontalOvershootMeters / 2.0
                    xOrigin = -horizontalOvershootLeftMeters
                }
                HorizontalOvershootSide.LEFT_ONLY -> {
                    horizontalOvershootLeftMeters = horizontalOvershootMeters
                    horizontalOvershootRightMeters = 0.0
                    xOrigin = -horizontalOvershootLeftMeters
                }
                HorizontalOvershootSide.RIGHT_ONLY -> {
                    horizontalOvershootLeftMeters = 0.0
                    horizontalOvershootRightMeters = horizontalOvershootMeters
                    xOrigin = 0.0
                }
            }
        } else {
            horizontalOvershootLeftMeters = 0.0
            horizontalOvershootRightMeters = 0.0
            xOrigin = (screenW - projectedTotalW) / 2.0
        }

        val yOriginBottom = (screenH - projectedTotalH) / 2.0
        val verticalOverscanMeters = projectedTotalH - screenH

        val rigPoints = buildList {
            var idx = 1
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val left = xOrigin + c * centerSpacingX
                    val right = left + projImgW
                    val topFromBottom = screenH - yOriginBottom - r * centerSpacingY
                    val bottomFromBottom = topFromBottom - projImgH
                    val centerX = left + projImgW / 2.0
                    val offsetFromCenterX = centerX - screenW / 2.0
                    val distNearestEnd = kotlin.math.min(abs(centerX), abs(screenW - centerX))
                    add(
                        ProjectorRigPoint(
                            index = idx,
                            row = r,
                            col = c,
                            label = "P$idx",
                            gridCode = "R${r + 1}C${c + 1}",
                            leftMeters = left,
                            rightMeters = right,
                            topFromBottomMeters = topFromBottom,
                            bottomFromBottomMeters = bottomFromBottom,
                            centerXMeters = centerX,
                            centerYMeters = bottomFromBottom + projImgH / 2.0,
                            offsetFromCenterXMeters = offsetFromCenterX,
                            distanceFromNearestEndMeters = distNearestEnd,
                            blendLeft = c > 0 && hBlendPercent > 0.0,
                            blendRight = c < cols - 1 && hBlendPercent > 0.0,
                            blendTop = r > 0 && vBlendPercent > 0.0,
                            blendBottom = r < rows - 1 && vBlendPercent > 0.0,
                        )
                    )
                    idx++
                }
            }
        }
        val topRowPoints = rigPoints.filter { it.row == 0 }.sortedBy { it.col }
        val leftOuterLensToEdgeX = topRowPoints.firstOrNull()?.centerXMeters ?: (screenW / 2.0)
        val rightOuterLensToEdgeX = topRowPoints.lastOrNull()?.let { screenW - it.centerXMeters } ?: (screenW / 2.0)
        val endToClosestLensX = rigPoints.minOfOrNull { it.distanceFromNearestEndMeters } ?: (screenW / 2.0)
        val closestRigToCenter = topRowPoints.minByOrNull { abs(it.offsetFromCenterXMeters) }
        val closestLensToCenterX = closestRigToCenter?.let { abs(it.offsetFromCenterXMeters) } ?: 0.0
        val closestLensToCenterSignedX = closestRigToCenter?.offsetFromCenterXMeters ?: 0.0
        val nearestOffCenterLensX = topRowPoints
            .map { abs(it.offsetFromCenterXMeters) }
            .filter { it > 0.005 }
            .minOrNull() ?: 0.0

        val totalUnits = cols * rows * stackMultiplier
        val hasProjectorSpecs = projector.hasPhysicalSpecs
        val hasLensSpecs = activeLens?.hasPhysicalSpecs == true
        val hasPowerSpecs = projector.hasPowerSpecs

        val projectorWeightKg = if (hasProjectorSpecs) projector.weightKg.coerceAtLeast(0.0) else 0.0
        val lensWeightKg = if (hasLensSpecs) activeLens!!.weightKg.coerceAtLeast(0.0) else 0.0
        val cageWeightKg = if (hasProjectorSpecs) projector.estimatedCageWeightKg.coerceAtLeast(0.0) else 0.0
        val hasCompleteWeight = hasProjectorSpecs && hasLensSpecs
        val singleUnitRiggedWeightKg = if (hasCompleteWeight) projectorWeightKg + lensWeightKg + cageWeightKg else 0.0
        val perZoneRiggedWeightKg = singleUnitRiggedWeightKg * stackMultiplier
        val totalArrayRiggedWeightKg = singleUnitRiggedWeightKg * totalUnits

        val projWidthMm = if (hasProjectorSpecs) projector.widthMm else 0.0
        val projHeightMm = if (hasProjectorSpecs) projector.heightMm else 0.0
        val projDepthMm = if (hasProjectorSpecs) projector.depthMm else 0.0
        val lensProtrusionMm = if (hasLensSpecs) activeLens!!.protrusionMm.coerceAtLeast(0.0) else 0.0
        val totalDepthWithLensMm = if (hasProjectorSpecs && hasLensSpecs) projDepthMm + lensProtrusionMm else 0.0

        val singleUnitPowerWatts = if (hasPowerSpecs) projector.maxPowerWatts.coerceAtLeast(0) else 0
        val perZonePowerWatts = singleUnitPowerWatts * stackMultiplier
        val totalArrayPowerWatts = singleUnitPowerWatts * totalUnits
        val singleUnitAmps208V = if (hasPowerSpecs) projector.ratedAmps208V.coerceAtLeast(0.0) else 0.0
        val totalArrayAmps208V = singleUnitAmps208V * totalUnits
        val totalThermalBtuPerHour = if (hasPowerSpecs) (totalArrayPowerWatts * 3.41214).roundToInt() else 0

        // Side-by-Side Convergence optical H-shift feasibility check
        // Horizontal coordinates (CL, edges, pair spacing) reference the average lens position (midpoint) of each L+R pair.
        // Pair lens-to-lens separation is estimated from effective chassis width + 150 mm (~6 in) cage/airflow clearance.
        val hasSideConvergeShiftEstimate = config.stackingMode == StackingMode.SIDE_CONVERGE && hasProjectorSpecs
        val effectiveChassisWidthMm = if (config.orientation == ProjectorOrientation.LANDSCAPE) projWidthMm else projHeightMm
        val sideConvergePairSpacingMeters = if (hasSideConvergeShiftEstimate) {
            (effectiveChassisWidthMm + SIDE_CONVERGE_CAGE_CLEARANCE_MM) / 1000.0
        } else {
            0.0
        }
        val sideConvergeRequiredHShiftMeters = if (hasSideConvergeShiftEstimate) {
            sideConvergePairSpacingMeters / 2.0
        } else {
            0.0
        }
        val sideConvergeRequiredHShiftPercent = if (hasSideConvergeShiftEstimate && projImgW > 1e-6) {
            (sideConvergeRequiredHShiftMeters / projImgW) * 100.0
        } else {
            0.0
        }
        val isSideConvergeHShiftWithinLens = !hasSideConvergeShiftEstimate ||
            sideConvergeRequiredHShiftMeters <= hShiftTravelMeters + 1e-6

        val advisories = buildAdvisories(
            cols = cols,
            rows = rows,
            screenW = screenW,
            screenH = screenH,
            projectedTotalW = projectedTotalW,
            projectedTotalH = projectedTotalH,
            horizontalOvershootMeters = horizontalOvershootMeters,
            horizontalOvershootSide = config.horizontalOvershootSide,
            hBlendPercent = hBlendPercent,
            vBlendPercent = vBlendPercent,
            isThrowWithinLensRange = isThrowWithinLensRange,
            activeThrowRatio = activeThrowRatio,
            lensMinTr = lensMinTr,
            lensMaxTr = lensMaxTr,
            lensLabel = activeLens?.model ?: projector.name,
            luminanceFootLamberts = luminanceFootLamberts,
            verticalOverscanMeters = verticalOverscanMeters,
            stackingMode = config.stackingMode,
            doubleStackLumens = config.doubleStackLumens,
            hasSideConvergeShiftEstimate = hasSideConvergeShiftEstimate,
            sideConvergeRequiredHShiftMeters = sideConvergeRequiredHShiftMeters,
            sideConvergeRequiredHShiftPercent = sideConvergeRequiredHShiftPercent,
            hShiftTravelMeters = hShiftTravelMeters,
            effHShiftPct = effHShiftPct,
            isSideConvergeHShiftWithinLens = isSideConvergeHShiftWithinLens,
        )

        val recommendedColsCount = recommendedCols(config)

        return ProjectionResult(
            effResWidth = effResW,
            effResHeight = effResH,
            totalProjectors = totalUnits,
            recommendedCols = recommendedColsCount,
            screenAspectRatio = screenW / screenH,
            projImageWidthMeters = projImgW,
            projImageHeightMeters = projImgH,
            projectedTotalWidthMeters = projectedTotalW,
            projectedTotalHeightMeters = projectedTotalH,
            horizontalOvershootMeters = horizontalOvershootMeters,
            horizontalOvershootLeftMeters = horizontalOvershootLeftMeters,
            horizontalOvershootRightMeters = horizontalOvershootRightMeters,
            verticalOverscanMeters = verticalOverscanMeters,
            hBlendSeams = hSeams,
            vBlendSeams = vSeams,
            hBlendPercent = hBlendPercent,
            vBlendPercent = vBlendPercent,
            hBlendWidthMeters = hBlendWidthMeters,
            vBlendHeightMeters = vBlendHeightMeters,
            hBlendPixels = hBlendPixels,
            vBlendPixels = vBlendPixels,
            compositeResWidth = compositeResW,
            compositeResHeight = compositeResH,
            totalMegapixels = totalMegapixels,
            pixelPitchMm = pixelPitchMm,
            pixelsPerInch = pixelsPerInch,
            minThrowMeters = minThrowMeters,
            maxThrowMeters = maxThrowMeters,
            activeThrowMeters = activeThrowMeters,
            activeThrowRatio = activeThrowRatio,
            isThrowWithinLensRange = isThrowWithinLensRange,
            hFovDegrees = hFovDegrees,
            vFovDegrees = vFovDegrees,
            vShiftTravelMeters = vShiftTravelMeters,
            hShiftTravelMeters = hShiftTravelMeters,
            effectiveHShiftPercent = effHShiftPct,
            hasSideConvergeShiftEstimate = hasSideConvergeShiftEstimate,
            sideConvergePairSpacingMeters = sideConvergePairSpacingMeters,
            sideConvergeRequiredHShiftMeters = sideConvergeRequiredHShiftMeters,
            sideConvergeRequiredHShiftPercent = sideConvergeRequiredHShiftPercent,
            isSideConvergeHShiftWithinLens = isSideConvergeHShiftWithinLens,
            centerSpacingXMeters = centerSpacingX,
            centerSpacingYMeters = centerSpacingY,
            endToClosestLensXMeters = endToClosestLensX,
            leftOuterLensToEdgeMeters = leftOuterLensToEdgeX,
            rightOuterLensToEdgeMeters = rightOuterLensToEdgeX,
            closestLensToCenterXMeters = closestLensToCenterX,
            closestLensToCenterSignedXMeters = closestLensToCenterSignedX,
            nearestOffCenterLensXMeters = nearestOffCenterLensX,
            hasProjectorSpecs = hasProjectorSpecs,
            hasLensSpecs = hasLensSpecs,
            hasPowerSpecs = hasPowerSpecs,
            projectorWeightKg = projectorWeightKg,
            lensWeightKg = lensWeightKg,
            estimatedCageWeightKg = cageWeightKg,
            singleUnitRiggedWeightKg = singleUnitRiggedWeightKg,
            perZoneRiggedWeightKg = perZoneRiggedWeightKg,
            totalArrayRiggedWeightKg = totalArrayRiggedWeightKg,
            projectorWidthMm = projWidthMm,
            projectorHeightMm = projHeightMm,
            projectorDepthMm = projDepthMm,
            lensProtrusionMm = lensProtrusionMm,
            totalDepthWithLensMm = totalDepthWithLensMm,
            singleUnitPowerWatts = singleUnitPowerWatts,
            perZonePowerWatts = perZonePowerWatts,
            totalArrayPowerWatts = totalArrayPowerWatts,
            singleUnitAmps208V = singleUnitAmps208V,
            totalArrayAmps208V = totalArrayAmps208V,
            totalThermalBtuPerHour = totalThermalBtuPerHour,
            illuminanceLux = illuminanceLux,
            luminanceNits = luminanceNits,
            luminanceFootLamberts = luminanceFootLamberts,
            brightnessGrade = brightnessGrade,
            rigPoints = rigPoints,
            advisories = advisories,
        )
    }

    private fun buildAdvisories(
        cols: Int,
        rows: Int,
        screenW: Double,
        screenH: Double,
        projectedTotalW: Double,
        projectedTotalH: Double,
        horizontalOvershootMeters: Double,
        horizontalOvershootSide: HorizontalOvershootSide,
        hBlendPercent: Double,
        vBlendPercent: Double,
        isThrowWithinLensRange: Boolean,
        activeThrowRatio: Double,
        lensMinTr: Double,
        lensMaxTr: Double,
        lensLabel: String,
        luminanceFootLamberts: Double,
        verticalOverscanMeters: Double,
        stackingMode: StackingMode,
        doubleStackLumens: Boolean,
        hasSideConvergeShiftEstimate: Boolean,
        sideConvergeRequiredHShiftMeters: Double,
        sideConvergeRequiredHShiftPercent: Double,
        hShiftTravelMeters: Double,
        effHShiftPct: Double,
        isSideConvergeHShiftWithinLens: Boolean,
    ): List<EngineeringAdvisory> {
        val list = mutableListOf<EngineeringAdvisory>()

        if (cols > 1 && hBlendPercent < 0.0) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.CRITICAL,
                title = "Horizontal Under-Coverage Gap",
                detail = "Array falls short by ${String.format("%.1f", abs(hBlendPercent))}% per seam. Add another column or adjust minimum overlap in Settings."
            )
        } else if (cols == 1 && projectedTotalW < screenW - 0.03) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.CRITICAL,
                title = "Single Projector Underscan",
                detail = "1 projector cannot fill this aspect ratio without cropping. Increase horizontal projector count."
            )
        }

        if (projectedTotalH < screenH - 0.03) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.CRITICAL,
                title = "Vertical Underscan",
                detail = "Projected height is smaller than screen height. Add a vertical row or adjust minimum overlap in Settings."
            )
        }

        if (!isThrowWithinLensRange) {
            val rangeDesc = if (abs(lensMaxTr - lensMinTr) < 0.005) {
                "${String.format("%.2f:1", lensMinTr)} fixed"
            } else {
                "${String.format("%.2f–%.2f:1", lensMinTr, lensMaxTr)}"
            }
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.CRITICAL,
                title = "Throw Ratio Outside Selected Lens",
                detail = "Required ${String.format("%.2f:1", activeThrowRatio)} falls outside $lensLabel ($rangeDesc). Select a different lens."
            )
        }

        if (hasSideConvergeShiftEstimate) {
            if (!isSideConvergeHShiftWithinLens) {
                list += EngineeringAdvisory(
                    severity = AdvisorySeverity.WARNING,
                    title = "Side-by-Side H-Shift Exceeds Lens Limit",
                    detail = "Est. ±${String.format(java.util.Locale.US, "%.2f", sideConvergeRequiredHShiftMeters)} m (±${String.format(java.util.Locale.US, "%.1f", sideConvergeRequiredHShiftPercent)}%) per unit exceeds $lensLabel H-shift (±${String.format(java.util.Locale.US, "%.2f", hShiftTravelMeters)} m / ±${String.format(java.util.Locale.US, "%.0f", effHShiftPct)}%). Toe-in/warping, double stacking, or a wider image may be required."
                )
            } else if (effHShiftPct > 0.0 && sideConvergeRequiredHShiftPercent >= effHShiftPct * 0.85) {
                list += EngineeringAdvisory(
                    severity = AdvisorySeverity.INFO,
                    title = "Tight Side-by-Side H-Shift Headroom",
                    detail = "Est. ±${String.format(java.util.Locale.US, "%.2f", sideConvergeRequiredHShiftMeters)} m (±${String.format(java.util.Locale.US, "%.1f", sideConvergeRequiredHShiftPercent)}%) uses most of $lensLabel ±${String.format(java.util.Locale.US, "%.0f", effHShiftPct)}% H-shift travel (reduced further if vertical shift is also applied)."
                )
            }
        }

        if (cols > 1 && hBlendPercent in 0.0..9.99) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.WARNING,
                title = "Narrow Horizontal Overlap (${String.format("%.1f", hBlendPercent)}%)",
                detail = "Horizontal overlap is below 10% of single-projector width."
            )
        } else if (cols > 1 && hBlendPercent > 35.0) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.WARNING,
                title = "High Horizontal Overlap (${String.format("%.1f", hBlendPercent)}%)",
                detail = "Horizontal overlap exceeds 35%. Enable Horizontal Overshoot in Settings to minimize blend regions."
            )
        }

        if (rows > 1 && vBlendPercent in 0.0..9.99) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.WARNING,
                title = "Narrow Vertical Overlap (${String.format("%.1f", vBlendPercent)}%)",
                detail = "Vertical overlap is below 10% of single-projector height."
            )
        }

        if (horizontalOvershootMeters > 0.02) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.INFO,
                title = "Horizontal Overshoot (${horizontalOvershootSide.shortLabel})",
                detail = "Array overshoots screen width by ${String.format("%.2f", horizontalOvershootMeters)} m (${String.format("%.1f", horizontalOvershootMeters / METERS_PER_FOOT)} ft) to minimize blend seams to ${String.format("%.1f", hBlendPercent)}%."
            )
        }

        if (verticalOverscanMeters > 0.05) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.INFO,
                title = "Vertical Overscan",
                detail = "Projected array height exceeds screen height by ${String.format("%.2f", verticalOverscanMeters)} m (${String.format("%.1f", verticalOverscanMeters / METERS_PER_FOOT)} ft)."
            )
        }

        val displayedLuminanceFl = (luminanceFootLamberts * 10.0).roundToInt() / 10.0
        if (displayedLuminanceFl < CRITICAL_LUMINANCE_FL) {
            val detail = when {
                stackingMode == StackingMode.SINGLE ->
                    "Critically low surface luminance (below 40 fL minimum; 50–70 fL is ideal). Upgrade to higher-lumen projectors, double stack / side converge, or reduce screen size."
                !doubleStackLumens ->
                    "Critically low surface luminance (below 40 fL minimum; 50–70 fL is ideal) based on 1× single-projector lumens for redundancy. Enable 'Double Lumens' in Settings if stacking for brightness, or use higher-lumen projectors."
                else ->
                    "Critically low surface luminance (below 40 fL minimum; 50–70 fL is ideal) even with 2× ${stackingMode.label.lowercase()} lumens. Upgrade to higher-lumen projectors, increase screen gain, or reduce screen size."
            }
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.CRITICAL,
                title = "Critical Low Luminance (${String.format("%.1f", luminanceFootLamberts)} fL < 40 fL)",
                detail = detail,
            )
        } else if (displayedLuminanceFl < RECOMMENDED_LUMINANCE_FL) {
            val detail = when {
                stackingMode == StackingMode.SINGLE ->
                    "Low surface luminance (below the 50–70 fL ideal range). Consider higher-lumen projectors, double stacking / side converge, or higher screen gain."
                !doubleStackLumens ->
                    "Low surface luminance (below the 50–70 fL ideal range) based on 1× single-projector lumens for redundancy. Enable 'Double Lumens' in Settings if stacking for brightness, or use higher-lumen projectors."
                else ->
                    "Low surface luminance (below the 50–70 fL ideal range) even with 2× ${stackingMode.label.lowercase()} lumens. Consider higher-lumen projectors or higher screen gain."
            }
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.WARNING,
                title = "Low Surface Luminance (${String.format("%.1f", luminanceFootLamberts)} fL < 50 fL)",
                detail = detail,
            )
        }

        if (list.isEmpty()) {
            list += EngineeringAdvisory(
                severity = AdvisorySeverity.NOMINAL,
                title = "Optical Geometry Nominal",
                detail = "Blend margins, lens throw window, and surface luminance are within professional AV tolerances."
            )
        }

        return list
    }
}
