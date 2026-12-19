package com.example.domain

/**
 * Central, easily extensible catalog of built-in Projector models, chip-accurate compatible
 * Lenses, and default Screen presets.
 *
 * Throw ratios are referenced against official Panasonic, Barco, Christie, and Epson
 * optical tables and ProjectorCentral, accounting for chip/panel size differences
 * (Panasonic 0.8" vs 0.96" DLP, Barco 0.96" vs 0.90" TLD+, Christie ILS1/Boxer/ILS4,
 * and Epson 1.03" WUXGA vs 1.04" 4K vs 1.43" 3LCD optics).
 */
object DefaultCatalog {

    val customLensOption: LensSpec = LensSpec(
        id = "custom_throw_lens",
        model = "Custom Throw Ratio",
        category = "Manual Entry",
        minThrowRatio = 0.15,
        maxThrowRatio = 20.0,
        vShiftPercent = 50.0,
        hShiftPercent = 20.0,
        isCustomLens = true,
        weightKg = 0.0,
        protrusionMm = 0.0,
    )

    data class ResolutionOption(
        val width: Int,
        val height: Int,
        val aspectTag: String,
    ) {
        val label: String get() = "$width × $height ($aspectTag)"
    }

    val resolutionOptions: List<ResolutionOption> = listOf(
        ResolutionOption(1920, 1080, "16:9"),
        ResolutionOption(1920, 1200, "16:10"),
        ResolutionOption(3840, 2160, "16:9"),
        ResolutionOption(4096, 2160, "17:9 DCI"),
    )

    val settingsResolutionOptions: List<ResolutionOption> = listOf(
        ResolutionOption(1920, 1080, "16:9 HD"),
        ResolutionOption(1920, 1200, "16:10 WUXGA"),
        ResolutionOption(3840, 2160, "16:9 UHD"),
        ResolutionOption(3840, 2400, "16:10 4K+"),
        ResolutionOption(4096, 2160, "17:9 DCI"),
    )

    fun resolutionOptionsFor(projector: ProjectorSpec): List<ResolutionOption> {
        if (projector.isGeneric) return resolutionOptions
        val nativeW = projector.nativeResWidth
        val nativeH = projector.nativeResHeight
        val nativeAspect = aspectTagFor(nativeW, nativeH)

        val candidates = mutableListOf(
            ResolutionOption(3840, 2160, "16:9 UHD"),
            ResolutionOption(1920, 1080, "16:9 HD"),
            ResolutionOption(nativeW, nativeH, "$nativeAspect Native"),
            ResolutionOption(4096, 2160, "17:9 DCI"),
            ResolutionOption(3840, 2400, "16:10 4K+"),
            ResolutionOption(1920, 1200, "16:10 WUXGA"),
        )

        val fitting = candidates
            .filter { it.width <= nativeW && it.height <= nativeH }
            .distinctBy { it.width to it.height }
            .toMutableList()

        // Ensure even non-standard lower-res custom projectors have a highest 16:9 option
        val has16x9 = fitting.any { is16By9(it.width, it.height) }
        if (!has16x9) {
            val (w16, h16) = max16By9Inside(nativeW, nativeH)
            if (w16 >= 320 && h16 >= 180) {
                fitting.add(0, ResolutionOption(w16, h16, "16:9"))
            }
        }

        // Order: highest 16:9 first, then native, then remaining descending by pixel count
        val default16x9 = fitting
            .filter { is16By9(it.width, it.height) }
            .maxByOrNull { it.width.toLong() * it.height.toLong() }

        return fitting.sortedWith(
            compareByDescending<ResolutionOption> { it == default16x9 }
                .thenByDescending { it.width == nativeW && it.height == nativeH }
                .thenByDescending { it.width.toLong() * it.height.toLong() }
        )
    }

    /**
     * Returns the default operating resolution for [projector] honoring the user's preferred
     * resolution from Settings (system default 1920×1080) whenever supported by the projector.
     * If the preferred resolution exceeds the projector's native panel (e.g., 4K preference on
     * a WUXGA body), falls back to the highest supported option matching the preferred aspect
     * ratio, or otherwise the highest supported 16:9 option.
     */
    fun defaultOperatingResolutionFor(
        projector: ProjectorSpec,
        preferredWidth: Int = 1920,
        preferredHeight: Int = 1080,
    ): Pair<Int, Int> {
        if (projector.isGeneric) return preferredWidth to preferredHeight
        val options = resolutionOptionsFor(projector)

        // 1. Exact match to user's preferred resolution if supported by this projector
        options.firstOrNull { it.width == preferredWidth && it.height == preferredHeight }?.let {
            return it.width to it.height
        }

        // 2. Highest supported option matching the preferred aspect ratio
        if (preferredHeight > 0) {
            val preferredAspect = preferredWidth.toDouble() / preferredHeight.toDouble()
            options
                .filter { kotlin.math.abs(it.width.toDouble() / it.height.toDouble() - preferredAspect) < 0.03 }
                .maxByOrNull { it.width.toLong() * it.height.toLong() }
                ?.let { return it.width to it.height }
        }

        // 3. Highest supported 16:9 option
        options
            .filter { is16By9(it.width, it.height) }
            .maxByOrNull { it.width.toLong() * it.height.toLong() }
            ?.let { return it.width to it.height }

        return max16By9Inside(projector.nativeResWidth, projector.nativeResHeight)
    }

