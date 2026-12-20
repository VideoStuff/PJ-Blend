package com.example.ui.diagrams

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectionResult
import com.example.domain.StackingMode
import com.example.domain.UnitFormatter
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ProjectorChannelColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class DiagramTab(val label: String) {
    FRONT_BLEND("Front Blend"),
    TOP_PLAN("Throw Plan"),
    SIDE_CONE("Side Cone"),
}

@Composable
fun ProjectionDiagramCanvas(
    activeTab: DiagramTab,
    config: ProjectionConfig,
    result: ProjectionResult,
    unit: MeasurementUnit,
    selectedProjectorIndex: Int?,
    showBlendHatch: Boolean,
    showCenterMarks: Boolean,
    showPixelGrid: Boolean,
    onSelectProjector: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 264.dp,
) {
    val studioColors = LocalStudioColors.current
    val colorScheme = MaterialTheme.colorScheme

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val targetHeight = if (activeTab == DiagramTab.TOP_PLAN) {
            val minWorldX = min(0.0, result.rigPoints.minOfOrNull { it.leftMeters } ?: 0.0)
            val maxWorldX = max(config.screenWidthMeters, result.rigPoints.maxOfOrNull { it.rightMeters } ?: config.screenWidthMeters)
            val spanW = (maxWorldX - minWorldX).coerceAtLeast(1.0)
            val maxDepthM = max(result.maxThrowMeters, result.activeThrowMeters).coerceAtLeast(1.5) * 1.08
            val availW = (maxWidth - 134.dp).coerceAtLeast(120.dp)
            val targetSpanDp = availW * 0.78f
            val desired = 128.dp + targetSpanDp * (maxDepthM / spanW).toFloat()
            desired.coerceIn(280.dp, 540.dp)
        } else {
            height
        }
        val animatedHeight by animateDpAsState(targetValue = targetHeight, label = "diagram_height")

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(studioColors.diagramBg)
                .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
                .testTag("diagram_viewport_${activeTab.name.lowercase(Locale.US)}")
        ) {
            when (activeTab) {
                DiagramTab.FRONT_BLEND -> FrontBlendElevationCanvas(
                    config = config,
                    result = result,
                    unit = unit,
                    selectedProjectorIndex = selectedProjectorIndex,
                    showBlendHatch = showBlendHatch,
                    showCenterMarks = showCenterMarks,
                    showPixelGrid = showPixelGrid,
                    onSelectProjector = onSelectProjector,
                )

                DiagramTab.TOP_PLAN -> TopDownThrowPlanCanvas(
                    config = config,
                    result = result,
                    unit = unit,
                    selectedProjectorIndex = selectedProjectorIndex,
                    onSelectProjector = onSelectProjector,
                )

                DiagramTab.SIDE_CONE -> SideElevationConeCanvas(
                    config = config,
                    result = result,
                    unit = unit,
                )
            }
        }
    }
}

