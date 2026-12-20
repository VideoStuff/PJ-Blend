package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.PresetRepository
import com.example.data.ThrowMapDatabase
import com.example.data.UserSettingsRepository
import com.example.domain.BlendMode
import com.example.domain.DefaultCatalog
import com.example.domain.HorizontalOvershootSide
import com.example.domain.LensSpec
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectionConfig
import com.example.domain.ProjectionEngine
import com.example.domain.ProjectionResult
import com.example.domain.ProjectorOrientation
import com.example.domain.ProjectorSpec
import com.example.domain.SavedProjectSetup
import com.example.domain.ScreenPreset
import com.example.domain.StackingMode
import com.example.domain.ThrowInputMode
import com.example.domain.UnitFormatter
import com.example.pdf.PdfReportGenerator
import com.example.ui.diagrams.DiagramTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AppDestination(val label: String) {
    CALCULATOR("Calculator"),
    PRESETS("Presets"),
    REPORT("Report"),
}

sealed interface PdfPreviewState {
    data object Idle : PdfPreviewState
    data object Generating : PdfPreviewState
    data class Ready(val file: File, val pages: List<Bitmap>) : PdfPreviewState
    data class Error(val message: String) : PdfPreviewState
}

data class ThrowMapUiState(
    val config: ProjectionConfig = ProjectionConfig(),
    val result: ProjectionResult = ProjectionEngine.calculate(ProjectionConfig()),
    val settings: AppSettings = AppSettings(),
    val unit: MeasurementUnit = MeasurementUnit.IMPERIAL,
    val darkTheme: Boolean = true,
    val activeDestination: AppDestination = AppDestination.CALCULATOR,
    val activeDiagramTab: DiagramTab = DiagramTab.FRONT_BLEND,
    val selectedProjectorIndex: Int? = null,
    val showBlendHatch: Boolean = true,
    val showCenterMarks: Boolean = true,
    val showPixelGrid: Boolean = true,
    val allProjectors: List<ProjectorSpec> = emptyList(),
    val allScreens: List<ScreenPreset> = emptyList(),
    val savedSetups: List<SavedProjectSetup> = emptyList(),
    val pdfPreviewState: PdfPreviewState = PdfPreviewState.Idle,
    val statusMessage: String? = null,
)

class ProjectionViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PresetRepository(ThrowMapDatabase.getInstance(application).throwMapDao())
    private val settingsRepository = UserSettingsRepository(application)
    private val initialSettings = settingsRepository.load()

    private val _settings = MutableStateFlow(initialSettings)
    private val _config = MutableStateFlow(buildInitialConfig(initialSettings))
    private val _unit = MutableStateFlow(initialSettings.unit)
    private val _darkTheme = MutableStateFlow(initialSettings.darkTheme)
    private val _destination = MutableStateFlow(AppDestination.CALCULATOR)
    private val _diagramTab = MutableStateFlow(DiagramTab.FRONT_BLEND)
    private val _selectedProjector = MutableStateFlow<Int?>(null)
    private val _layerToggles = MutableStateFlow(Triple(true, true, true))
    private val _pdfState = MutableStateFlow<PdfPreviewState>(PdfPreviewState.Idle)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private var hasManualColsOverride: Boolean = false

    private fun buildInitialConfig(settings: AppSettings): ProjectionConfig {
        val defaultProj = DefaultCatalog.panasonicRq25k
        val defaultLens = DefaultCatalog.defaultLensFor(defaultProj)
        val (defaultResW, defaultResH) = DefaultCatalog.defaultOperatingResolutionFor(
            projector = defaultProj,
            preferredWidth = settings.defaultResWidth,
            preferredHeight = settings.defaultResHeight,
        )
        val configuredProj = defaultProj.copy(
            resWidth = defaultResW,
            resHeight = defaultResH,
        )
        val minTr = defaultLens?.minThrowRatio ?: configuredProj.minThrowRatio
        val maxTr = defaultLens?.maxThrowRatio ?: configuredProj.maxThrowRatio
        val midRatio = (minTr + maxTr) / 2.0

        val base = ProjectionConfig(
            projector = configuredProj,
            selectedLens = defaultLens,
            activeThrowRatio = midRatio,
            useCustomThrowOverride = defaultLens == null || defaultLens.isCustomLens,
            customThrowRatio = midRatio,
            blendMode = BlendMode.AUTO_FIT,
            targetHOverlapPercent = settings.minOverlapPercent,
            targetVOverlapPercent = settings.minOverlapPercent,
            horizontalOvershootEnabled = settings.horizontalOvershootEnabled,
            horizontalOvershootSide = settings.horizontalOvershootSide,
            maxBlendPercent = settings.maxBlendPercent,
            doubleStackLumens = settings.doubleStackLumens,
        )
        return base.copy(cols = ProjectionEngine.recommendedCols(base))
    }

    private fun ProjectionConfig.withRecommendedCols(): ProjectionConfig =
        copy(cols = ProjectionEngine.recommendedCols(this))

    private val baseFlow = combine(
        _config,
        _unit,
        _darkTheme,
        _destination,
        _diagramTab,
    ) { cfg, unit, dark, dest, diag ->
        BaseSlice(cfg, ProjectionEngine.calculate(cfg), unit, dark, dest, diag)
    }

    private val dataFlow = combine(
        repository.allProjectors,
        repository.allScreens,
        repository.savedProjects,
    ) { projs, screens, setups ->
        Triple(projs, screens, setups)
    }

    private val chromeFlow = combine(
        _selectedProjector,
        _layerToggles,
        _pdfState,
        _statusMessage,
        _settings,
    ) { sel, layers, pdf, msg, settings ->
        ChromeSlice(sel, layers, pdf, msg, settings)
    }

    val uiState: StateFlow<ThrowMapUiState> = combine(baseFlow, dataFlow, chromeFlow) { base, data, chrome ->
        ThrowMapUiState(
            config = base.config,
            result = base.result,
            settings = chrome.settings,
            unit = base.unit,
            darkTheme = base.darkTheme,
            activeDestination = base.destination,
            activeDiagramTab = base.diagramTab,
            selectedProjectorIndex = chrome.selectedProjectorIndex,
            showBlendHatch = chrome.layerToggles.first,
            showCenterMarks = chrome.layerToggles.second,
            showPixelGrid = chrome.layerToggles.third,
            allProjectors = data.first,
            allScreens = data.second,
            savedSetups = data.third,
            pdfPreviewState = chrome.pdfState,
            statusMessage = chrome.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThrowMapUiState(
            config = _config.value,
            result = ProjectionEngine.calculate(_config.value),
            settings = initialSettings,
            unit = initialSettings.unit,
            darkTheme = initialSettings.darkTheme,
        ),
    )

    private data class BaseSlice(
        val config: ProjectionConfig,
        val result: ProjectionResult,
        val unit: MeasurementUnit,
        val darkTheme: Boolean,
        val destination: AppDestination,
        val diagramTab: DiagramTab,
    )

    private data class ChromeSlice(
        val selectedProjectorIndex: Int?,
        val layerToggles: Triple<Boolean, Boolean, Boolean>,
        val pdfState: PdfPreviewState,
        val statusMessage: String?,
        val settings: AppSettings,
    )

    fun setDestination(destination: AppDestination) {
        _destination.value = destination
        if (destination == AppDestination.REPORT) {
            regeneratePdfPreview()
        }
    }

    fun setDiagramTab(tab: DiagramTab) {
        _diagramTab.value = tab
    }

    fun selectProjectorMarker(index: Int?) {
        _selectedProjector.value = index
    }

    fun toggleUnit() {
        val next = if (_unit.value == MeasurementUnit.IMPERIAL) MeasurementUnit.METRIC else MeasurementUnit.IMPERIAL
        setUnit(next)
    }

    fun setUnit(unit: MeasurementUnit) {
        _unit.value = unit
        settingsRepository.saveUnit(unit)
        _settings.update { it.copy(unit = unit) }
    }

    fun toggleTheme() {
        setDarkTheme(!_darkTheme.value)
    }

    fun setDarkTheme(darkTheme: Boolean) {
        _darkTheme.value = darkTheme
        settingsRepository.saveDarkTheme(darkTheme)
        _settings.update { it.copy(darkTheme = darkTheme) }
    }

    fun updateDefaultResolutionSetting(width: Int, height: Int) {
        val safeW = width.coerceIn(320, 16384)
        val safeH = height.coerceIn(240, 16384)
        settingsRepository.saveDefaultResolution(safeW, safeH)
        _settings.update { it.copy(defaultResWidth = safeW, defaultResHeight = safeH) }
        _config.update { cur ->
            val (nextW, nextH) = DefaultCatalog.defaultOperatingResolutionFor(
                projector = cur.projector,
                preferredWidth = safeW,
                preferredHeight = safeH,
            )
            val updated = cur.copy(
                projector = cur.projector.copy(resWidth = nextW, resHeight = nextH),
            )
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun updateMinOverlapSetting(percent: Double) {
        val clamped = percent.coerceIn(0.0, 45.0)
        val adjustedMaxBlend = kotlin.math.max(_settings.value.maxBlendPercent, clamped)
        settingsRepository.saveMinOverlapPercent(clamped)
        if (adjustedMaxBlend != _settings.value.maxBlendPercent) {
            settingsRepository.saveMaxBlendPercent(adjustedMaxBlend)
        }
        _settings.update {
            it.copy(
                minOverlapPercent = clamped,
                maxBlendPercent = adjustedMaxBlend,
            )
        }
        hasManualColsOverride = false
        _config.update { cur ->
            cur.copy(
                targetHOverlapPercent = clamped,
                targetVOverlapPercent = clamped,
                maxBlendPercent = adjustedMaxBlend,
            ).withRecommendedCols()
        }
        _selectedProjector.value = null
    }

    fun updateHorizontalOvershootEnabled(enabled: Boolean) {
        settingsRepository.saveHorizontalOvershootEnabled(enabled)
        _settings.update { it.copy(horizontalOvershootEnabled = enabled) }
        _config.update { cur ->
            cur.copy(
                blendMode = BlendMode.AUTO_FIT,
                horizontalOvershootEnabled = enabled,
            )
        }
        _selectedProjector.value = null
    }

    fun updateHorizontalOvershootSide(side: HorizontalOvershootSide) {
        settingsRepository.saveHorizontalOvershootSide(side)
        _settings.update { it.copy(horizontalOvershootSide = side) }
        _config.update { cur ->
            cur.copy(
                blendMode = BlendMode.AUTO_FIT,
                horizontalOvershootSide = side,
            )
        }
        _selectedProjector.value = null
    }

    fun updateMaxBlendSetting(percent: Double) {
        val minAllowed = _settings.value.minOverlapPercent
        val clamped = percent.coerceIn(minAllowed, 45.0)
        settingsRepository.saveMaxBlendPercent(clamped)
        _settings.update { it.copy(maxBlendPercent = clamped) }
        _config.update { cur ->
            cur.copy(
                blendMode = BlendMode.AUTO_FIT,
                maxBlendPercent = clamped,
            )
        }
        _selectedProjector.value = null
    }

    fun updateDoubleStackLumens(enabled: Boolean) {
        settingsRepository.saveDoubleStackLumens(enabled)
        _settings.update { it.copy(doubleStackLumens = enabled) }
        _config.update { cur -> cur.copy(doubleStackLumens = enabled) }
    }

    fun resetSettingsToDefaults() {
        val reset = settingsRepository.resetDefaults()
        _settings.value = reset
        hasManualColsOverride = false
        _config.update { cur ->
            val (nextW, nextH) = DefaultCatalog.defaultOperatingResolutionFor(
                projector = cur.projector,
                preferredWidth = reset.defaultResWidth,
                preferredHeight = reset.defaultResHeight,
            )
            cur.copy(
                projector = cur.projector.copy(resWidth = nextW, resHeight = nextH),
                blendMode = BlendMode.AUTO_FIT,
                targetHOverlapPercent = reset.minOverlapPercent,
                targetVOverlapPercent = reset.minOverlapPercent,
                horizontalOvershootEnabled = reset.horizontalOvershootEnabled,
                horizontalOvershootSide = reset.horizontalOvershootSide,
                maxBlendPercent = reset.maxBlendPercent,
                doubleStackLumens = reset.doubleStackLumens,
            ).withRecommendedCols()
        }
        _selectedProjector.value = null
        _statusMessage.value = "Settings reset to defaults (1920×1080, 30% overlap, 1× redundant lumens)"
    }

    fun toggleBlendHatch() {
        _layerToggles.update { it.copy(first = !it.first) }
    }

    fun toggleCenterMarks() {
        _layerToggles.update { it.copy(second = !it.second) }
    }

    fun togglePixelGrid() {
        _layerToggles.update { it.copy(third = !it.third) }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateScreenWidthDisplay(displayVal: Double) {
        if (displayVal <= 0.0) return
        val meters = UnitFormatter.displayToMeters(displayVal, _unit.value).coerceIn(0.5, 200.0)
        hasManualColsOverride = false
        _config.update { it.copy(screenWidthMeters = meters).withRecommendedCols() }
        _selectedProjector.value = null
    }

    fun updateScreenHeightDisplay(displayVal: Double) {
        if (displayVal <= 0.0) return
        val meters = UnitFormatter.displayToMeters(displayVal, _unit.value).coerceIn(0.5, 100.0)
        hasManualColsOverride = false
        _config.update { it.copy(screenHeightMeters = meters).withRecommendedCols() }
        _selectedProjector.value = null
    }

    fun updateScreenGain(gain: Double) {
        _config.update { it.copy(screenGain = gain.coerceIn(0.4, 3.0)) }
    }

    fun applyScreenPreset(preset: ScreenPreset) {
        hasManualColsOverride = false
        _config.update {
            it.copy(
                screenWidthMeters = preset.widthMeters,
                screenHeightMeters = preset.heightMeters,
                screenGain = preset.screenGain,
            ).withRecommendedCols()
        }
        _selectedProjector.value = null
        _statusMessage.value = "Loaded screen: ${preset.name}"
    }

    fun selectProjector(spec: ProjectorSpec) {
        val prefs = _settings.value
        _config.update { cur ->
            if (spec.isGeneric) {
                val currentRes = ProjectionEngine.calculate(cur)
                val updated = cur.copy(
                    projector = spec.copy(
                        resWidth = prefs.defaultResWidth,
                        resHeight = prefs.defaultResHeight,
                        ansiLumens = cur.projector.ansiLumens,
                    ),
                    selectedLens = null,
                    useCustomThrowOverride = true,
                    customThrowRatio = currentRes.activeThrowRatio,
                    customThrowDistanceMeters = currentRes.activeThrowMeters,
                    activeThrowRatio = currentRes.activeThrowRatio,
                )
                if (hasManualColsOverride) updated else updated.withRecommendedCols()
            } else {
                val defaultLens = DefaultCatalog.defaultLensFor(spec)
                val (defaultResW, defaultResH) = DefaultCatalog.defaultOperatingResolutionFor(
                    projector = spec,
                    preferredWidth = prefs.defaultResWidth,
                    preferredHeight = prefs.defaultResHeight,
                )
                val configuredSpec = spec.copy(
                    resWidth = defaultResW,
                    resHeight = defaultResH,
                )
                val minTr = defaultLens?.minThrowRatio ?: configuredSpec.minThrowRatio
                val maxTr = defaultLens?.maxThrowRatio ?: configuredSpec.maxThrowRatio
                val midRatio = (minTr + maxTr) / 2.0
                val nextRatio = if (cur.activeThrowRatio in minTr..maxTr) cur.activeThrowRatio else midRatio
                val updated = cur.copy(
                    projector = configuredSpec,
                    selectedLens = defaultLens,
                    activeThrowRatio = nextRatio,
                    useCustomThrowOverride = defaultLens == null || defaultLens.isCustomLens,
                    customThrowRatio = nextRatio,
                )
                if (hasManualColsOverride) updated else updated.withRecommendedCols()
            }
        }
        _statusMessage.value = if (spec.isGeneric) {
            "Custom projector mode"
        } else {
            "Projector: ${spec.name}"
        }
    }

    fun selectLens(lens: LensSpec) {
        _config.update { cur ->
            if (lens.isCustomLens) {
                val currentRes = ProjectionEngine.calculate(cur)
                cur.copy(
                    selectedLens = lens,
                    useCustomThrowOverride = true,
                    customThrowRatio = currentRes.activeThrowRatio,
                    customThrowDistanceMeters = currentRes.activeThrowMeters,
                    activeThrowRatio = currentRes.activeThrowRatio,
                )
            } else {
                val midRatio = (lens.minThrowRatio + lens.maxThrowRatio) / 2.0
                val nextRatio = if (cur.activeThrowRatio in lens.minThrowRatio..lens.maxThrowRatio) {
                    cur.activeThrowRatio
                } else {
                    midRatio
                }
                cur.copy(
                    selectedLens = lens,
                    activeThrowRatio = nextRatio,
                    useCustomThrowOverride = false,
                    customThrowRatio = nextRatio,
                )
            }
        }
        _statusMessage.value = "Lens: ${lens.model}"
    }

    fun clearSpecificProjector() {
        selectProjector(DefaultCatalog.genericProjector)
    }

    fun setGenericResolution(resWidth: Int, resHeight: Int) {
        _config.update { cur ->
            val updated = cur.copy(
                projector = cur.projector.copy(
                    resWidth = resWidth.coerceIn(320, 16384),
                    resHeight = resHeight.coerceIn(240, 16384),
                )
            )
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun setGenericResWidth(resWidth: Int) {
        _config.update { cur ->
            if (!cur.projector.isGeneric) return@update cur
            val updated = cur.copy(projector = cur.projector.copy(resWidth = resWidth.coerceIn(320, 16384)))
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun setGenericResHeight(resHeight: Int) {
        _config.update { cur ->
            if (!cur.projector.isGeneric) return@update cur
            val updated = cur.copy(projector = cur.projector.copy(resHeight = resHeight.coerceIn(240, 16384)))
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun setGenericLumens(ansiLumens: Int) {
        _config.update { cur ->
            if (!cur.projector.isGeneric) return@update cur
            cur.copy(projector = cur.projector.copy(ansiLumens = ansiLumens.coerceIn(500, 200_000)))
        }
    }

    fun setOrientation(orientation: ProjectorOrientation) {
        _config.update { cur ->
            val updated = cur.copy(orientation = orientation)
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun setCols(cols: Int) {
        val clamped = cols.coerceIn(1, 8)
        _config.update { cur ->
            val recommended = ProjectionEngine.recommendedCols(cur)
            hasManualColsOverride = (clamped != recommended)
            cur.copy(cols = clamped)
        }
        _selectedProjector.value = null
    }

    fun setRows(rows: Int) {
        _config.update { cur ->
            val updated = cur.copy(rows = rows.coerceIn(1, 4))
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
        _selectedProjector.value = null
    }

    fun setStackingMode(mode: StackingMode) {
        _config.update { it.copy(stackingMode = mode) }
    }

    fun setBlendMode(mode: BlendMode) {
        _config.update { it.copy(blendMode = mode) }
    }

    fun setTargetHOverlap(percent: Double) {
        val clamped = percent.coerceIn(0.0, 40.0)
        _config.update { cur ->
            val updated = cur.copy(targetHOverlapPercent = clamped)
            if (cur.blendMode == BlendMode.AUTO_FIT || !hasManualColsOverride) {
                hasManualColsOverride = false
                updated.withRecommendedCols()
            } else {
                updated
            }
        }
    }

    fun setTargetVOverlap(percent: Double) {
        _config.update { cur ->
            val updated = cur.copy(targetVOverlapPercent = percent.coerceIn(0.0, 40.0))
            if (hasManualColsOverride) updated else updated.withRecommendedCols()
        }
    }

    fun setActiveThrowRatio(ratio: Double) {
        _config.update { cur ->
            val minTr = cur.selectedLens?.minThrowRatio ?: cur.projector.minThrowRatio
            val maxTr = cur.selectedLens?.maxThrowRatio ?: cur.projector.maxThrowRatio
            cur.copy(
                activeThrowRatio = ratio.coerceIn(minTr, maxTr),
                useCustomThrowOverride = false,
            )
        }
    }

    fun setCustomThrowOverride(enabled: Boolean) {
        _config.update { cur ->
            val currentRes = ProjectionEngine.calculate(cur)
            cur.copy(
                useCustomThrowOverride = enabled,
                customThrowRatio = currentRes.activeThrowRatio,
                customThrowDistanceMeters = currentRes.activeThrowMeters,
            )
        }
    }

    fun setCustomThrowInputMode(mode: ThrowInputMode) {
        _config.update { cur ->
            val currentRes = ProjectionEngine.calculate(cur)
            cur.copy(
                customThrowInputMode = mode,
                customThrowRatio = currentRes.activeThrowRatio,
                customThrowDistanceMeters = currentRes.activeThrowMeters,
            )
        }
    }

    fun setCustomThrowRatio(ratio: Double) {
        if (ratio <= 0.1) return
        _config.update { it.copy(useCustomThrowOverride = true, customThrowInputMode = ThrowInputMode.RATIO, customThrowRatio = ratio.coerceIn(0.15, 20.0)) }
    }

    fun setCustomThrowDistanceDisplay(displayVal: Double) {
        if (displayVal <= 0.1) return
        val meters = UnitFormatter.displayToMeters(displayVal, _unit.value).coerceIn(0.3, 500.0)
        _config.update { it.copy(useCustomThrowOverride = true, customThrowInputMode = ThrowInputMode.DISTANCE, customThrowDistanceMeters = meters) }
    }

    fun updateMountHeightDisplay(displayVal: Double) {
        if (displayVal < 0.0) return
        val meters = UnitFormatter.displayToMeters(displayVal, _unit.value).coerceIn(0.5, 40.0)
        _config.update { it.copy(mountHeightMeters = meters) }
    }

    fun updateReportMetadata(
        projectName: String? = null,
        venueName: String? = null,
        preparedBy: String? = null,
        notes: String? = null,
    ) {
        _config.update { cur ->
            cur.copy(
                projectName = projectName ?: cur.projectName,
                venueName = venueName ?: cur.venueName,
                preparedBy = preparedBy ?: cur.preparedBy,
                engineeringNotes = notes ?: cur.engineeringNotes,
            )
        }
    }

    fun createCustomProjector(
        name: String,
        category: String,
        resWidth: Int,
        resHeight: Int,
        ansiLumens: Int,
        minThrowRatio: Double,
        maxThrowRatio: Double,
        vShiftPercent: Double,
        hShiftPercent: Double,
        applyImmediately: Boolean = true,
    ) {
        viewModelScope.launch {
            val saved = repository.addCustomProjector(
                name = name,
                category = category,
                resWidth = resWidth,
                resHeight = resHeight,
                ansiLumens = ansiLumens,
                minThrowRatio = minThrowRatio,
                maxThrowRatio = maxThrowRatio,
                vShiftPercent = vShiftPercent,
                hShiftPercent = hShiftPercent,
            )
            if (applyImmediately) {
                selectProjector(saved)
            }
            _statusMessage.value = "Saved custom projector: ${saved.name}"
        }
    }

    fun deleteCustomProjector(specId: String) {
        viewModelScope.launch {
            repository.deleteCustomProjector(specId)
            _statusMessage.value = "Deleted custom projector"
        }
    }

    fun createCustomScreen(
        name: String,
        widthDisplay: Double,
        heightDisplay: Double,
        screenGain: Double,
        applyImmediately: Boolean = true,
    ) {
        val unitNow = _unit.value
        val wM = UnitFormatter.displayToMeters(widthDisplay, unitNow).coerceIn(0.5, 200.0)
        val hM = UnitFormatter.displayToMeters(heightDisplay, unitNow).coerceIn(0.5, 100.0)
        viewModelScope.launch {
            val saved = repository.addCustomScreen(name, wM, hM, screenGain.coerceIn(0.4, 3.0))
            if (applyImmediately) {
                applyScreenPreset(saved)
            }
            _statusMessage.value = "Saved custom screen: ${saved.name}"
        }
    }

    fun deleteCustomScreen(screenId: String) {
        viewModelScope.launch {
            repository.deleteCustomScreen(screenId)
            _statusMessage.value = "Deleted custom screen"
        }
    }

    fun saveCurrentSetup(customName: String? = null) {
        val cfg = _config.value
        val title = customName?.takeIf { it.isNotBlank() } ?: cfg.projectName.ifBlank { "Untitled Rig" }
        viewModelScope.launch {
            repository.saveSetup(cfg.copy(projectName = title), title)
            _config.update { it.copy(projectName = title) }
            _statusMessage.value = "Saved setup \"$title\""
        }
    }

    fun loadSavedSetup(setup: SavedProjectSetup) {
        val parts = setup.projectorId.split("|", limit = 2)
        val rawProjId = parts.firstOrNull().orEmpty()
        val rawLensId = parts.getOrNull(1).orEmpty()

        val matchedProjector = if (rawProjId == DefaultCatalog.genericProjector.id) {
            DefaultCatalog.genericProjector
        } else {
            uiState.value.allProjectors.firstOrNull { it.id == rawProjId }
                ?: uiState.value.allProjectors.firstOrNull { it.name == setup.projectorName.substringBefore(" · ") }
                ?: DefaultCatalog.genericProjector
        }

        val matchedLens = when {
            matchedProjector.isGeneric -> null
            rawLensId == DefaultCatalog.customLensOption.id -> DefaultCatalog.customLensOption
            rawLensId.isNotEmpty() -> matchedProjector.effectiveLenses.firstOrNull { it.id == rawLensId }
                ?: DefaultCatalog.defaultLensFor(matchedProjector)
            else -> DefaultCatalog.defaultLensFor(matchedProjector)
        }

        val loadedConfig = ProjectionConfig(
            projectName = setup.name,
            venueName = setup.venue,
            engineeringNotes = setup.notes,
            screenWidthMeters = setup.screenWidthMeters,
            screenHeightMeters = setup.screenHeightMeters,
            screenGain = setup.screenGain,
            projector = matchedProjector,
            selectedLens = matchedLens,
            orientation = setup.orientation,
            cols = setup.cols,
            rows = setup.rows,
            blendMode = BlendMode.AUTO_FIT,
            targetHOverlapPercent = setup.targetHOverlapPercent,
            targetVOverlapPercent = setup.targetVOverlapPercent,
            horizontalOvershootEnabled = _settings.value.horizontalOvershootEnabled,
            horizontalOvershootSide = _settings.value.horizontalOvershootSide,
            maxBlendPercent = kotlin.math.max(setup.targetHOverlapPercent, _settings.value.maxBlendPercent),
            activeThrowRatio = setup.activeThrowRatio,
            useCustomThrowOverride = matchedProjector.isGeneric || matchedLens == null || matchedLens.isCustomLens,
            customThrowInputMode = setup.customThrowInputMode,
            customThrowRatio = setup.customThrowRatio,
            customThrowDistanceMeters = setup.customThrowDistanceMeters,
            mountHeightMeters = setup.mountHeightMeters,
        )
        hasManualColsOverride = (loadedConfig.cols != ProjectionEngine.recommendedCols(loadedConfig))
        _config.value = loadedConfig
        _selectedProjector.value = null
        _destination.value = AppDestination.CALCULATOR
        _statusMessage.value = "Loaded setup: ${setup.name}"
    }

    fun deleteSavedSetup(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedSetup(id)
            _statusMessage.value = "Removed saved setup"
        }
    }

    fun regeneratePdfPreview() {
        val cfg = _config.value
        val unitNow = _unit.value
        val res = ProjectionEngine.calculate(cfg)
        viewModelScope.launch {
            _pdfState.value = PdfPreviewState.Generating
            try {
                val (file, bitmaps) = withContext(Dispatchers.IO) {
                    val pdfFile = PdfReportGenerator.generateReportFile(getApplication(), cfg, res, unitNow)
                    val rendered = PdfReportGenerator.renderPreviewBitmaps(pdfFile)
                    pdfFile to rendered
                }
                _pdfState.value = PdfPreviewState.Ready(file, bitmaps)
            } catch (e: Exception) {
                _pdfState.value = PdfPreviewState.Error(e.message ?: "Failed to generate PDF report")
            }
        }
    }

    fun exportPdfToUri(uri: Uri) {
        val cfg = _config.value
        val unitNow = _unit.value
        val res = ProjectionEngine.calculate(cfg)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val existingFile = (_pdfState.value as? PdfPreviewState.Ready)?.file?.takeIf { it.exists() }
                        ?: PdfReportGenerator.generateReportFile(getApplication(), cfg, res, unitNow)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        existingFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Unable to open destination file stream")
                }
                _statusMessage.value = "PDF engineering report saved"
            } catch (e: Exception) {
                _statusMessage.value = "Export failed: ${e.message ?: "Unknown error"}"
            }
        }
    }

    fun prepareFreshPdfForShare(
        onComplete: () -> Unit = {},
        onReady: (File) -> Unit,
    ) {
        val cfg = _config.value
        val unitNow = _unit.value
        val res = ProjectionEngine.calculate(cfg)
        viewModelScope.launch {
            try {
                val pdfFile = withContext(Dispatchers.IO) {
                    PdfReportGenerator.generateReportFile(getApplication(), cfg, res, unitNow)
                }
                onComplete()
                onReady(pdfFile)
            } catch (e: Exception) {
                onComplete()
                _statusMessage.value = "Could not prepare PDF: ${e.message ?: "Unknown error"}"
            }
        }
    }

    fun showStatusMessage(message: String) {
        _statusMessage.value = message
    }

    fun suggestedPdfFilename(): String {
        val clean = _config.value.projectName
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "projection_spec" }
        return "PJ_Blend_${clean}.pdf"
    }
}