    private fun is16By9(width: Int, height: Int): Boolean {
        if (height <= 0) return false
        return kotlin.math.abs(width.toDouble() / height.toDouble() - 16.0 / 9.0) < 0.03
    }

    private fun max16By9Inside(maxW: Int, maxH: Int): Pair<Int, Int> {
        val hFromW = kotlin.math.round(maxW * 9.0 / 16.0).toInt()
        return if (hFromW <= maxH) {
            maxW to hFromW
        } else {
            val wFromH = kotlin.math.round(maxH * 16.0 / 9.0).toInt()
            wFromH to maxH
        }
    }

    private fun aspectTagFor(width: Int, height: Int): String {
        val ratio = width.toDouble() / height.toDouble()
        return when {
            kotlin.math.abs(ratio - 16.0 / 10.0) < 0.03 -> "16:10"
            kotlin.math.abs(ratio - 16.0 / 9.0) < 0.03 -> "16:9"
            kotlin.math.abs(ratio - 1.896) < 0.03 -> "17:9 DCI"
            kotlin.math.abs(ratio - 4.0 / 3.0) < 0.03 -> "4:3"
            else -> String.format(java.util.Locale.US, "%.2f:1", ratio)
        }
    }

    val genericProjector: ProjectorSpec = ProjectorSpec(
        id = "generic_custom_throw",
        name = "Custom Projector",
        category = "Generic",
        resWidth = 1920,
        resHeight = 1080,
        ansiLumens = 20_000,
        minThrowRatio = 0.15,
        maxThrowRatio = 20.0,
        vShiftPercent = 50.0,
        hShiftPercent = 20.0,
        isBuiltIn = true,
        isGeneric = true,
        weightKg = 0.0,
        estimatedCageWeightKg = 0.0,
        widthMm = 0.0,
        heightMm = 0.0,
        depthMm = 0.0,
        maxPowerWatts = 0,
        powerVoltageSpec = "--",
        ratedAmps208V = 0.0,
    )

    // ─────────────────────────────────────────────────────────────────────────────────────────
    // PANASONIC 3-CHIP DLP LENS SUITES (CHIP-SPECIFIC THROW RATIOS, WEIGHTS & PROTRUSIONS)
    // ─────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Panasonic 0.8" 3-Chip DLP (4K+ 16:10) lens table: PT-RQ18K, PT-RQ25K.
     * The smaller 0.8" panel yields longer effective throw ratios than 0.96" bodies.
     */
    private fun panasonic080Lenses(prefix: String): List<LensSpec> = listOf(
        LensSpec(
            id = "${prefix}_et_d3leu100",
            model = "ET-D3LEU100",
            category = "Ultra-Short Throw (Fixed)",
            minThrowRatio = 0.37,
            maxThrowRatio = 0.37,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 8.0,
            protrusionMm = 285.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le95",
            model = "ET-D75LE95",
            category = "Ultra-Short Mirror (Fixed)",
            minThrowRatio = 0.44,
            maxThrowRatio = 0.44,
            vShiftPercent = 71.0,
            hShiftPercent = 18.0,
            weightKg = 5.7,
            protrusionMm = 315.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew200",
            model = "ET-D3LEW200",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.78,
            maxThrowRatio = 1.02,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 9.0,
            protrusionMm = 350.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew50",
            model = "ET-D3LEW50 / ET-D75LE50",
            category = "Short-Throw (Fixed)",
            minThrowRatio = 0.84,
            maxThrowRatio = 0.84,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 7.1,
            protrusionMm = 204.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew60",
            model = "ET-D3LEW60 / ET-D75LE6",
            category = "Short-Throw Zoom",
            minThrowRatio = 1.12,
            maxThrowRatio = 1.32,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 8.7,
            protrusionMm = 212.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew10",
            model = "ET-D3LEW10 / ET-D75LE10",
            category = "Wide Zoom",
            minThrowRatio = 1.52,
            maxThrowRatio = 2.07,
            vShiftPercent = 66.0,
            hShiftPercent = 24.0,
            weightKg = 6.2,
            protrusionMm = 210.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3les20",
            model = "ET-D3LES20 / ET-D75LE20",
            category = "Standard Zoom",
            minThrowRatio = 2.00,
            maxThrowRatio = 2.90,
            vShiftPercent = 66.0,
            hShiftPercent = 24.0,
            weightKg = 5.2,
            protrusionMm = 122.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let30",
            model = "ET-D3LET30 / ET-D75LE30",
            category = "Long-Throw Zoom",
            minThrowRatio = 2.88,
            maxThrowRatio = 5.61,
            vShiftPercent = 66.0,
            hShiftPercent = 24.0,
            weightKg = 5.8,
            protrusionMm = 180.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let40",
            model = "ET-D3LET40 / ET-D75LE40",
            category = "Long-Throw Zoom",
            minThrowRatio = 5.54,
            maxThrowRatio = 8.90,
            vShiftPercent = 66.0,
            hShiftPercent = 24.0,
            weightKg = 5.0,
            protrusionMm = 135.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let80",
            model = "ET-D3LET80 / ET-D75LE8",
            category = "Ultra-Long Zoom",
            minThrowRatio = 8.83,
            maxThrowRatio = 16.60,
            vShiftPercent = 66.0,
            hShiftPercent = 24.0,
            weightKg = 8.5,
            protrusionMm = 262.0,
        ),
    )