@Composable
private fun FrontBlendElevationCanvas(
    config: ProjectionConfig,
    result: ProjectionResult,
    unit: MeasurementUnit,
    selectedProjectorIndex: Int?,
    showBlendHatch: Boolean,
    showCenterMarks: Boolean,
    showPixelGrid: Boolean,
    onSelectProjector: (Int?) -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val colorScheme = MaterialTheme.colorScheme
    val hitBoxes = remember { mutableListOf<Pair<Int, Rect>>() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(result.rigPoints, selectedProjectorIndex) {
                detectTapGestures { tap ->
                    val hit = hitBoxes.lastOrNull { (_, rect) -> rect.contains(tap) }?.first
                    if (hit != null) {
                        onSelectProjector(if (hit == selectedProjectorIndex) null else hit)
                    } else {
                        onSelectProjector(null)
                    }
                }
            }
    ) {
        drawBlueprintGrid(studioColors.gridLine.copy(alpha = 0.25f))

        val padLeft = 58.dp.toPx()
        val padRight = 24.dp.toPx()
        val padTop = 36.dp.toPx()
        val padBottom = if (showCenterMarks) 76.dp.toPx() else 28.dp.toPx()

        val availW = (size.width - padLeft - padRight).coerceAtLeast(40f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(40f)

        val minWorldX = min(0.0, result.rigPoints.minOfOrNull { it.leftMeters } ?: 0.0)
        val maxWorldX = max(config.screenWidthMeters, result.rigPoints.maxOfOrNull { it.rightMeters } ?: config.screenWidthMeters)
        val worldW = (maxWorldX - minWorldX).coerceAtLeast(0.5)
        val worldH = max(config.screenHeightMeters, result.projectedTotalHeightMeters).coerceAtLeast(0.5)
        val scale = min(availW / worldW.toFloat(), availH / worldH.toFloat())

        val totalPxW = worldW.toFloat() * scale
        val screenPxW = config.screenWidthMeters.toFloat() * scale
        val screenPxH = config.screenHeightMeters.toFloat() * scale
        val worldOriginX = padLeft + (availW - totalPxW) / 2f
        val originX = worldOriginX + (-minWorldX).toFloat() * scale
        val originY = padTop + (availH - screenPxH) / 2f

        fun toScreenX(metersFromLeft: Double): Float = originX + metersFromLeft.toFloat() * scale
        fun toScreenY(metersFromBottom: Double): Float = originY + screenPxH - metersFromBottom.toFloat() * scale

        drawRect(
            color = colorScheme.surface.copy(alpha = 0.55f),
            topLeft = Offset(originX, originY),
            size = Size(screenPxW, screenPxH),
        )

        if (showPixelGrid) {
            val colsGrid = max(config.cols * 4, 8)
            val rowsGrid = max(config.rows * 3, 4)
            val stepX = screenPxW / colsGrid
            val stepY = screenPxH / rowsGrid
            for (i in 1 until colsGrid) {
                val x = originX + i * stepX
                drawLine(
                    color = studioColors.gridLine.copy(alpha = 0.45f),
                    start = Offset(x, originY),
                    end = Offset(x, originY + screenPxH),
                    strokeWidth = 0.8f,
                )
            }
            for (j in 1 until rowsGrid) {
                val y = originY + j * stepY
                drawLine(
                    color = studioColors.gridLine.copy(alpha = 0.45f),
                    start = Offset(originX, y),
                    end = Offset(originX + screenPxW, y),
                    strokeWidth = 0.8f,
                )
            }
        }

        hitBoxes.clear()
        val labelPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            textSize = 11.dp.toPx()
        }

        result.rigPoints.forEach { rig ->
            val left = toScreenX(rig.leftMeters)
            val right = toScreenX(rig.rightMeters)
            val top = toScreenY(rig.topFromBottomMeters)
            val bottom = toScreenY(rig.bottomFromBottomMeters)
            val rect = Rect(left, top, right, bottom)
            hitBoxes.add(rig.index to rect)

            val chColor = ProjectorChannelColors[(rig.index - 1) % ProjectorChannelColors.size]
            val isSelected = selectedProjectorIndex == rig.index
            val fillAlpha = when {
                isSelected -> 0.28f
                selectedProjectorIndex == null -> 0.12f
                else -> 0.05f
            }

            drawRect(
                color = chColor.copy(alpha = fillAlpha),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
            )
            drawRect(
                color = chColor.copy(alpha = if (isSelected) 1f else 0.72f),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = if (isSelected) 2.2.dp.toPx() else 1.2.dp.toPx()),
            )
        }

        if (showBlendHatch) {
            val rigMap = result.rigPoints.associateBy { it.row to it.col }
            for (r in 0 until config.rows) {
                for (c in 0 until config.cols - 1) {
                    val leftProj = rigMap[r to c] ?: continue
                    val rightProj = rigMap[r to (c + 1)] ?: continue
                    val overlapLeftM = max(leftProj.leftMeters, rightProj.leftMeters)
                    val overlapRightM = min(leftProj.rightMeters, rightProj.rightMeters)
                    val topY = toScreenY(leftProj.topFromBottomMeters)
                    val botY = toScreenY(leftProj.bottomFromBottomMeters)

                    if (overlapRightM > overlapLeftM + 0.001) {
                        val bLeft = toScreenX(overlapLeftM)
                        val bRight = toScreenX(overlapRightM)
                        drawHatchedZone(
                            rect = Rect(bLeft, topY, bRight, botY),
                            fillColor = studioColors.blendFill,
                            strokeColor = studioColors.blendAccent,
                        )
                        if (r == 0 && (bRight - bLeft) >= 14.dp.toPx()) {
                            drawBadgeText(
                                text = "${result.hBlendPixels}px",
                                center = Offset((bLeft + bRight) / 2f, (topY + botY) / 2f),
                                bgColor = studioColors.diagramBg.copy(alpha = 0.88f),
                                borderColor = studioColors.blendAccent,
                                textColor = studioColors.blendAccent,
                            )
                        }
                    } else if (overlapLeftM > overlapRightM + 0.001) {
                        val gLeft = toScreenX(overlapRightM)
                        val gRight = toScreenX(overlapLeftM)
                        drawHatchedZone(
                            rect = Rect(gLeft, topY, gRight, botY),
                            fillColor = colorScheme.error.copy(alpha = 0.28f),
                            strokeColor = colorScheme.error,
                        )
                    }
                }
            }

            for (r in 0 until config.rows - 1) {
                for (c in 0 until config.cols) {
                    val topProj = rigMap[r to c] ?: continue
                    val botProj = rigMap[(r + 1) to c] ?: continue
                    val overlapBotM = max(topProj.bottomFromBottomMeters, botProj.bottomFromBottomMeters)
                    val overlapTopM = min(topProj.topFromBottomMeters, botProj.topFromBottomMeters)
                    if (overlapTopM > overlapBotM + 0.001) {
                        val bLeft = toScreenX(topProj.leftMeters)
                        val bRight = toScreenX(topProj.rightMeters)
                        val bTop = toScreenY(overlapTopM)
                        val bBot = toScreenY(overlapBotM)
                        drawHatchedZone(
                            rect = Rect(bLeft, bTop, bRight, bBot),
                            fillColor = studioColors.blendFill,
                            strokeColor = studioColors.blendAccent,
                        )
                        if (c == 0 && (bBot - bTop) >= 12.dp.toPx()) {
                            drawBadgeText(
                                text = "${result.vBlendPixels}px",
                                center = Offset((bLeft + bRight) / 2f, (bTop + bBot) / 2f),
                                bgColor = studioColors.diagramBg.copy(alpha = 0.88f),
                                borderColor = studioColors.blendAccent,
                                textColor = studioColors.blendAccent,
                            )
                        }
                    }
                }
            }
        }

        // Highlight horizontal overshoot regions past left/right screen edges
        val overshootTint = colorScheme.tertiary.copy(alpha = 0.16f)
        val overshootStroke = colorScheme.tertiary
        if (result.horizontalOvershootLeftMeters > 0.005) {
            val ovLeft = toScreenX(-result.horizontalOvershootLeftMeters)
            drawRect(
                color = overshootTint,
                topLeft = Offset(ovLeft, originY),
                size = Size(originX - ovLeft, screenPxH),
            )
            drawRect(
                color = overshootStroke,
                topLeft = Offset(ovLeft, originY),
                size = Size(originX - ovLeft, screenPxH),
                style = Stroke(width = 1.1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))),
            )
            if (originX - ovLeft >= 16.dp.toPx()) {
                drawBadgeText(
                    text = "+${UnitFormatter.formatLengthCompact(result.horizontalOvershootLeftMeters, unit)}",
                    center = Offset((ovLeft + originX) / 2f, originY + 14.dp.toPx()),
                    bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    borderColor = overshootStroke,
                    textColor = overshootStroke,
                )
            }
        }
        if (result.horizontalOvershootRightMeters > 0.005) {
            val ovRight = toScreenX(config.screenWidthMeters + result.horizontalOvershootRightMeters)
            val screenRightX = originX + screenPxW
            drawRect(
                color = overshootTint,
                topLeft = Offset(screenRightX, originY),
                size = Size(ovRight - screenRightX, screenPxH),
            )
            drawRect(
                color = overshootStroke,
                topLeft = Offset(screenRightX, originY),
                size = Size(ovRight - screenRightX, screenPxH),
                style = Stroke(width = 1.1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))),
            )
            if (ovRight - screenRightX >= 16.dp.toPx()) {
                drawBadgeText(
                    text = "+${UnitFormatter.formatLengthCompact(result.horizontalOvershootRightMeters, unit)}",
                    center = Offset((screenRightX + ovRight) / 2f, originY + 14.dp.toPx()),
                    bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    borderColor = overshootStroke,
                    textColor = overshootStroke,
                )
            }
        }

        drawRect(
            color = colorScheme.primary,
            topLeft = Offset(originX, originY),
            size = Size(screenPxW, screenPxH),
            style = Stroke(width = 1.8.dp.toPx()),
        )

        // Screen Centerline (CL)
        val centerLineX = toScreenX(config.screenWidthMeters / 2.0)
        drawLine(
            color = studioColors.nominal.copy(alpha = 0.65f),
            start = Offset(centerLineX, originY - 6.dp.toPx()),
            end = Offset(centerLineX, originY + screenPxH + (if (showCenterMarks) 46.dp.toPx() else 8.dp.toPx())),
            strokeWidth = 1.1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
        )

        result.rigPoints.forEach { rig ->
            val cx = toScreenX(rig.centerXMeters)
            val cy = toScreenY(rig.centerYMeters)
            val isSelected = selectedProjectorIndex == rig.index
            val chColor = ProjectorChannelColors[(rig.index - 1) % ProjectorChannelColors.size]

            if (showCenterMarks) {
                val cross = 5.dp.toPx()
                drawLine(chColor, Offset(cx - cross, cy), Offset(cx + cross, cy), strokeWidth = 1.3.dp.toPx())
                drawLine(chColor, Offset(cx, cy - cross), Offset(cx, cy + cross), strokeWidth = 1.3.dp.toPx())
                if (rig.row == config.rows - 1) {
                    drawLine(
                        color = chColor.copy(alpha = 0.38f),
                        start = Offset(cx, originY + screenPxH),
                        end = Offset(cx, originY + screenPxH + 54.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                    )
                    labelPaint.color = chColor.toArgb()
                    labelPaint.textSize = if (config.cols > 4) 7.5.dp.toPx() else 8.5.dp.toPx()
                    labelPaint.isFakeBoldText = false
                    val offsetText = UnitFormatter.formatCenterOffsetCompact(rig.offsetFromCenterXMeters, unit)
                    drawContext.canvas.nativeCanvas.drawText(
                        offsetText,
                        cx,
                        originY + screenPxH + 66.dp.toPx(),
                        labelPaint,
                    )
                }
            }

            labelPaint.color = if (isSelected) colorScheme.onSurface.toArgb() else chColor.toArgb()
            labelPaint.textSize = if (config.cols > 5) 9.dp.toPx() else 11.dp.toPx()
            labelPaint.isFakeBoldText = isSelected
            val labelY = if (showCenterMarks) cy - 8.dp.toPx() else cy + 4.dp.toPx()
            val frontTag = when (config.stackingMode) {
                StackingMode.SINGLE -> rig.label
                StackingMode.DOUBLE_STACK -> "${rig.label} (2×)"
                StackingMode.SIDE_CONVERGE -> "${rig.label} (L+R)"
            }
            drawContext.canvas.nativeCanvas.drawText(frontTag, cx, labelY, labelPaint)
        }

        // Visual CAD dimension tracks below screen for Outer Edge, Closest Lens to Center, and Between Lenses
        if (showCenterMarks) {
            val bottomRow = result.rigPoints.filter { it.row == config.rows - 1 }.sortedBy { it.col }
            if (bottomRow.isNotEmpty()) {
                val track1Y = originY + screenPxH + 18.dp.toPx()
                val track2Y = originY + screenPxH + 40.dp.toPx()
                val isAsymmetric = abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01

                // Left & Right screen edge drop guides
                drawLine(
                    color = studioColors.blendAccent.copy(alpha = 0.55f),
                    start = Offset(originX, originY + screenPxH),
                    end = Offset(originX, track1Y + 4.dp.toPx()),
                    strokeWidth = 0.9.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)),
                )
                if (isAsymmetric) {
                    drawLine(
                        color = studioColors.blendAccent.copy(alpha = 0.55f),
                        start = Offset(originX + screenPxW, originY + screenPxH),
                        end = Offset(originX + screenPxW, track1Y + 4.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)),
                    )
                }

                // 1. Left Outer Lens -> Left Screen Edge (amber)
                val firstLensX = toScreenX(bottomRow.first().centerXMeters)
                if (abs(firstLensX - originX) >= 16.dp.toPx()) {
                    drawCompactDimensionCallout(
                        startX = originX,
                        endX = firstLensX,
                        y = track1Y,
                        label = "${if (isAsymmetric) "L-EDGE" else "EDGE"} ${UnitFormatter.formatLengthCompact(abs(result.leftOuterLensToEdgeMeters), unit)}",
                        lineColor = studioColors.blendAccent,
                        textColor = studioColors.blendAccent,
                        bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    )
                }

                // Right Outer Lens -> Right Screen Edge when asymmetric (amber)
                if (isAsymmetric && bottomRow.size >= 2) {
                    val lastLensX = toScreenX(bottomRow.last().centerXMeters)
                    val rightEdgeX = originX + screenPxW
                    if (abs(rightEdgeX - lastLensX) >= 16.dp.toPx()) {
                        drawCompactDimensionCallout(
                            startX = lastLensX,
                            endX = rightEdgeX,
                            y = track1Y,
                            label = "R-EDGE ${UnitFormatter.formatLengthCompact(abs(result.rightOuterLensToEdgeMeters), unit)}",
                            lineColor = studioColors.blendAccent,
                            textColor = studioColors.blendAccent,
                            bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                        )
                    }
                }

                // 2. Closest Lens -> Center (CL) (emerald)
                val targetClLens = if (isAsymmetric) {
                    bottomRow.minByOrNull { abs(it.offsetFromCenterXMeters) }
                } else {
                    bottomRow.firstOrNull { it.offsetFromCenterXMeters > 0.005 }
                }
                if (targetClLens != null && abs(targetClLens.offsetFromCenterXMeters) > 0.005) {
                    val targetX = toScreenX(targetClLens.centerXMeters)
                    if (abs(targetX - centerLineX) >= 16.dp.toPx()) {
                        val clPrefix = if (!isAsymmetric && config.cols % 2 == 1) "CL→" else "CL"
                        drawCompactDimensionCallout(
                            startX = centerLineX,
                            endX = targetX,
                            y = track1Y,
                            label = "$clPrefix ${UnitFormatter.formatLengthCompact(abs(targetClLens.offsetFromCenterXMeters), unit)}",
                            lineColor = studioColors.nominal,
                            textColor = studioColors.nominal,
                            bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                        )
                    }
                } else {
                    drawBadgeText(
                        text = if (config.stackingMode == StackingMode.SIDE_CONVERGE) "PAIR ON CL" else "ON CL",
                        center = Offset(centerLineX, track1Y),
                        bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                        borderColor = studioColors.nominal,
                        textColor = studioColors.nominal,
                    )
                }

                // 3. Distance Between Lenses (cyan) on Track 2
                if (bottomRow.size >= 2) {
                    val p0x = toScreenX(bottomRow[0].centerXMeters)
                    val p1x = toScreenX(bottomRow[1].centerXMeters)
                    drawCompactDimensionCallout(
                        startX = p0x,
                        endX = p1x,
                        y = track2Y,
                        label = "${if (config.stackingMode == StackingMode.SIDE_CONVERGE) "PAIR Δ" else "LENS Δ"} ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)}",
                        lineColor = colorScheme.primary,
                        textColor = colorScheme.primary,
                        bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    )
                }
            }
        }

        val dimY = originY - 14.dp.toPx()
        drawDimensionLine(
            start = Offset(originX, dimY),
            end = Offset(originX + screenPxW, dimY),
            label = "${UnitFormatter.formatLength(config.screenWidthMeters, unit, 1)} · ${result.compositeResWidth}×${result.compositeResHeight}px",
            lineColor = colorScheme.onSurfaceVariant,
            textColor = colorScheme.onSurface,
        )

        val dimX = worldOriginX - 14.dp.toPx()
        drawVerticalDimensionLine(
            top = Offset(dimX, originY),
            bottom = Offset(dimX, originY + screenPxH),
            label = UnitFormatter.formatLength(config.screenHeightMeters, unit, 1),
            lineColor = colorScheme.onSurfaceVariant,
            textColor = colorScheme.onSurface,
        )
    }
}

