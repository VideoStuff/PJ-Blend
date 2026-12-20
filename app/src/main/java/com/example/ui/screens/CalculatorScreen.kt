package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.BrightnessGrade
import com.example.domain.DefaultCatalog
import com.example.domain.HorizontalOvershootSide
import com.example.domain.ProjectionEngine
import com.example.domain.LensSpec
import com.example.domain.ProjectorOrientation
import com.example.domain.ProjectorSpec
import com.example.domain.ScreenPreset
import com.example.domain.StackingMode
import com.example.domain.ThrowInputMode
import com.example.domain.UnitFormatter
import com.example.ui.components.AdvisoryBannerCard
import com.example.ui.components.CompactStepper
import com.example.ui.components.DimensionNumberField
import com.example.ui.components.IntegerNumberField
import com.example.ui.components.SegmentedToggleRow
import com.example.ui.components.SpecKeyValueRow
import com.example.ui.components.StudioSectionCard
import com.example.ui.components.TelemetryMetricTile
import com.example.ui.diagrams.DiagramTab
import com.example.ui.diagrams.ProjectionDiagramCanvas
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ProjectorChannelColors
import com.example.ui.theme.TelemetryCaptionStyle
import com.example.ui.theme.TelemetryValueStyle
import com.example.ui.viewmodel.ThrowMapUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    uiState: ThrowMapUiState,
    onDiagramTabChange: (DiagramTab) -> Unit,
    onSelectProjectorMarker: (Int?) -> Unit,
    onToggleBlendHatch: () -> Unit,
    onToggleCenterMarks: () -> Unit,
    onTogglePixelGrid: () -> Unit,
    onScreenWidthChange: (Double) -> Unit,
    onScreenHeightChange: (Double) -> Unit,
    onScreenGainChange: (Double) -> Unit,
    onApplyScreenPreset: (ScreenPreset) -> Unit,
    onSelectProjectorSpec: (ProjectorSpec) -> Unit,
    onSelectLens: (LensSpec) -> Unit,
    onClearSpecificProjector: () -> Unit,
    onSetGenericResolution: (Int, Int) -> Unit,
    onSetGenericResWidth: (Int) -> Unit,
    onSetGenericResHeight: (Int) -> Unit,
    onSetGenericLumens: (Int) -> Unit,
    onOrientationChange: (ProjectorOrientation) -> Unit,
    onColsChange: (Int) -> Unit,
    onRowsChange: (Int) -> Unit,
    onStackingModeChange: (StackingMode) -> Unit,
    onActiveThrowRatioChange: (Double) -> Unit,
    onCustomThrowModeChange: (ThrowInputMode) -> Unit,
    onCustomThrowRatioChange: (Double) -> Unit,
    onCustomThrowDistanceChange: (Double) -> Unit,
    onMountHeightChange: (Double) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPresetsTab: () -> Unit,
    onOpenReportTab: () -> Unit,
    onSharePdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showProjectorPicker by remember { mutableStateOf(false) }
    var showLensPicker by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ScreenSurfaceSection(
                        uiState = uiState,
                        onScreenWidthChange = onScreenWidthChange,
                        onScreenHeightChange = onScreenHeightChange,
                        onScreenGainChange = onScreenGainChange,
                        onApplyScreenPreset = onApplyScreenPreset,
                    )
                    ProjectorOpticsSection(
                        uiState = uiState,
                        onOpenProjectorPicker = { showProjectorPicker = true },
                        onOpenLensPicker = { showLensPicker = true },
                        onSetGenericResolution = onSetGenericResolution,
                        onSetGenericResWidth = onSetGenericResWidth,
                        onSetGenericResHeight = onSetGenericResHeight,
                        onSetGenericLumens = onSetGenericLumens,
                        onOrientationChange = onOrientationChange,
                        onActiveThrowRatioChange = onActiveThrowRatioChange,
                        onCustomThrowModeChange = onCustomThrowModeChange,
                        onCustomThrowRatioChange = onCustomThrowRatioChange,
                        onCustomThrowDistanceChange = onCustomThrowDistanceChange,
                        onMountHeightChange = onMountHeightChange,
                    )
                    ArrayBlendingSection(
                        uiState = uiState,
                        onColsChange = onColsChange,
                        onRowsChange = onRowsChange,
                        onStackingModeChange = onStackingModeChange,
                        onOpenSettings = onOpenSettings,
                    )
                    PhysicalRiggingPowerSection(uiState = uiState)
                    BrightnessPhotometricsSection(uiState = uiState)
                    QuickExportPdfCard(
                        onOpenReportTab = onOpenReportTab,
                        onSharePdf = onSharePdf,
                    )
                    Spacer(Modifier.height(24.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DiagramViewportSection(
                        uiState = uiState,
                        diagramHeight = 352.dp,
                        onDiagramTabChange = onDiagramTabChange,
                        onSelectProjectorMarker = onSelectProjectorMarker,
                        onToggleBlendHatch = onToggleBlendHatch,
                        onToggleCenterMarks = onToggleCenterMarks,
                        onTogglePixelGrid = onTogglePixelGrid,
                    )
                    TelemetryGridSection(uiState = uiState)
                    if (uiState.result.advisories.isNotEmpty()) {
                        AdvisoriesSection(uiState = uiState)
                    }
                    RiggingScheduleSection(
                        uiState = uiState,
                        onSelectProjectorMarker = onSelectProjectorMarker,
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "section_screen_surface") {
                    ScreenSurfaceSection(
                        uiState = uiState,
                        onScreenWidthChange = onScreenWidthChange,
                        onScreenHeightChange = onScreenHeightChange,
                        onScreenGainChange = onScreenGainChange,
                        onApplyScreenPreset = onApplyScreenPreset,
                    )
                }
                item(key = "section_projector_optics") {
                    ProjectorOpticsSection(
                        uiState = uiState,
                        onOpenProjectorPicker = { showProjectorPicker = true },
                        onOpenLensPicker = { showLensPicker = true },
                        onSetGenericResolution = onSetGenericResolution,
                        onSetGenericResWidth = onSetGenericResWidth,
                        onSetGenericResHeight = onSetGenericResHeight,
                        onSetGenericLumens = onSetGenericLumens,
                        onOrientationChange = onOrientationChange,
                        onActiveThrowRatioChange = onActiveThrowRatioChange,
                        onCustomThrowModeChange = onCustomThrowModeChange,
                        onCustomThrowRatioChange = onCustomThrowRatioChange,
                        onCustomThrowDistanceChange = onCustomThrowDistanceChange,
                        onMountHeightChange = onMountHeightChange,
                    )
                }
                item(key = "section_array_blending") {
                    ArrayBlendingSection(
                        uiState = uiState,
                        onColsChange = onColsChange,
                        onRowsChange = onRowsChange,
                        onStackingModeChange = onStackingModeChange,
                        onOpenSettings = onOpenSettings,
                    )
                }
                item(key = "section_diagram_viewport") {
                    DiagramViewportSection(
                        uiState = uiState,
                        diagramHeight = 294.dp,
                        onDiagramTabChange = onDiagramTabChange,
                        onSelectProjectorMarker = onSelectProjectorMarker,
                        onToggleBlendHatch = onToggleBlendHatch,
                        onToggleCenterMarks = onToggleCenterMarks,
                        onTogglePixelGrid = onTogglePixelGrid,
                    )
                }
                item(key = "section_telemetry_grid") {
                    TelemetryGridSection(uiState = uiState)
                }
                if (uiState.result.advisories.isNotEmpty()) {
                    item(key = "section_advisories") {
                        AdvisoriesSection(uiState = uiState)
                    }
                }
                item(key = "section_physical_power") {
                    PhysicalRiggingPowerSection(uiState = uiState)
                }
                item(key = "section_brightness") {
                    BrightnessPhotometricsSection(uiState = uiState)
                }
                item(key = "section_quick_export_pdf") {
                    QuickExportPdfCard(
                        onOpenReportTab = onOpenReportTab,
                        onSharePdf = onSharePdf,
                    )
                }
                item(key = "section_rigging_schedule") {
                    RiggingScheduleSection(
                        uiState = uiState,
                        onSelectProjectorMarker = onSelectProjectorMarker,
                    )
                }
                item(key = "bottom_spacer") { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showProjectorPicker) {
        var selectedBrandFilter by remember { mutableStateOf("All") }
        var searchQuery by remember { mutableStateOf("") }
        val brandFilters = remember(uiState.allProjectors) {
            buildList {
                add("All")
                if (uiState.allProjectors.any { it.brand == "Panasonic" }) add("Panasonic")
                if (uiState.allProjectors.any { it.brand == "Barco" }) add("Barco")
                if (uiState.allProjectors.any { it.brand == "Christie" }) add("Christie")
                if (uiState.allProjectors.any { it.brand == "Epson" }) add("Epson")
                if (uiState.allProjectors.any { !it.isBuiltIn }) add("Saved")
            }
        }
        val trimmedQuery = searchQuery.trim()
        val filteredProjectors = remember(uiState.allProjectors, selectedBrandFilter, trimmedQuery) {
            val byBrand = when (selectedBrandFilter) {
                "Panasonic" -> uiState.allProjectors.filter { it.brand == "Panasonic" }
                "Barco" -> uiState.allProjectors.filter { it.brand == "Barco" }
                "Christie" -> uiState.allProjectors.filter { it.brand == "Christie" }
                "Epson" -> uiState.allProjectors.filter { it.brand == "Epson" }
                "Saved" -> uiState.allProjectors.filter { !it.isBuiltIn }
                else -> uiState.allProjectors
            }
            if (trimmedQuery.isEmpty()) {
                byBrand
            } else {
                val tokens = trimmedQuery.lowercase(Locale.US).split(Regex("\\s+")).filter { it.isNotBlank() }
                byBrand.filter { spec ->
                    val searchable = "${spec.name} ${spec.brand} ${spec.category} ${spec.resWidth}x${spec.resHeight} ${spec.nativeAspectLabel} ${spec.ansiLumens}".lowercase(Locale.US)
                    tokens.all { token -> searchable.contains(token) }
                }
            }
        }
        val showCustomItem = selectedBrandFilter == "All" && (
            trimmedQuery.isEmpty() ||
                "custom projector generic manual".contains(trimmedQuery, ignoreCase = true)
            )

        Dialog(
            onDismissRequest = { showProjectorPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.86f)
                    .testTag("projector_picker_dialog"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Select Projector", style = MaterialTheme.typography.titleLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    showProjectorPicker = false
                                    onOpenPresetsTab()
                                }
                            ) {
                                Text("+ Add Model")
                            }
                            IconButton(
                                onClick = { showProjectorPicker = false },
                                modifier = Modifier.testTag("picker_proj_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close projector selector",
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("picker_proj_search_input"),
                        placeholder = { Text("Search model, brand, or resolution...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("picker_proj_search_clear"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        brandFilters.forEach { brand ->
                            FilterChip(
                                selected = selectedBrandFilter == brand,
                                onClick = { selectedBrandFilter = brand },
                                label = { Text(brand) },
                                modifier = Modifier.testTag("picker_brand_filter_${brand.lowercase()}"),
                            )
                        }
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("picker_proj_list"),
                    ) {
                        if (showCustomItem) {
                            item(key = DefaultCatalog.genericProjector.id) {
                                val isGenericSelected = uiState.config.projector.isGeneric
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onClearSpecificProjector()
                                            showProjectorPicker = false
                                        }
                                        .testTag("picker_proj_generic"),
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isGenericSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, if (isGenericSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text("Custom Projector", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "Enter resolution, lumens, and custom throw ratio directly",
                                            style = TelemetryCaptionStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        if (filteredProjectors.isEmpty() && !showCustomItem) {
                            item(key = "empty_search_state") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "No projectors match \"$trimmedQuery\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = { searchQuery = "" }) {
                                        Text("Clear Search")
                                    }
                                }
                            }
                        }
                        items(filteredProjectors, key = { it.id }) { spec ->
                            val isSelected = !uiState.config.projector.isGeneric && spec.id == uiState.config.projector.id
                            val lensNote = if (spec.compatibleLenses.size > 1) {
                                "${spec.compatibleLenses.size} lenses"
                            } else {
                                "Lens ${UnitFormatter.formatRatio(spec.minThrowRatio)}–${UnitFormatter.formatRatio(spec.maxThrowRatio)}"
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectProjectorSpec(spec)
                                        showProjectorPicker = false
                                    }
                                    .testTag("picker_proj_${spec.id}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(spec.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${spec.resWidth}×${spec.resHeight} (${spec.nativeAspectLabel}) · ${UnitFormatter.formatLumens(spec.ansiLumens)} · $lensNote",
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = if (spec.hasPhysicalSpecs && spec.hasPowerSpecs) {
                                            "${spec.category} · ${UnitFormatter.formatWeight(spec.weightKg, uiState.unit, 0)} · ${UnitFormatter.formatWatts(spec.maxPowerWatts)}"
                                        } else {
                                            "${spec.category} · Weight -- · Power --"
                                        },
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (spec.hasPhysicalSpecs) {
                                            "Body ${UnitFormatter.formatChassisDimensions(spec.widthMm, spec.heightMm, spec.depthMm, uiState.unit)} · Cage est. ${UnitFormatter.formatWeight(spec.estimatedCageWeightKg, uiState.unit, 0)}"
                                        } else {
                                            "Body -- · Cage --"
                                        },
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLensPicker && !uiState.config.projector.isGeneric) {
        val projector = uiState.config.projector
        val refWidthM = if (uiState.config.orientation == ProjectorOrientation.LANDSCAPE) {
            uiState.result.projImageWidthMeters
        } else {
            uiState.result.projImageHeightMeters
        }
        val lensChoices = projector.effectiveLenses + DefaultCatalog.customLensOption
        val lensSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLensPicker = false },
            sheetState = lensSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Select Lens", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${projector.name} · Compatible lenses & throw for current screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(400.dp),
                ) {
                    items(lensChoices, key = { it.id }) { lens ->
                        val isSelected = uiState.config.selectedLens?.id == lens.id
                        val throwPreview = when {
                            lens.isCustomLens -> "Enter any throw ratio or venue distance"
                            lens.isFixed -> "Throw: ${UnitFormatter.formatLength(refWidthM * lens.minThrowRatio, uiState.unit, 1)} · Shift V±${lens.vShiftPercent.toInt()}% H±${lens.hShiftPercent.toInt()}%"
                            else -> "Throw: ${UnitFormatter.formatLengthCompact(refWidthM * lens.minThrowRatio, uiState.unit)}–${UnitFormatter.formatLengthCompact(refWidthM * lens.maxThrowRatio, uiState.unit)} · Shift V±${lens.vShiftPercent.toInt()}% H±${lens.hShiftPercent.toInt()}%"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLens(lens)
                                    showLensPicker = false
                                }
                                .testTag("picker_lens_${lens.id}"),
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(lens.model, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${lens.category} · ${lens.ratioRangeLabel}",
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = throwPreview,
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (lens.hasPhysicalSpecs) {
                                            "Weight ${UnitFormatter.formatWeight(lens.weightKg, uiState.unit, 1)} · Protrudes +${UnitFormatter.formatSmallLength(lens.protrusionMm, uiState.unit)}"
                                        } else {
                                            "Weight -- · Protrusion --"
                                        },
                                        style = TelemetryCaptionStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagramViewportSection(
    uiState: ThrowMapUiState,
    diagramHeight: androidx.compose.ui.unit.Dp,
    onDiagramTabChange: (DiagramTab) -> Unit,
    onSelectProjectorMarker: (Int?) -> Unit,
    onToggleBlendHatch: () -> Unit,
    onToggleCenterMarks: () -> Unit,
    onTogglePixelGrid: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SegmentedToggleRow(
            options = DiagramTab.entries,
            selected = uiState.activeDiagramTab,
            labelOf = { it.label },
            onSelect = onDiagramTabChange,
            testTagPrefix = "diagram_mode_tab",
        )
        ProjectionDiagramCanvas(
            activeTab = uiState.activeDiagramTab,
            config = uiState.config,
            result = uiState.result,
            unit = uiState.unit,
            selectedProjectorIndex = uiState.selectedProjectorIndex,
            showBlendHatch = uiState.showBlendHatch,
            showCenterMarks = uiState.showCenterMarks,
            showPixelGrid = uiState.showPixelGrid,
            onSelectProjector = onSelectProjectorMarker,
            height = diagramHeight,
        )
        AnimatedVisibility(visible = uiState.activeDiagramTab == DiagramTab.FRONT_BLEND) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.showBlendHatch,
                    onClick = onToggleBlendHatch,
                    label = { Text("Blend Zones") },
                    leadingIcon = { Icon(Icons.Default.Texture, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier.testTag("toggle_blend_hatch"),
                )
                FilterChip(
                    selected = uiState.showCenterMarks,
                    onClick = onToggleCenterMarks,
                    label = { Text("Rig Centers") },
                    leadingIcon = { Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("toggle_center_marks"),
                )
                FilterChip(
                    selected = uiState.showPixelGrid,
                    onClick = onTogglePixelGrid,
                    label = { Text("Test Grid") },
                    leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("toggle_pixel_grid"),
                )
            }
        }
    }
}

@Composable
private fun TelemetryGridSection(uiState: ThrowMapUiState) {
    val result = uiState.result
    val unit = uiState.unit
    val studioColors = LocalStudioColors.current
    val cs = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryMetricTile(
                label = "Throw Distance",
                value = UnitFormatter.formatLength(result.activeThrowMeters, unit, 2),
                subtitle = when {
                    uiState.config.isCustomThrowMode -> "${UnitFormatter.formatRatio(result.activeThrowRatio)} · Custom ratio"
                    uiState.config.selectedLens?.isFixed == true -> "${UnitFormatter.formatRatio(result.activeThrowRatio)} · Fixed lens"
                    else -> "${UnitFormatter.formatRatio(result.activeThrowRatio)} · ${UnitFormatter.formatLengthCompact(result.minThrowMeters, unit)}–${UnitFormatter.formatLengthCompact(result.maxThrowMeters, unit)}"
                },
                accentColor = if (result.isThrowWithinLensRange) cs.primary else cs.error,
                modifier = Modifier.weight(1f),
            )
            TelemetryMetricTile(
                label = if (result.hBlendSeams > 0) "H-Blend Zone" else "Single Image",
                value = if (result.hBlendSeams > 0) UnitFormatter.formatPercent(result.hBlendPercent) else "0.0%",
                subtitle = if (result.hBlendSeams > 0) {
                    "${result.hBlendPixels}px · ${UnitFormatter.formatLengthCompact(result.hBlendWidthMeters, unit)}"
                } else {
                    "${result.effResWidth}×${result.effResHeight}px"
                },
                accentColor = if (result.hBlendPercent < 0.0) cs.error else studioColors.blendAccent,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryMetricTile(
                label = "Canvas",
                value = "${result.compositeResWidth}×${result.compositeResHeight}",
                subtitle = String.format(Locale.US, "%.1f MP · %.2fmm pitch", result.totalMegapixels, result.pixelPitchMm),
                accentColor = cs.primary,
                modifier = Modifier.weight(1f),
            )
            val lumBasisTag = when {
                uiState.config.stackingMode == StackingMode.SINGLE -> ""
                uiState.config.doubleStackLumens -> " · 2× stacked"
                else -> " · 1× single"
            }
            TelemetryMetricTile(
                label = "Luminance",
                value = UnitFormatter.formatLuminancePrimary(result, unit),
                subtitle = String.format(Locale.US, "%.0f nits%s", result.luminanceNits, lumBasisTag),
                accentColor = when (result.brightnessGrade) {
                    BrightnessGrade.CRITICAL_LOW -> cs.error
                    BrightnessGrade.LOW -> studioColors.blendAccent
                    BrightnessGrade.IDEAL, BrightnessGrade.HIGH_OUTPUT -> studioColors.nominal
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AdvisoriesSection(uiState: ThrowMapUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.result.advisories.forEach { advisory ->
            AdvisoryBannerCard(advisory = advisory)
        }
    }
}

@Composable
private fun ScreenSurfaceSection(
    uiState: ThrowMapUiState,
    onScreenWidthChange: (Double) -> Unit,
    onScreenHeightChange: (Double) -> Unit,
    onScreenGainChange: (Double) -> Unit,
    onApplyScreenPreset: (ScreenPreset) -> Unit,
) {
    val cfg = uiState.config
    val res = uiState.result
    val unit = uiState.unit
    val cs = MaterialTheme.colorScheme

    StudioSectionCard(
            title = stringResource(R.string.section_screen_surface),
            icon = Icons.Default.AspectRatio,
            trailing = {
                Text(
                    text = String.format(Locale.US, "AR %.2f:1", res.screenAspectRatio),
                    style = TelemetryValueStyle,
                    color = cs.primary,
                )
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.allScreens.forEach { preset ->
                    val matched = kotlin.math.abs(preset.widthMeters - cfg.screenWidthMeters) < 0.02 &&
                        kotlin.math.abs(preset.heightMeters - cfg.screenHeightMeters) < 0.02
                    FilterChip(
                        selected = matched,
                        onClick = { onApplyScreenPreset(preset) },
                        label = { Text(preset.name) },
                        modifier = Modifier.testTag("screen_preset_chip_${preset.id}"),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DimensionNumberField(
                    label = "Width",
                    value = UnitFormatter.metersToDisplay(cfg.screenWidthMeters, unit),
                    suffix = unit.shortLabel,
                    onValueCommitted = onScreenWidthChange,
                    testTag = "screen_width_input",
                    modifier = Modifier.weight(1f),
                )
                DimensionNumberField(
                    label = "Height",
                    value = UnitFormatter.metersToDisplay(cfg.screenHeightMeters, unit),
                    suffix = unit.shortLabel,
                    onValueCommitted = onScreenHeightChange,
                    testTag = "screen_height_input",
                    modifier = Modifier.weight(1f),
                )
            }
            DimensionNumberField(
                label = "Screen Gain",
                value = cfg.screenGain,
                suffix = "",
                onValueCommitted = onScreenGainChange,
                testTag = "screen_gain_input",
                decimals = 2,
                trimTrailingZeros = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
}

@Composable
private fun ArrayBlendingSection(
    uiState: ThrowMapUiState,
    onColsChange: (Int) -> Unit,
    onRowsChange: (Int) -> Unit,
    onStackingModeChange: (StackingMode) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cfg = uiState.config
    val res = uiState.result
    val unit = uiState.unit
    val cs = MaterialTheme.colorScheme
    val studioColors = LocalStudioColors.current

    StudioSectionCard(
            title = stringResource(R.string.section_array_blending),
            icon = Icons.Default.Layers,
            trailing = {
                Text(
                    text = "${cfg.cols}×${cfg.rows} (${res.totalProjectors} units)",
                    style = TelemetryValueStyle,
                    color = studioColors.blendAccent,
                )
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactStepper(
                    label = "Columns (H)",
                    value = cfg.cols,
                    minValue = 1,
                    maxValue = 8,
                    onValueChange = onColsChange,
                    testTagPrefix = "cols_stepper",
                    modifier = Modifier.weight(1f),
                )
                CompactStepper(
                    label = "Rows (V)",
                    value = cfg.rows,
                    minValue = 1,
                    maxValue = 4,
                    onValueChange = onRowsChange,
                    testTagPrefix = "rows_stepper",
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedVisibility(visible = cfg.cols != res.recommendedCols) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Min for ${UnitFormatter.formatPercent(cfg.targetHOverlapPercent)} overlap: ${res.recommendedCols} cols",
                        style = TelemetryCaptionStyle,
                        color = cs.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onColsChange(res.recommendedCols) },
                        modifier = Modifier.testTag("reset_cols_to_min_button"),
                    ) {
                        Text("Use ${res.recommendedCols}")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "STACKING / CONVERGENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                SegmentedToggleRow(
                    options = StackingMode.entries,
                    selected = cfg.stackingMode,
                    labelOf = { it.label },
                    onSelect = onStackingModeChange,
                    testTagPrefix = "stacking_mode_toggle",
                )
                if (cfg.stackingMode != StackingMode.SINGLE) {
                    val lumenNote = if (cfg.doubleStackLumens) {
                        "2× doubled lumens"
                    } else {
                        "1× single-projector lumens only (redundancy; toggle 2× in Settings)"
                    }
                    Text(
                        text = if (cfg.stackingMode == StackingMode.DOUBLE_STACK) {
                            "2× vertical stack per zone · $lumenNote · Align via V-shift on same CL"
                        } else {
                            "2× side-by-side per zone · $lumenNote · Horizontal distances measure the average lens midpoint of each L+R pair"
                        },
                        style = TelemetryCaptionStyle,
                        color = cs.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Min Overlap & Overshoot (Settings)",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    val overshootSummary = if (cfg.horizontalOvershootEnabled) {
                        " · Max ${UnitFormatter.formatPercent(cfg.maxBlendPercent)} (${cfg.horizontalOvershootSide.shortLabel})"
                    } else {
                        " · Exact Width Fit"
                    }
                    Text(
                        text = "Min ${UnitFormatter.formatPercent(cfg.targetHOverlapPercent)}$overshootSummary",
                        style = TelemetryValueStyle,
                        color = studioColors.blendAccent,
                    )
                }
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_from_overlap_button"),
                ) {
                    Text("Settings")
                }
            }

            HorizontalDivider(color = cs.outlineVariant)
            SpecKeyValueRow(
                label = "Per-Projector Image",
                value = "${UnitFormatter.formatLengthCompact(res.projImageWidthMeters, unit)} × ${UnitFormatter.formatLengthCompact(res.projImageHeightMeters, unit)}",
            )
            if (res.hBlendSeams > 0) {
                SpecKeyValueRow(
                    label = "H-Blend (${res.hBlendSeams} seams)",
                    value = "${UnitFormatter.formatPercent(res.hBlendPercent)} · ${res.hBlendPixels}px · ${UnitFormatter.formatLength(res.hBlendWidthMeters, unit, 2)}",
                    valueColor = if (res.hBlendPercent < 0.0) cs.error else studioColors.blendAccent,
                )
            }
            if (res.vBlendSeams > 0) {
                SpecKeyValueRow(
                    label = "V-Blend (${res.vBlendSeams} seams)",
                    value = "${UnitFormatter.formatPercent(res.vBlendPercent)} · ${res.vBlendPixels}px · ${UnitFormatter.formatLength(res.vBlendHeightMeters, unit, 2)}",
                    valueColor = studioColors.blendAccent,
                )
            }
            if (res.horizontalOvershootMeters > 0.005) {
                val overshootDetail = when {
                    res.horizontalOvershootLeftMeters > 0.005 && res.horizontalOvershootRightMeters > 0.005 ->
                        "+${UnitFormatter.formatLength(res.horizontalOvershootMeters, unit, 2)} (${UnitFormatter.formatLengthCompact(res.horizontalOvershootLeftMeters, unit)}/side)"
                    res.horizontalOvershootLeftMeters > 0.005 ->
                        "+${UnitFormatter.formatLength(res.horizontalOvershootLeftMeters, unit, 2)} (Left)"
                    else ->
                        "+${UnitFormatter.formatLength(res.horizontalOvershootRightMeters, unit, 2)} (Right)"
                }
                SpecKeyValueRow(
                    label = "Horizontal Overshoot",
                    value = overshootDetail,
                    valueColor = cs.primary,
                )
            }
            val isSideConverge = cfg.stackingMode == StackingMode.SIDE_CONVERGE
            SpecKeyValueRow(
                label = if (isSideConverge) "Between Pair Centers (Avg Lens)" else "Distance Between Lenses",
                value = if (cfg.cols > 1 || cfg.rows > 1) {
                    buildString {
                        if (cfg.cols > 1) append("H ${UnitFormatter.formatLength(res.centerSpacingXMeters, unit, 2)}")
                        if (cfg.cols > 1 && cfg.rows > 1) append(" · ")
                        if (cfg.rows > 1) append("V ${UnitFormatter.formatLength(res.centerSpacingYMeters, unit, 2)}")
                    }
                } else {
                    if (isSideConverge) "Single pair" else "Single lens"
                },
            )
            val isAsymmetricEdges = kotlin.math.abs(res.leftOuterLensToEdgeMeters - res.rightOuterLensToEdgeMeters) > 0.01
            SpecKeyValueRow(
                label = if (isSideConverge) "Closest Pair Center to CL" else "Closest Lens to Center (CL)",
                value = when {
                    isAsymmetricEdges -> UnitFormatter.formatCenterOffset(res.closestLensToCenterSignedXMeters, unit, 2)
                    cfg.cols == 1 -> "${UnitFormatter.formatLength(0.0, unit, 2)} (On CL)"
                    cfg.cols % 2 == 0 -> "±${UnitFormatter.formatLength(res.closestLensToCenterXMeters, unit, 2)}"
                    else -> "CL + ±${UnitFormatter.formatLength(res.nearestOffCenterLensXMeters, unit, 2)}"
                },
                valueColor = studioColors.nominal,
            )
            SpecKeyValueRow(
                label = if (isSideConverge) "Outer Pair Center to Edge" else "Outer Lens to Screen Edge",
                value = if (isAsymmetricEdges) {
                    "Left ${UnitFormatter.formatLengthCompact(res.leftOuterLensToEdgeMeters, unit)} · Right ${UnitFormatter.formatLengthCompact(res.rightOuterLensToEdgeMeters, unit)}"
                } else {
                    UnitFormatter.formatLength(res.endToClosestLensXMeters, unit, 2)
                },
                valueColor = studioColors.blendAccent,
            )
            if (isSideConverge) {
                SpecKeyValueRow(
                    label = "Est. Pair Lens Spacing",
                    value = if (res.hasSideConvergeShiftEstimate) {
                        "${UnitFormatter.formatLength(res.sideConvergePairSpacingMeters, unit, 2)} (incl. cage gap)"
                    } else {
                        "--"
                    },
                )
                SpecKeyValueRow(
                    label = "Side-by-Side H-Shift (Est.)",
                    value = if (res.hasSideConvergeShiftEstimate) {
                        "±${UnitFormatter.formatLength(res.sideConvergeRequiredHShiftMeters, unit, 2)} (${String.format(Locale.US, "%.1f", res.sideConvergeRequiredHShiftPercent)}%) · ±${String.format(Locale.US, "%.0f", res.effectiveHShiftPercent)}% avail"
                    } else {
                        "--"
                    },
                    valueColor = when {
                        !res.hasSideConvergeShiftEstimate -> cs.onSurfaceVariant
                        !res.isSideConvergeHShiftWithinLens -> cs.error
                        res.effectiveHShiftPercent > 0.0 && res.sideConvergeRequiredHShiftPercent >= res.effectiveHShiftPercent * 0.85 -> studioColors.blendAccent
                        else -> studioColors.nominal
                    },
                )
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectorOpticsSection(
    uiState: ThrowMapUiState,
    onOpenProjectorPicker: () -> Unit,
    onOpenLensPicker: () -> Unit,
    onSetGenericResolution: (Int, Int) -> Unit,
    onSetGenericResWidth: (Int) -> Unit,
    onSetGenericResHeight: (Int) -> Unit,
    onSetGenericLumens: (Int) -> Unit,
    onOrientationChange: (ProjectorOrientation) -> Unit,
    onActiveThrowRatioChange: (Double) -> Unit,
    onCustomThrowModeChange: (ThrowInputMode) -> Unit,
    onCustomThrowRatioChange: (Double) -> Unit,
    onCustomThrowDistanceChange: (Double) -> Unit,
    onMountHeightChange: (Double) -> Unit,
) {
    val cfg = uiState.config
    val res = uiState.result
    val unit = uiState.unit
    val cs = MaterialTheme.colorScheme
    val studioColors = LocalStudioColors.current

    StudioSectionCard(
            title = stringResource(R.string.section_projector_optics),
            icon = Icons.Default.Videocam,
        ) {
            // Step 1: Projector selector (Custom vs Specific Model)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "PROJECTOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenProjectorPicker)
                        .testTag("open_projector_picker_button"),
                    shape = MaterialTheme.shapes.small,
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (cfg.projector.isGeneric) "Custom Projector" else cfg.projector.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (cfg.projector.isGeneric) {
                                    "${cfg.projector.resWidth}×${cfg.projector.resHeight} (${cfg.projector.nativeAspectLabel}) · ${UnitFormatter.formatLumens(cfg.projector.ansiLumens)}"
                                } else {
                                    "${cfg.projector.resWidth}×${cfg.projector.resHeight} (${cfg.projector.nativeAspectLabel}) · ${UnitFormatter.formatLumens(cfg.projector.ansiLumens)}"
                                },
                                style = TelemetryCaptionStyle,
                                color = cs.primary,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Choose projector model",
                            tint = cs.primary,
                        )
                    }
                }
            }

            if (cfg.projector.isGeneric) {
                var resolutionMenuExpanded by remember { mutableStateOf(false) }
                var customResExpanded by remember { mutableStateOf(false) }
                val matchedPreset = DefaultCatalog.resolutionOptions.firstOrNull {
                    it.width == cfg.projector.resWidth && it.height == cfg.projector.resHeight
                }
                val dropdownLabel = if (customResExpanded && matchedPreset == null) {
                    "Custom (${cfg.projector.resWidth} × ${cfg.projector.resHeight})"
                } else {
                    matchedPreset?.label ?: "${cfg.projector.resWidth} × ${cfg.projector.resHeight}"
                }

                ExposedDropdownMenuBox(
                    expanded = resolutionMenuExpanded,
                    onExpandedChange = { resolutionMenuExpanded = !resolutionMenuExpanded },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = dropdownLabel,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Resolution", style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = resolutionMenuExpanded) },
                        textStyle = TelemetryValueStyle.copy(color = cs.onSurface),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = cs.outline,
                            focusedContainerColor = cs.surfaceContainer,
                            unfocusedContainerColor = cs.surfaceContainer,
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("custom_resolution_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = resolutionMenuExpanded,
                        onDismissRequest = { resolutionMenuExpanded = false },
                        containerColor = cs.surfaceContainerHigh,
                    ) {
                        DefaultCatalog.resolutionOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        style = TelemetryValueStyle,
                                        color = if (matchedPreset == option) cs.primary else cs.onSurface,
                                    )
                                },
                                onClick = {
                                    customResExpanded = false
                                    onSetGenericResolution(option.width, option.height)
                                    resolutionMenuExpanded = false
                                },
                                modifier = Modifier.testTag("resolution_option_${option.width}x${option.height}"),
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Custom...",
                                    style = TelemetryValueStyle,
                                    color = if (customResExpanded) cs.primary else cs.onSurfaceVariant,
                                )
                            },
                            onClick = {
                                customResExpanded = true
                                resolutionMenuExpanded = false
                            },
                            modifier = Modifier.testTag("resolution_option_custom"),
                        )
                    }
                }

                AnimatedVisibility(visible = customResExpanded || matchedPreset == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IntegerNumberField(
                            label = "Res Width",
                            value = cfg.projector.resWidth,
                            suffix = "px",
                            onValueCommitted = onSetGenericResWidth,
                            testTag = "custom_proj_res_width_input",
                            modifier = Modifier.weight(1f),
                        )
                        IntegerNumberField(
                            label = "Res Height",
                            value = cfg.projector.resHeight,
                            suffix = "px",
                            onValueCommitted = onSetGenericResHeight,
                            testTag = "custom_proj_res_height_input",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                IntegerNumberField(
                    label = "Projector Brightness",
                    value = cfg.projector.ansiLumens,
                    suffix = "lm",
                    onValueCommitted = onSetGenericLumens,
                    testTag = "custom_proj_lumens_input",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // Step 2: Lens selector for the chosen specific projector
                val activeLens = cfg.selectedLens
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "LENS",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLensPicker)
                            .testTag("open_lens_picker_button"),
                        shape = MaterialTheme.shapes.small,
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, studioColors.blendAccent.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeLens?.model ?: "Select Lens",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (activeLens != null) {
                                        "${activeLens.category} · ${activeLens.ratioRangeLabel}"
                                    } else {
                                        "Tap to select compatible lens"
                                    },
                                    style = TelemetryCaptionStyle,
                                    color = studioColors.blendAccent,
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Choose compatible lens",
                                tint = studioColors.blendAccent,
                            )
                        }
                    }
                }

                // Operating Resolution selector appropriate for this specific projector
                val projectorResOptions = remember(cfg.projector.id, cfg.projector.nativeResWidth, cfg.projector.nativeResHeight) {
                    DefaultCatalog.resolutionOptionsFor(cfg.projector)
                }
                var specificResMenuExpanded by remember(cfg.projector.id) { mutableStateOf(false) }
                val matchedSpecificRes = projectorResOptions.firstOrNull {
                    it.width == cfg.projector.resWidth && it.height == cfg.projector.resHeight
                }
                val specificResLabel = matchedSpecificRes?.label
                    ?: "${cfg.projector.resWidth} × ${cfg.projector.resHeight} (${cfg.projector.nativeAspectLabel})"

                ExposedDropdownMenuBox(
                    expanded = specificResMenuExpanded,
                    onExpandedChange = {
                        if (projectorResOptions.size > 1) {
                            specificResMenuExpanded = !specificResMenuExpanded
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = specificResLabel,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Resolution", style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = {
                            if (projectorResOptions.size > 1) {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = specificResMenuExpanded)
                            }
                        },
                        textStyle = TelemetryValueStyle.copy(color = cs.onSurface),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = cs.outline,
                            focusedContainerColor = cs.surfaceContainer,
                            unfocusedContainerColor = cs.surfaceContainer,
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("projector_resolution_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = specificResMenuExpanded,
                        onDismissRequest = { specificResMenuExpanded = false },
                        containerColor = cs.surfaceContainerHigh,
                    ) {
                        projectorResOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        style = TelemetryValueStyle,
                                        color = if (matchedSpecificRes == option) cs.primary else cs.onSurface,
                                    )
                                },
                                onClick = {
                                    onSetGenericResolution(option.width, option.height)
                                    specificResMenuExpanded = false
                                },
                                modifier = Modifier.testTag("projector_res_option_${option.width}x${option.height}"),
                            )
                        }
                    }
                }
            }

            SegmentedToggleRow(
                options = ProjectorOrientation.entries,
                selected = cfg.orientation,
                labelOf = { it.label },
                onSelect = onOrientationChange,
                testTagPrefix = "orientation_toggle",
            )

            val selectedLens = cfg.selectedLens
            if (cfg.isCustomThrowMode) {
                // Direct custom throw ratio / throw distance input
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SegmentedToggleRow(
                        options = ThrowInputMode.entries,
                        selected = cfg.customThrowInputMode,
                        labelOf = { it.label },
                        onSelect = onCustomThrowModeChange,
                        testTagPrefix = "custom_throw_mode",
                    )
                    if (cfg.customThrowInputMode == ThrowInputMode.RATIO) {
                        DimensionNumberField(
                            label = "Throw Ratio",
                            value = cfg.customThrowRatio,
                            suffix = ":1",
                            onValueCommitted = onCustomThrowRatioChange,
                            testTag = "custom_throw_ratio_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        DimensionNumberField(
                            label = "Throw Distance",
                            value = UnitFormatter.metersToDisplay(cfg.customThrowDistanceMeters, unit),
                            suffix = unit.shortLabel,
                            onValueCommitted = onCustomThrowDistanceChange,
                            testTag = "custom_throw_distance_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else if (selectedLens != null) {
                // Specific Lens chosen (Fixed or Zoom)
                if (selectedLens.isFixed) {
                    SpecKeyValueRow(
                        label = "Fixed Lens Throw",
                        value = "${UnitFormatter.formatRatio(res.activeThrowRatio)} · ${UnitFormatter.formatLength(res.activeThrowMeters, unit, 2)}",
                        valueColor = cs.primary,
                    )
                } else {
                    val minTr = selectedLens.minThrowRatio.toFloat()
                    val maxTr = selectedLens.maxThrowRatio.toFloat().coerceAtLeast(minTr + 0.01f)
                    val clampedRatio = cfg.activeThrowRatio.toFloat().coerceIn(minTr, maxTr)
                    val span = (maxTr - minTr).coerceAtLeast(0.01f)
                    val normalizedPos = (clampedRatio - minTr) / span
                    val isNearLimit = selectedLens.isNearThrowLimit(clampedRatio.toDouble())
                    val sliderTint = if (isNearLimit) cs.error else cs.primary
                    val limitHint = when {
                        normalizedPos <= 0.15f -> "Near wide limit (within 15% of end)"
                        normalizedPos >= 0.85f -> "Near tele limit (within 15% of end)"
                        else -> "Range ${UnitFormatter.formatRatio(selectedLens.minThrowRatio)} – ${UnitFormatter.formatRatio(selectedLens.maxThrowRatio)}"
                    }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Lens Zoom Throw Ratio",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isNearLimit) cs.error else cs.onSurfaceVariant,
                            )
                            Text(
                                text = "${UnitFormatter.formatRatio(res.activeThrowRatio)} (${UnitFormatter.formatLength(res.activeThrowMeters, unit, 2)})",
                                style = TelemetryValueStyle,
                                color = sliderTint,
                            )
                        }
                        Slider(
                            value = clampedRatio,
                            onValueChange = { onActiveThrowRatioChange(it.toDouble()) },
                            valueRange = minTr..maxTr,
                            colors = SliderDefaults.colors(
                                thumbColor = sliderTint,
                                activeTrackColor = sliderTint,
                                inactiveTrackColor = if (isNearLimit) cs.error.copy(alpha = 0.28f) else cs.surfaceContainerHighest,
                            ),
                            modifier = Modifier.testTag("throw_ratio_slider"),
                        )
                        Text(
                            text = limitHint,
                            style = TelemetryCaptionStyle,
                            color = if (isNearLimit) cs.error else cs.onSurfaceVariant,
                            modifier = Modifier.testTag("throw_ratio_limit_hint"),
                        )
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant)
            if (!cfg.isCustomThrowMode && selectedLens != null && !selectedLens.isFixed) {
                SpecKeyValueRow(
                    label = "Lens Throw Range",
                    value = "${UnitFormatter.formatLength(res.minThrowMeters, unit, 2)} – ${UnitFormatter.formatLength(res.maxThrowMeters, unit, 2)}",
                )
            }
            SpecKeyValueRow(
                label = "Field of View (H × V)",
                value = String.format(Locale.US, "%.1f° × %.1f°", res.hFovDegrees, res.vFovDegrees),
            )
            SpecKeyValueRow(
                label = "Optical Lens Shift (V / H)",
                value = "±${UnitFormatter.formatLengthCompact(res.vShiftTravelMeters, unit)} / ±${UnitFormatter.formatLengthCompact(res.hShiftTravelMeters, unit)}",
                valueColor = studioColors.nominal,
            )
        }
}

@Composable
private fun PhysicalRiggingPowerSection(
    uiState: ThrowMapUiState,
) {
    val cfg = uiState.config
    val res = uiState.result
    val unit = uiState.unit
    val cs = MaterialTheme.colorScheme
    val studioColors = LocalStudioColors.current

    StudioSectionCard(
            title = "Physical, Rigging & Power Specs",
            icon = Icons.Default.Bolt,
            trailing = {
                Text(
                    text = if (res.hasCompleteRiggedWeight) {
                        "${UnitFormatter.formatWeight(res.singleUnitRiggedWeightKg, unit, 0)}/ea"
                    } else {
                        "--"
                    },
                    style = TelemetryValueStyle,
                    color = cs.primary,
                )
            },
        ) {
            Text(
                text = "WEIGHTS (PROJECTOR · LENS · CAGE)",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
            SpecKeyValueRow(
                label = "Projector Body Weight",
                value = if (res.hasProjectorSpecs) UnitFormatter.formatWeight(res.projectorWeightKg, unit, 1) else "--",
            )
            SpecKeyValueRow(
                label = "Lens Weight",
                value = if (res.hasLensSpecs) UnitFormatter.formatWeight(res.lensWeightKg, unit, 1) else "--",
            )
            SpecKeyValueRow(
                label = "Est. Projector Cage Weight",
                value = if (res.hasProjectorSpecs) UnitFormatter.formatWeight(res.estimatedCageWeightKg, unit, 1) else "--",
            )
            SpecKeyValueRow(
                label = "Rigged Weight / Unit",
                value = if (res.hasCompleteRiggedWeight) UnitFormatter.formatWeight(res.singleUnitRiggedWeightKg, unit, 1) else "--",
                valueColor = cs.primary,
            )
            if (cfg.stackingMode != StackingMode.SINGLE) {
                SpecKeyValueRow(
                    label = "Per-Zone Load (${cfg.stackingMode.shortLabel})",
                    value = if (res.hasCompleteRiggedWeight) UnitFormatter.formatWeight(res.perZoneRiggedWeightKg, unit, 1) else "--",
                    valueColor = studioColors.blendAccent,
                )
            }
            SpecKeyValueRow(
                label = "Total Array Weight (${res.totalProjectors} units)",
                value = if (res.hasCompleteRiggedWeight) UnitFormatter.formatWeight(res.totalArrayRiggedWeightKg, unit, 1) else "--",
                valueColor = studioColors.blendAccent,
            )

            HorizontalDivider(color = cs.outlineVariant)
            Text(
                text = "CHASSIS DIMENSIONS & LENS CLEARANCE",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
            SpecKeyValueRow(
                label = "Projector Body (W × H × D)",
                value = if (res.hasProjectorSpecs) {
                    UnitFormatter.formatChassisDimensions(
                        res.projectorWidthMm,
                        res.projectorHeightMm,
                        res.projectorDepthMm,
                        unit,
                    )
                } else {
                    "--"
                },
            )
            SpecKeyValueRow(
                label = "Lens Protrusion (from front)",
                value = if (res.hasLensSpecs) "+${UnitFormatter.formatSmallLength(res.lensProtrusionMm, unit)}" else "--",
                valueColor = cs.primary,
            )
            SpecKeyValueRow(
                label = "Total Depth (Body + Lens)",
                value = if (res.hasTotalDepthWithLens) UnitFormatter.formatSmallLength(res.totalDepthWithLensMm, unit) else "--",
            )

            HorizontalDivider(color = cs.outlineVariant)
            Text(
                text = "ELECTRICAL POWER REQUIREMENTS",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
            SpecKeyValueRow(
                label = "Power / Projector (Max)",
                value = if (res.hasPowerSpecs) {
                    "${UnitFormatter.formatWatts(res.singleUnitPowerWatts)} (${UnitFormatter.formatAmps(res.singleUnitAmps208V)} @ 208V)"
                } else {
                    "--"
                },
            )
            SpecKeyValueRow(
                label = "Supply Voltage",
                value = if (res.hasPowerSpecs) cfg.projector.powerVoltageSpec else "--",
            )
            if (cfg.stackingMode != StackingMode.SINGLE) {
                SpecKeyValueRow(
                    label = "Per-Zone Power (${cfg.stackingMode.shortLabel})",
                    value = if (res.hasPowerSpecs) UnitFormatter.formatPowerWithKw(res.perZonePowerWatts) else "--",
                )
            }
            SpecKeyValueRow(
                label = "Total Array Power (${res.totalProjectors} units)",
                value = if (res.hasPowerSpecs) {
                    "${UnitFormatter.formatPowerWithKw(res.totalArrayPowerWatts)} · ${UnitFormatter.formatAmps(res.totalArrayAmps208V)}"
                } else {
                    "--"
                },
                valueColor = studioColors.nominal,
            )
            SpecKeyValueRow(
                label = "Est. Heat Load",
                value = if (res.hasPowerSpecs) UnitFormatter.formatBtuPerHour(res.totalThermalBtuPerHour) else "--",
            )
        }
}

@Composable
private fun BrightnessPhotometricsSection(
    uiState: ThrowMapUiState,
) {
    val cfg = uiState.config
    val res = uiState.result
    val cs = MaterialTheme.colorScheme
    val studioColors = LocalStudioColors.current

    StudioSectionCard(
            title = "Brightness & Photometrics",
            icon = Icons.Default.LightMode,
            trailing = {
                val lumColor = when (res.brightnessGrade) {
                    BrightnessGrade.CRITICAL_LOW -> cs.error
                    BrightnessGrade.LOW -> studioColors.blendAccent
                    BrightnessGrade.IDEAL, BrightnessGrade.HIGH_OUTPUT -> studioColors.nominal
                }
                Text(
                    text = res.brightnessGrade.label.substringBefore(" ("),
                    style = TelemetryValueStyle,
                    color = lumColor,
                )
            },
        ) {
            SpecKeyValueRow(
                "Foot-Lamberts (fL)",
                String.format(Locale.US, "%.1f fL", res.luminanceFootLamberts),
                when (res.brightnessGrade) {
                    BrightnessGrade.CRITICAL_LOW -> cs.error
                    BrightnessGrade.LOW -> studioColors.blendAccent
                    BrightnessGrade.IDEAL, BrightnessGrade.HIGH_OUTPUT -> studioColors.nominal
                },
            )
            SpecKeyValueRow("Luminance (SI Nits)", String.format(Locale.US, "%.0f cd/m²", res.luminanceNits))
            SpecKeyValueRow("Surface Illuminance", String.format(Locale.US, "%.0f lux", res.illuminanceLux))
            if (cfg.stackingMode != StackingMode.SINGLE) {
                if (cfg.doubleStackLumens) {
                    SpecKeyValueRow(
                        label = "Per-Zone Converged (2×)",
                        value = "${UnitFormatter.formatLumens(cfg.projector.ansiLumens * cfg.stackingMode.projectorsPerZone)} (${cfg.stackingMode.shortLabel})",
                        valueColor = studioColors.nominal,
                    )
                } else {
                    SpecKeyValueRow(
                        label = "Luminance Basis",
                        value = "${UnitFormatter.formatLumens(cfg.projector.ansiLumens)} (1× single projector only)",
                        valueColor = cs.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = if (cfg.stackingMode != StackingMode.SINGLE && !cfg.doubleStackLumens) {
                    "Venue Classification: ${res.brightnessGrade.label} — ${res.brightnessGrade.detail} (calculated at 1× single-projector lumens for redundancy)."
                } else {
                    "Venue Classification: ${res.brightnessGrade.label} — ${res.brightnessGrade.detail}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
}

@Composable
private fun QuickExportPdfCard(
    onOpenReportTab: () -> Unit,
    onSharePdf: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_export_pdf_card"),
        shape = MaterialTheme.shapes.medium,
        color = cs.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, cs.primary),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = cs.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Engineering PDF Spec",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = "2-page vector spec with blend maps, throw cones & rigging schedule",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onOpenReportTab,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_preview_pdf_button"),
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onSharePdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_share_pdf_contacts_button"),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Specs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun RiggingScheduleSection(
    uiState: ThrowMapUiState,
    onSelectProjectorMarker: (Int?) -> Unit,
) {
    val result = uiState.result
    val unit = uiState.unit
    val cs = MaterialTheme.colorScheme
    val studioColors = LocalStudioColors.current

    val isSideConverge = uiState.config.stackingMode == StackingMode.SIDE_CONVERGE

    StudioSectionCard(
        title = stringResource(R.string.section_rigging_schedule),
        icon = Icons.Default.LocationOn,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.Straighten, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Text(
                    text = if (isSideConverge) "Avg Pair Centers" else "Lens Positions",
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
            }
        },
    ) {
        val isAsymmetricEdges = kotlin.math.abs(result.leftOuterLensToEdgeMeters - result.rightOuterLensToEdgeMeters) > 0.01
        if (isSideConverge) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("side_converge_avg_lens_note"),
                shape = MaterialTheme.shapes.small,
                color = cs.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "Side-by-Side Convergence: All horizontal distances (CL, screen edges, and spacing) measure the average lens position (midpoint) between each converged L+R pair.",
                    style = TelemetryCaptionStyle,
                    color = cs.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        // Key Lens Spacing & Rigging Load Summary Grid (3 key distances + zone load)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TelemetryMetricTile(
                    label = if (isSideConverge) "Between Pair CLs" else "Between Lenses",
                    value = if (uiState.config.cols > 1) {
                        UnitFormatter.formatLength(result.centerSpacingXMeters, unit, 2)
                    } else {
                        if (isSideConverge) "Single pair" else "Single"
                    },
                    subtitle = if (uiState.config.rows > 1) {
                        "V-Δ ${UnitFormatter.formatLength(result.centerSpacingYMeters, unit, 2)}"
                    } else {
                        if (isSideConverge) "Avg pair-to-pair (H)" else "Center-to-center (H)"
                    },
                    accentColor = cs.primary,
                    modifier = Modifier.weight(1f).testTag("metric_between_lenses"),
                )
                TelemetryMetricTile(
                    label = if (isSideConverge) "Closest Pair to CL" else "Closest Lens to CL",
                    value = when {
                        isAsymmetricEdges -> UnitFormatter.formatCenterOffset(result.closestLensToCenterSignedXMeters, unit, 2)
                        uiState.config.cols == 1 -> UnitFormatter.formatLength(0.0, unit, 2)
                        uiState.config.cols % 2 == 0 -> "±${UnitFormatter.formatLength(result.closestLensToCenterXMeters, unit, 2)}"
                        else -> "CL (0)"
                    },
                    subtitle = when {
                        isAsymmetricEdges -> "Shifted (${uiState.config.horizontalOvershootSide.shortLabel})"
                        uiState.config.cols == 1 -> if (isSideConverge) "Pair avg centered on CL" else "Centered on CL"
                        uiState.config.cols % 2 == 0 -> if (isSideConverge) "2 inner pair avgs from CL" else "2 inner lenses from CL"
                        else -> "Next ±${UnitFormatter.formatLength(result.nearestOffCenterLensXMeters, unit, 2)}"
                    },
                    accentColor = studioColors.nominal,
                    modifier = Modifier.weight(1f).testTag("metric_closest_lens_to_center"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TelemetryMetricTile(
                    label = if (isSideConverge) "Outer Pair to Edge" else "Outer Lens to Edge",
                    value = if (isAsymmetricEdges) {
                        "L ${UnitFormatter.formatLengthCompact(result.leftOuterLensToEdgeMeters, unit)} / R ${UnitFormatter.formatLengthCompact(result.rightOuterLensToEdgeMeters, unit)}"
                    } else {
                        UnitFormatter.formatLength(result.endToClosestLensXMeters, unit, 2)
                    },
                    subtitle = if (result.horizontalOvershootMeters > 0.005) {
                        "Overshoot +${UnitFormatter.formatLengthCompact(result.horizontalOvershootMeters, unit)} (${uiState.config.horizontalOvershootSide.shortLabel})"
                    } else {
                        if (isSideConverge) "Edge to outer pair avg lens" else "Screen edge to outer lens"
                    },
                    accentColor = studioColors.blendAccent,
                    modifier = Modifier.weight(1f).testTag("metric_end_to_closest_lens"),
                )
                val totalWeightText = if (result.hasCompleteRiggedWeight) {
                    "Total ${UnitFormatter.formatWeightCompact(result.totalArrayRiggedWeightKg, unit)}"
                } else {
                    "Total --"
                }
                val totalPowerText = if (result.hasPowerSpecs) {
                    UnitFormatter.formatPowerWithKw(result.totalArrayPowerWatts)
                } else {
                    "--"
                }
                TelemetryMetricTile(
                    label = if (uiState.config.stackingMode == StackingMode.SINGLE) "Rigged Point Load" else "Zone Load (${uiState.config.stackingMode.shortLabel})",
                    value = if (result.hasCompleteRiggedWeight) {
                        UnitFormatter.formatWeight(result.perZoneRiggedWeightKg, unit, 1)
                    } else {
                        "--"
                    },
                    subtitle = "$totalWeightText · $totalPowerText",
                    accentColor = cs.primary,
                    modifier = Modifier.weight(1f).testTag("metric_rigged_point_load"),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            result.rigPoints.forEach { rig ->
                val isSelected = uiState.selectedProjectorIndex == rig.index
                val chColor = ProjectorChannelColors[(rig.index - 1) % ProjectorChannelColors.size]
                val edges = buildString {
                    if (rig.blendLeft) append("L ")
                    if (rig.blendRight) append("R ")
                    if (rig.blendTop) append("T ")
                    if (rig.blendBottom) append("B ")
                }.trim().ifEmpty { "None" }
                val isOuter = rig.col == 0 || rig.col == uiState.config.cols - 1
                val spacingSnippet = if (uiState.config.cols > 1) {
                    " · Δ ${UnitFormatter.formatLengthCompact(result.centerSpacingXMeters, unit)}"
                } else {
                    ""
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectProjectorMarker(if (isSelected) null else rig.index)
                        }
                        .testTag("rig_row_${rig.label}"),
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) chColor.copy(alpha = 0.16f) else cs.surfaceContainer,
                    border = BorderStroke(1.dp, if (isSelected) chColor else cs.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 38.dp)
                                    .background(chColor, MaterialTheme.shapes.extraSmall)
                            )
                            Column {
                                val rigTitle = when (uiState.config.stackingMode) {
                                    StackingMode.SINGLE -> "${rig.label} (${rig.gridCode})"
                                    StackingMode.DOUBLE_STACK -> "${rig.label}A / ${rig.label}B (${rig.gridCode} · 2× Stack)"
                                    StackingMode.SIDE_CONVERGE -> "${rig.label}L / ${rig.label}R (${rig.gridCode} · 2× Side)"
                                }
                                Text(rigTitle, style = TelemetryValueStyle, color = chColor)
                                Text(
                                    text = "${if (isOuter) "Outer Edge" else "Edge"}: ${UnitFormatter.formatLength(rig.distanceFromNearestEndMeters, unit, 2)}$spacingSnippet",
                                    style = TelemetryCaptionStyle,
                                    color = cs.onSurfaceVariant,
                                )
                                val rowLoadText = if (result.hasCompleteRiggedWeight) {
                                    UnitFormatter.formatWeight(result.perZoneRiggedWeightKg, unit, 1)
                                } else {
                                    "--"
                                }
                                val rowPowerText = if (result.hasPowerSpecs) {
                                    UnitFormatter.formatWatts(result.perZonePowerWatts)
                                } else {
                                    "--"
                                }
                                Text(
                                    text = "Load: $rowLoadText · $rowPowerText · Blends: $edges",
                                    style = TelemetryCaptionStyle,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = UnitFormatter.formatCenterOffset(rig.offsetFromCenterXMeters, unit, 2),
                                style = TelemetryValueStyle,
                                color = cs.onSurface,
                            )
                            Text(
                                text = if (isSideConverge) "Pair Avg from CL" else "From Center (CL)",
                                style = TelemetryCaptionStyle,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