    /**
     * Panasonic 0.96" 3-Chip DLP WUXGA (16:10) lens table: PT-RZ12K, PT-RZ21K, PT-RZ31K.
     */
    private fun panasonic096WuxgaLenses(prefix: String): List<LensSpec> = listOf(
        LensSpec(
            id = "${prefix}_et_d75le95",
            model = "ET-D75LE95",
            category = "Ultra-Short Mirror (Fixed)",
            minThrowRatio = 0.36,
            maxThrowRatio = 0.36,
            vShiftPercent = 71.0,
            hShiftPercent = 18.0,
            weightKg = 5.7,
            protrusionMm = 315.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3leu100",
            model = "ET-D3LEU100",
            category = "Ultra-Short Throw (Fixed)",
            minThrowRatio = 0.37,
            maxThrowRatio = 0.37,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 8.0,
            protrusionMm = 285.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew200",
            model = "ET-D3LEW200",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.65,
            maxThrowRatio = 0.85,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 9.0,
            protrusionMm = 350.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le50",
            model = "ET-D75LE50 / ET-D3LEW50",
            category = "Short-Throw (Fixed)",
            minThrowRatio = 0.69,
            maxThrowRatio = 0.69,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 7.1,
            protrusionMm = 204.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le6",
            model = "ET-D75LE6 / ET-D3LEW60",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.92,
            maxThrowRatio = 1.10,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 8.7,
            protrusionMm = 212.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le10",
            model = "ET-D75LE10 / ET-D3LEW10",
            category = "Wide Zoom",
            minThrowRatio = 1.30,
            maxThrowRatio = 1.67,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 6.2,
            protrusionMm = 210.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le20",
            model = "ET-D75LE20 / ET-D3LES20",
            category = "Standard Zoom",
            minThrowRatio = 1.67,
            maxThrowRatio = 2.41,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 5.2,
            protrusionMm = 122.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le30",
            model = "ET-D75LE30 / ET-D3LET30",
            category = "Long-Throw Zoom",
            minThrowRatio = 2.40,
            maxThrowRatio = 4.66,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 5.8,
            protrusionMm = 180.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le40",
            model = "ET-D75LE40 / ET-D3LET40",
            category = "Long-Throw Zoom",
            minThrowRatio = 4.62,
            maxThrowRatio = 7.38,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 5.0,
            protrusionMm = 135.0,
        ),
        LensSpec(
            id = "${prefix}_et_d75le8",
            model = "ET-D75LE8 / ET-D3LET80",
            category = "Ultra-Long Zoom",
            minThrowRatio = 7.34,
            maxThrowRatio = 13.80,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 8.5,
            protrusionMm = 262.0,
        ),
    )