@Composable
private fun TopDownThrowPlanCanvas(
    config: ProjectionConfig,
    result: ProjectionResult,
    unit: MeasurementUnit,
    selectedProjectorIndex: Int?,
    onSelectProjector: (Int?) -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val colorScheme = MaterialTheme.colorScheme
    val colHitBoxes = remember { mutableListOf<Pair<Int, Rect>>() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(result.rigPoints, selectedProjectorIndex) {
                detectTapGestures { tap ->
                    val hit = colHitBoxes.lastOrNull { (_, rect) -> rect.contains(tap) }?.first
                    if (hit != null) {
                        onSelectProjector(if (hit == selectedProjectorIndex) null else hit)
                    } else {
                        onSelectProjector(null)
                    }
                }
            }
    ) {
        val padLeft = 52.dp.toPx()
        val padRight = 82.dp.toPx()
        val padTop = 38.dp.toPx()
        val padBottom = 86.dp.toPx()

        val availW = (size.width - padLeft - padRight).coerceAtLeast(40f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(40f)

        val rawMaxDepthM = max(result.maxThrowMeters, result.activeThrowMeters).coerceAtLeast(1.5)
        val maxDepthDisplay = UnitFormatter.metersToDisplay(rawMaxDepthM * 1.08, unit)
        val stepCandidates = if (unit == MeasurementUnit.IMPERIAL) {
            listOf(2, 5, 10, 20, 25, 50, 100)
        } else {
            listOf(1, 2, 5, 10, 20, 50)
        }
        val stepDisplay = stepCandidates.firstOrNull { maxDepthDisplay / it <= 6.5 } ?: stepCandidates.last()
        val stepMeters = UnitFormatter.displayToMeters(stepDisplay.toDouble(), unit)
        val maxDepthM = max(rawMaxDepthM * 1.08, ceil(rawMaxDepthM / stepMeters) * stepMeters)

        val minWorldX = min(0.0, result.rigPoints.minOfOrNull { it.leftMeters } ?: 0.0)
        val maxWorldX = max(config.screenWidthMeters, result.rigPoints.maxOfOrNull { it.rightMeters } ?: config.screenWidthMeters)
        val spanW = (maxWorldX - minWorldX).coerceAtLeast(1.0)
        // Strict 1:1 true geometric scale
        val scale = min(availW / spanW.toFloat(), availH / maxDepthM.toFloat())

        val totalPxW = spanW.toFloat() * scale
        val screenPxW = config.screenWidthMeters.toFloat() * scale
        val worldOriginX = padLeft + (availW - totalPxW) / 2f
        val originX = worldOriginX + (-minWorldX).toFloat() * scale
        val screenY = padTop

        fun xOf(meters: Double): Float = originX + meters.toFloat() * scale
        fun yOf(depthMeters: Double): Float = screenY + depthMeters.toFloat() * scale

        val clX = xOf(config.screenWidthMeters / 2.0)
        val stepPx = stepMeters.toFloat() * scale

        // 1. Calibrated 1:1 square floor grid aligned to screen plane (0) and CL
        val gridLeft = padLeft - 4.dp.toPx()
        val gridRight = size.width - 8.dp.toPx()
        val gridTop = 22.dp.toPx()
        val gridBottom = size.height - 8.dp.toPx()
        if (stepPx >= 8.dp.toPx()) {
            val gridCol = studioColors.gridLine.copy(alpha = 0.28f)
            clipRect(gridLeft, gridTop, gridRight, gridBottom) {
                var k = -1
                while (true) {
                    val gy = screenY + k * stepPx
                    if (gy > gridBottom + 1f) break
                    if (gy >= gridTop - 1f) {
                        drawLine(gridCol, Offset(gridLeft, gy), Offset(gridRight, gy), strokeWidth = 1f)
                    }
                    k++
                }
                val leftCount = ceil((clX - gridLeft) / stepPx).toInt() + 1
                val rightCount = ceil((gridRight - clX) / stepPx).toInt() + 1
                for (i in -leftCount..rightCount) {
                    val gx = clX + i * stepPx
                    if (gx in (gridLeft - 1f)..(gridRight + 1f)) {
                        drawLine(gridCol, Offset(gx, gridTop), Offset(gx, gridBottom), strokeWidth = 1f)
                    }
                }
            }
        }

        // 2. Calibrated vertical distance ruler on the left (0 ft, 10 ft, 20 ft, ...)
        val rulerX = padLeft - 6.dp.toPx()
        val maxTickIdx = ceil(maxDepthM / stepMeters).toInt()
        val rulerBottomY = min(size.height - 12.dp.toPx(), yOf(maxTickIdx * stepMeters))
        val unitShort = if (unit == MeasurementUnit.IMPERIAL) "ft" else "m"
        val rulerPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
            textSize = 8.5.dp.toPx()
            color = colorScheme.onSurfaceVariant.toArgb()
        }
        drawLine(
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            start = Offset(rulerX, screenY),
            end = Offset(rulerX, rulerBottomY),
            strokeWidth = 1.dp.toPx(),
        )
        for (k in 0..maxTickIdx) {
            val yTick = yOf(k * stepMeters)
            if (yTick > size.height - 10.dp.toPx()) break
            drawLine(
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                start = Offset(rulerX, yTick),
                end = Offset(rulerX + 5.dp.toPx(), yTick),
                strokeWidth = 1.dp.toPx(),
            )
            drawContext.canvas.nativeCanvas.drawText(
                "${k * stepDisplay} $unitShort",
                rulerX - 4.dp.toPx(),
                yTick + rulerPaint.textSize * 0.34f,
                rulerPaint,
            )
            if (k < maxTickIdx && stepPx >= 24.dp.toPx()) {
                val subs = if (stepPx >= 44.dp.toPx()) 4 else 2
                for (s in 1 until subs) {
                    val ySub = yTick + (stepPx * s) / subs
                    if (ySub > size.height - 12.dp.toPx()) break
                    val len = if (s == subs / 2) 3.8.dp.toPx() else 2.4.dp.toPx()
                    drawLine(
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        start = Offset(rulerX, ySub),
                        end = Offset(rulerX + len, ySub),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                }
            }
        }

        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
        if (!config.isCustomThrowMode && config.selectedLens?.isFixed != true) {
            val minThrowY = yOf(result.minThrowMeters)
            val maxThrowY = yOf(result.maxThrowMeters)
            val bandColor = if (result.isThrowWithinLensRange) {
                studioColors.nominal.copy(alpha = 0.16f)
            } else {
                colorScheme.error.copy(alpha = 0.16f)
            }
            drawRect(
                color = bandColor,
                topLeft = Offset(originX, minThrowY),
                size = Size(screenPxW, (maxThrowY - minThrowY).coerceAtLeast(2f)),
            )
            val edgeCol = if (result.isThrowWithinLensRange) studioColors.nominal.copy(alpha = 0.55f) else colorScheme.error.copy(alpha = 0.55f)
            drawLine(edgeCol, Offset(originX, minThrowY), Offset(originX + screenPxW, minThrowY), strokeWidth = 1f, pathEffect = dash)
            drawLine(edgeCol, Offset(originX, maxThrowY), Offset(originX + screenPxW, maxThrowY), strokeWidth = 1f, pathEffect = dash)
        }

        val topRow = result.rigPoints.filter { it.row == 0 }
        val activeThrowY = yOf(result.activeThrowMeters)

        // Screen Centerline (CL) & Screen Edge reference drop guides
        drawLine(
            color = studioColors.nominal.copy(alpha = 0.65f),
            start = Offset(clX, screenY),
            end = Offset(clX, activeThrowY + 52.dp.toPx()),
            strokeWidth = 1.1.dp.toPx(),
            pathEffect = dash,
        )
        drawLine(
            color = studioColors.blendAccent.copy(alpha = 0.45f),
            start = Offset(originX, screenY),
            end = Offset(originX, activeThrowY + 52.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            pathEffect = dash,
        )
        drawLine(
            color = studioColors.blendAccent.copy(alpha = 0.30f),
            start = Offset(originX + screenPxW, screenY),
            end = Offset(originX + screenPxW, activeThrowY + 12.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            pathEffect = dash,
        )

        val isSideConverge = config.stackingMode == StackingMode.SIDE_CONVERGE
        val boxW = 16.dp.toPx()
        val boxH = 11.dp.toPx()
        val effectiveProtrusionForIcon = if (result.hasLensSpecs) result.lensProtrusionMm else 180.0
        val noseH = (4.5f + ((effectiveProtrusionForIcon / 350.0).coerceIn(0.25, 1.0) * 3.5)).dp.toPx()
        val pairHalfW = boxW * 0.62f
        val pairGap = 2.5.dp.toPx()
        val lensTipY = activeThrowY - boxH / 2f - noseH

        if (topRow.size > 1) {
            val trussPad = if (isSideConverge) 16.dp.toPx() else 12.dp.toPx()
            drawLine(
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                start = Offset(xOf(topRow.first().centerXMeters) - trussPad, activeThrowY),
                end = Offset(xOf(topRow.last().centerXMeters) + trussPad, activeThrowY),
                strokeWidth = 2.dp.toPx(),
            )
        }

        val rightConeDash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
        topRow.forEach { rig ->
            val chColor = ProjectorChannelColors[(rig.index - 1) % ProjectorChannelColors.size]
            val isSelected = selectedProjectorIndex == rig.index
            val cx = xOf(rig.centerXMeters)
            val leftScreen = Offset(xOf(rig.leftMeters), screenY)
            val rightScreen = Offset(xOf(rig.rightMeters), screenY)

            if (isSideConverge) {
                val leftLensX = cx - pairGap / 2f - pairHalfW / 2f
                val rightLensX = cx + pairGap / 2f + pairHalfW / 2f

                // Left projector cone — solid outline
                val leftCone = Path().apply {
                    moveTo(leftLensX, lensTipY)
                    lineTo(leftScreen.x, leftScreen.y)
                    lineTo(rightScreen.x, rightScreen.y)
                    close()
                }
                drawPath(
                    path = leftCone,
                    color = chColor.copy(alpha = if (isSelected) 0.22f else 0.10f),
                )
                drawPath(
                    path = leftCone,
                    color = chColor.copy(alpha = if (isSelected) 0.95f else 0.64f),
                    style = Stroke(width = if (isSelected) 1.7.dp.toPx() else 1.05.dp.toPx()),
                )

                // Right projector cone — dashed outline converging on identical zone edges
                val rightCone = Path().apply {
                    moveTo(rightLensX, lensTipY)
                    lineTo(leftScreen.x, leftScreen.y)
                    lineTo(rightScreen.x, rightScreen.y)
                    close()
                }
                drawPath(
                    path = rightCone,
                    color = chColor.copy(alpha = if (isSelected) 0.14f else 0.06f),
                )
                drawPath(
                    path = rightCone,
                    color = chColor.copy(alpha = if (isSelected) 0.95f else 0.72f),
                    style = Stroke(
                        width = if (isSelected) 1.6.dp.toPx() else 1.0.dp.toPx(),
                        pathEffect = rightConeDash,
                    ),
                )
            } else {
                val conePath = Path().apply {
                    moveTo(cx, lensTipY)
                    lineTo(leftScreen.x, leftScreen.y)
                    lineTo(rightScreen.x, rightScreen.y)
                    close()
                }
                drawPath(
                    path = conePath,
                    color = chColor.copy(alpha = if (isSelected) 0.28f else 0.12f),
                )
                drawPath(
                    path = conePath,
                    color = chColor.copy(alpha = if (isSelected) 0.95f else 0.55f),
                    style = Stroke(width = if (isSelected) 1.8.dp.toPx() else 1.dp.toPx()),
                )
            }
        }

        // Overshoot plane extensions beyond physical screen edges
        if (result.horizontalOvershootLeftMeters > 0.005) {
            drawLine(
                color = colorScheme.tertiary,
                start = Offset(xOf(-result.horizontalOvershootLeftMeters), screenY),
                end = Offset(originX, screenY),
                strokeWidth = 3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f)),
            )
        }
        if (result.horizontalOvershootRightMeters > 0.005) {
            drawLine(
                color = colorScheme.tertiary,
                start = Offset(originX + screenPxW, screenY),
                end = Offset(xOf(config.screenWidthMeters + result.horizontalOvershootRightMeters), screenY),
                strokeWidth = 3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f)),
            )
        }

        drawLine(
            color = colorScheme.primary,
            start = Offset(originX, screenY),
            end = Offset(originX + screenPxW, screenY),
            strokeWidth = 4.dp.toPx(),
        )

        for (i in 0 until topRow.size - 1) {
            val lProj = topRow[i]
            val rProj = topRow[i + 1]
            val bStart = max(lProj.leftMeters, rProj.leftMeters)
            val bEnd = min(lProj.rightMeters, rProj.rightMeters)
            if (bEnd > bStart) {
                drawLine(
                    color = studioColors.blendAccent,
                    start = Offset(xOf(bStart), screenY),
                    end = Offset(xOf(bEnd), screenY),
                    strokeWidth = 6.dp.toPx(),
                )
            }
        }

        colHitBoxes.clear()
        val labelPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            textSize = 10.dp.toPx()
        }
        val offsetPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            textSize = if (config.cols > 4) 7.5.dp.toPx() else 8.5.dp.toPx()
            color = colorScheme.onSurfaceVariant.toArgb()
        }
        val noseW = 5.dp.toPx()
        val pairNoseW = 3.6.dp.toPx()
        topRow.forEach { rig ->
            val cx = xOf(rig.centerXMeters)
            val chColor = ProjectorChannelColors[(rig.index - 1) % ProjectorChannelColors.size]
            val isSelected = selectedProjectorIndex == rig.index
            val rect = Rect(cx - boxW / 2f, activeThrowY - boxH / 2f, cx + boxW / 2f, activeThrowY + boxH / 2f)
            colHitBoxes.add(rig.index to rect.inflate(14.dp.toPx()))

            when (config.stackingMode) {
                StackingMode.SINGLE -> {
                    drawRect(
                        color = if (isSelected) chColor else colorScheme.surfaceVariant,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height),
                    )
                    drawRect(
                        color = chColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawRect(
                        color = chColor,
                        topLeft = Offset(cx - noseW / 2f, lensTipY),
                        size = Size(noseW, noseH),
                    )
                }
                StackingMode.DOUBLE_STACK -> {
                    val stackOff = 3.dp.toPx()
                    drawRect(
                        color = colorScheme.surfaceVariant,
                        topLeft = Offset(rect.left + stackOff, rect.top - stackOff),
                        size = Size(rect.width, rect.height),
                    )
                    drawRect(
                        color = chColor.copy(alpha = 0.7f),
                        topLeft = Offset(rect.left + stackOff, rect.top - stackOff),
                        size = Size(rect.width, rect.height),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    drawRect(
                        color = if (isSelected) chColor else colorScheme.surfaceVariant,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height),
                    )
                    drawRect(
                        color = chColor,
                        topLeft = Offset(rect.left, rect.top),
                        size = Size(rect.width, rect.height),
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                    drawRect(
                        color = chColor,
                        topLeft = Offset(cx - noseW / 2f, lensTipY),
                        size = Size(noseW, noseH),
                    )
                }
                StackingMode.SIDE_CONVERGE -> {
                    val leftBox = Offset(cx - pairGap / 2f - pairHalfW, activeThrowY - boxH / 2f)
                    val rightBox = Offset(cx + pairGap / 2f, activeThrowY - boxH / 2f)
                    val leftLensX = cx - pairGap / 2f - pairHalfW / 2f
                    val rightLensX = cx + pairGap / 2f + pairHalfW / 2f
                    listOf(leftBox, rightBox).forEach { topLeft ->
                        drawRect(
                            color = if (isSelected) chColor else colorScheme.surfaceVariant,
                            topLeft = topLeft,
                            size = Size(pairHalfW, boxH),
                        )
                        drawRect(
                            color = chColor,
                            topLeft = topLeft,
                            size = Size(pairHalfW, boxH),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                    // Individual protruding lens barrel per side-by-side projector
                    drawRect(
                        color = chColor,
                        topLeft = Offset(leftLensX - pairNoseW / 2f, lensTipY),
                        size = Size(pairNoseW, noseH),
                    )
                    drawRect(
                        color = chColor,
                        topLeft = Offset(rightLensX - pairNoseW / 2f, lensTipY),
                        size = Size(pairNoseW, noseH),
                    )
                    // Midpoint (average lens position) tick between the two lenses
                    drawLine(
                        color = studioColors.nominal,
                        start = Offset(cx, activeThrowY - boxH / 2f - 2.dp.toPx()),
                        end = Offset(cx, activeThrowY + boxH / 2f + 2.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx(),
                    )
                    drawCircle(
                        color = studioColors.nominal,
                        radius = 2.dp.toPx(),
                        center = Offset(cx, activeThrowY),
                    )
                }
            }

            labelPaint.color = chColor.toArgb()
            labelPaint.isFakeBoldText = isSelected
            val rowSuffix = if (config.rows > 1) "×${config.rows}" else ""
            val stackSuffix = when (config.stackingMode) {
                StackingMode.SINGLE -> ""
                StackingMode.DOUBLE_STACK -> " (2×)"
                StackingMode.SIDE_CONVERGE -> " (L+R)"
            }
            drawContext.canvas.nativeCanvas.drawText(
                "${rig.label}$rowSuffix$stackSuffix",
                cx,
                activeThrowY + boxH / 2f + 11.dp.toPx(),
                labelPaint,
            )
            val hOffsetText = UnitFormatter.formatCenterOffsetCompact(rig.offsetFromCenterXMeters, unit)
            drawContext.canvas.nativeCanvas.drawText(
                hOffsetText,
                cx,
                activeThrowY + boxH / 2f + 21.dp.toPx(),
                offsetPaint,
            )
        }

        // Dedicated CAD dimension tracks below the truss for Edge->Outer Lens, CL->Closest Lens, and Lens->Lens
        val sortedTopRow = topRow.sortedBy { it.col }
        val isAsymmetricTop = abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01
        if (sortedTopRow.isNotEmpty()) {
            val dimTrack1Y = activeThrowY + boxH / 2f + 37.dp.toPx()
            val dimTrack2Y = activeThrowY + boxH / 2f + 59.dp.toPx()

            // Vertical tick extensions down from lenses to dimension tracks
            sortedTopRow.forEach { rig ->
                val rx = xOf(rig.centerXMeters)
                drawLine(
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                    start = Offset(rx, activeThrowY + boxH / 2f + 24.dp.toPx()),
                    end = Offset(rx, dimTrack2Y + 4.dp.toPx()),
                    strokeWidth = 0.8.dp.toPx(),
                )
            }

            // 1. Left Outer Lens -> Screen Edge (amber)
            val firstX = xOf(sortedTopRow.first().centerXMeters)
            if (abs(firstX - originX) >= 16.dp.toPx()) {
                drawCompactDimensionCallout(
                    startX = originX,
                    endX = firstX,
                    y = dimTrack1Y,
                    label = "${if (isAsymmetricTop) "L-EDGE" else "EDGE"} ${UnitFormatter.formatLengthCompact(abs(result.leftOuterLensToEdgeMeters), unit)}",
                    lineColor = studioColors.blendAccent,
                    textColor = studioColors.blendAccent,
                    bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                )
            }

            // 2. Closest Lens -> Center (CL) (emerald)
            val targetClLens = if (isAsymmetricTop) {
                sortedTopRow.minByOrNull { abs(it.offsetFromCenterXMeters) }
            } else {
                sortedTopRow.firstOrNull { it.offsetFromCenterXMeters > 0.005 }
            }
            if (targetClLens != null && abs(targetClLens.offsetFromCenterXMeters) > 0.005) {
                val targetX = xOf(targetClLens.centerXMeters)
                if (abs(targetX - clX) >= 16.dp.toPx()) {
                    val clPrefix = if (!isAsymmetricTop && config.cols % 2 == 1) "CL→" else "CL"
                    drawCompactDimensionCallout(
                        startX = clX,
                        endX = targetX,
                        y = dimTrack1Y,
                        label = "$clPrefix ${UnitFormatter.formatLengthCompact(abs(targetClLens.offsetFromCenterXMeters), unit)}",
                        lineColor = studioColors.nominal,
                        textColor = studioColors.nominal,
                        bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    )
                }
            } else {
                drawBadgeText(
                    text = if (isSideConverge) "PAIR ON CL" else "ON CL",
                    center = Offset(clX, dimTrack1Y),
                    bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                    borderColor = studioColors.nominal,
                    textColor = studioColors.nominal,
                )
            }

            // 3. Distance Between Lenses (Track 2, cyan)
            if (sortedTopRow.size >= 2) {
                val p0x = xOf(sortedTopRow[0].centerXMeters)
                val p1x = xOf(sortedTopRow[1].centerXMeters)
                drawCompactDimensionCallout(
                    startX = p0x,
                    endX = p1x,
                    y = dimTrack2Y,
                    label = "${if (isSideConverge) "PAIR Δ" else "LENS Δ"} ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)}",
                    lineColor = colorScheme.primary,
                    textColor = colorScheme.primary,
                    bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
                )
            }
        }

        // Right-side vertical THROW dimension callout (matching Option 3 layout)
        val throwDimColor = if (result.isThrowWithinLensRange) studioColors.blendAccent else colorScheme.error
        val rightDimX = min(size.width - 42.dp.toPx(), originX + screenPxW + 16.dp.toPx())
        drawLine(throwDimColor, Offset(originX + screenPxW + 3.dp.toPx(), screenY), Offset(rightDimX + 4.dp.toPx(), screenY), strokeWidth = 1.1.dp.toPx())
        drawLine(throwDimColor, Offset(rightDimX, screenY), Offset(rightDimX, activeThrowY), strokeWidth = 1.1.dp.toPx())
        drawLine(throwDimColor, Offset(rightDimX - 4.dp.toPx(), activeThrowY), Offset(rightDimX + 4.dp.toPx(), activeThrowY), strokeWidth = 1.1.dp.toPx())
        drawBadgeText(
            text = "THROW ${UnitFormatter.formatLengthCompact(result.activeThrowMeters, unit)}",
            center = Offset(min(size.width - 38.dp.toPx(), max(rightDimX, originX + screenPxW + 34.dp.toPx())), (screenY + activeThrowY) / 2f),
            bgColor = studioColors.diagramBg.copy(alpha = 0.94f),
            borderColor = throwDimColor,
            textColor = throwDimColor,
        )

        // Top-right calibrated scale legend (SCALE: 1 SQ = 10 FT)
        val scaleBadgeText = "1 SQ = $stepDisplay ${unitShort.uppercase(Locale.US)}"
        drawBadgeText(
            text = scaleBadgeText,
            center = Offset(size.width - 44.dp.toPx(), 13.dp.toPx()),
            bgColor = studioColors.diagramBg.copy(alpha = 0.94f),
            borderColor = colorScheme.outline,
            textColor = colorScheme.onSurface,
        )

        val topCaptionPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            typeface = Typeface.MONOSPACE
            textSize = 8.4.dp.toPx()
            color = colorScheme.onSurfaceVariant.toArgb()
        }
        val topCaptionText = if (isSideConverge) {
            "1:1 THROW PLAN · AVG PAIR (SOLID L / DASH R)"
        } else {
            "1:1 THROW PLAN · ${UnitFormatter.formatRatio(result.activeThrowRatio)} · HFOV ${String.format(Locale.US, "%.1f°", result.hFovDegrees)}"
        }
        drawContext.canvas.nativeCanvas.drawText(
            topCaptionText,
            10.dp.toPx(),
            16.dp.toPx(),
            topCaptionPaint,
        )
    }
}

@Composable
private fun SideElevationConeCanvas(
    config: ProjectionConfig,
    result: ProjectionResult,
    unit: MeasurementUnit,
) {
    val studioColors = LocalStudioColors.current
    val colorScheme = MaterialTheme.colorScheme

    Canvas(modifier = Modifier.fillMaxSize()) {
        val padLeft = 36.dp.toPx()
        val padRight = 54.dp.toPx()
        val padTop = 30.dp.toPx()
        val padBottom = 42.dp.toPx()

        val availW = (size.width - padLeft - padRight).coerceAtLeast(40f)
        val availH = (size.height - padTop - padBottom).coerceAtLeast(40f)

        val screenH = config.screenHeightMeters.coerceAtLeast(0.5)
        val spanH = max(screenH, result.projectedTotalHeightMeters) * 1.32
        val activeThrowM = result.activeThrowMeters.coerceAtLeast(0.5)
        val rawMaxThrowM = max(activeThrowM, result.maxThrowMeters).coerceAtLeast(1.5)
        val maxThrowDisplay = UnitFormatter.metersToDisplay(rawMaxThrowM * 1.08, unit)
        val stepCandidates = if (unit == MeasurementUnit.IMPERIAL) {
            listOf(2, 5, 10, 20, 25, 50, 100)
        } else {
            listOf(1, 2, 5, 10, 20, 50)
        }
        val stepDisplay = stepCandidates.firstOrNull { maxThrowDisplay / it <= 6.5 } ?: stepCandidates.last()
        val stepMeters = UnitFormatter.displayToMeters(stepDisplay.toDouble(), unit)
        val maxDepthM = max(rawMaxThrowM * 1.08, ceil(rawMaxThrowM / stepMeters) * stepMeters)

        // Strict 1:1 scale anchored to lens max throw so projector physically slides closer/farther
        val scale = min(availW / maxDepthM.toFloat(), availH / spanH.toFloat())
        val totalSpanPx = maxDepthM.toFloat() * scale
        val screenX = padLeft + (availW + totalSpanPx) / 2f // Stationary screen at right (d = 0)
        val midY = padTop + availH / 2f

        fun xAtDepth(depthMeters: Double): Float = screenX - depthMeters.toFloat() * scale
        fun yFromCenter(metersFromCenter: Double): Float = midY - metersFromCenter.toFloat() * scale

        val projX = xAtDepth(activeThrowM)
        val screenTopY = yFromCenter(screenH / 2.0)
        val screenBotY = yFromCenter(-screenH / 2.0)
        val centerY = midY
        val stepPx = stepMeters.toFloat() * scale
        val unitShort = if (unit == MeasurementUnit.IMPERIAL) "ft" else "m"

        // 1. Calibrated 1:1 square grid aligned to screen plane (d = 0) and center optical axis
        val gridLeft = 10.dp.toPx()
        val gridRight = screenX + 6.dp.toPx()
        val gridTop = 20.dp.toPx()
        val gridBottom = size.height - padBottom + 6.dp.toPx()
        if (stepPx >= 8.dp.toPx()) {
            val gridCol = studioColors.gridLine.copy(alpha = 0.28f)
            clipRect(gridLeft, gridTop, gridRight, gridBottom) {
                var k = 0
                while (true) {
                    val gx = xAtDepth(k * stepMeters)
                    if (gx < gridLeft - 1f) break
                    drawLine(gridCol, Offset(gx, gridTop), Offset(gx, gridBottom), strokeWidth = 1f)
                    k++
                }
                val stepsY = ceil(max(midY - gridTop, gridBottom - midY) / stepPx).toInt() + 1
                for (i in -stepsY..stepsY) {
                    val gy = midY + i * stepPx
                    if (gy in (gridTop - 1f)..(gridBottom + 1f)) {
                        drawLine(gridCol, Offset(gridLeft, gy), Offset(gridRight, gy), strokeWidth = 1f)
                    }
                }
            }
        }

        // 2. Calibrated horizontal distance ruler along bottom (0 ft at screen, expanding left)
        val rulerY = gridBottom + 2.dp.toPx()
        val maxTickIdx = ceil(maxDepthM / stepMeters).toInt()
        val rulerLeftX = max(12.dp.toPx(), xAtDepth(maxTickIdx * stepMeters))
        drawLine(
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            start = Offset(rulerLeftX, rulerY),
            end = Offset(screenX, rulerY),
            strokeWidth = 1.dp.toPx(),
        )
        val rulerPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            textSize = 8.dp.toPx()
            color = colorScheme.onSurfaceVariant.toArgb()
        }
        for (k in 0..maxTickIdx) {
            val tx = xAtDepth(k * stepMeters)
            if (tx < 12.dp.toPx()) break
            drawLine(
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                start = Offset(tx, rulerY - 4.dp.toPx()),
                end = Offset(tx, rulerY + 2.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
            drawContext.canvas.nativeCanvas.drawText(
                "${k * stepDisplay} $unitShort",
                tx,
                rulerY + 10.dp.toPx(),
                rulerPaint,
            )
        }

        // 3. Lens zoom range band (minThrow -> maxThrow)
        val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
        if (!config.isCustomThrowMode && config.selectedLens?.isFixed != true) {
            val xMin = xAtDepth(result.minThrowMeters)
            val xMax = xAtDepth(result.maxThrowMeters)
            val leftBand = min(xMin, xMax)
            val bandW = abs(xMax - xMin).coerceAtLeast(2f)
            val bandColor = if (result.isThrowWithinLensRange) {
                studioColors.nominal.copy(alpha = 0.14f)
            } else {
                colorScheme.error.copy(alpha = 0.14f)
            }
            val edgeCol = if (result.isThrowWithinLensRange) studioColors.nominal.copy(alpha = 0.55f) else colorScheme.error.copy(alpha = 0.55f)
            drawRect(
                color = bandColor,
                topLeft = Offset(leftBand, screenTopY - 6.dp.toPx()),
                size = Size(bandW, (screenBotY - screenTopY) + 12.dp.toPx()),
            )
            drawLine(edgeCol, Offset(xMin, screenTopY - 6.dp.toPx()), Offset(xMin, screenBotY + 6.dp.toPx()), strokeWidth = 1f, pathEffect = dash)
            drawLine(edgeCol, Offset(xMax, screenTopY - 6.dp.toPx()), Offset(xMax, screenBotY + 6.dp.toPx()), strokeWidth = 1f, pathEffect = dash)
        }

        // 4. V-shift vertical travel indicator at active projector position
        val shiftHalfPx = result.vShiftTravelMeters.toFloat() * scale
        val shiftTopY = (centerY - shiftHalfPx).coerceAtLeast(gridTop + 4.dp.toPx())
        val shiftBotY = (centerY + shiftHalfPx).coerceAtMost(gridBottom - 4.dp.toPx())
        drawLine(
            color = studioColors.nominal.copy(alpha = 0.7f),
            start = Offset(projX - 20.dp.toPx(), shiftTopY),
            end = Offset(projX - 20.dp.toPx(), shiftBotY),
            strokeWidth = 2.dp.toPx(),
            pathEffect = dash,
        )

        val distinctRows = result.rigPoints.filter { it.col == 0 }
        distinctRows.forEachIndexed { rIdx, rig ->
            val chColor = ProjectorChannelColors[rIdx % ProjectorChannelColors.size]
            val rowTopY = yFromCenter(rig.topFromBottomMeters - screenH / 2.0)
            val rowBotY = yFromCenter(rig.bottomFromBottomMeters - screenH / 2.0)
            val rowMountY = if (distinctRows.size == 1) {
                centerY
            } else {
                yFromCenter(rig.centerYMeters - screenH / 2.0)
            }

            val conePath = Path().apply {
                moveTo(projX, rowMountY)
                lineTo(screenX, rowTopY)
                lineTo(screenX, rowBotY)
                close()
            }
            drawPath(conePath, color = chColor.copy(alpha = 0.16f))
            drawPath(conePath, color = chColor.copy(alpha = 0.75f), style = Stroke(width = 1.2.dp.toPx()))

            // Dashed horizontal optical centerline straight to screen center
            drawLine(
                color = studioColors.blendAccent.copy(alpha = 0.65f),
                start = Offset(projX, rowMountY),
                end = Offset(screenX, rowMountY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash,
            )

            val bodyW = 16.dp.toPx()
            val bodyH = 10.dp.toPx()
            val effectiveProtrusionForIcon = if (result.hasLensSpecs) result.lensProtrusionMm else 180.0
            val barrelL = (5.0 + (effectiveProtrusionForIcon / 350.0).coerceIn(0.25, 1.0) * 5.0).dp.toPx()
            drawRect(
                color = colorScheme.surfaceVariant,
                topLeft = Offset(projX - bodyW - barrelL, rowMountY - bodyH / 2f),
                size = Size(bodyW, bodyH),
            )
            drawRect(
                color = chColor,
                topLeft = Offset(projX - bodyW - barrelL, rowMountY - bodyH / 2f),
                size = Size(bodyW, bodyH),
                style = Stroke(width = 1.4.dp.toPx()),
            )
            // Protruding lens barrel on front of projector facing screen
            drawRect(
                color = chColor,
                topLeft = Offset(projX - barrelL, rowMountY - 2.5.dp.toPx()),
                size = Size(barrelL, 5.dp.toPx()),
            )
        }

        drawLine(
            color = colorScheme.primary,
            start = Offset(screenX, screenTopY),
            end = Offset(screenX, screenBotY),
            strokeWidth = 4.dp.toPx(),
        )

        val dimLineY = min(gridBottom - 10.dp.toPx(), screenBotY + 18.dp.toPx())
        val throwDimCol = if (result.isThrowWithinLensRange) studioColors.blendAccent else colorScheme.error
        drawCompactDimensionCallout(
            startX = projX,
            endX = screenX,
            y = dimLineY,
            label = "THROW ${UnitFormatter.formatLength(result.activeThrowMeters, unit, 1)}",
            lineColor = throwDimCol,
            textColor = throwDimCol,
            bgColor = studioColors.diagramBg.copy(alpha = 0.92f),
        )

        drawVerticalDimensionLine(
            top = Offset(screenX + 18.dp.toPx(), screenTopY),
            bottom = Offset(screenX + 18.dp.toPx(), screenBotY),
            label = UnitFormatter.formatLength(config.screenHeightMeters, unit, 1),
            lineColor = colorScheme.onSurfaceVariant,
            textColor = colorScheme.onSurface,
        )

        drawBadgeText(
            text = "1 SQ = $stepDisplay ${unitShort.uppercase(Locale.US)}",
            center = Offset(size.width - 42.dp.toPx(), 12.dp.toPx()),
            bgColor = studioColors.diagramBg.copy(alpha = 0.94f),
            borderColor = colorScheme.outline,
            textColor = colorScheme.onSurface,
        )

        val captionPaint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            typeface = Typeface.MONOSPACE
            textSize = 8.4.dp.toPx()
            color = studioColors.nominal.toArgb()
        }
        drawContext.canvas.nativeCanvas.drawText(
            "1:1 SIDE CONE · VFOV ${String.format(Locale.US, "%.1f°", result.vFovDegrees)} · V-SHIFT ±${UnitFormatter.formatLengthCompact(result.vShiftTravelMeters, unit)}",
            10.dp.toPx(),
            15.dp.toPx(),
            captionPaint,
        )
    }
}

private fun DrawScope.drawBlueprintGrid(gridColor: Color) {
    val step = 24.dp.toPx()
    var x = step
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.7f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.7f)
        y += step
    }
}

