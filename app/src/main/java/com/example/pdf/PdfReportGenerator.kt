package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.domain.AdvisorySeverity
import com.example.domain.BrightnessGrade
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectionEngine
import com.example.domain.ProjectionResult
import com.example.domain.StackingMode
import com.example.domain.UnitFormatter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object PdfReportGenerator {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN = 32f

    private val colorHeaderBg = Color.parseColor("#0B1120")
    private val colorCyan = Color.parseColor("#0284C7")
    private val colorCyanLight = Color.parseColor("#E0F2FE")
    private val colorAmber = Color.parseColor("#D97706")
    private val colorAmberFill = Color.parseColor("#44F59E0B")
    private val colorEmerald = Color.parseColor("#059669")
    private val colorCoral = Color.parseColor("#E11D48")
    private val colorInk = Color.parseColor("#0F172A")
    private val colorMuted = Color.parseColor("#475569")
    private val colorBorder = Color.parseColor("#CBD5E1")
    private val colorPanelBg = Color.parseColor("#F8FAFC")
    private val colorDiagramBg = Color.parseColor("#F1F5F9")

    private val channelColors = intArrayOf(
        Color.parseColor("#0284C7"),
        Color.parseColor("#2563EB"),
        Color.parseColor("#4F46E5"),
        Color.parseColor("#059669"),
        Color.parseColor("#7C3AED"),
        Color.parseColor("#0D9488"),
        Color.parseColor("#0369A1"),
        Color.parseColor("#16A34A"),
    )

    fun generateReportFile(
        context: Context,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = config.projectName
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "projection_spec" }
        val outFile = File(reportsDir, "pj_blend_${safeName}.pdf")

        val document = PdfDocument()
        try {
            val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page1 = document.startPage(page1Info)
            drawPage1(page1.canvas, config, result, unit)
            document.finishPage(page1)

            val page2Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
            val page2 = document.startPage(page2Info)
            drawPage2(page2.canvas, config, result, unit)
            document.finishPage(page2)

            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }
        return outFile
    }

    fun renderPreviewBitmaps(file: File, scale: Float = 1.6f): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val w = (page.width * scale).toInt()
                        val h = (page.height * scale).toInt()
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps += bmp
                    }
                }
            }
        }
        return bitmaps
    }

    private fun drawPage1(
        canvas: Canvas,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ) {
        canvas.drawColor(Color.WHITE)
        val contentW = PAGE_WIDTH - MARGIN * 2

        drawHeaderBanner(
            canvas = canvas,
            title = config.projectName.ifBlank { "Projection Mapping Specification" },
            subtitle = "${config.venueName.ifBlank { "AV Engineering Spec" }}  ·  Prepared by ${config.preparedBy.ifBlank { "AV Engineering" }}",
            rightBadge = "UNITS: ${unit.name}  ·  ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}",
        )

        var y = 96f
        val kpiGap = 8f
        val kpiW = (contentW - kpiGap * 3) / 4f
        val kpiH = 54f

        drawKpiBox(
            canvas,
            RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "SCREEN SURFACE",
            "${UnitFormatter.formatLengthCompact(config.screenWidthMeters, unit)} × ${UnitFormatter.formatLengthCompact(config.screenHeightMeters, unit)}",
            "AR ${String.format(Locale.US, "%.2f:1", result.screenAspectRatio)} · Gain ${String.format(Locale.US, "%.2f", config.screenGain)}",
            colorCyan,
        )
        drawKpiBox(
            canvas,
            RectF(MARGIN + (kpiW + kpiGap), y, MARGIN + kpiW * 2 + kpiGap, y + kpiH),
            "ARRAY & CANVAS",
            "${config.cols}×${config.rows} (${result.totalProjectors} Proj)",
            "${result.compositeResWidth}×${result.compositeResHeight}px (${String.format(Locale.US, "%.1f", result.totalMegapixels)} MP)",
            colorCyan,
        )
        drawKpiBox(
            canvas,
            RectF(MARGIN + (kpiW + kpiGap) * 2, y, MARGIN + kpiW * 3 + kpiGap * 2, y + kpiH),
            "THROW DISTANCE",
            UnitFormatter.formatLength(result.activeThrowMeters, unit, 2),
            "Ratio ${UnitFormatter.formatRatio(result.activeThrowRatio)} · HFOV ${String.format(Locale.US, "%.1f°", result.hFovDegrees)}",
            if (result.isThrowWithinLensRange) colorEmerald else colorCoral,
        )
        drawKpiBox(
            canvas,
            RectF(MARGIN + (kpiW + kpiGap) * 3, y, MARGIN + contentW, y + kpiH),
            "LUMINANCE",
            "${String.format(Locale.US, "%.1f", result.luminanceFootLamberts)} fL",
            "${String.format(Locale.US, "%.0f", result.luminanceNits)} nits · ${result.brightnessGrade.label.substringBefore(" (")}",
            when (result.brightnessGrade) {
                BrightnessGrade.CRITICAL_LOW -> colorCoral
                BrightnessGrade.LOW -> colorAmber
                BrightnessGrade.IDEAL, BrightnessGrade.HIGH_OUTPUT -> colorEmerald
            },
        )

        y += kpiH + 16f

        val isSideConvergePage1 = config.stackingMode == StackingMode.SIDE_CONVERGE
        drawSectionTitle(
            canvas,
            MARGIN,
            y,
            if (isSideConvergePage1) {
                "1. FRONT ELEVATION — EDGE-BLENDING & PAIR AVERAGE LENS CENTERS"
            } else {
                "1. FRONT ELEVATION — EDGE-BLENDING & RIGGING CENTERS"
            },
        )
        y += 10f
        val frontRect = RectF(MARGIN, y, MARGIN + contentW, y + 235f)
        drawPdfFrontBlendDiagram(canvas, frontRect, config, result, unit)
        y = frontRect.bottom + 16f

        val planW = contentW * 0.58f
        val lowerDiagramH = 220f

        drawSectionTitle(
            canvas,
            MARGIN,
            y,
            if (isSideConvergePage1) "2. TOP-DOWN THROW PLAN (DUAL-LENS CONVERGENCE)" else "2. TOP-DOWN THROW PLAN",
        )
        drawSectionTitle(canvas, MARGIN + planW + 10f, y, "3. SIDE ELEVATION & SHIFT")
        y += 10f

        drawPdfTopPlanDiagram(
            canvas,
            RectF(MARGIN, y, MARGIN + planW, y + lowerDiagramH),
            config,
            result,
            unit,
        )
        drawPdfSideElevationDiagram(
            canvas,
            RectF(MARGIN + planW + 10f, y, MARGIN + contentW, y + lowerDiagramH),
            config,
            result,
            unit,
        )
        y += lowerDiagramH + 14f

        drawAdvisorySummaryStrip(canvas, RectF(MARGIN, y, MARGIN + contentW, y + 66f), result)

        drawFooter(canvas, "PJ Blend AV Projection Engineering Report", "Page 1 of 2")
    }

    private fun drawPage2(
        canvas: Canvas,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ) {
        canvas.drawColor(Color.WHITE)
        val contentW = PAGE_WIDTH - MARGIN * 2

        drawHeaderBanner(
            canvas = canvas,
            title = "${config.projectName.ifBlank { "Projection Specification" }} — Data & Rigging",
            subtitle = "Projector: ${config.projector.name}  ·  ${config.cols}×${config.rows} ${config.orientation.label}",
            rightBadge = "ENGINEERING SCHEDULE",
        )

        var y = 88f
        val colGap = 12f
        val colW = (contentW - colGap) / 2f
        val rightX = MARGIN + colW + colGap

        // Row 1: Screen & Optics
        val leftY1 = drawKeyValueTable(
            canvas = canvas,
            x = MARGIN,
            startY = y,
            width = colW,
            title = "SCREEN & CANVAS",
            rows = listOf(
                "Physical Width" to UnitFormatter.formatLength(config.screenWidthMeters, unit, 2),
                "Physical Height" to UnitFormatter.formatLength(config.screenHeightMeters, unit, 2),
                "Screen Aspect Ratio" to String.format(Locale.US, "%.2f:1", result.screenAspectRatio),
                "Screen Gain" to String.format(Locale.US, "%.2f", config.screenGain),
                "Canvas Resolution" to "${result.compositeResWidth} × ${result.compositeResHeight} px",
                "Total Megapixels" to String.format(Locale.US, "%.2f MP", result.totalMegapixels),
                "Pixel Pitch / Density" to String.format(Locale.US, "%.2f mm · %.1f PPI", result.pixelPitchMm, result.pixelsPerInch),
            ),
        )

        val rightY1 = drawKeyValueTable(
            canvas = canvas,
            x = rightX,
            startY = y,
            width = colW,
            title = "PROJECTOR & THROW OPTICS",
            rows = listOf(
                "Model / Preset" to config.projector.name.take(28),
                "Selected Lens" to (config.selectedLens?.model ?: if (config.projector.isGeneric) "Custom Throw" else "Standard").take(28),
                "Active Resolution" to "${result.effResWidth} × ${result.effResHeight} (${config.orientation.label})",
                "Lens Throw Range" to (config.selectedLens?.ratioRangeLabel ?: "Custom"),
                "Active Throw Ratio" to UnitFormatter.formatRatio(result.activeThrowRatio),
                "Active Throw Distance" to UnitFormatter.formatLength(result.activeThrowMeters, unit, 2),
                "FOV (H × V) / V-Shift" to String.format(Locale.US, "%.1f° × %.1f° · ±%s", result.hFovDegrees, result.vFovDegrees, UnitFormatter.formatLengthCompact(result.vShiftTravelMeters, unit)),
            ),
        )

        // Row 2: Brightness & Blending/Lens Spacing
        val row2Y = max(leftY1, rightY1) + 8f
        val leftY2 = drawKeyValueTable(
            canvas = canvas,
            x = MARGIN,
            startY = row2Y,
            width = colW,
            title = "BRIGHTNESS & PHOTOMETRICS",
            rows = buildList {
                add("Per-Projector Output" to UnitFormatter.formatLumens(config.projector.ansiLumens))
                if (config.stackingMode != StackingMode.SINGLE) {
                    if (config.doubleStackLumens) {
                        add(
                            "Per-Zone Converged (2×)" to "${UnitFormatter.formatLumens(config.projector.ansiLumens * config.stackingMode.projectorsPerZone)} (${config.stackingMode.shortLabel})"
                        )
                    } else {
                        add(
                            "Luminance Basis" to "1× Single Projector Only (Redundant Backup)"
                        )
                    }
                }
                add("Surface Illuminance" to String.format(Locale.US, "%.0f lux", result.illuminanceLux))
                add("Surface Luminance (SI)" to String.format(Locale.US, "%.1f cd/m² (nits)", result.luminanceNits))
                add("Foot-Lamberts" to String.format(Locale.US, "%.1f fL", result.luminanceFootLamberts))
                add("Venue Rating" to result.brightnessGrade.label)
            },
        )

        val hBlendSummary = if (result.hBlendSeams > 0) {
            "${UnitFormatter.formatPercent(result.hBlendPercent)} · ${result.hBlendPixels}px · ${UnitFormatter.formatLengthCompact(result.hBlendWidthMeters, unit)}"
        } else {
            "None (1 col)"
        }
        val vBlendSummary = if (result.vBlendSeams > 0) {
            "${UnitFormatter.formatPercent(result.vBlendPercent)} · ${result.vBlendPixels}px · ${UnitFormatter.formatLengthCompact(result.vBlendHeightMeters, unit)}"
        } else {
            "None (1 row)"
        }
        val isAsymmetricPdf = kotlin.math.abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01
        val closestToClValue = when {
            isAsymmetricPdf -> UnitFormatter.formatCenterOffset(result.closestLensToCenterSignedXMeters, unit, 2)
            result.closestLensToCenterXMeters < 0.005 -> if (config.cols > 1) {
                "On CL (next ${UnitFormatter.formatLengthCompact(result.nearestOffCenterLensXMeters, unit)})"
            } else {
                "On CL (${UnitFormatter.formatLength(0.0, unit, 1)})"
            }
            else -> UnitFormatter.formatLength(result.closestLensToCenterXMeters, unit, 2)
        }
        val outerEdgeValue = if (isAsymmetricPdf) {
            "L ${UnitFormatter.formatLengthCompact(result.leftOuterLensToEdgeMeters, unit)} · R ${UnitFormatter.formatLengthCompact(result.rightOuterLensToEdgeMeters, unit)}"
        } else {
            UnitFormatter.formatLength(result.endToClosestLensXMeters, unit, 2)
        }
        val overshootModeValue = if (config.horizontalOvershootEnabled) {
            val ovAmt = if (result.horizontalOvershootMeters > 0.005) {
                "+${UnitFormatter.formatLengthCompact(result.horizontalOvershootMeters, unit)} "
            } else {
                ""
            }
            "${ovAmt}${config.horizontalOvershootSide.shortLabel} (Max ${UnitFormatter.formatPercent(config.maxBlendPercent)})"
        } else {
            "Exact Fit · ${config.stackingMode.shortLabel} (${result.totalProjectors}u)"
        }

        val isSideConverge = config.stackingMode == StackingMode.SIDE_CONVERGE
        val rightY2 = drawKeyValueTable(
            canvas = canvas,
            x = rightX,
            startY = row2Y,
            width = colW,
            title = if (isSideConverge) "BLENDING & PAIR LENS SPACING (AVG CL)" else "BLENDING & LENS SPACING",
            rows = buildList {
                add("Overshoot / Stacking" to overshootModeValue)
                add("Per-Projector Image" to "${UnitFormatter.formatLengthCompact(result.projImageWidthMeters, unit)} × ${UnitFormatter.formatLengthCompact(result.projImageHeightMeters, unit)}")
                add("H-Blend (${result.hBlendSeams} seams)" to hBlendSummary)
                add("V-Blend (${result.vBlendSeams} seams)" to vBlendSummary)
                add(
                    (if (isSideConverge) "Between Pair Centers (Avg)" else "Distance Between Lenses") to if (config.cols > 1) {
                        UnitFormatter.formatLength(result.centerSpacingXMeters, unit, 2)
                    } else {
                        if (isSideConverge) "Single pair" else "Single projector"
                    }
                )
                add((if (isSideConverge) "Closest Pair Center to CL" else "Closest Lens to Center (CL)") to closestToClValue)
                add((if (isSideConverge) "Outer Pair Center to Edge" else "Outer Lens to Screen Edge") to outerEdgeValue)
                if (isSideConverge) {
                    val shiftVal = if (result.hasSideConvergeShiftEstimate) {
                        "±${UnitFormatter.formatLengthCompact(result.sideConvergeRequiredHShiftMeters, unit)} (${String.format(Locale.US, "%.1f", result.sideConvergeRequiredHShiftPercent)}%) / ±${String.format(Locale.US, "%.0f", result.effectiveHShiftPercent)}%"
                    } else {
                        "--"
                    }
                    add("Side-by-Side H-Shift (Est.)" to shiftVal)
                }
            },
        )

        // Row 3: Physical Specs, Weights, Lens Protrusion & Electrical Power Requirements
        val row3Y = max(leftY2, rightY2) + 8f
        val leftY3 = drawKeyValueTable(
            canvas = canvas,
            x = MARGIN,
            startY = row3Y,
            width = colW,
            title = "PHYSICAL SPECS, WEIGHTS & LENS CLEARANCE",
            rows = listOf(
                "Projector Weight (Body)" to if (result.hasProjectorSpecs) UnitFormatter.formatWeight(result.projectorWeightKg, unit) else "--",
                "Lens Weight" to if (result.hasLensSpecs) UnitFormatter.formatWeight(result.lensWeightKg, unit) else "--",
                "Est. Projector Cage Weight" to if (result.hasProjectorSpecs) UnitFormatter.formatWeight(result.estimatedCageWeightKg, unit) else "--",
                "Rigged Weight (Unit / Array)" to if (result.hasCompleteRiggedWeight) {
                    "${UnitFormatter.formatWeightCompact(result.singleUnitRiggedWeightKg, unit)} / ${UnitFormatter.formatWeightCompact(result.totalArrayRiggedWeightKg, unit)}"
                } else {
                    "--"
                },
                "Projector Chassis (W×H×D)" to if (result.hasProjectorSpecs) {
                    UnitFormatter.formatChassisDimensions(result.projectorWidthMm, result.projectorHeightMm, result.projectorDepthMm, unit)
                } else {
                    "--"
                },
                "Lens Protrusion / Tot. Depth" to when {
                    result.hasTotalDepthWithLens -> "+${UnitFormatter.formatSmallLength(result.lensProtrusionMm, unit)} (${UnitFormatter.formatSmallLength(result.totalDepthWithLensMm, unit)} tot)"
                    result.hasLensSpecs -> "+${UnitFormatter.formatSmallLength(result.lensProtrusionMm, unit)} / --"
                    else -> "--"
                },
            ),
        )

        val rightY3 = drawKeyValueTable(
            canvas = canvas,
            x = rightX,
            startY = row3Y,
            width = colW,
            title = "ELECTRICAL POWER REQUIREMENTS",
            rows = listOf(
                "Max Power / Projector" to if (result.hasPowerSpecs) UnitFormatter.formatPowerWithKw(result.singleUnitPowerWatts) else "--",
                "Supply Voltage / Circuit" to if (result.hasPowerSpecs) config.projector.powerVoltageSpec.take(28) else "--",
                "Rated Current (@ 208V)" to if (result.hasPowerSpecs) "${UnitFormatter.formatAmps(result.singleUnitAmps208V)} / projector" else "--",
                "Per-Zone Power (${config.stackingMode.shortLabel})" to if (result.hasPowerSpecs) UnitFormatter.formatPowerWithKw(result.perZonePowerWatts) else "--",
                "Total Array Power (${result.totalProjectors}u)" to if (result.hasPowerSpecs) {
                    "${UnitFormatter.formatPowerWithKw(result.totalArrayPowerWatts)} · ${UnitFormatter.formatAmps(result.totalArrayAmps208V)}"
                } else {
                    "--"
                },
                "Est. Thermal Heat Load" to if (result.hasPowerSpecs) UnitFormatter.formatBtuPerHour(result.totalThermalBtuPerHour) else "--",
            ),
        )

        y = max(leftY3, rightY3) + 12f

        drawSectionTitle(
            canvas,
            MARGIN,
            y,
            if (isSideConverge) {
                "PER-PAIR RIGGING SCHEDULE — AVG LENS MIDPOINT (CL, OUTER EDGE, PAIR Δ, LOAD & PWR)"
            } else {
                "PER-PROJECTOR RIGGING SCHEDULE (CL OFFSET, OUTER EDGE, LENS Δ, ZONE LOAD & POWER)"
            },
        )
        y += 8f
        y = drawRiggingScheduleTable(canvas, MARGIN, y, contentW, config.stackingMode, result, unit) + 10f

        if (y < PAGE_HEIGHT - 82f) {
            val notesBottom = min(PAGE_HEIGHT - 38f, y + 58f)
            drawNotesBox(canvas, RectF(MARGIN, y, MARGIN + contentW, notesBottom), config.engineeringNotes)
        }

        drawFooter(canvas, "PJ Blend AV Projection Engineering Report", "Page 2 of 2")
    }

    private fun drawHeaderBanner(
        canvas: Canvas,
        title: String,
        subtitle: String,
        rightBadge: String,
    ) {
        val bgPaint = Paint().apply { color = colorHeaderBg }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 80f, bgPaint)

        val accentPaint = Paint().apply { color = colorCyan }
        canvas.drawRect(0f, 77f, PAGE_WIDTH.toFloat(), 80f, accentPaint)

        val titlePaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(title.take(48), MARGIN, 36f, titlePaint)

        val subPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#94A3B8")
            textSize = 9.5f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText(subtitle.take(76), MARGIN, 54f, subPaint)

        val badgePaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#38BDF8")
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(rightBadge, PAGE_WIDTH - MARGIN, 34f, badgePaint)

        val brandPaint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#F59E0B")
            textSize = 8f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("PJ BLEND AV ENGINEERING", PAGE_WIDTH - MARGIN, 54f, brandPaint)
    }

    private fun drawKpiBox(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        accentColor: Int,
    ) {
        val bgPaint = Paint().apply { color = colorPanelBg }
        val borderPaint = Paint().apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val barPaint = Paint().apply { color = accentColor }
        canvas.drawRoundRect(rect, 5f, 5f, bgPaint)
        canvas.drawRoundRect(rect, 5f, 5f, borderPaint)
        canvas.drawRect(rect.left, rect.top + 4f, rect.left + 3f, rect.bottom - 4f, barPaint)

        val lblPaint = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 7f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val valPaint = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 12.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 7.2f
            typeface = Typeface.SANS_SERIF
        }
        canvas.drawText(label, rect.left + 9f, rect.top + 14f, lblPaint)
        canvas.drawText(value, rect.left + 9f, rect.top + 31f, valPaint)
        canvas.drawText(sub, rect.left + 9f, rect.top + 44f, subPaint)
    }

    private fun drawSectionTitle(canvas: Canvas, x: Float, y: Float, text: String) {
        val paint = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(text, x, y, paint)
    }

    private fun drawPdfFrontBlendDiagram(
        canvas: Canvas,
        box: RectF,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ) {
        drawDiagramFrame(canvas, box)

        val padL = 44f
        val padR = 20f
        val padT = 26f
        val padB = 48f
        val availW = box.width() - padL - padR
        val availH = box.height() - padT - padB

        val minWorldX = min(0.0, result.rigPoints.minOfOrNull { it.leftMeters } ?: 0.0)
        val maxWorldX = max(config.screenWidthMeters, result.rigPoints.maxOfOrNull { it.rightMeters } ?: config.screenWidthMeters)
        val worldW = (maxWorldX - minWorldX).coerceAtLeast(0.5)
        val worldH = max(config.screenHeightMeters, result.projectedTotalHeightMeters).coerceAtLeast(0.5)
        val scale = min(availW / worldW.toFloat(), availH / worldH.toFloat())

        val totalPxW = worldW.toFloat() * scale
        val screenPxW = config.screenWidthMeters.toFloat() * scale
        val screenPxH = config.screenHeightMeters.toFloat() * scale
        val worldOriginX = box.left + padL + (availW - totalPxW) / 2f
        val originX = worldOriginX + (-minWorldX).toFloat() * scale
        val originY = box.top + padT + (availH - screenPxH) / 2f

        fun sx(m: Double) = originX + m.toFloat() * scale
        fun sy(mFromBot: Double) = originY + screenPxH - mFromBot.toFloat() * scale

        canvas.drawRect(originX, originY, originX + screenPxW, originY + screenPxH, Paint().apply { color = Color.WHITE })

        result.rigPoints.forEach { rig ->
            val ch = channelColors[(rig.index - 1) % channelColors.size]
            val r = RectF(sx(rig.leftMeters), sy(rig.topFromBottomMeters), sx(rig.rightMeters), sy(rig.bottomFromBottomMeters))
            canvas.drawRect(r, Paint().apply { color = Color.argb(26, Color.red(ch), Color.green(ch), Color.blue(ch)) })
            canvas.drawRect(r, Paint().apply {
                color = ch
                style = Paint.Style.STROKE
                strokeWidth = 1.1f
            })
        }

        val rigMap = result.rigPoints.associateBy { it.row to it.col }
        val hatchPaint = Paint().apply {
            color = colorAmber
            strokeWidth = 0.7f
            isAntiAlias = true
        }
        val blendFillPaint = Paint().apply { color = colorAmberFill }
        val blendBorderPaint = Paint().apply {
            color = colorAmber
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }

        for (r in 0 until config.rows) {
            for (c in 0 until config.cols - 1) {
                val lp = rigMap[r to c] ?: continue
                val rp = rigMap[r to (c + 1)] ?: continue
                val bL = max(lp.leftMeters, rp.leftMeters)
                val bR = min(lp.rightMeters, rp.rightMeters)
                if (bR > bL + 0.001) {
                    val zone = RectF(sx(bL), sy(lp.topFromBottomMeters), sx(bR), sy(lp.bottomFromBottomMeters))
                    drawPdfHatchedRect(canvas, zone, blendFillPaint, hatchPaint, blendBorderPaint)
                    if (r == 0 && zone.width() > 14f) {
                        val txtP = Paint().apply {
                            isAntiAlias = true
                            color = colorInk
                            textSize = 7.2f
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        }
                        canvas.drawText("${result.hBlendPixels}px", zone.centerX(), zone.centerY() + 2.5f, txtP)
                    }
                }
            }
        }
        for (r in 0 until config.rows - 1) {
            for (c in 0 until config.cols) {
                val tp = rigMap[r to c] ?: continue
                val bp = rigMap[(r + 1) to c] ?: continue
                val bBot = max(tp.bottomFromBottomMeters, bp.bottomFromBottomMeters)
                val bTop = min(tp.topFromBottomMeters, bp.topFromBottomMeters)
                if (bTop > bBot + 0.001) {
                    val zone = RectF(sx(tp.leftMeters), sy(bTop), sx(tp.rightMeters), sy(bBot))
                    drawPdfHatchedRect(canvas, zone, blendFillPaint, hatchPaint, blendBorderPaint)
                }
            }
        }

        // Overshoot highlights outside physical screen width
        val ovColor = Color.parseColor("#7C3AED")
        val ovFill = Paint().apply { color = Color.argb(30, 124, 58, 237) }
        val ovStroke = Paint().apply {
            color = ovColor
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(3.5f, 2.5f), 0f)
        }
        if (result.horizontalOvershootLeftMeters > 0.005) {
            val ovL = RectF(sx(-result.horizontalOvershootLeftMeters), originY, originX, originY + screenPxH)
            canvas.drawRect(ovL, ovFill)
            canvas.drawRect(ovL, ovStroke)
            if (ovL.width() > 14f) {
                drawPdfCompactBadge(canvas, ovL.centerX(), originY + 11f, "+${UnitFormatter.formatLengthCompact(result.horizontalOvershootLeftMeters, unit)}", ovColor)
            }
        }
        if (result.horizontalOvershootRightMeters > 0.005) {
            val ovR = RectF(originX + screenPxW, originY, sx(config.screenWidthMeters + result.horizontalOvershootRightMeters), originY + screenPxH)
            canvas.drawRect(ovR, ovFill)
            canvas.drawRect(ovR, ovStroke)
            if (ovR.width() > 14f) {
                drawPdfCompactBadge(canvas, ovR.centerX(), originY + 11f, "+${UnitFormatter.formatLengthCompact(result.horizontalOvershootRightMeters, unit)}", ovColor)
            }
        }

        canvas.drawRect(
            originX,
            originY,
            originX + screenPxW,
            originY + screenPxH,
            Paint().apply {
                color = colorCyan
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            },
        )

        // Screen Centerline (CL)
        val clX = sx(config.screenWidthMeters / 2.0)
        canvas.drawLine(
            clX,
            originY - 5f,
            clX,
            originY + screenPxH + 5f,
            Paint().apply {
                color = colorMuted
                strokeWidth = 0.7f
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            },
        )

        val lblPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subOffsetPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            color = colorMuted
            textSize = if (config.cols > 4) 6.0f else 6.8f
            typeface = Typeface.MONOSPACE
        }
        val guideDashPaint = Paint().apply {
            color = Color.argb(135, 71, 85, 105)
            strokeWidth = 0.6f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2.5f), 0f)
        }

        val bottomRow = result.rigPoints.filter { it.row == config.rows - 1 }.sortedBy { it.col }
        val track1Y = originY + screenPxH + 15f
        val track2Y = originY + screenPxH + 32f

        // Edge & Centerline vertical drop guides for CAD callouts
        canvas.drawLine(originX, originY + screenPxH, originX, track1Y + 4f, guideDashPaint)
        canvas.drawLine(clX, originY + screenPxH, clX, track1Y + 4f, guideDashPaint)

        result.rigPoints.forEach { rig ->
            val ch = channelColors[(rig.index - 1) % channelColors.size]
            val cx = sx(rig.centerXMeters)
            val cy = sy(rig.centerYMeters)
            val crossP = Paint().apply { color = ch; strokeWidth = 1f }
            canvas.drawLine(cx - 4f, cy, cx + 4f, cy, crossP)
            canvas.drawLine(cx, cy - 4f, cx, cy + 4f, crossP)

            lblPaint.color = ch
            lblPaint.textSize = if (config.cols > 5) 7.2f else 8.6f
            val frontTag = when (config.stackingMode) {
                StackingMode.SINGLE -> rig.label
                StackingMode.DOUBLE_STACK -> "${rig.label} (2×)"
                StackingMode.SIDE_CONVERGE -> "${rig.label} (L+R)"
            }
            canvas.drawText(frontTag, cx, cy - 6f, lblPaint)

            if (rig.row == config.rows - 1) {
                val offsetLabel = UnitFormatter.formatCenterOffsetCompact(rig.offsetFromCenterXMeters, unit)
                canvas.drawText(offsetLabel, cx, cy + 12f, subOffsetPaint)
                canvas.drawLine(cx, originY + screenPxH, cx, track2Y + 4f, guideDashPaint)
            }
        }

        // Track 1: Outer lens -> Screen Edge (amber) + Closest lens -> Center CL (emerald)
        val isAsymmetricFront = kotlin.math.abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01
        if (bottomRow.isNotEmpty()) {
            val firstLensX = sx(bottomRow.first().centerXMeters)
            drawPdfCompactDimCallout(
                canvas = canvas,
                x1 = originX,
                x2 = firstLensX,
                y = track1Y,
                label = "${if (isAsymmetricFront) "L-EDGE" else "EDGE"} ${UnitFormatter.formatLengthCompact(kotlin.math.abs(result.leftOuterLensToEdgeMeters), unit)}",
                color = colorAmber,
            )
            if (isAsymmetricFront && bottomRow.size >= 2) {
                val lastLensX = sx(bottomRow.last().centerXMeters)
                canvas.drawLine(originX + screenPxW, originY + screenPxH, originX + screenPxW, track1Y + 4f, guideDashPaint)
                drawPdfCompactDimCallout(
                    canvas = canvas,
                    x1 = lastLensX,
                    x2 = originX + screenPxW,
                    y = track1Y,
                    label = "R-EDGE ${UnitFormatter.formatLengthCompact(kotlin.math.abs(result.rightOuterLensToEdgeMeters), unit)}",
                    color = colorAmber,
                )
            }

            val targetClLens = if (isAsymmetricFront) {
                bottomRow.minByOrNull { kotlin.math.abs(it.offsetFromCenterXMeters) }
            } else {
                bottomRow.firstOrNull { it.offsetFromCenterXMeters > 0.005 }
            }
            if (targetClLens != null && kotlin.math.abs(targetClLens.offsetFromCenterXMeters) > 0.005) {
                val clPrefix = if (!isAsymmetricFront && result.closestLensToCenterXMeters < 0.005) "CL→NEXT" else "CL"
                drawPdfCompactDimCallout(
                    canvas = canvas,
                    x1 = clX,
                    x2 = sx(targetClLens.centerXMeters),
                    y = track1Y,
                    label = "$clPrefix ${UnitFormatter.formatLengthCompact(kotlin.math.abs(targetClLens.offsetFromCenterXMeters), unit)}",
                    color = colorEmerald,
                )
            } else {
                drawPdfCompactBadge(
                    canvas,
                    clX,
                    track1Y,
                    if (config.stackingMode == StackingMode.SIDE_CONVERGE) "PAIR ON CL (0)" else "LENS ON CL (0)",
                    colorEmerald,
                )
            }
        }

        // Track 2: Distance between adjacent lenses (cyan)
        if (bottomRow.size >= 2) {
            drawPdfCompactDimCallout(
                canvas = canvas,
                x1 = sx(bottomRow[0].centerXMeters),
                x2 = sx(bottomRow[1].centerXMeters),
                y = track2Y,
                label = "${if (config.stackingMode == StackingMode.SIDE_CONVERGE) "PAIR Δ" else "LENS Δ"} ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)}",
                color = colorCyan,
            )
        }

        drawPdfDimH(
            canvas,
            originX,
            originX + screenPxW,
            originY - 10f,
            "WIDTH ${UnitFormatter.formatLength(config.screenWidthMeters, unit, 2)}  ·  CANVAS ${result.compositeResWidth}×${result.compositeResHeight} px",
        )
        drawPdfDimV(
            canvas,
            worldOriginX - 12f,
            originY,
            originY + screenPxH,
            UnitFormatter.formatLength(config.screenHeightMeters, unit, 1),
        )
    }

    private fun drawPdfTopPlanDiagram(
        canvas: Canvas,
        box: RectF,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ) {
        drawDiagramFrame(canvas, box)

        val padL = 38f
        val padR = 14f
        val padT = 22f
        val padB = 54f
        val availW = box.width() - padL - padR
        val availH = box.height() - padT - padB

        val maxDepth = max(result.maxThrowMeters, result.activeThrowMeters).coerceAtLeast(1.0) * 1.1
        val minWorldX = min(0.0, result.rigPoints.minOfOrNull { it.leftMeters } ?: 0.0)
        val maxWorldX = max(config.screenWidthMeters, result.rigPoints.maxOfOrNull { it.rightMeters } ?: config.screenWidthMeters)
        val spanW = (maxWorldX - minWorldX).coerceAtLeast(1.0)
        val scale = min(availW / spanW.toFloat(), availH / maxDepth.toFloat())

        val totalPxW = spanW.toFloat() * scale
        val screenPxW = config.screenWidthMeters.toFloat() * scale
        val worldOriginX = box.left + padL + (availW - totalPxW) / 2f
        val originX = worldOriginX + (-minWorldX).toFloat() * scale
        val screenY = box.top + padT

        fun xOf(m: Double) = originX + m.toFloat() * scale
        fun yOf(d: Double) = screenY + d.toFloat() * scale

        if (!config.isCustomThrowMode && config.selectedLens?.isFixed != true) {
            val minY = yOf(result.minThrowMeters)
            val maxY = yOf(result.maxThrowMeters)
            canvas.drawRect(
                originX,
                minY,
                originX + screenPxW,
                max(maxY, minY + 2f),
                Paint().apply { color = Color.argb(26, 5, 150, 105) },
            )
        }

        val topRow = result.rigPoints.filter { it.row == 0 }
        val throwY = yOf(result.activeThrowMeters)

        // Screen Centerline (CL)
        val topClX = xOf(config.screenWidthMeters / 2.0)
        canvas.drawLine(
            topClX,
            screenY,
            topClX,
            throwY + 6f,
            Paint().apply {
                color = colorMuted
                strokeWidth = 0.7f
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            },
        )

        val isSideConverge = config.stackingMode == StackingMode.SIDE_CONVERGE
        val pairHalfW = 7.2f
        val pairGap = 2.0f
        val boxHalfH = 3.8f
        val barrelH = 4.2f
        val barrelW = 2.6f
        val lensTipY = throwY - boxHalfH - barrelH

        val dashedConeEffect = DashPathEffect(floatArrayOf(3.5f, 2.5f), 0f)
        topRow.forEach { rig ->
            val ch = channelColors[(rig.index - 1) % channelColors.size]
            val cx = xOf(rig.centerXMeters)
            val leftScreenX = xOf(rig.leftMeters)
            val rightScreenX = xOf(rig.rightMeters)

            if (isSideConverge) {
                val leftLensX = cx - pairGap / 2f - pairHalfW / 2f
                val rightLensX = cx + pairGap / 2f + pairHalfW / 2f

                // Left lens cone — solid outline
                val leftCone = Path().apply {
                    moveTo(leftLensX, lensTipY)
                    lineTo(leftScreenX, screenY)
                    lineTo(rightScreenX, screenY)
                    close()
                }
                canvas.drawPath(leftCone, Paint().apply { color = Color.argb(24, Color.red(ch), Color.green(ch), Color.blue(ch)) })
                canvas.drawPath(leftCone, Paint().apply {
                    color = ch
                    style = Paint.Style.STROKE
                    strokeWidth = 0.85f
                    isAntiAlias = true
                })

                // Right lens cone — dashed outline converging on identical zone edges
                val rightCone = Path().apply {
                    moveTo(rightLensX, lensTipY)
                    lineTo(leftScreenX, screenY)
                    lineTo(rightScreenX, screenY)
                    close()
                }
                canvas.drawPath(rightCone, Paint().apply { color = Color.argb(14, Color.red(ch), Color.green(ch), Color.blue(ch)) })
                canvas.drawPath(rightCone, Paint().apply {
                    color = ch
                    style = Paint.Style.STROKE
                    strokeWidth = 0.85f
                    pathEffect = dashedConeEffect
                    isAntiAlias = true
                })
            } else {
                val p = Path().apply {
                    moveTo(cx, lensTipY)
                    lineTo(leftScreenX, screenY)
                    lineTo(rightScreenX, screenY)
                    close()
                }
                canvas.drawPath(p, Paint().apply { color = Color.argb(26, Color.red(ch), Color.green(ch), Color.blue(ch)) })
                canvas.drawPath(p, Paint().apply {
                    color = ch
                    style = Paint.Style.STROKE
                    strokeWidth = 0.85f
                    isAntiAlias = true
                })
            }
        }

        canvas.drawLine(originX, screenY, originX + screenPxW, screenY, Paint().apply {
            color = colorCyan
            strokeWidth = 3f
        })

        for (i in 0 until topRow.size - 1) {
            val bStart = max(topRow[i].leftMeters, topRow[i + 1].leftMeters)
            val bEnd = min(topRow[i].rightMeters, topRow[i + 1].rightMeters)
            if (bEnd > bStart) {
                canvas.drawLine(xOf(bStart), screenY, xOf(bEnd), screenY, Paint().apply {
                    color = colorAmber
                    strokeWidth = 4.5f
                })
            }
        }

        if (topRow.size > 1) {
            val trussPad = if (isSideConverge) 11f else 8f
            canvas.drawLine(
                xOf(topRow.first().centerXMeters) - trussPad,
                throwY,
                xOf(topRow.last().centerXMeters) + trussPad,
                throwY,
                Paint().apply { color = colorMuted; strokeWidth = 1.2f },
            )
        }
        val lblP = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = if (isSideConverge) 6.4f else 7.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val guideDash = Paint().apply {
            color = Color.argb(125, 71, 85, 105)
            strokeWidth = 0.6f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2.5f), 0f)
        }
        val track1Y = throwY + 23f
        val track2Y = throwY + 38f

        // Edge & CL drop guides down to CAD tracks
        canvas.drawLine(originX, screenY, originX, track1Y + 3f, guideDash)
        canvas.drawLine(topClX, throwY + 4f, topClX, track1Y + 3f, guideDash)

        val sortedTopRow = topRow.sortedBy { it.col }
        sortedTopRow.forEach { rig ->
            val ch = channelColors[(rig.index - 1) % channelColors.size]
            val cx = xOf(rig.centerXMeters)
            when (config.stackingMode) {
                StackingMode.SIDE_CONVERGE -> {
                    val leftLensX = cx - pairGap / 2f - pairHalfW / 2f
                    val rightLensX = cx + pairGap / 2f + pairHalfW / 2f
                    // Individual protruding lens barrel per projector
                    canvas.drawRect(RectF(leftLensX - barrelW / 2f, lensTipY, leftLensX + barrelW / 2f, throwY - boxHalfH), Paint().apply { color = ch })
                    canvas.drawRect(RectF(rightLensX - barrelW / 2f, lensTipY, rightLensX + barrelW / 2f, throwY - boxHalfH), Paint().apply { color = ch })
                    // Dual projector bodies
                    val leftRect = RectF(cx - pairGap / 2f - pairHalfW, throwY - boxHalfH, cx - pairGap / 2f, throwY + boxHalfH)
                    val rightRect = RectF(cx + pairGap / 2f, throwY - boxHalfH, cx + pairGap / 2f + pairHalfW, throwY + boxHalfH)
                    listOf(leftRect, rightRect).forEach { r ->
                        canvas.drawRect(r, Paint().apply { color = Color.WHITE })
                        canvas.drawRect(r, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 1.0f })
                    }
                    // Pair midpoint (average lens position) marker
                    canvas.drawLine(cx, throwY - boxHalfH - 1.5f, cx, throwY + boxHalfH + 1.5f, Paint().apply { color = colorEmerald; strokeWidth = 0.9f })
                    canvas.drawCircle(cx, throwY, 1.3f, Paint().apply { color = colorEmerald; isAntiAlias = true })
                    lblP.color = ch
                    canvas.drawText("${rig.label} (L+R)", cx, throwY + 12f, lblP)
                }
                StackingMode.DOUBLE_STACK -> {
                    val barrel = RectF(cx - 2.3f, lensTipY, cx + 2.3f, throwY - boxHalfH)
                    canvas.drawRect(barrel, Paint().apply { color = ch })
                    val backRect = RectF(cx - 4.2f, throwY - boxHalfH - 1.8f, cx + 7.8f, throwY + boxHalfH - 1.8f)
                    canvas.drawRect(backRect, Paint().apply { color = Color.WHITE })
                    canvas.drawRect(backRect, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 0.9f })
                    val rect = RectF(cx - 6f, throwY - boxHalfH, cx + 6f, throwY + boxHalfH)
                    canvas.drawRect(rect, Paint().apply { color = Color.WHITE })
                    canvas.drawRect(rect, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 1.2f })
                    lblP.color = ch
                    canvas.drawText("${rig.label} (2×)", cx, throwY + 12f, lblP)
                }
                StackingMode.SINGLE -> {
                    val barrel = RectF(cx - 2.3f, lensTipY, cx + 2.3f, throwY - boxHalfH)
                    canvas.drawRect(barrel, Paint().apply { color = ch })
                    val rect = RectF(cx - 6f, throwY - boxHalfH, cx + 6f, throwY + boxHalfH)
                    canvas.drawRect(rect, Paint().apply { color = Color.WHITE })
                    canvas.drawRect(rect, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 1.2f })
                    lblP.color = ch
                    canvas.drawText(rig.label, cx, throwY + 12f, lblP)
                }
            }
            canvas.drawLine(cx, throwY + 14f, cx, track2Y + 3f, guideDash)
        }

        // Track 1: Outer lens -> Edge (amber) + Closest lens -> CL (emerald)
        val isAsymmetricTop = kotlin.math.abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01
        if (sortedTopRow.isNotEmpty()) {
            drawPdfCompactDimCallout(
                canvas = canvas,
                x1 = originX,
                x2 = xOf(sortedTopRow.first().centerXMeters),
                y = track1Y,
                label = "${if (isAsymmetricTop) "L-EDGE" else "EDGE"} ${UnitFormatter.formatLengthCompact(kotlin.math.abs(result.leftOuterLensToEdgeMeters), unit)}",
                color = colorAmber,
            )
            val targetClLens = if (isAsymmetricTop) {
                sortedTopRow.minByOrNull { kotlin.math.abs(it.offsetFromCenterXMeters) }
            } else {
                sortedTopRow.firstOrNull { it.offsetFromCenterXMeters > 0.005 }
            }
            if (targetClLens != null && kotlin.math.abs(targetClLens.offsetFromCenterXMeters) > 0.005) {
                drawPdfCompactDimCallout(
                    canvas = canvas,
                    x1 = topClX,
                    x2 = xOf(targetClLens.centerXMeters),
                    y = track1Y,
                    label = "CL ${UnitFormatter.formatLengthCompact(kotlin.math.abs(targetClLens.offsetFromCenterXMeters), unit)}",
                    color = colorEmerald,
                )
            } else {
                drawPdfCompactBadge(canvas, topClX, track1Y, if (isSideConverge) "PAIR ON CL" else "ON CL", colorEmerald)
            }
        }

        // Track 2: Distance between lenses (cyan)
        if (sortedTopRow.size >= 2) {
            drawPdfCompactDimCallout(
                canvas = canvas,
                x1 = xOf(sortedTopRow[0].centerXMeters),
                x2 = xOf(sortedTopRow[1].centerXMeters),
                y = track2Y,
                label = "${if (isSideConverge) "PAIR Δ" else "LENS Δ"} ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)}",
                color = colorCyan,
            )
        }

        drawPdfDimV(canvas, worldOriginX - 14f, screenY, throwY, UnitFormatter.formatLengthCompact(result.activeThrowMeters, unit))

        val capP = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = if (isSideConverge) 6.1f else 6.7f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        val spacingCaption = if (config.cols > 1) {
            "Δ ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)} · "
        } else {
            ""
        }
        val clCaption = if (result.closestLensToCenterXMeters < 0.005) {
            "ON CL"
        } else {
            "CL ${UnitFormatter.formatLengthCompact(result.closestLensToCenterXMeters, unit)}"
        }
        val lensPart = if (result.hasLensSpecs) "LENS +${UnitFormatter.formatSmallLength(result.lensProtrusionMm, unit)}" else "LENS --"
        val captionLine = if (isSideConverge) {
            "AVG PAIR CL · ${spacingCaption}${clCaption} · SOLID=L / DASH=R"
        } else {
            "${spacingCaption}${clCaption} · EDGE ${UnitFormatter.formatLengthCompact(result.endToClosestLensXMeters, unit)} · $lensPart"
        }
        canvas.drawText(
            captionLine,
            box.centerX(),
            box.top + 13f,
            capP,
        )
    }

    private fun drawPdfSideElevationDiagram(
        canvas: Canvas,
        box: RectF,
        config: ProjectionConfig,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ) {
        drawDiagramFrame(canvas, box)

        val padL = 24f
        val padR = 36f
        val padT = 24f
        val padB = 22f
        val availW = box.width() - padL - padR
        val availH = box.height() - padT - padB

        val screenH = config.screenHeightMeters.coerceAtLeast(0.5)
        val spanH = max(screenH, result.projectedTotalHeightMeters) * 1.28
        val activeThrowM = result.activeThrowMeters.coerceAtLeast(0.5)
        val maxDepthM = max(activeThrowM, result.maxThrowMeters).coerceAtLeast(1.5) * 1.08

        val scale = min(availW / maxDepthM.toFloat(), availH / spanH.toFloat())
        val midY = box.top + padT + availH / 2f
        val screenX = box.left + padL + (availW + maxDepthM.toFloat() * scale) / 2f
        val projX = screenX - activeThrowM.toFloat() * scale

        fun yFromCenter(mFromCenter: Double) = midY - mFromCenter.toFloat() * scale

        val screenTopY = yFromCenter(screenH / 2.0)
        val screenBotY = yFromCenter(-screenH / 2.0)
        if (!config.isCustomThrowMode && config.selectedLens?.isFixed != true) {
            val xMin = screenX - result.minThrowMeters.toFloat() * scale
            val xMax = screenX - result.maxThrowMeters.toFloat() * scale
            val bandCol = if (result.isThrowWithinLensRange) colorEmerald else colorCoral
            canvas.drawRect(
                min(xMin, xMax),
                screenTopY - 4f,
                max(xMin, xMax),
                screenBotY + 4f,
                Paint().apply { color = Color.argb(26, Color.red(bandCol), Color.green(bandCol), Color.blue(bandCol)) },
            )
        }
        val shiftHalfPx = result.vShiftTravelMeters.toFloat() * scale
        canvas.drawLine(
            projX - 8f,
            (midY - shiftHalfPx).coerceAtLeast(box.top + 16f),
            projX - 8f,
            (midY + shiftHalfPx).coerceAtMost(box.bottom - 18f),
            Paint().apply {
                color = colorEmerald
                strokeWidth = 1.4f
                pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
            },
        )

        val distinctRows = result.rigPoints.filter { it.col == 0 }
        distinctRows.forEachIndexed { idx, rig ->
            val ch = channelColors[idx % channelColors.size]
            val rTopY = yFromCenter(rig.topFromBottomMeters - screenH / 2.0)
            val rBotY = yFromCenter(rig.bottomFromBottomMeters - screenH / 2.0)
            val rMountY = if (distinctRows.size == 1) midY else yFromCenter(rig.centerYMeters - screenH / 2.0)

            val cone = Path().apply {
                moveTo(projX, rMountY)
                lineTo(screenX, rTopY)
                lineTo(screenX, rBotY)
                close()
            }
            canvas.drawPath(cone, Paint().apply { color = Color.argb(28, Color.red(ch), Color.green(ch), Color.blue(ch)) })
            canvas.drawPath(cone, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 0.9f })

            canvas.drawLine(
                projX,
                rMountY,
                screenX,
                rMountY,
                Paint().apply {
                    color = colorAmber
                    strokeWidth = 0.8f
                    pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
                },
            )

            val pBox = RectF(projX - 6f, rMountY - 4f, projX + 6f, rMountY + 4f)
            canvas.drawRect(pBox, Paint().apply { color = Color.WHITE })
            canvas.drawRect(pBox, Paint().apply { color = ch; style = Paint.Style.STROKE; strokeWidth = 1.1f })
            // Protruding lens barrel extending toward screen
            val barrel = RectF(projX + 6f, rMountY - 2.2f, projX + 10.5f, rMountY + 2.2f)
            canvas.drawRect(barrel, Paint().apply { color = ch })
        }

        canvas.drawLine(screenX, screenTopY, screenX, screenBotY, Paint().apply {
            color = colorCyan
            strokeWidth = 3f
        })

        drawPdfDimV(canvas, screenX + 14f, screenTopY, screenBotY, UnitFormatter.formatLengthCompact(config.screenHeightMeters, unit))

        val capP = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 6.7f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        val weightCap = if (result.hasCompleteRiggedWeight) UnitFormatter.formatWeightCompact(result.singleUnitRiggedWeightKg, unit) else "--"
        val lensCap = if (result.hasLensSpecs) "+${UnitFormatter.formatSmallLength(result.lensProtrusionMm, unit)}" else "--"
        canvas.drawText(
            "CENTER-AXIS · VFOV ${String.format(Locale.US, "%.1f°", result.vFovDegrees)} · V-SHIFT ±${UnitFormatter.formatLengthCompact(result.vShiftTravelMeters, unit)} · $weightCap",
            box.centerX(),
            box.top + 13f,
            capP,
        )
        canvas.drawText(
            "THROW ${UnitFormatter.formatLengthCompact(result.activeThrowMeters, unit)} · LENS $lensCap",
            (projX + screenX) / 2f,
            box.bottom - 7f,
            capP,
        )
    }

    private fun drawAdvisorySummaryStrip(canvas: Canvas, box: RectF, result: ProjectionResult) {
        val topAdvisory = result.advisories.firstOrNull()
        val accent = when (topAdvisory?.severity) {
            AdvisorySeverity.CRITICAL -> colorCoral
            AdvisorySeverity.WARNING -> colorAmber
            AdvisorySeverity.INFO -> colorCyan
            else -> colorEmerald
        }
        canvas.drawRoundRect(box, 5f, 5f, Paint().apply { color = colorPanelBg })
        canvas.drawRoundRect(box, 5f, 5f, Paint().apply { color = borderFor(accent); style = Paint.Style.STROKE; strokeWidth = 1f })
        canvas.drawRect(box.left, box.top + 4f, box.left + 3.5f, box.bottom - 4f, Paint().apply { color = accent })

        val headP = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("OPTICAL STATUS & ADVISORIES", box.left + 10f, box.top + 14f, headP)

        val itemP = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 7.8f
            typeface = Typeface.SANS_SERIF
        }
        var lineY = box.top + 27f
        result.advisories.take(3).forEach { adv ->
            val tag = when (adv.severity) {
                AdvisorySeverity.CRITICAL -> "[ALERT]"
                AdvisorySeverity.WARNING -> "[WARN]"
                AdvisorySeverity.INFO -> "[INFO]"
                AdvisorySeverity.NOMINAL -> "[OK]"
            }
            canvas.drawText("$tag ${adv.title} — ${adv.detail}".take(112), box.left + 10f, lineY, itemP)
            lineY += 12f
        }
    }

    private fun drawKeyValueTable(
        canvas: Canvas,
        x: Float,
        startY: Float,
        width: Float,
        title: String,
        rows: List<Pair<String, String>>,
    ): Float {
        val rowH = 13.6f
        val headerH = 16.5f
        val totalH = headerH + rows.size * rowH
        val box = RectF(x, startY, x + width, startY + totalH)

        canvas.drawRoundRect(box, 4f, 4f, Paint().apply { color = Color.WHITE })
        canvas.drawRect(x, startY, x + width, startY + headerH, Paint().apply { color = colorCyanLight })

        val headP = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 7.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(title, x + 7f, startY + 11.2f, headP)

        val kPaint = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 7.2f
            typeface = Typeface.SANS_SERIF
        }
        val vPaint = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 7.2f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val lineP = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.55f }

        var curY = startY + headerH
        rows.forEachIndexed { idx, (k, v) ->
            if (idx % 2 == 1) {
                canvas.drawRect(x, curY, x + width, curY + rowH, Paint().apply { color = colorPanelBg })
            }
            canvas.drawLine(x, curY, x + width, curY, lineP)
            canvas.drawText(k, x + 7f, curY + 9.8f, kPaint)
            canvas.drawText(v, x + width - 7f, curY + 9.8f, vPaint)
            curY += rowH
        }

        canvas.drawRoundRect(box, 4f, 4f, Paint().apply { color = colorBorder; style = Paint.Style.STROKE; strokeWidth = 0.8f })
        return startY + totalH
    }

    private fun drawRiggingScheduleTable(
        canvas: Canvas,
        x: Float,
        startY: Float,
        width: Float,
        stackingMode: StackingMode,
        result: ProjectionResult,
        unit: MeasurementUnit,
    ): Float {
        val isSideConverge = stackingMode == StackingMode.SIDE_CONVERGE
        val visibleRows = result.rigPoints.take(12)
        val headerH = 18f
        val rowH = 14.8f
        val totalH = headerH + visibleRows.size * rowH
        val box = RectF(x, startY, x + width, startY + totalH)

        canvas.drawRect(x, startY, x + width, startY + headerH, Paint().apply { color = colorHeaderBg })

        val colOffsets = floatArrayOf(0.015f, 0.090f, 0.165f, 0.315f, 0.445f, 0.575f, 0.705f, 0.840f)
        val headers = if (isSideConverge) {
            listOf("PAIR", "GRID", "AVG TO CL", "AVG TO EDGE", "PAIR Δ", "ZONE LOAD", "ZONE PWR", "THROW / BLD")
        } else {
            listOf("ID", "GRID", "TO CENTER (CL)", "OUTER EDGE", "LENS Δ", "ZONE LOAD", "ZONE PWR", "THROW / BLD")
        }
        val hPaint = Paint().apply {
            isAntiAlias = true
            color = Color.WHITE
            textSize = 6.7f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        headers.forEachIndexed { idx, text ->
            canvas.drawText(text, x + width * colOffsets[idx], startY + 12f, hPaint)
        }

        val cellPaint = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 6.9f
            typeface = Typeface.MONOSPACE
        }
        val lineP = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.55f }
        val spacingLabel = if (result.hBlendSeams > 0) UnitFormatter.formatLength(result.centerSpacingXMeters, unit, 2) else "—"
        val zoneLoadLabel = if (result.hasCompleteRiggedWeight) UnitFormatter.formatWeightCompact(result.perZoneRiggedWeightKg, unit) else "--"
        val zonePowerLabel = if (result.hasPowerSpecs) UnitFormatter.formatWatts(result.perZonePowerWatts) else "--"

        var curY = startY + headerH
        visibleRows.forEachIndexed { idx, rig ->
            if (idx % 2 == 1) {
                canvas.drawRect(x, curY, x + width, curY + rowH, Paint().apply { color = colorPanelBg })
            }
            canvas.drawLine(x, curY, x + width, curY, lineP)
            val edges = buildString {
                if (rig.blendLeft) append("L")
                if (rig.blendRight) append("R")
                if (rig.blendTop) append("T")
                if (rig.blendBottom) append("B")
            }.ifEmpty { "—" }

            val idCell = when (stackingMode) {
                StackingMode.SIDE_CONVERGE -> "${rig.label} L/R"
                StackingMode.DOUBLE_STACK -> "${rig.label} A/B"
                StackingMode.SINGLE -> rig.label
            }
            val cells = listOf(
                idCell,
                rig.gridCode,
                UnitFormatter.formatCenterOffset(rig.offsetFromCenterXMeters, unit, 2),
                UnitFormatter.formatLength(rig.distanceFromNearestEndMeters, unit, 2),
                spacingLabel,
                zoneLoadLabel,
                zonePowerLabel,
                "${UnitFormatter.formatLengthCompact(result.activeThrowMeters, unit)} · $edges",
            )
            cells.forEachIndexed { cIdx, value ->
                cellPaint.color = if (cIdx == 0) channelColors[(rig.index - 1) % channelColors.size] else colorInk
                cellPaint.isFakeBoldText = cIdx == 0
                canvas.drawText(value, x + width * colOffsets[cIdx], curY + 10.6f, cellPaint)
            }
            curY += rowH
        }

        canvas.drawRect(box, Paint().apply { color = colorBorder; style = Paint.Style.STROKE; strokeWidth = 0.8f })
        if (isSideConverge) {
            val footPaint = Paint().apply {
                isAntiAlias = true
                color = colorMuted
                textSize = 6.9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            }
            canvas.drawText(
                "* Side-by-Side Convergence: All horizontal distances (AVG TO CL, AVG TO EDGE, PAIR Δ) measure the average lens position (midpoint) of each L+R pair.",
                x,
                startY + totalH + 9.5f,
                footPaint,
            )
            return startY + totalH + 12f
        }
        return startY + totalH
    }

    private fun drawNotesBox(canvas: Canvas, box: RectF, notes: String) {
        canvas.drawRoundRect(box, 4f, 4f, Paint().apply { color = colorPanelBg })
        canvas.drawRoundRect(box, 4f, 4f, Paint().apply { color = colorBorder; style = Paint.Style.STROKE; strokeWidth = 0.8f })

        val headP = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 7.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("ENGINEERING & FIELD NOTES", box.left + 8f, box.top + 13f, headP)

        val bodyP = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 8f
            typeface = Typeface.SANS_SERIF
        }
        val text = notes.ifBlank { "No additional field notes specified." }
        val lines = text.chunked(98).take(3)
        var y = box.top + 26f
        lines.forEach { line ->
            canvas.drawText(line.trim(), box.left + 8f, y, bodyP)
            y += 12f
        }
    }

    private fun drawDiagramFrame(canvas: Canvas, box: RectF) {
        canvas.drawRoundRect(box, 5f, 5f, Paint().apply { color = colorDiagramBg })
        val gridP = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.5f }
        var gx = box.left + 16f
        while (gx < box.right) {
            canvas.drawLine(gx, box.top, gx, box.bottom, gridP)
            gx += 16f
        }
        var gy = box.top + 16f
        while (gy < box.bottom) {
            canvas.drawLine(box.left, gy, box.right, gy, gridP)
            gy += 16f
        }
        canvas.drawRoundRect(box, 5f, 5f, Paint().apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        })
    }

    private fun drawPdfHatchedRect(
        canvas: Canvas,
        rect: RectF,
        fillPaint: Paint,
        hatchPaint: Paint,
        borderPaint: Paint,
    ) {
        canvas.drawRect(rect, fillPaint)
        canvas.save()
        canvas.clipRect(rect)
        val step = 5f
        var off = -rect.height()
        while (off < rect.width() + rect.height()) {
            canvas.drawLine(rect.left + off, rect.top, rect.left + off + rect.height(), rect.bottom, hatchPaint)
            off += step
        }
        canvas.restore()
        canvas.drawRect(rect, borderPaint)
    }

    private fun drawPdfDimH(canvas: Canvas, x1: Float, x2: Float, y: Float, label: String) {
        val p = Paint().apply { color = colorMuted; strokeWidth = 0.7f }
        canvas.drawLine(x1, y, x2, y, p)
        canvas.drawLine(x1, y - 3f, x1, y + 3f, p)
        canvas.drawLine(x2, y - 3f, x2, y + 3f, p)
        val t = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(label, (x1 + x2) / 2f, y - 3.5f, t)
    }

    private fun drawPdfCompactDimCallout(
        canvas: Canvas,
        x1: Float,
        x2: Float,
        y: Float,
        label: String,
        color: Int,
    ) {
        val left = min(x1, x2)
        val right = max(x1, x2)
        if (right - left < 3f) return
        val lineP = Paint().apply {
            this.color = color
            strokeWidth = 1.0f
            isAntiAlias = true
        }
        canvas.drawLine(left, y, right, y, lineP)
        canvas.drawLine(left, y - 3.2f, left, y + 3.2f, lineP)
        canvas.drawLine(right, y - 3.2f, right, y + 3.2f, lineP)
        drawPdfCompactBadge(canvas, (left + right) / 2f, y, label, color)
    }

    private fun drawPdfCompactBadge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        label: String,
        color: Int,
    ) {
        val txtP = Paint().apply {
            isAntiAlias = true
            this.color = color
            textSize = 6.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tw = txtP.measureText(label)
        val padH = 3.5f
        val halfH = 5.0f
        val rect = RectF(cx - tw / 2f - padH, cy - halfH, cx + tw / 2f + padH, cy + halfH)
        canvas.drawRoundRect(rect, 2.5f, 2.5f, Paint().apply { this.color = Color.WHITE })
        canvas.drawRoundRect(
            rect,
            2.5f,
            2.5f,
            Paint().apply {
                this.color = Color.argb(145, Color.red(color), Color.green(color), Color.blue(color))
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            },
        )
        canvas.drawText(label, cx, cy + 2.2f, txtP)
    }

    private fun drawPdfDimV(canvas: Canvas, x: Float, y1: Float, y2: Float, label: String) {
        val p = Paint().apply { color = colorMuted; strokeWidth = 0.7f }
        canvas.drawLine(x, y1, x, y2, p)
        canvas.drawLine(x - 3f, y1, x + 3f, y1, p)
        canvas.drawLine(x - 3f, y2, x + 3f, y2, p)
        val t = Paint().apply {
            isAntiAlias = true
            color = colorInk
            textSize = 7.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        val midY = (y1 + y2) / 2f
        canvas.save()
        canvas.rotate(-90f, x - 4f, midY)
        canvas.drawText(label, x - 4f, midY, t)
        canvas.restore()
    }

    private fun drawFooter(canvas: Canvas, leftText: String, rightText: String) {
        val lineY = PAGE_HEIGHT - 28f
        canvas.drawLine(MARGIN, lineY, PAGE_WIDTH - MARGIN, lineY, Paint().apply { color = colorBorder; strokeWidth = 0.7f })
        val p = Paint().apply {
            isAntiAlias = true
            color = colorMuted
            textSize = 7.5f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(leftText, MARGIN, PAGE_HEIGHT - 15f, p)
        p.textAlign = Paint.Align.RIGHT
        canvas.drawText(rightText, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 15f, p)
    }

    private fun borderFor(accent: Int): Int = Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent))
}