    /**
     * Panasonic 0.96" 3-Chip DLP 4K+ (16:10 Quad Pixel Drive) lens table: PT-RQ35K, PT-RQ45K.
     */
    private fun panasonic0964kLenses(prefix: String): List<LensSpec> = listOf(
        LensSpec(
            id = "${prefix}_et_d75le95",
            model = "ET-D75LE95",
            category = "Ultra-Short Mirror (Fixed)",
            minThrowRatio = 0.36,
            maxThrowRatio = 0.36,
            vShiftPercent = 71.0,
            hShiftPercent = 18.0,
            weightKg = 5.7,
            protrusionMm = 315.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3leu100",
            model = "ET-D3LEU100",
            category = "Ultra-Short Throw (Fixed)",
            minThrowRatio = 0.37,
            maxThrowRatio = 0.37,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 8.0,
            protrusionMm = 285.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew200",
            model = "ET-D3LEW200",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.65,
            maxThrowRatio = 0.85,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 9.0,
            protrusionMm = 350.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew50",
            model = "ET-D3LEW50 / ET-D75LE50",
            category = "Short-Throw (Fixed)",
            minThrowRatio = 0.69,
            maxThrowRatio = 0.69,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 7.1,
            protrusionMm = 204.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew60",
            model = "ET-D3LEW60 / ET-D75LE6",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.92,
            maxThrowRatio = 1.10,
            vShiftPercent = 52.0,
            hShiftPercent = 18.0,
            weightKg = 8.7,
            protrusionMm = 212.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3lew10",
            model = "ET-D3LEW10 / ET-D75LE10",
            category = "Wide Zoom",
            minThrowRatio = 1.26,
            maxThrowRatio = 1.72,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 6.2,
            protrusionMm = 210.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3les20",
            model = "ET-D3LES20 / ET-D75LE20",
            category = "Standard Zoom",
            minThrowRatio = 1.67,
            maxThrowRatio = 2.41,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 5.2,
            protrusionMm = 122.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let30",
            model = "ET-D3LET30 / ET-D75LE30",
            category = "Long-Throw Zoom",
            minThrowRatio = 2.40,
            maxThrowRatio = 4.66,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 5.8,
            protrusionMm = 180.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let40",
            model = "ET-D3LET40 / ET-D75LE40",
            category = "Long-Throw Zoom",
            minThrowRatio = 4.61,
            maxThrowRatio = 7.41,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 5.0,
            protrusionMm = 135.0,
        ),
        LensSpec(
            id = "${prefix}_et_d3let80",
            model = "ET-D3LET80 / ET-D75LE8",
            category = "Ultra-Long Zoom",
            minThrowRatio = 7.34,
            maxThrowRatio = 13.80,
            vShiftPercent = 59.0,
            hShiftPercent = 29.0,
            weightKg = 8.5,
            protrusionMm = 262.0,
        ),
    )

    // ─────────────────────────────────────────────────────────────────────────────────────────
    // BARCO TLD+ 3-CHIP DLP LENS SUITES (CHIP-SPECIFIC THROW RATIOS, WEIGHTS & PROTRUSIONS)
    // ─────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Barco TLD+ lens suite on 0.96" DMD platforms: UDM-W15, UDM-W22, UDX-W32, QDX-4K45.
     */
    private fun barcoTld096Lenses(prefix: String): List<LensSpec> = listOf(
        LensSpec(
            id = "${prefix}_tld_038",
            model = "TLD+ 0.38:1 UST 90° (R9801661)",
            category = "Ultra-Short Throw 90° (Fixed)",
            minThrowRatio = 0.39,
            maxThrowRatio = 0.39,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 8.5,
            protrusionMm = 295.0,
        ),
        LensSpec(
            id = "${prefix}_tld_065_085",
            model = "TLD+ 0.65–0.85:1 UST 90° (R9862001)",
            category = "Short-Throw 90° Zoom",
            minThrowRatio = 0.67,
            maxThrowRatio = 0.88,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 9.8,
            protrusionMm = 320.0,
        ),
        LensSpec(
            id = "${prefix}_tld_080_116",
            model = "TLD+ 0.8–1.16:1 (R9801414)",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.86,
            maxThrowRatio = 1.25,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 9.2,
            protrusionMm = 270.0,
        ),
        LensSpec(
            id = "${prefix}_tld_116_149",
            model = "TLD+ 1.16–1.49:1 (R9862005)",
            category = "Wide Zoom",
            minThrowRatio = 1.16,
            maxThrowRatio = 1.49,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.4,
            protrusionMm = 165.0,
        ),
        LensSpec(
            id = "${prefix}_tld_139_187",
            model = "TLD+ 1.39–1.87:1 (R9862010)",
            category = "Standard Zoom",
            minThrowRatio = 1.39,
            maxThrowRatio = 1.87,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 6.0,
            protrusionMm = 155.0,
        ),
        LensSpec(
            id = "${prefix}_tld_187_256",
            model = "TLD+ 1.87–2.56:1 (R9862020)",
            category = "Standard Zoom",
            minThrowRatio = 1.87,
            maxThrowRatio = 2.56,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.1,
            protrusionMm = 135.0,
        ),
        LensSpec(
            id = "${prefix}_tld_256_417",
            model = "TLD+ 2.56–4.17:1 (R9862030)",
            category = "Long-Throw Zoom",
            minThrowRatio = 2.56,
            maxThrowRatio = 4.17,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.2,
            protrusionMm = 160.0,
        ),
        LensSpec(
            id = "${prefix}_tld_417_695",
            model = "TLD+ 4.17–6.95:1 (R9862040)",
            category = "Long-Throw Zoom",
            minThrowRatio = 4.17,
            maxThrowRatio = 6.95,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 4.5,
            protrusionMm = 145.0,
        ),
        LensSpec(
            id = "${prefix}_tld_695_1083",
            model = "TLD+ 6.95–10.83:1 (R9829997)",
            category = "Ultra-Long Zoom",
            minThrowRatio = 6.95,
            maxThrowRatio = 10.83,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.5,
            protrusionMm = 230.0,
        ),
    )