private fun DrawScope.drawHatchedZone(
    rect: Rect,
    fillColor: Color,
    strokeColor: Color,
) {
    drawRect(
        color = fillColor,
        topLeft = rect.topLeft,
        size = rect.size,
    )
    clipRect(rect.left, rect.top, rect.right, rect.bottom) {
        val spacing = 6.dp.toPx()
        val diag = rect.width + rect.height
        var offset = -rect.height
        while (offset < diag) {
            drawLine(
                color = strokeColor.copy(alpha = 0.65f),
                start = Offset(rect.left + offset, rect.top),
                end = Offset(rect.left + offset + rect.height, rect.bottom),
                strokeWidth = 1.dp.toPx(),
            )
            offset += spacing
        }
    }
    drawRect(
        color = strokeColor,
        topLeft = rect.topLeft,
        size = rect.size,
        style = Stroke(width = 1.1.dp.toPx()),
    )
}

private fun DrawScope.drawBadgeText(
    text: String,
    center: Offset,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
) {
    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        textSize = 9.dp.toPx()
        isFakeBoldText = true
        color = textColor.toArgb()
    }
    val textW = paint.measureText(text)
    val padH = 4.dp.toPx()
    val padV = 3.dp.toPx()
    val boxH = paint.textSize + padV * 2
    val boxW = textW + padH * 2
    val topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f)

    drawRoundRect(
        color = bgColor,
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
    )
    drawRoundRect(
        color = borderColor,
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
        style = Stroke(width = 0.9.dp.toPx()),
    )
    drawContext.canvas.nativeCanvas.drawText(
        text,
        center.x,
        center.y + paint.textSize * 0.34f,
        paint,
    )
}

