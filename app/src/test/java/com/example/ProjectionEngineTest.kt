package com.example

import com.example.domain.AdvisorySeverity
import com.example.domain.BlendMode
import com.example.domain.BrightnessGrade
import com.example.domain.DefaultCatalog
import com.example.domain.HorizontalOvershootSide
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectionEngine
import com.example.domain.ProjectorOrientation
import com.example.domain.StackingMode
import com.example.domain.ThrowInputMode
import com.example.domain.UnitFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectionEngineTest {

    @Test
    fun `RQ25K with ET-D3LEW10 on 12x36 screen computes exact blend and throw`() {
        val rq25k = DefaultCatalog.panasonicRq25k
        val lew10 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3lew10" } // 1.52-2.07:1
        val screen12x36 = DefaultCatalog.defaultScreens.first { it.id == "screen_12x36" } // 36x12 ft
        val cfg = ProjectionConfig(
            screenWidthMeters = screen12x36.widthMeters,
            screenHeightMeters = screen12x36.heightMeters,
            projector = rq25k,
            selectedLens = lew10,
            cols = 2,
            rows = 1,
            blendMode = BlendMode.AUTO_FIT,
            activeThrowRatio = 1.60,
            useCustomThrowOverride = false,
        )
        val res = ProjectionEngine.calculate(cfg)

        // Single image width = 12 ft * 1.6 = 19.2 ft = 5.85216 m
        assertEquals(5.85216, res.projImageWidthMeters, 0.001)
        assertEquals(1, res.hBlendSeams)
        assertEquals(0, res.vBlendSeams)
        assertTrue("Expected positive horizontal blend", res.hBlendPercent > 0.0)
        // Throw at 1.60:1 = 5.85216 * 1.60 = 9.363456 m
        assertEquals(9.363456, res.activeThrowMeters, 0.001)
        assertTrue(res.isThrowWithinLensRange)
        assertEquals(2, res.rigPoints.size)
        assertEquals(0.0, res.rigPoints.first().leftMeters, 0.001)
        assertEquals(screen12x36.widthMeters, res.rigPoints.last().rightMeters, 0.001)
    }

    @Test
    fun `RQ25K fixed UST lens ET-D3LEU100 and ultra-long ET-D3LET80 calculate accurately`() {
        val rq25k = DefaultCatalog.panasonicRq25k
        val leu100 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3leu100" } // 0.37:1 fixed
        val let80 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3let80" } // 8.83-16.60:1
        assertTrue(leu100.isFixed)
        assertFalse(let80.isFixed)

        val ustRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 9.144, // 30 ft
                screenHeightMeters = 3.048, // 10 ft
                projector = rq25k,
                selectedLens = leu100,
                cols = 2,
                activeThrowRatio = 0.37,
                useCustomThrowOverride = false,
            )
        )
        assertEquals(0.37, ustRes.activeThrowRatio, 0.001)
        assertEquals(ustRes.projImageWidthMeters * 0.37, ustRes.activeThrowMeters, 0.001)
        assertTrue(ustRes.isThrowWithinLensRange)

        val longRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 9.144,
                screenHeightMeters = 3.048,
                projector = rq25k,
                selectedLens = let80,
                cols = 2,
                activeThrowRatio = 15.0,
                useCustomThrowOverride = false,
            )
        )
        assertEquals(15.0, longRes.activeThrowRatio, 0.001)
        assertTrue(longRes.isThrowWithinLensRange)
    }

    @Test
    fun `2x2 multi-row target overlap computes both H and V blend zones and rigging points`() {
        val cfg = ProjectionConfig(
            screenWidthMeters = 10.0,
            screenHeightMeters = 6.0,
            projector = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1200, ansiLumens = 20_000),
            cols = 2,
            rows = 2,
            blendMode = BlendMode.TARGET_OVERLAP,
            targetHOverlapPercent = 20.0,
            targetVOverlapPercent = 15.0,
            customThrowRatio = 1.60,
        )
        val res = ProjectionEngine.calculate(cfg)

        assertEquals(4, res.totalProjectors)
        assertEquals(4, res.rigPoints.size)
        assertEquals(1, res.hBlendSeams)
        assertEquals(1, res.vBlendSeams)
        assertEquals(20.0, res.hBlendPercent, 0.01)
        assertEquals(15.0, res.vBlendPercent, 0.01)
        assertEquals(384, res.hBlendPixels) // 20% of 1920
        assertEquals(180, res.vBlendPixels) // 15% of 1200
        assertEquals(3456, res.compositeResWidth) // 2*1920 - 384
        assertEquals(2220, res.compositeResHeight) // 2*1200 - 180
        assertTrue(res.luminanceFootLamberts > 10.0)
        assertTrue(res.luminanceNits > 30.0)
        assertTrue(res.illuminanceLux > 100.0)
    }

    @Test
    fun `custom throw distance outside selected RQ25K lens triggers critical advisory`() {
        val rq25k = DefaultCatalog.panasonicRq25k
        val lew10 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3lew10" } // 1.52-2.07:1
        val cfg = ProjectionConfig(
            screenWidthMeters = 10.0,
            screenHeightMeters = 3.0,
            projector = rq25k,
            selectedLens = lew10,
            cols = 2,
            rows = 1,
            useCustomThrowOverride = true,
            customThrowInputMode = ThrowInputMode.DISTANCE,
            customThrowDistanceMeters = 2.0, // very short -> outside 1.52-2.07 lens
        )
        val res = ProjectionEngine.calculate(cfg)

        assertFalse(res.isThrowWithinLensRange)
        assertTrue(res.advisories.any { it.severity == AdvisorySeverity.CRITICAL && it.title.contains("Lens") })
    }

    @Test
    fun `custom projector without specific lens accepts any throw ratio and custom resolution or lumens`() {
        val cfg = ProjectionConfig(
            screenWidthMeters = 9.144, // 30 ft
            screenHeightMeters = 3.048, // 10 ft
            projector = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1080, ansiLumens = 15_000),
            selectedLens = null,
            cols = 2,
            rows = 1,
            customThrowInputMode = ThrowInputMode.RATIO,
            customThrowRatio = 0.80,
        )
        val res = ProjectionEngine.calculate(cfg)

        assertTrue(res.isThrowWithinLensRange)
        assertEquals(0.80, res.activeThrowRatio, 0.001)
        assertEquals(res.projImageWidthMeters * 0.80, res.activeThrowMeters, 0.001)
        assertEquals(15_000.0 / (res.projImageWidthMeters * res.projImageHeightMeters), res.illuminanceLux, 0.01)
        assertFalse(res.advisories.any { it.title.contains("Lens") })
    }

    @Test
    fun `portrait orientation swaps effective sensor dimensions`() {
        val cfg = ProjectionConfig(
            screenWidthMeters = 6.0,
            screenHeightMeters = 4.0,
            projector = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1200),
            cols = 3,
            rows = 1,
            orientation = ProjectorOrientation.PORTRAIT,
        )
        val res = ProjectionEngine.calculate(cfg)

        assertEquals(1200, res.effResWidth)
        assertEquals(1920, res.effResHeight)
    }

    @Test
    fun `lens positions compute exact distance from center, between lenses, and end to closest lens`() {
        // 40 ft x 10 ft screen (12.192m x 3.048m), 3x1 16:10 (16 ft x 10 ft per projector)
        // Blend = 4 ft (25%), P1 center = 8 ft, P2 center = 20 ft (CL), P3 center = 32 ft
        val feetToMeters = 0.3048
        val proj16x10 = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1200)
        val cfgOdd = ProjectionConfig(
            screenWidthMeters = 40.0 * feetToMeters,
            screenHeightMeters = 10.0 * feetToMeters,
            projector = proj16x10,
            cols = 3,
            rows = 1,
            blendMode = BlendMode.AUTO_FIT,
        )
        val resOdd = ProjectionEngine.calculate(cfgOdd)

        assertEquals(12.0 * feetToMeters, resOdd.centerSpacingXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resOdd.endToClosestLensXMeters, 0.001)
        assertEquals(-12.0 * feetToMeters, resOdd.rigPoints[0].offsetFromCenterXMeters, 0.001)
        assertEquals(0.0, resOdd.rigPoints[1].offsetFromCenterXMeters, 0.001)
        assertEquals(12.0 * feetToMeters, resOdd.rigPoints[2].offsetFromCenterXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resOdd.rigPoints[0].distanceFromNearestEndMeters, 0.001)
        assertEquals(20.0 * feetToMeters, resOdd.rigPoints[1].distanceFromNearestEndMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resOdd.rigPoints[2].distanceFromNearestEndMeters, 0.001)

        // Default 10x30 ft screen, 2x1 16:10 (16 ft each, 2 ft blend)
        // P1 center = 8 ft (-7 ft from CL), P2 center = 22 ft (+7 ft from CL)
        val cfgDefault = ProjectionConfig(
            screenWidthMeters = 30.0 * feetToMeters,
            screenHeightMeters = 10.0 * feetToMeters,
            projector = proj16x10,
            cols = 2,
            rows = 1,
            blendMode = BlendMode.AUTO_FIT,
        )
        val resDefault = ProjectionEngine.calculate(cfgDefault)

        assertEquals(14.0 * feetToMeters, resDefault.centerSpacingXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resDefault.endToClosestLensXMeters, 0.001)
        assertEquals(-7.0 * feetToMeters, resDefault.rigPoints[0].offsetFromCenterXMeters, 0.001)
        assertEquals(7.0 * feetToMeters, resDefault.rigPoints[1].offsetFromCenterXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resDefault.rigPoints[0].distanceFromNearestEndMeters, 0.001)
        assertEquals(8.0 * feetToMeters, resDefault.rigPoints[1].distanceFromNearestEndMeters, 0.001)
    }

    @Test
    fun `default screens, RQ25K lenses, and resolution dropdown defaults match spec`() {
        assertEquals(listOf("10×30 ft", "12×36 ft", "15×45 ft"), DefaultCatalog.defaultScreens.map { it.name })
        assertEquals(10, DefaultCatalog.panasonicRq25k.compatibleLenses.size)
        assertEquals(1920, DefaultCatalog.genericProjector.resWidth)
        assertEquals(1080, DefaultCatalog.genericProjector.resHeight)
        assertEquals(
            listOf(1920 to 1080, 1920 to 1200, 3840 to 2160, 4096 to 2160),
            DefaultCatalog.resolutionOptions.map { it.width to it.height },
        )
    }

    @Test
    fun `all 7 Panasonic models and Barco equivalents exist with chip-specific throw ratios`() {
        val panasonicNames = DefaultCatalog.defaultProjectors
            .filter { it.brand == "Panasonic" }
            .map { it.name }
        assertEquals(
            listOf(
                "Panasonic PT-RQ18K",
                "Panasonic PT-RQ25K",
                "Panasonic PT-RQ35K",
                "Panasonic PT-RQ45K",
                "Panasonic PT-RZ12K",
                "Panasonic PT-RZ21K",
                "Panasonic PT-RZ31K",
            ),
            panasonicNames,
        )

        val barcoModels = DefaultCatalog.defaultProjectors.filter { it.brand == "Barco" }
        assertEquals(8, barcoModels.size)

        // All lens IDs across the entire built-in catalog must be globally unique
        val allLensIds = DefaultCatalog.defaultProjectors.flatMap { it.compatibleLenses }.map { it.id }
        assertEquals(allLensIds.size, allLensIds.toSet().size)

        // Verify Panasonic 0.8" vs 0.96" chip throw ratio difference on ET-D3LEW10 / ET-D75LE10
        val rq25kLew10 = DefaultCatalog.panasonicRq25k.compatibleLenses.first { it.model.contains("LEW10") }
        val rq35kLew10 = DefaultCatalog.panasonicRq35k.compatibleLenses.first { it.model.contains("LEW10") }
        val rz21kLe10 = DefaultCatalog.panasonicRz21k.compatibleLenses.first { it.model.contains("LE10") }
        assertEquals(1.52, rq25kLew10.minThrowRatio, 0.001)
        assertEquals(2.07, rq25kLew10.maxThrowRatio, 0.001)
        assertEquals(1.26, rq35kLew10.minThrowRatio, 0.001)
        assertEquals(1.72, rq35kLew10.maxThrowRatio, 0.001)
        assertEquals(1.30, rz21kLe10.minThrowRatio, 0.001)
        assertEquals(1.67, rz21kLe10.maxThrowRatio, 0.001)

        // Verify Barco 0.96" WUXGA/QDX vs 0.90" 4K-UHD chip throw ratio difference on TLD+ 1.39-1.87:1
        val udmW22Std = DefaultCatalog.barcoUdmW22.compatibleLenses.first { it.model.contains("R9862010") }
        val udm4k22Std = DefaultCatalog.barcoUdm4k22.compatibleLenses.first { it.model.contains("R9862010") }
        val qdx4k45Std = DefaultCatalog.barcoQdx4k45.compatibleLenses.first { it.model.contains("R9862010") }
        assertEquals(1.39, udmW22Std.minThrowRatio, 0.001)
        assertEquals(1.87, udmW22Std.maxThrowRatio, 0.001)
        assertEquals(1.48, udm4k22Std.minThrowRatio, 0.001)
        assertEquals(1.99, udm4k22Std.maxThrowRatio, 0.001)
        assertEquals(1.39, qdx4k45Std.minThrowRatio, 0.001)
        assertEquals(1.87, qdx4k45Std.maxThrowRatio, 0.001)
    }

    @Test
    fun `lens throw limit detection flags within 15 percent of either zoom end`() {
        // 1.00 - 2.00:1 span = 1.00 -> <= 1.15 or >= 1.85 is near limit; 1.16..1.84 is safe
        val zoomLens = DefaultCatalog.barcoUdmW22.compatibleLenses.first { it.model.contains("R9862010") } // 1.39..1.87 (span 0.48, 15% = 0.072)
        val wideEdge = zoomLens.minThrowRatio + 0.15 * (zoomLens.maxThrowRatio - zoomLens.minThrowRatio)
        val teleEdge = zoomLens.maxThrowRatio - 0.15 * (zoomLens.maxThrowRatio - zoomLens.minThrowRatio)

        assertTrue(zoomLens.isNearThrowLimit(zoomLens.minThrowRatio))
        assertTrue(zoomLens.isNearThrowLimit(wideEdge - 0.001))
        assertFalse(zoomLens.isNearThrowLimit(wideEdge + 0.01))
        assertFalse(zoomLens.isNearThrowLimit((zoomLens.minThrowRatio + zoomLens.maxThrowRatio) / 2.0))
        assertFalse(zoomLens.isNearThrowLimit(teleEdge - 0.01))
        assertTrue(zoomLens.isNearThrowLimit(teleEdge + 0.001))
        assertTrue(zoomLens.isNearThrowLimit(zoomLens.maxThrowRatio))

        // Fixed and custom lenses should never trigger the zoom-end warning
        val fixedLens = DefaultCatalog.panasonicRq25k.compatibleLenses.first { it.isFixed }
        assertFalse(fixedLens.isNearThrowLimit(fixedLens.minThrowRatio))
        assertFalse(DefaultCatalog.customLensOption.isNearThrowLimit(0.20))
    }

    @Test
    fun `target overlap defaults to 30 percent and recommendedCols returns exact minimum to fulfill it`() {
        val defaultCfg = ProjectionConfig()
        assertEquals(30.0, defaultCfg.targetHOverlapPercent, 0.001)
        assertEquals(30.0, defaultCfg.targetVOverlapPercent, 0.001)

        val feetToMeters = 0.3048
        val proj16x9 = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1080)
        val proj16x10 = DefaultCatalog.panasonicRq25k // 3840x2400 (16:10)

        // Single projector sufficient for 10x15 ft on 16:9
        assertEquals(
            1,
            ProjectionEngine.recommendedCols(
                defaultCfg.copy(
                    screenWidthMeters = 15.0 * feetToMeters,
                    screenHeightMeters = 10.0 * feetToMeters,
                    projector = proj16x9,
                )
            )
        )

        // 10x30 ft on 16:9 -> 2 projectors give 31.25% >= 30%
        val cfg30x10_16x9 = defaultCfg.copy(
            screenWidthMeters = 30.0 * feetToMeters,
            screenHeightMeters = 10.0 * feetToMeters,
            projector = proj16x9,
        )
        assertEquals(2, ProjectionEngine.recommendedCols(cfg30x10_16x9))
        assertTrue(ProjectionEngine.calculate(cfg30x10_16x9.copy(cols = 2)).hBlendPercent >= 30.0)

        // 10x30 ft on 16:10 -> 2 gives 12.5% (< 30%), 3 gives 56.25% (>= 30%) -> minimum is 3
        val cfg30x10_16x10 = cfg30x10_16x9.copy(projector = proj16x10)
        assertEquals(3, ProjectionEngine.recommendedCols(cfg30x10_16x10))
        assertTrue(ProjectionEngine.calculate(cfg30x10_16x10.copy(cols = 2)).hBlendPercent < 30.0)
        assertTrue(ProjectionEngine.calculate(cfg30x10_16x10.copy(cols = 3)).hBlendPercent >= 30.0)

        // 10x40 ft on 16:10 -> 3 gives 25.0% (< 30%), 4 gives 50.0% (>= 30%) -> minimum is 4 at 30%
        val cfg40x10_16x10 = cfg30x10_16x10.copy(screenWidthMeters = 40.0 * feetToMeters)
        assertEquals(4, ProjectionEngine.recommendedCols(cfg40x10_16x10))
        assertEquals(25.0, ProjectionEngine.calculate(cfg40x10_16x10.copy(cols = 3)).hBlendPercent, 0.01)
        assertTrue(ProjectionEngine.calculate(cfg40x10_16x10.copy(cols = 4)).hBlendPercent >= 30.0)

        // When user lowers Settings minimum overlap to 25%, 10x40 ft on 16:10 needs only 3 projectors
        val cfg40x10_at25 = cfg40x10_16x10.copy(targetHOverlapPercent = 25.0)
        assertEquals(3, ProjectionEngine.recommendedCols(cfg40x10_at25))

        // 10x60 ft on 16:10 -> 4 gives 8.3% (< 30%), 5 gives 31.25% (>= 30%) -> minimum is 5
        val cfg60x10_16x10 = cfg30x10_16x10.copy(screenWidthMeters = 60.0 * feetToMeters)
        assertEquals(5, ProjectionEngine.recommendedCols(cfg60x10_16x10))
        assertTrue(ProjectionEngine.calculate(cfg60x10_16x10.copy(cols = 4)).hBlendPercent < 30.0)
        assertTrue(ProjectionEngine.calculate(cfg60x10_16x10.copy(cols = 5)).hBlendPercent >= 30.0)
    }

    @Test
    fun `specific projectors expose appropriate operating resolutions and honor Settings default 1920x1080`() {
        // System default preference is 1920x1080 for both 4K+ and WUXGA projectors
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRq25k))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoUdm4k22))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoQdx4k45))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRz21k))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoUdmW22))

        // When user changes Settings default to 3840x2160, 4K projectors use 3840x2160 and WUXGA gracefully falls back to 1920x1080
        assertEquals(3840 to 2160, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRq25k, 3840, 2160))
        assertEquals(3840 to 2160, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoUdm4k22, 3840, 2160))
        assertEquals(3840 to 2160, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoQdx4k45, 3840, 2160))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRz21k, 3840, 2160))
        assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.barcoUdmW22, 3840, 2160))

        // When user chooses 1920x1200 in Settings, both 4K+ and WUXGA 16:10 models honor it
        assertEquals(1920 to 1200, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRq25k, 1920, 1200))
        assertEquals(1920 to 1200, DefaultCatalog.defaultOperatingResolutionFor(DefaultCatalog.panasonicRz21k, 1920, 1200))

        val rq25kOptions = DefaultCatalog.resolutionOptionsFor(DefaultCatalog.panasonicRq25k)
        assertEquals(
            listOf(3840 to 2160, 3840 to 2400, 1920 to 1200, 1920 to 1080),
            rq25kOptions.map { it.width to it.height },
        )

        // Switching RQ25K to 1920x1080 must still keep all 4 native-capable options available
        val rq25kIn1080p = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080)
        assertEquals(
            listOf(3840 to 2160, 3840 to 2400, 1920 to 1200, 1920 to 1080),
            DefaultCatalog.resolutionOptionsFor(rq25kIn1080p).map { it.width to it.height },
        )

        val rz21kOptions = DefaultCatalog.resolutionOptionsFor(DefaultCatalog.panasonicRz21k)
        assertEquals(
            listOf(1920 to 1080, 1920 to 1200),
            rz21kOptions.map { it.width to it.height },
        )

        // Every built-in projector defaults to 1920x1080 under system defaults
        DefaultCatalog.defaultProjectors.forEach { spec ->
            assertEquals(1920 to 1080, DefaultCatalog.defaultOperatingResolutionFor(spec))
        }
    }

    @Test
    fun `double stack and side converge keep 1x single projector lumens by default and double lumens when enabled`() {
        val baseCfg = ProjectionConfig(
            screenWidthMeters = 9.144,
            screenHeightMeters = 3.048,
            projector = DefaultCatalog.panasonicRq25k,
            cols = 2,
            rows = 1,
            stackingMode = StackingMode.SINGLE,
        )
        val single = ProjectionEngine.calculate(baseCfg)
        val doubleStackRedundant = ProjectionEngine.calculate(baseCfg.copy(stackingMode = StackingMode.DOUBLE_STACK))
        val sideConvergeRedundant = ProjectionEngine.calculate(baseCfg.copy(stackingMode = StackingMode.SIDE_CONVERGE))
        val doubleStackDoubled = ProjectionEngine.calculate(
            baseCfg.copy(stackingMode = StackingMode.DOUBLE_STACK, doubleStackLumens = true)
        )
        val sideConvergeDoubled = ProjectionEngine.calculate(
            baseCfg.copy(stackingMode = StackingMode.SIDE_CONVERGE, doubleStackLumens = true)
        )

        // Total hardware count always doubles regardless of lumen toggle
        assertEquals(2, single.totalProjectors)
        assertEquals(4, doubleStackRedundant.totalProjectors)
        assertEquals(4, sideConvergeRedundant.totalProjectors)
        assertEquals(4, doubleStackDoubled.totalProjectors)
        assertEquals(4, sideConvergeDoubled.totalProjectors)

        // Default (doubleStackLumens = false): 1x single-projector lumens for redundancy
        assertEquals(single.illuminanceLux, doubleStackRedundant.illuminanceLux, 0.01)
        assertEquals(single.luminanceNits, doubleStackRedundant.luminanceNits, 0.01)
        assertEquals(single.luminanceFootLamberts, doubleStackRedundant.luminanceFootLamberts, 0.01)
        assertEquals(single.luminanceFootLamberts, sideConvergeRedundant.luminanceFootLamberts, 0.01)

        // When enabled (doubleStackLumens = true): 2x brightness
        assertEquals(single.illuminanceLux * 2.0, doubleStackDoubled.illuminanceLux, 0.01)
        assertEquals(single.luminanceNits * 2.0, doubleStackDoubled.luminanceNits, 0.01)
        assertEquals(single.luminanceFootLamberts * 2.0, doubleStackDoubled.luminanceFootLamberts, 0.01)
        assertEquals(single.illuminanceLux * 2.0, sideConvergeDoubled.illuminanceLux, 0.01)
        assertEquals(single.luminanceNits * 2.0, sideConvergeDoubled.luminanceNits, 0.01)
        assertEquals(single.luminanceFootLamberts * 2.0, sideConvergeDoubled.luminanceFootLamberts, 0.01)

        // Blend geometry and lens center spacing remain identical
        assertEquals(single.hBlendPercent, doubleStackRedundant.hBlendPercent, 0.001)
        assertEquals(single.centerSpacingXMeters, sideConvergeRedundant.centerSpacingXMeters, 0.001)
    }

    @Test
    fun `closest lens to center and nearest off-center lens compute accurately for 1, 2, 3, and 4 columns`() {
        val feetToMeters = 0.3048
        val proj16x10 = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1200)

        // 1 column: single projector sits directly on CL
        val res1 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 16.0 * feetToMeters,
                screenHeightMeters = 10.0 * feetToMeters,
                projector = proj16x10,
                cols = 1,
                rows = 1,
                blendMode = BlendMode.AUTO_FIT,
            )
        )
        assertEquals(0.0, res1.closestLensToCenterXMeters, 0.001)
        assertEquals(0.0, res1.nearestOffCenterLensXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, res1.endToClosestLensXMeters, 0.001)

        // 2 columns on 30x10 ft: P1 at -7ft, P2 at +7ft -> closest to CL = 7ft, spacing = 14ft, edge = 8ft
        val res2 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 30.0 * feetToMeters,
                screenHeightMeters = 10.0 * feetToMeters,
                projector = proj16x10,
                cols = 2,
                rows = 1,
                blendMode = BlendMode.AUTO_FIT,
            )
        )
        assertEquals(7.0 * feetToMeters, res2.closestLensToCenterXMeters, 0.001)
        assertEquals(7.0 * feetToMeters, res2.nearestOffCenterLensXMeters, 0.001)
        assertEquals(14.0 * feetToMeters, res2.centerSpacingXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, res2.endToClosestLensXMeters, 0.001)

        // 3 columns on 40x10 ft: P1 at -12ft, P2 at 0ft (CL), P3 at +12ft -> closest = 0, nearest off-center = 12ft
        val res3 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 40.0 * feetToMeters,
                screenHeightMeters = 10.0 * feetToMeters,
                projector = proj16x10,
                cols = 3,
                rows = 1,
                blendMode = BlendMode.AUTO_FIT,
            )
        )
        assertEquals(0.0, res3.closestLensToCenterXMeters, 0.001)
        assertEquals(12.0 * feetToMeters, res3.nearestOffCenterLensXMeters, 0.001)
        assertEquals(12.0 * feetToMeters, res3.centerSpacingXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, res3.endToClosestLensXMeters, 0.001)

        // 4 columns on 50x10 ft: each 16ft wide, span between outer centers = 50 - 16 = 34ft -> spacing = 34/3 ft
        // Inner two lenses sit at +/- (spacing / 2) = 17/3 ft from CL
        val res4 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 50.0 * feetToMeters,
                screenHeightMeters = 10.0 * feetToMeters,
                projector = proj16x10,
                cols = 4,
                rows = 1,
                blendMode = BlendMode.AUTO_FIT,
            )
        )
        val expectedSpacing4 = (34.0 / 3.0) * feetToMeters
        assertEquals(expectedSpacing4, res4.centerSpacingXMeters, 0.001)
        assertEquals(expectedSpacing4 / 2.0, res4.closestLensToCenterXMeters, 0.001)
        assertEquals(expectedSpacing4 / 2.0, res4.nearestOffCenterLensXMeters, 0.001)
        assertEquals(8.0 * feetToMeters, res4.endToClosestLensXMeters, 0.001)
    }

    @Test
    fun `physical specs, rigged weights, lens protrusion, and power scale accurately with stacking`() {
        val rq25k = DefaultCatalog.panasonicRq25k
        val lew10 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3lew10" }
        val baseCfg = ProjectionConfig(
            screenWidthMeters = 9.144,
            screenHeightMeters = 3.048,
            projector = rq25k,
            selectedLens = lew10,
            cols = 2,
            rows = 1,
            stackingMode = StackingMode.SINGLE,
        )

        val single = ProjectionEngine.calculate(baseCfg)
        val expectedUnitWeight = rq25k.weightKg + lew10.weightKg + rq25k.estimatedCageWeightKg
        assertEquals(rq25k.weightKg, single.projectorWeightKg, 0.001)
        assertEquals(lew10.weightKg, single.lensWeightKg, 0.001)
        assertEquals(rq25k.estimatedCageWeightKg, single.estimatedCageWeightKg, 0.001)
        assertEquals(expectedUnitWeight, single.singleUnitRiggedWeightKg, 0.001)
        assertEquals(expectedUnitWeight, single.perZoneRiggedWeightKg, 0.001)
        assertEquals(expectedUnitWeight * 2.0, single.totalArrayRiggedWeightKg, 0.001)
        assertEquals(rq25k.depthMm + lew10.protrusionMm, single.totalDepthWithLensMm, 0.001)
        assertEquals(rq25k.maxPowerWatts, single.singleUnitPowerWatts)
        assertEquals(rq25k.maxPowerWatts, single.perZonePowerWatts)
        assertEquals(rq25k.maxPowerWatts * 2, single.totalArrayPowerWatts)
        assertEquals(rq25k.ratedAmps208V * 2.0, single.totalArrayAmps208V, 0.01)
        assertTrue(single.totalThermalBtuPerHour > 10_000)

        // Double stack doubles per-zone and total array weight, power, current, and thermal load
        val stacked = ProjectionEngine.calculate(baseCfg.copy(stackingMode = StackingMode.DOUBLE_STACK))
        assertEquals(expectedUnitWeight, stacked.singleUnitRiggedWeightKg, 0.001)
        assertEquals(expectedUnitWeight * 2.0, stacked.perZoneRiggedWeightKg, 0.001)
        assertEquals(expectedUnitWeight * 4.0, stacked.totalArrayRiggedWeightKg, 0.001)
        assertEquals(rq25k.maxPowerWatts * 2, stacked.perZonePowerWatts)
        assertEquals(rq25k.maxPowerWatts * 4, stacked.totalArrayPowerWatts)
        assertEquals(rq25k.ratedAmps208V * 4.0, stacked.totalArrayAmps208V, 0.01)
        assertTrue(kotlin.math.abs(single.totalThermalBtuPerHour * 2 - stacked.totalThermalBtuPerHour) <= 2)
    }

    @Test
    fun `all built-in projectors and lenses define positive physical, protrusion, and power specs`() {
        DefaultCatalog.defaultProjectors.forEach { proj ->
            assertTrue("${proj.name} weight must be positive", proj.weightKg > 15.0)
            assertTrue("${proj.name} cage weight must be positive", proj.estimatedCageWeightKg > 5.0)
            assertTrue("${proj.name} width must be positive", proj.widthMm > 300.0)
            assertTrue("${proj.name} height must be positive", proj.heightMm > 150.0)
            assertTrue("${proj.name} depth must be positive", proj.depthMm > 400.0)
            assertTrue("${proj.name} power watts must be positive", proj.maxPowerWatts >= 500)
            assertTrue("${proj.name} voltage spec must not be blank", proj.powerVoltageSpec.isNotBlank())
            assertTrue("${proj.name} 208V amps must be positive", proj.ratedAmps208V >= 2.5)

            proj.compatibleLenses.forEach { lens ->
                assertTrue("${lens.model} weight must be positive", lens.weightKg > 1.0)
                assertTrue("${lens.model} protrusion must be positive", lens.protrusionMm > 30.0)
            }
        }
    }

    @Test
    fun `center offset formatting spells out Left and Right so it never resembles fL foot-Lamberts`() {
        val sevenFtMeters = 7.0 * ProjectionEngine.METERS_PER_FOOT
        assertEquals("7.00 ft Left", UnitFormatter.formatCenterOffset(-sevenFtMeters, MeasurementUnit.IMPERIAL, 2))
        assertEquals("7.00 ft Right", UnitFormatter.formatCenterOffset(sevenFtMeters, MeasurementUnit.IMPERIAL, 2))
        assertEquals("0.00 ft (CL)", UnitFormatter.formatCenterOffset(0.0, MeasurementUnit.IMPERIAL, 2))

        assertEquals("Left 7.0ft", UnitFormatter.formatCenterOffsetCompact(-sevenFtMeters, MeasurementUnit.IMPERIAL))
        assertEquals("Right 7.0ft", UnitFormatter.formatCenterOffsetCompact(sevenFtMeters, MeasurementUnit.IMPERIAL))
        assertEquals("CL", UnitFormatter.formatCenterOffsetCompact(0.0, MeasurementUnit.IMPERIAL))

        assertFalse(UnitFormatter.formatCenterOffset(-sevenFtMeters, MeasurementUnit.IMPERIAL, 2).contains("ft L "))
        assertFalse(UnitFormatter.formatCenterOffset(-sevenFtMeters, MeasurementUnit.IMPERIAL, 2).endsWith("ft L"))
        assertFalse(UnitFormatter.formatCenterOffset(sevenFtMeters, MeasurementUnit.IMPERIAL, 2).endsWith("ft R"))
    }

    @Test
    fun `horizontal overshoot caps blend at maxBlendPercent and supports equal, left-only, and right-only placement`() {
        val feetToMeters = ProjectionEngine.METERS_PER_FOOT
        val proj16x9 = DefaultCatalog.genericProjector.copy(resWidth = 1920, resHeight = 1080)
        // 10 ft x 25 ft screen, 2x 16:9 projectors (each 17.7778 ft wide -> 35.5556 ft raw)
        // Exact fit forces 10.5556 ft overlap = 59.375% blend!
        val screenW = 25.0 * feetToMeters
        val screenH = 10.0 * feetToMeters
        val singleProjW = screenH * (16.0 / 9.0)

        // 1. Overshoot OFF: exact fit, 0 overshoot
        val offRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = screenW,
                screenHeightMeters = screenH,
                projector = proj16x9,
                cols = 2,
                rows = 1,
                targetHOverlapPercent = 20.0,
                horizontalOvershootEnabled = false,
                maxBlendPercent = 30.0,
            )
        )
        assertEquals(0.0, offRes.horizontalOvershootMeters, 0.001)
        assertEquals(screenW, offRes.projectedTotalWidthMeters, 0.001)
        assertTrue(offRes.hBlendPercent > 55.0)

        // 2. Overshoot ON with maxBlendPercent = 30%, BOTH_SIDES:
        // Blend capped at 30% -> projectedTotalW = singleProjW * (2 - 0.30) = 1.7 * singleProjW
        val expectedProjectedW = singleProjW * 1.7
        val expectedOvershoot = expectedProjectedW - screenW
        val equalRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = screenW,
                screenHeightMeters = screenH,
                projector = proj16x9,
                cols = 2,
                rows = 1,
                targetHOverlapPercent = 20.0,
                horizontalOvershootEnabled = true,
                horizontalOvershootSide = HorizontalOvershootSide.BOTH_SIDES,
                maxBlendPercent = 30.0,
            )
        )
        assertEquals(30.0, equalRes.hBlendPercent, 0.001)
        assertEquals(expectedOvershoot, equalRes.horizontalOvershootMeters, 0.001)
        assertEquals(expectedOvershoot / 2.0, equalRes.horizontalOvershootLeftMeters, 0.001)
        assertEquals(expectedOvershoot / 2.0, equalRes.horizontalOvershootRightMeters, 0.001)
        assertEquals(-expectedOvershoot / 2.0, equalRes.rigPoints.first().leftMeters, 0.001)
        assertEquals(screenW + expectedOvershoot / 2.0, equalRes.rigPoints.last().rightMeters, 0.001)
        assertEquals(equalRes.leftOuterLensToEdgeMeters, equalRes.rightOuterLensToEdgeMeters, 0.001)

        // 3. LEFT_ONLY: right edge flush with screenW, all overshoot on left
        val leftRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = screenW,
                screenHeightMeters = screenH,
                projector = proj16x9,
                cols = 2,
                rows = 1,
                targetHOverlapPercent = 20.0,
                horizontalOvershootEnabled = true,
                horizontalOvershootSide = HorizontalOvershootSide.LEFT_ONLY,
                maxBlendPercent = 30.0,
            )
        )
        assertEquals(30.0, leftRes.hBlendPercent, 0.001)
        assertEquals(expectedOvershoot, leftRes.horizontalOvershootLeftMeters, 0.001)
        assertEquals(0.0, leftRes.horizontalOvershootRightMeters, 0.001)
        assertEquals(-expectedOvershoot, leftRes.rigPoints.first().leftMeters, 0.001)
        assertEquals(screenW, leftRes.rigPoints.last().rightMeters, 0.001)
        assertEquals(singleProjW / 2.0, leftRes.rightOuterLensToEdgeMeters, 0.001)
        assertEquals(singleProjW / 2.0 - expectedOvershoot, leftRes.leftOuterLensToEdgeMeters, 0.001)

        // 4. RIGHT_ONLY: left edge flush with 0.0, all overshoot on right
        val rightRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = screenW,
                screenHeightMeters = screenH,
                projector = proj16x9,
                cols = 2,
                rows = 1,
                targetHOverlapPercent = 20.0,
                horizontalOvershootEnabled = true,
                horizontalOvershootSide = HorizontalOvershootSide.RIGHT_ONLY,
                maxBlendPercent = 30.0,
            )
        )
        assertEquals(30.0, rightRes.hBlendPercent, 0.001)
        assertEquals(0.0, rightRes.horizontalOvershootLeftMeters, 0.001)
        assertEquals(expectedOvershoot, rightRes.horizontalOvershootRightMeters, 0.001)
        assertEquals(0.0, rightRes.rigPoints.first().leftMeters, 0.001)
        assertEquals(screenW + expectedOvershoot, rightRes.rigPoints.last().rightMeters, 0.001)
        assertEquals(singleProjW / 2.0, rightRes.leftOuterLensToEdgeMeters, 0.001)
        assertEquals(singleProjW / 2.0 - expectedOvershoot, rightRes.rightOuterLensToEdgeMeters, 0.001)

        // Horizontal overshoot must NOT inflate total screen resolution, megapixels, or pixel density
        listOf(equalRes, leftRes, rightRes).forEach { ovRes ->
            assertEquals(offRes.compositeResWidth, ovRes.compositeResWidth)
            assertEquals(offRes.compositeResHeight, ovRes.compositeResHeight)
            assertEquals(offRes.totalMegapixels, ovRes.totalMegapixels, 0.001)
            assertEquals(offRes.pixelPitchMm, ovRes.pixelPitchMm, 0.005)
            assertEquals(offRes.pixelsPerInch, ovRes.pixelsPerInch, 0.05)
        }

        // 5. When exact-fit blend is already <= maxBlendPercent (e.g., 10x30 ft -> 31.25% <= 35%), zero overshoot occurs
        val withinCapRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 30.0 * feetToMeters,
                screenHeightMeters = 10.0 * feetToMeters,
                projector = proj16x9,
                cols = 2,
                rows = 1,
                targetHOverlapPercent = 30.0,
                horizontalOvershootEnabled = true,
                horizontalOvershootSide = HorizontalOvershootSide.BOTH_SIDES,
                maxBlendPercent = 35.0,
            )
        )
        assertEquals(0.0, withinCapRes.horizontalOvershootMeters, 0.001)
        assertEquals(31.25, withinCapRes.hBlendPercent, 0.01)
    }

    @Test
    fun `custom projector and custom lens do not guess physical weight, size, protrusion, or power specs`() {
        // 1. Custom (generic) projector -> no guessed projector, lens, or power specs
        val customProjRes = ProjectionEngine.calculate(
            ProjectionConfig(
                projector = DefaultCatalog.genericProjector,
                selectedLens = null,
                cols = 2,
                rows = 1,
            )
        )
        assertFalse(customProjRes.hasProjectorSpecs)
        assertFalse(customProjRes.hasLensSpecs)
        assertFalse(customProjRes.hasPowerSpecs)
        assertFalse(customProjRes.hasCompleteRiggedWeight)
        assertFalse(customProjRes.hasTotalDepthWithLens)
        assertEquals(0.0, customProjRes.projectorWeightKg, 0.001)
        assertEquals(0.0, customProjRes.lensWeightKg, 0.001)
        assertEquals(0.0, customProjRes.estimatedCageWeightKg, 0.001)
        assertEquals(0.0, customProjRes.singleUnitRiggedWeightKg, 0.001)
        assertEquals(0.0, customProjRes.projectorWidthMm, 0.001)
        assertEquals(0.0, customProjRes.lensProtrusionMm, 0.001)
        assertEquals(0.0, customProjRes.totalDepthWithLensMm, 0.001)
        assertEquals(0, customProjRes.singleUnitPowerWatts)
        assertEquals(0, customProjRes.totalArrayPowerWatts)

        // 2. Known projector (RQ25K) with Custom Lens -> projector & power specs known, lens weight & protrusion unknown
        val rq25kCustomLensRes = ProjectionEngine.calculate(
            ProjectionConfig(
                projector = DefaultCatalog.panasonicRq25k,
                selectedLens = DefaultCatalog.customLensOption,
                cols = 2,
                rows = 1,
            )
        )
        assertTrue(rq25kCustomLensRes.hasProjectorSpecs)
        assertTrue(rq25kCustomLensRes.hasPowerSpecs)
        assertFalse(rq25kCustomLensRes.hasLensSpecs)
        assertFalse(rq25kCustomLensRes.hasCompleteRiggedWeight)
        assertFalse(rq25kCustomLensRes.hasTotalDepthWithLens)
        assertEquals(DefaultCatalog.panasonicRq25k.weightKg, rq25kCustomLensRes.projectorWeightKg, 0.001)
        assertEquals(DefaultCatalog.panasonicRq25k.maxPowerWatts, rq25kCustomLensRes.singleUnitPowerWatts)
        assertEquals(0.0, rq25kCustomLensRes.lensWeightKg, 0.001)
        assertEquals(0.0, rq25kCustomLensRes.lensProtrusionMm, 0.001)
        assertEquals(0.0, rq25kCustomLensRes.totalDepthWithLensMm, 0.001)
        assertEquals(0.0, rq25kCustomLensRes.singleUnitRiggedWeightKg, 0.001)
    }

    @Test
    fun `side-by-side convergence preserves average lens midpoint coordinates and checks H-shift limits`() {
        val rq25k = DefaultCatalog.panasonicRq25k
        val lew10 = rq25k.compatibleLenses.first { it.id == "rq25k_et_d3lew10" } // H-shift ±20%, V-shift ±59%
        val baseCfg = ProjectionConfig(
            screenWidthMeters = 9.144, // 30 ft
            screenHeightMeters = 3.048, // 10 ft
            projector = rq25k,
            selectedLens = lew10,
            cols = 2,
            rows = 1,
            stackingMode = StackingMode.SINGLE,
        )
        val singleRes = ProjectionEngine.calculate(baseCfg)
        val sideRes = ProjectionEngine.calculate(baseCfg.copy(stackingMode = StackingMode.SIDE_CONVERGE))

        // Horizontal rigging coordinates remain anchored to the average lens position (midpoint) of each L+R pair
        assertEquals(singleRes.centerSpacingXMeters, sideRes.centerSpacingXMeters, 0.0001)
        assertEquals(singleRes.closestLensToCenterXMeters, sideRes.closestLensToCenterXMeters, 0.0001)
        assertEquals(singleRes.leftOuterLensToEdgeMeters, sideRes.leftOuterLensToEdgeMeters, 0.0001)
        assertEquals(singleRes.rightOuterLensToEdgeMeters, sideRes.rightOuterLensToEdgeMeters, 0.0001)
        assertEquals(singleRes.rigPoints.size, sideRes.rigPoints.size)
        singleRes.rigPoints.zip(sideRes.rigPoints).forEach { (s, c) ->
            assertEquals(s.centerXMeters, c.centerXMeters, 0.0001)
            assertEquals(s.offsetFromCenterXMeters, c.offsetFromCenterXMeters, 0.0001)
            assertEquals(s.distanceFromNearestEndMeters, c.distanceFromNearestEndMeters, 0.0001)
        }

        // Known projector computes pair spacing = chassisWidth + 150 mm cage clearance, required H-shift = spacing / 2
        val expectedSpacingM = (rq25k.widthMm + ProjectionEngine.SIDE_CONVERGE_CAGE_CLEARANCE_MM) / 1000.0
        val expectedShiftM = expectedSpacingM / 2.0
        assertTrue(sideRes.hasSideConvergeShiftEstimate)
        assertEquals(expectedSpacingM, sideRes.sideConvergePairSpacingMeters, 0.0001)
        assertEquals(expectedShiftM, sideRes.sideConvergeRequiredHShiftMeters, 0.0001)
        assertEquals((expectedShiftM / sideRes.projImageWidthMeters) * 100.0, sideRes.sideConvergeRequiredHShiftPercent, 0.01)
        assertEquals(lew10.hShiftPercent, sideRes.effectiveHShiftPercent, 0.001)
        assertTrue(sideRes.isSideConvergeHShiftWithinLens)
        assertFalse(sideRes.advisories.any { it.title.contains("Side-by-Side H-Shift Exceeds") })

        // Portrait orientation uses projector heightMm as side-by-side width and lens vShiftPercent as effective H-shift
        val portraitSideRes = ProjectionEngine.calculate(
            baseCfg.copy(
                stackingMode = StackingMode.SIDE_CONVERGE,
                orientation = ProjectorOrientation.PORTRAIT,
            )
        )
        val expectedPortraitSpacingM = (rq25k.heightMm + ProjectionEngine.SIDE_CONVERGE_CAGE_CLEARANCE_MM) / 1000.0
        assertEquals(expectedPortraitSpacingM, portraitSideRes.sideConvergePairSpacingMeters, 0.0001)
        assertEquals(lew10.vShiftPercent, portraitSideRes.effectiveHShiftPercent, 0.001)

        // Tight headroom (21.9% >= 85% of ±24% H-shift) triggers INFO advisory while remaining within lens travel
        val tightHeadroomRes = ProjectionEngine.calculate(
            baseCfg.copy(
                screenWidthMeters = 1.6,
                screenHeightMeters = 1.0,
                cols = 1,
                rows = 1,
                stackingMode = StackingMode.SIDE_CONVERGE,
            )
        )
        assertTrue(tightHeadroomRes.hasSideConvergeShiftEstimate)
        assertTrue(tightHeadroomRes.isSideConvergeHShiftWithinLens)
        assertTrue(
            tightHeadroomRes.advisories.any {
                it.severity == AdvisorySeverity.INFO && it.title.contains("Tight Side-by-Side H-Shift")
            }
        )

        // Narrow screen (1.2 m wide -> ±29.2% required > ±24% available) triggers WARNING advisory
        val narrowOverLimitRes = ProjectionEngine.calculate(
            baseCfg.copy(
                screenWidthMeters = 1.2,
                screenHeightMeters = 0.75,
                cols = 1,
                rows = 1,
                stackingMode = StackingMode.SIDE_CONVERGE,
            )
        )
        assertTrue(narrowOverLimitRes.hasSideConvergeShiftEstimate)
        assertFalse(narrowOverLimitRes.isSideConvergeHShiftWithinLens)
        assertTrue(
            narrowOverLimitRes.advisories.any {
                it.severity == AdvisorySeverity.WARNING && it.title.contains("Side-by-Side H-Shift Exceeds")
            }
        )

        // Custom projector does not guess body width or emit fake H-shift warnings
        val customSideRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 1.6,
                screenHeightMeters = 1.0,
                projector = DefaultCatalog.genericProjector,
                selectedLens = null,
                cols = 1,
                rows = 1,
                stackingMode = StackingMode.SIDE_CONVERGE,
            )
        )
        assertFalse(customSideRes.hasSideConvergeShiftEstimate)
        assertEquals(0.0, customSideRes.sideConvergePairSpacingMeters, 0.0001)
        assertEquals(0.0, customSideRes.sideConvergeRequiredHShiftMeters, 0.0001)
        assertTrue(customSideRes.isSideConvergeHShiftWithinLens)
        assertFalse(customSideRes.advisories.any { it.title.contains("Side-by-Side H-Shift") })
    }

    @Test
    fun `Christie and Epson projectors and mount-specific lens suites are complete and accurate`() {
        val christieModels = DefaultCatalog.defaultProjectors.filter { it.brand == "Christie" }
        val epsonModels = DefaultCatalog.defaultProjectors.filter { it.brand == "Epson" }

        assertEquals(6, christieModels.size)
        assertEquals(7, epsonModels.size)

        // All built-in projector IDs and lens IDs must be globally unique
        val allProjIds = DefaultCatalog.defaultProjectors.map { it.id }
        assertEquals(allProjIds.size, allProjIds.toSet().size)
        val allLensIds = DefaultCatalog.defaultProjectors.flatMap { it.compatibleLenses }.map { it.id }
        assertEquals(allLensIds.size, allLensIds.toSet().size)

        // Verify Christie ILS1 vs Boxer vs ILS4 lens suites and default lens selection
        val m4k25Default = DefaultCatalog.defaultLensFor(DefaultCatalog.christieM4k25Rgb)
        val boxerDefault = DefaultCatalog.defaultLensFor(DefaultCatalog.christieBoxer4k30)
        val griffynDefault = DefaultCatalog.defaultLensFor(DefaultCatalog.christieGriffyn4k50Rgb)
        assertEquals(1.40, m4k25Default!!.minThrowRatio, 0.001)
        assertEquals(1.80, m4k25Default.maxThrowRatio, 0.001)
        assertEquals(1.31, boxerDefault!!.minThrowRatio, 0.001)
        assertEquals(1.63, boxerDefault.maxThrowRatio, 0.001)
        assertEquals(1.45, griffynDefault!!.minThrowRatio, 0.001)
        assertEquals(2.17, griffynDefault.maxThrowRatio, 0.001)

        // Verify Epson 1.03" PU vs 1.04" PQ 4K panel throw-ratio difference on ELPLM15 and 1.43" EB-L30000U ELPLW07
        val pu2220M15 = DefaultCatalog.epsonEbPu2220b.compatibleLenses.first { it.model == "ELPLM15" }
        val pq2220M15 = DefaultCatalog.epsonEbPq2220b.compatibleLenses.first { it.model == "ELPLM15" }
        val l30kDefault = DefaultCatalog.defaultLensFor(DefaultCatalog.epsonEbL30000u)
        assertEquals(1.57, pu2220M15.minThrowRatio, 0.001)
        assertEquals(2.56, pu2220M15.maxThrowRatio, 0.001)
        assertEquals(1.52, pq2220M15.minThrowRatio, 0.001)
        assertEquals(2.47, pq2220M15.maxThrowRatio, 0.001)
        assertEquals("ELPLW07", l30kDefault!!.model)
        assertEquals(1.29, l30kDefault.minThrowRatio, 0.001)
        assertEquals(1.76, l30kDefault.maxThrowRatio, 0.001)

        // Verify end-to-end calculation on Christie Griffyn 4K50-RGB and Epson EB-PQ2220B
        val griffynRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 12.192, // 40 ft
                screenHeightMeters = 3.6576, // 12 ft
                projector = DefaultCatalog.christieGriffyn4k50Rgb,
                selectedLens = griffynDefault,
                cols = 2,
                rows = 1,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(griffynRes.isThrowWithinLensRange)
        assertTrue(griffynRes.luminanceFootLamberts > 50.0)
        assertEquals(DefaultCatalog.christieGriffyn4k50Rgb.maxPowerWatts * 2, griffynRes.totalArrayPowerWatts)

        val epsonRes = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 9.144, // 30 ft
                screenHeightMeters = 3.048, // 10 ft
                projector = DefaultCatalog.epsonEbPq2220b,
                selectedLens = pq2220M15,
                cols = 2,
                rows = 1,
                activeThrowRatio = 1.90,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(epsonRes.isThrowWithinLensRange)
        assertEquals(epsonRes.projImageWidthMeters * 1.90, epsonRes.activeThrowMeters, 0.001)
        assertEquals(DefaultCatalog.epsonEbPq2220b.weightKg, epsonRes.projectorWeightKg, 0.001)
    }

    @Test
    fun `surface luminance tiers classify below 40 critical, 40 to 50 warning, 50 to 70 ideal, and above 70 high output`() {
        val lew10 = DefaultCatalog.panasonicRq25kLenses.first { it.model.contains("ET-D3LEW10") }

        // 20x60 ft screen with single 20,000 lm RQ25K (~28.1 fL) -> <40 fL must be CRITICAL red
        val below40 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 18.288,
                screenHeightMeters = 6.096,
                projector = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080),
                selectedLens = lew10,
                cols = 2,
                rows = 1,
                stackingMode = StackingMode.SINGLE,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(below40.luminanceFootLamberts < 40.0)
        assertEquals(BrightnessGrade.CRITICAL_LOW, below40.brightnessGrade)
        assertTrue(
            below40.advisories.any {
                it.severity == AdvisorySeverity.CRITICAL && it.title.contains("40 fL")
            }
        )

        // 16x48 ft screen with single 20,000 lm RQ25K (~43.9 fL) -> 40 to <50 fL must be WARNING yellow
        val band40to50 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 14.6304,
                screenHeightMeters = 4.8768,
                projector = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080),
                selectedLens = lew10,
                cols = 2,
                rows = 1,
                stackingMode = StackingMode.SINGLE,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(band40to50.luminanceFootLamberts >= 40.0 && band40to50.luminanceFootLamberts < 50.0)
        assertEquals(BrightnessGrade.LOW, band40to50.brightnessGrade)
        assertTrue(
            band40to50.advisories.any {
                it.severity == AdvisorySeverity.WARNING && it.title.contains("50 fL")
            }
        )
        assertFalse(band40to50.advisories.any { it.severity == AdvisorySeverity.CRITICAL && it.title.contains("Luminance") })

        // 15x45 ft screen with single 20,000 lm RQ25K (20,000 lm / 400 sq ft = exact 50.0 fL) -> IDEAL green, no warning
        val exact50 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 13.716,
                screenHeightMeters = 4.572,
                projector = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080),
                selectedLens = lew10,
                cols = 2,
                rows = 1,
                stackingMode = StackingMode.SINGLE,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertEquals(50.0, exact50.luminanceFootLamberts, 0.001)
        assertEquals(BrightnessGrade.IDEAL, exact50.brightnessGrade)
        assertFalse(exact50.advisories.any { it.title.contains("Luminance") })

        // 14x42 ft screen with single 20,000 lm RQ25K (~57.4 fL) -> 50–70 fL is IDEAL with no warning
        val ideal50to70 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 12.8016,
                screenHeightMeters = 4.2672,
                projector = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080),
                selectedLens = lew10,
                cols = 2,
                rows = 1,
                stackingMode = StackingMode.SINGLE,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(ideal50to70.luminanceFootLamberts in 50.0..70.0)
        assertEquals(BrightnessGrade.IDEAL, ideal50to70.brightnessGrade)
        assertFalse(ideal50to70.advisories.any { it.title.contains("Luminance") })

        // 10x30 ft screen with Double Stack RQ25K + doubled lumens (>70 fL) -> HIGH_OUTPUT with no warning
        val above70 = ProjectionEngine.calculate(
            ProjectionConfig(
                screenWidthMeters = 9.144,
                screenHeightMeters = 3.048,
                projector = DefaultCatalog.panasonicRq25k.copy(resWidth = 1920, resHeight = 1080),
                selectedLens = lew10,
                cols = 2,
                rows = 1,
                stackingMode = StackingMode.DOUBLE_STACK,
                doubleStackLumens = true,
                activeThrowRatio = 1.80,
                useCustomThrowOverride = false,
            )
        )
        assertTrue(above70.luminanceFootLamberts > 70.0)
        assertEquals(BrightnessGrade.HIGH_OUTPUT, above70.brightnessGrade)
        assertFalse(above70.advisories.any { it.title.contains("Luminance") })
    }
}