    /**
     * Barco TLD+ lens suite on 0.90" 4K-UHD/WQXGA DMD platforms:
     * UDM-4K15, UDM-4K22, UDX-4K32, UDX-4K40 FLEX.
     * The 0.90" DMD shifts effective throw ratios ~7% longer than 0.96" WUXGA/QDX bodies.
     */
    private fun barcoTld0904kLenses(prefix: String): List<LensSpec> = listOf(
        LensSpec(
            id = "${prefix}_tld_038",
            model = "TLD+ 0.38:1 UST 90° (R9801661)",
            category = "Ultra-Short Throw 90° (Fixed)",
            minThrowRatio = 0.42,
            maxThrowRatio = 0.42,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 8.5,
            protrusionMm = 295.0,
        ),
        LensSpec(
            id = "${prefix}_tld_065_085",
            model = "TLD+ 0.65–0.85:1 UST 90° (R9862001)",
            category = "Short-Throw 90° Zoom",
            minThrowRatio = 0.71,
            maxThrowRatio = 0.93,
            vShiftPercent = 55.0,
            hShiftPercent = 20.0,
            weightKg = 9.8,
            protrusionMm = 320.0,
        ),
        LensSpec(
            id = "${prefix}_tld_080_116",
            model = "TLD+ 0.8–1.16:1 (R9801414)",
            category = "Short-Throw Zoom",
            minThrowRatio = 0.92,
            maxThrowRatio = 1.33,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 9.2,
            protrusionMm = 270.0,
        ),
        LensSpec(
            id = "${prefix}_tld_116_149",
            model = "TLD+ 1.16–1.49:1 (R9862005)",
            category = "Wide Zoom",
            minThrowRatio = 1.24,
            maxThrowRatio = 1.56,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.4,
            protrusionMm = 165.0,
        ),
        LensSpec(
            id = "${prefix}_tld_139_187",
            model = "TLD+ 1.39–1.87:1 (R9862010)",
            category = "Standard Zoom",
            minThrowRatio = 1.48,
            maxThrowRatio = 1.99,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 6.0,
            protrusionMm = 155.0,
        ),
        LensSpec(
            id = "${prefix}_tld_187_256",
            model = "TLD+ 1.87–2.56:1 (R9862020)",
            category = "Standard Zoom",
            minThrowRatio = 2.02,
            maxThrowRatio = 2.72,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.1,
            protrusionMm = 135.0,
        ),
        LensSpec(
            id = "${prefix}_tld_256_417",
            model = "TLD+ 2.56–4.17:1 (R9862030)",
            category = "Long-Throw Zoom",
            minThrowRatio = 2.73,
            maxThrowRatio = 4.41,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.2,
            protrusionMm = 160.0,
        ),
        LensSpec(
            id = "${prefix}_tld_417_695",
            model = "TLD+ 4.17–6.95:1 (R9862040)",
            category = "Long-Throw Zoom",
            minThrowRatio = 4.39,
            maxThrowRatio = 7.43,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 4.5,
            protrusionMm = 145.0,
        ),
        LensSpec(
            id = "${prefix}_tld_695_1083",
            model = "TLD+ 6.95–10.83:1 (R9829997)",
            category = "Ultra-Long Zoom",
            minThrowRatio = 7.38,
            maxThrowRatio = 10.89,
            vShiftPercent = 100.0,
            hShiftPercent = 40.0,
            weightKg = 5.5,
            protrusionMm = 230.0,
        ),
    )

    // ─────────────────────────────────────────────────────────────────────────────────────────
    // PANASONIC BUILT-IN PROJECTORS (7 MODELS)
    // ─────────────────────────────────────────────────────────────────────────────────────────