private fun DrawScope.drawDimensionLine(
    start: Offset,
    end: Offset,
    label: String,
    lineColor: Color,
    textColor: Color,
) {
    val tick = 4.dp.toPx()
    drawLine(lineColor, start, end, strokeWidth = 1.dp.toPx())
    drawLine(lineColor, Offset(start.x, start.y - tick), Offset(start.x, start.y + tick), strokeWidth = 1.dp.toPx())
    drawLine(lineColor, Offset(end.x, end.y - tick), Offset(end.x, end.y + tick), strokeWidth = 1.dp.toPx())

    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        textSize = 10.dp.toPx()
        color = textColor.toArgb()
    }
    drawContext.canvas.nativeCanvas.drawText(
        label,
        (start.x + end.x) / 2f,
        start.y - 5.dp.toPx(),
        paint,
    )
}

private fun DrawScope.drawCompactDimensionCallout(
    startX: Float,
    endX: Float,
    y: Float,
    label: String,
    lineColor: Color,
    textColor: Color,
    bgColor: Color,
) {
    val leftX = min(startX, endX)
    val rightX = max(startX, endX)
    val tick = 4.dp.toPx()
    drawLine(lineColor, Offset(leftX, y), Offset(rightX, y), strokeWidth = 1.3.dp.toPx())
    drawLine(lineColor, Offset(leftX, y - tick), Offset(leftX, y + tick), strokeWidth = 1.3.dp.toPx())
    drawLine(lineColor, Offset(rightX, y - tick), Offset(rightX, y + tick), strokeWidth = 1.3.dp.toPx())

    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        textSize = 8.4.dp.toPx()
        isFakeBoldText = true
        color = textColor.toArgb()
    }
    val textW = paint.measureText(label)
    val padH = 3.5.dp.toPx()
    val padV = 2.dp.toPx()
    val boxW = textW + padH * 2
    val boxH = paint.textSize + padV * 2
    val midX = ((leftX + rightX) / 2f).coerceIn(boxW / 2f + 4.dp.toPx(), size.width - boxW / 2f - 4.dp.toPx())
    val topLeft = Offset(midX - boxW / 2f, y - boxH / 2f)

    drawRoundRect(
        color = bgColor,
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
    )
    drawRoundRect(
        color = lineColor.copy(alpha = 0.7f),
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )
    drawContext.canvas.nativeCanvas.drawText(
        label,
        midX,
        y + paint.textSize * 0.34f,
        paint,
    )
}

private fun DrawScope.drawVerticalDimensionLine(
    top: Offset,
    bottom: Offset,
    label: String,
    lineColor: Color,
    textColor: Color,
) {
    val tick = 4.dp.toPx()
    drawLine(lineColor, top, bottom, strokeWidth = 1.dp.toPx())
    drawLine(lineColor, Offset(top.x - tick, top.y), Offset(top.x + tick, top.y), strokeWidth = 1.dp.toPx())
    drawLine(lineColor, Offset(bottom.x - tick, bottom.y), Offset(bottom.x + tick, bottom.y), strokeWidth = 1.dp.toPx())

    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        textSize = 9.5.dp.toPx()
        color = textColor.toArgb()
    }
    val midX = top.x
    val midY = (top.y + bottom.y) / 2f
    drawContext.canvas.nativeCanvas.save()
    drawContext.canvas.nativeCanvas.rotate(-90f, midX - 6.dp.toPx(), midY)
    drawContext.canvas.nativeCanvas.drawText(label, midX - 6.dp.toPx(), midY, paint)
    drawContext.canvas.nativeCanvas.restore()
}