    val panasonicRz12k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rz12k",
        name = "Panasonic PT-RZ12K",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 12_000,
        minThrowRatio = 1.30,
        maxThrowRatio = 1.67,
        vShiftPercent = 55.0,
        hShiftPercent = 20.0,
        isBuiltIn = true,
        compatibleLenses = panasonic096WuxgaLenses("rz12k"),
        weightKg = 44.0,
        estimatedCageWeightKg = 19.4,
        widthMm = 578.0,
        heightMm = 270.0,
        depthMm = 725.0,
        maxPowerWatts = 1_200,
        powerVoltageSpec = "100–240V AC 50/60Hz",
        ratedAmps208V = 6.2,
    )

    val panasonicRq18k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rq18k",
        name = "Panasonic PT-RQ18K",
        category = "0.8\" 3-Chip DLP · 4K+",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 16_000,
        minThrowRatio = 1.52,
        maxThrowRatio = 2.07,
        vShiftPercent = 66.0,
        hShiftPercent = 24.0,
        isBuiltIn = true,
        compatibleLenses = panasonic080Lenses("rq18k"),
        weightKg = 35.0,
        estimatedCageWeightKg = 16.5,
        widthMm = 550.0,
        heightMm = 220.0,
        depthMm = 570.0,
        maxPowerWatts = 1_190,
        powerVoltageSpec = "200–240V AC (100–120V reduced)",
        ratedAmps208V = 6.0,
    )

    val panasonicRz21k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rz21k",
        name = "Panasonic PT-RZ21K",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 20_000,
        minThrowRatio = 1.30,
        maxThrowRatio = 1.67,
        vShiftPercent = 55.0,
        hShiftPercent = 20.0,
        isBuiltIn = true,
        compatibleLenses = panasonic096WuxgaLenses("rz21k"),
        weightKg = 49.0,
        estimatedCageWeightKg = 19.4,
        widthMm = 598.0,
        heightMm = 270.0,
        depthMm = 725.0,
        maxPowerWatts = 1_510,
        powerVoltageSpec = "200–240V AC (100–120V ~50% out)",
        ratedAmps208V = 7.7,
    )

    val panasonicRq25kLenses: List<LensSpec> = panasonic080Lenses("rq25k")

    val panasonicRq25k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rq25k",
        name = "Panasonic PT-RQ25K",
        category = "0.8\" 3-Chip DLP · 4K+",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 20_000,
        minThrowRatio = 1.52,
        maxThrowRatio = 2.07,
        vShiftPercent = 66.0,
        hShiftPercent = 24.0,
        isBuiltIn = true,
        compatibleLenses = panasonicRq25kLenses,
        weightKg = 35.0,
        estimatedCageWeightKg = 16.5,
        widthMm = 550.0,
        heightMm = 220.0,
        depthMm = 570.0,
        maxPowerWatts = 1_490,
        powerVoltageSpec = "200–240V AC (100–120V ~15K lm)",
        ratedAmps208V = 7.5,
    )

    val panasonicRz31k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rz31k",
        name = "Panasonic PT-RZ31K",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 30_000,
        minThrowRatio = 1.30,
        maxThrowRatio = 1.67,
        vShiftPercent = 55.0,
        hShiftPercent = 20.0,
        isBuiltIn = true,
        compatibleLenses = panasonic096WuxgaLenses("rz31k"),
        weightKg = 79.0,
        estimatedCageWeightKg = 21.0,
        widthMm = 700.0,
        heightMm = 373.0,
        depthMm = 1070.0,
        maxPowerWatts = 2_870,
        powerVoltageSpec = "200–240V AC 20A/30A circuit",
        ratedAmps208V = 14.3,
    )

    val panasonicRq35k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rq35k",
        name = "Panasonic PT-RQ35K",
        category = "0.96\" 3-Chip DLP · 4K+",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 30_500,
        minThrowRatio = 1.26,
        maxThrowRatio = 1.72,
        vShiftPercent = 59.0,
        hShiftPercent = 29.0,
        isBuiltIn = true,
        compatibleLenses = panasonic0964kLenses("rq35k"),
        weightKg = 69.8,
        estimatedCageWeightKg = 20.5,
        widthMm = 598.0,
        heightMm = 353.0,
        depthMm = 780.0,
        maxPowerWatts = 2_550,
        powerVoltageSpec = "200–240V AC 20A circuit",
        ratedAmps208V = 12.6,
    )

    val panasonicRq45k: ProjectorSpec = ProjectorSpec(
        id = "panasonic_pt_rq45k",
        name = "Panasonic PT-RQ45K",
        category = "0.96\" 3-Chip DLP · 4K+",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 40_000,
        minThrowRatio = 1.26,
        maxThrowRatio = 1.72,
        vShiftPercent = 59.0,
        hShiftPercent = 29.0,
        isBuiltIn = true,
        compatibleLenses = panasonic0964kLenses("rq45k"),
        weightKg = 68.0,
        estimatedCageWeightKg = 20.5,
        widthMm = 598.0,
        heightMm = 352.0,
        depthMm = 780.0,
        maxPowerWatts = 3_170,
        powerVoltageSpec = "200–240V AC 20A/30A circuit",
        ratedAmps208V = 15.8,
    )

    // ─────────────────────────────────────────────────────────────────────────────────────────
    // BARCO EQUIVALENT BUILT-IN PROJECTORS (8 MODELS COVERING 14K–41K ANSI WUXGA & 4K)
    // ─────────────────────────────────────────────────────────────────────────────────────────

    val barcoUdmW15: ProjectorSpec = ProjectorSpec(
        id = "barco_udm_w15",
        name = "Barco UDM-W15",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 14_000,
        minThrowRatio = 1.39,
        maxThrowRatio = 1.87,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld096Lenses("udmw15"),
        weightKg = 48.0,
        estimatedCageWeightKg = 23.0,
        widthMm = 540.0,
        heightMm = 339.0,
        depthMm = 725.0,
        maxPowerWatts = 1_550,
        powerVoltageSpec = "200–240V AC (120V reduced)",
        ratedAmps208V = 8.5,
    )

    val barcoUdm4k15: ProjectorSpec = ProjectorSpec(
        id = "barco_udm_4k15",
        name = "Barco UDM-4K15",
        category = "0.90\" 3-Chip DLP · 4K UHD",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 14_000,
        minThrowRatio = 1.48,
        maxThrowRatio = 1.99,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld0904kLenses("udm4k15"),
        weightKg = 48.0,
        estimatedCageWeightKg = 23.0,
        widthMm = 540.0,
        heightMm = 339.0,
        depthMm = 725.0,
        maxPowerWatts = 1_550,
        powerVoltageSpec = "200–240V AC (120V reduced)",
        ratedAmps208V = 8.5,
    )

    val barcoUdmW22: ProjectorSpec = ProjectorSpec(
        id = "barco_udm_w22",
        name = "Barco UDM-W22",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 20_000,
        minThrowRatio = 1.39,
        maxThrowRatio = 1.87,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld096Lenses("udmw22"),
        weightKg = 48.0,
        estimatedCageWeightKg = 23.0,
        widthMm = 540.0,
        heightMm = 339.0,
        depthMm = 725.0,
        maxPowerWatts = 2_200,
        powerVoltageSpec = "200–240V AC (120V ~70% out)",
        ratedAmps208V = 11.5,
    )

    val barcoUdm4k22: ProjectorSpec = ProjectorSpec(
        id = "barco_udm_4k22",
        name = "Barco UDM-4K22",
        category = "0.90\" 3-Chip DLP · 4K UHD",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 19_000,
        minThrowRatio = 1.48,
        maxThrowRatio = 1.99,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld0904kLenses("udm4k22"),
        weightKg = 48.0,
        estimatedCageWeightKg = 23.0,
        widthMm = 540.0,
        heightMm = 339.0,
        depthMm = 725.0,
        maxPowerWatts = 2_200,
        powerVoltageSpec = "200–240V AC (120V ~70% out)",
        ratedAmps208V = 11.5,
    )

    val barcoUdxW32: ProjectorSpec = ProjectorSpec(
        id = "barco_udx_w32",
        name = "Barco UDX-W32",
        category = "0.96\" 3-Chip DLP · WUXGA",
        resWidth = 1920,
        resHeight = 1200,
        ansiLumens = 31_000,
        minThrowRatio = 1.39,
        maxThrowRatio = 1.87,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld096Lenses("udxw32"),
        weightKg = 92.0,
        estimatedCageWeightKg = 27.0,
        widthMm = 660.0,
        heightMm = 350.0,
        depthMm = 830.0,
        maxPowerWatts = 3_100,
        powerVoltageSpec = "200–240V AC 20A circuit",
        ratedAmps208V = 15.5,
    )

    val barcoUdx4k32: ProjectorSpec = ProjectorSpec(
        id = "barco_udx_4k32",
        name = "Barco UDX-4K32",
        category = "0.90\" 3-Chip DLP · 4K UHD",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 30_000,
        minThrowRatio = 1.48,
        maxThrowRatio = 1.99,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld0904kLenses("udx4k32"),
        weightKg = 92.0,
        estimatedCageWeightKg = 27.0,
        widthMm = 660.0,
        heightMm = 350.0,
        depthMm = 830.0,
        maxPowerWatts = 3_100,
        powerVoltageSpec = "200–240V AC 20A circuit",
        ratedAmps208V = 15.5,
    )

    val barcoUdx4k40Flex: ProjectorSpec = ProjectorSpec(
        id = "barco_udx_4k40_flex",
        name = "Barco UDX-4K40 FLEX",
        category = "0.90\" 3-Chip DLP · 4K UHD",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 37_500,
        minThrowRatio = 1.48,
        maxThrowRatio = 1.99,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld0904kLenses("udx4k40"),
        weightKg = 92.0,
        estimatedCageWeightKg = 27.0,
        widthMm = 660.0,
        heightMm = 350.0,
        depthMm = 830.0,
        maxPowerWatts = 3_750,
        powerVoltageSpec = "200–240V AC 20A/30A circuit",
        ratedAmps208V = 18.5,
    )

    val barcoQdx4k45: ProjectorSpec = ProjectorSpec(
        id = "barco_qdx_4k45",
        name = "Barco QDX-4K45",
        category = "0.96\" 3-Chip DLP · 4K UHD",
        resWidth = 3840,
        resHeight = 2400,
        ansiLumens = 41_000,
        minThrowRatio = 1.39,
        maxThrowRatio = 1.87,
        vShiftPercent = 100.0,
        hShiftPercent = 40.0,
        isBuiltIn = true,
        compatibleLenses = barcoTld096Lenses("qdx4k45"),
        weightKg = 78.0,
        estimatedCageWeightKg = 27.0,
        widthMm = 660.0,
        heightMm = 350.0,
        depthMm = 830.0,
        maxPowerWatts = 3_500,
        powerVoltageSpec = "200–240V AC 20A/30A circuit",
        ratedAmps208V = 17.2,
    )

    val christieM4k15Rgb: ProjectorSpec get() = ChristieCatalog.christieM4k15Rgb
    val christieM4k25Rgb: ProjectorSpec get() = ChristieCatalog.christieM4k25Rgb
    val christieCrimsonWu31: ProjectorSpec get() = ChristieCatalog.christieCrimsonWu31
    val christieBoxer4k30: ProjectorSpec get() = ChristieCatalog.christieBoxer4k30
    val christieGriffyn4k35Rgb: ProjectorSpec get() = ChristieCatalog.christieGriffyn4k35Rgb
    val christieGriffyn4k50Rgb: ProjectorSpec get() = ChristieCatalog.christieGriffyn4k50Rgb

    val epsonEbPu2010b: ProjectorSpec get() = EpsonCatalog.epsonEbPu2010b
    val epsonEbPu2213b: ProjectorSpec get() = EpsonCatalog.epsonEbPu2213b
    val epsonEbPu2216b: ProjectorSpec get() = EpsonCatalog.epsonEbPu2216b
    val epsonEbPu2220b: ProjectorSpec get() = EpsonCatalog.epsonEbPu2220b
    val epsonEbPq2216b: ProjectorSpec get() = EpsonCatalog.epsonEbPq2216b
    val epsonEbPq2220b: ProjectorSpec get() = EpsonCatalog.epsonEbPq2220b
    val epsonEbL30000u: ProjectorSpec get() = EpsonCatalog.epsonEbL30000u

    val defaultProjectors: List<ProjectorSpec> = listOf(
        panasonicRq18k,
        panasonicRq25k,
        panasonicRq35k,
        panasonicRq45k,
        panasonicRz12k,
        panasonicRz21k,
        panasonicRz31k,
        barcoUdmW15,
        barcoUdm4k15,
        barcoUdmW22,
        barcoUdm4k22,
        barcoUdxW32,
        barcoUdx4k32,
        barcoUdx4k40Flex,
        barcoQdx4k45,
    ) + ChristieCatalog.projectors + EpsonCatalog.projectors

    val defaultProjector: ProjectorSpec = panasonicRq25k

    fun defaultLensFor(spec: ProjectorSpec): LensSpec? {
        if (spec.isGeneric) return null
        val lenses = spec.effectiveLenses
        // Default to standard mid-range zoom (e.g., ET-D3LEW10 or TLD+ 1.39–1.87) when available
        return lenses.firstOrNull { it.minThrowRatio in 1.25..1.60 }
            ?: lenses.firstOrNull { it.minThrowRatio in 1.10..2.20 }
            ?: lenses.firstOrNull()
    }

    val defaultScreens: List<ScreenPreset> = listOf(
        ScreenPreset(
            id = "screen_10x30",
            name = "10×30 ft",
            widthMeters = 9.144, // 30 ft W
            heightMeters = 3.048, // 10 ft H
            screenGain = 1.0,
            isBuiltIn = true,
        ),
        ScreenPreset(
            id = "screen_12x36",
            name = "12×36 ft",
            widthMeters = 10.9728, // 36 ft W
            heightMeters = 3.6576, // 12 ft H
            screenGain = 1.0,
            isBuiltIn = true,
        ),
        ScreenPreset(
            id = "screen_15x45",
            name = "15×45 ft",
            widthMeters = 13.716, // 45 ft W
            heightMeters = 4.572, // 15 ft H
            screenGain = 1.0,
            isBuiltIn = true,
        ),
    )
}
