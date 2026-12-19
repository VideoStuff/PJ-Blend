package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.MeasurementUnit
import com.example.domain.ProjectorSpec
import com.example.domain.SavedProjectSetup
import com.example.domain.ScreenPreset
import com.example.domain.UnitFormatter
import com.example.ui.components.SegmentedToggleRow
import com.example.ui.theme.TelemetryCaptionStyle
import com.example.ui.theme.TelemetryValueStyle
import com.example.ui.viewmodel.ThrowMapUiState

private enum class PresetSection(val label: String) {
    PROJECTORS("Projectors"),
    SCREENS("Screens"),
    SETUPS("Saved Setups"),
}

@Composable
fun PresetsScreen(
    uiState: ThrowMapUiState,
    onSelectProjector: (ProjectorSpec) -> Unit,
    onCreateProjector: (String, String, Int, Int, Int, Double, Double, Double, Double) -> Unit,
    onDeleteProjector: (String) -> Unit,
    onApplyScreen: (ScreenPreset) -> Unit,
    onCreateScreen: (String, Double, Double, Double) -> Unit,
    onDeleteScreen: (String) -> Unit,
    onLoadSetup: (SavedProjectSetup) -> Unit,
    onDeleteSetup: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSection by remember { mutableStateOf(PresetSection.PROJECTORS) }
    var showAddProjectorDialog by remember { mutableStateOf(false) }
    var showAddScreenDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            SegmentedToggleRow(
                options = PresetSection.entries,
                selected = activeSection,
                labelOf = { it.label },
                onSelect = { activeSection = it },
                testTagPrefix = "presets_section_tab",
            )
            Spacer(Modifier.height(12.dp))

            when (activeSection) {
                PresetSection.PROJECTORS -> {
                    var selectedBrand by remember { mutableStateOf("All") }
                    val brandFilters = remember(uiState.allProjectors) {
                        buildList {
                            add("All")
                            if (uiState.allProjectors.any { it.brand == "Panasonic" }) add("Panasonic")
                            if (uiState.allProjectors.any { it.brand == "Barco" }) add("Barco")
                            if (uiState.allProjectors.any { it.brand == "Christie" }) add("Christie")
                            if (uiState.allProjectors.any { it.brand == "Epson" }) add("Epson")
                            if (uiState.allProjectors.any { !it.isBuiltIn }) add("Custom")
                        }
                    }
                    val filteredProjectors = remember(uiState.allProjectors, selectedBrand) {
                        when (selectedBrand) {
                            "Panasonic" -> uiState.allProjectors.filter { it.brand == "Panasonic" }
                            "Barco" -> uiState.allProjectors.filter { it.brand == "Barco" }
                            "Christie" -> uiState.allProjectors.filter { it.brand == "Christie" }
                            "Epson" -> uiState.allProjectors.filter { it.brand == "Epson" }
                            "Custom" -> uiState.allProjectors.filter { !it.isBuiltIn }
                            else -> uiState.allProjectors
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${filteredProjectors.size} Projector Profiles",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FilledTonalButton(
                            onClick = { showAddProjectorDialog = true },
                            modifier = Modifier.testTag("add_custom_projector_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Custom Projector")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        brandFilters.forEach { brand ->
                            FilterChip(
                                selected = selectedBrand == brand,
                                onClick = { selectedBrand = brand },
                                label = { Text(brand) },
                                modifier = Modifier.testTag("presets_brand_filter_${brand.lowercase()}"),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filteredProjectors, key = { it.id }) { spec ->
                            ProjectorPresetCard(
                                spec = spec,
                                unit = uiState.unit,
                                isSelected = uiState.config.projector.id == spec.id,
                                onSelect = { onSelectProjector(spec) },
                                onDelete = if (!spec.isBuiltIn) ({ onDeleteProjector(spec.id) }) else null,
                            )
                        }
                    }
                }

                PresetSection.SCREENS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${uiState.allScreens.size} Screen Presets",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FilledTonalButton(
                            onClick = { showAddScreenDialog = true },
                            modifier = Modifier.testTag("add_custom_screen_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Custom Screen")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(uiState.allScreens, key = { it.id }) { preset ->
                            ScreenPresetCard(
                                preset = preset,
                                unit = uiState.unit,
                                onApply = { onApplyScreen(preset) },
                                onDelete = if (!preset.isBuiltIn) ({ onDeleteScreen(preset.id) }) else null,
                            )
                        }
                    }
                }

                PresetSection.SETUPS -> {
                    if (uiState.savedSetups.isEmpty()) {
                        EmptySavedSetupsState()
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(uiState.savedSetups, key = { it.id }) { setup ->
                                SavedSetupCard(
                                    setup = setup,
                                    unit = uiState.unit,
                                    onLoad = { onLoadSetup(setup) },
                                    onDelete = { onDeleteSetup(setup.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddProjectorDialog) {
        AddCustomProjectorDialog(
            onDismiss = { showAddProjectorDialog = false },
            onConfirm = { name, cat, resW, resH, lm, minTr, maxTr, vShift, hShift ->
                onCreateProjector(name, cat, resW, resH, lm, minTr, maxTr, vShift, hShift)
                showAddProjectorDialog = false
            },
        )
    }

    if (showAddScreenDialog) {
        AddCustomScreenDialog(
            unit = uiState.unit,
            onDismiss = { showAddScreenDialog = false },
            onConfirm = { name, wDisp, hDisp, gain ->
                onCreateScreen(name, wDisp, hDisp, gain)
                showAddScreenDialog = false
            },
        )
    }
}

@Composable
private fun ProjectorPresetCard(
    spec: ProjectorSpec,
    unit: MeasurementUnit,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("projector_card_${spec.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) cs.primaryContainer.copy(alpha = 0.4f) else cs.surface,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) cs.primary else cs.outline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) cs.primary else cs.surfaceContainerHigh,
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.Check else Icons.Default.Videocam,
                    contentDescription = null,
                    tint = if (isSelected) cs.onPrimary else cs.primary,
                    modifier = Modifier.padding(10.dp).size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TagPill(
                        text = if (spec.isBuiltIn) "DEFAULT" else "CUSTOM",
                        isAccent = !spec.isBuiltIn,
                    )
                }
                Text(
                    text = "${spec.resWidth}×${spec.resHeight} (${spec.nativeAspectLabel}) · ${UnitFormatter.formatLumens(spec.ansiLumens)}",
                    style = TelemetryValueStyle,
                    color = cs.primary,
                )
                val lensSummary = if (spec.compatibleLenses.size > 1) {
                    val minAll = spec.compatibleLenses.minOf { it.minThrowRatio }
                    val maxAll = spec.compatibleLenses.maxOf { it.maxThrowRatio }
                    "${spec.compatibleLenses.size} Compatible Lenses · ${UnitFormatter.formatRatio(minAll)}–${UnitFormatter.formatRatio(maxAll)}"
                } else {
                    "Lens ${UnitFormatter.formatRatio(spec.minThrowRatio)}–${UnitFormatter.formatRatio(spec.maxThrowRatio)} · Shift V±${spec.vShiftPercent.toInt()}% H±${spec.hShiftPercent.toInt()}%"
                }
                Text(
                    text = lensSummary,
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = if (spec.hasPhysicalSpecs) {
                        "${UnitFormatter.formatWeight(spec.weightKg, unit, 0)} (+${UnitFormatter.formatWeight(spec.estimatedCageWeightKg, unit, 0)} cage) · ${UnitFormatter.formatChassisDimensions(spec.widthMm, spec.heightMm, spec.depthMm, unit)}"
                    } else {
                        "Weight -- · Body --"
                    },
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = if (spec.hasPowerSpecs) {
                        "Power: ${UnitFormatter.formatWatts(spec.maxPowerWatts)} (${UnitFormatter.formatAmps(spec.ratedAmps208V)} @ 208V) · ${spec.powerVoltageSpec}"
                    } else {
                        "Power: --"
                    },
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete custom projector ${spec.name}",
                        tint = cs.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenPresetCard(
    preset: ScreenPreset,
    unit: MeasurementUnit,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    val aspect = preset.widthMeters / preset.heightMeters
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onApply)
            .testTag("screen_card_${preset.id}"),
        shape = MaterialTheme.shapes.medium,
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.small, color = cs.surfaceContainerHigh) {
                Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.padding(10.dp).size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(preset.name, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                    TagPill(text = if (preset.isBuiltIn) "DEFAULT" else "CUSTOM", isAccent = !preset.isBuiltIn)
                }
                Text(
                    text = "${UnitFormatter.formatLength(preset.widthMeters, unit, 1)} × ${UnitFormatter.formatLength(preset.heightMeters, unit, 1)}",
                    style = TelemetryValueStyle,
                    color = cs.primary,
                )
                Text(
                    text = String.format(java.util.Locale.US, "Aspect %.2f:1 · Gain %.2f", aspect, preset.screenGain),
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete custom screen ${preset.name}",
                        tint = cs.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedSetupCard(
    setup: SavedProjectSetup,
    unit: MeasurementUnit,
    onLoad: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLoad)
            .testTag("saved_setup_${setup.id}"),
        shape = MaterialTheme.shapes.medium,
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(setup.name, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                if (setup.venue.isNotBlank()) {
                    Text(setup.venue, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Text(
                    text = "${UnitFormatter.formatLengthCompact(setup.screenWidthMeters, unit)} × ${UnitFormatter.formatLengthCompact(setup.screenHeightMeters, unit)} · ${setup.cols}×${setup.rows} · ${setup.projectorName}",
                    style = TelemetryCaptionStyle,
                    color = cs.primary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete saved setup ${setup.name}",
                    tint = cs.error,
                )
            }
        }
    }
}

@Composable
private fun EmptySavedSetupsState() {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        shape = MaterialTheme.shapes.medium,
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.BookmarkBorder,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(36.dp),
            )
            Text("No Saved Show Setups", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            Text(
                text = stringResource(R.string.empty_saved_setups),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TagPill(text: String, isAccent: Boolean) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (isAccent) cs.secondaryContainer else cs.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isAccent) cs.secondary else cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun AddCustomProjectorDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, Int, Int, Double, Double, Double, Double) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("House Fleet") }
    var resW by remember { mutableStateOf("1920") }
    var resH by remember { mutableStateOf("1200") }
    var lumens by remember { mutableStateOf("20000") }
    var minTr by remember { mutableStateOf("1.40") }
    var maxTr by remember { mutableStateOf("2.00") }
    var vShift by remember { mutableStateOf("50") }
    var hShift by remember { mutableStateOf("20") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Projector", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Model / Lens Name") },
                    placeholder = { Text("e.g., Barco UDM-4K22 · TLD+ 1.6-2.0") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_proj_name_input"),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category / Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = resW,
                        onValueChange = { resW = it.filter(Char::isDigit) },
                        label = { Text("Res W (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = resH,
                        onValueChange = { resH = it.filter(Char::isDigit) },
                        label = { Text("Res H (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = lumens,
                    onValueChange = { lumens = it.filter(Char::isDigit) },
                    label = { Text("ANSI Lumens") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minTr,
                        onValueChange = { minTr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Min Throw :1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxTr,
                        onValueChange = { maxTr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Max Throw :1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vShift,
                        onValueChange = { vShift = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("V-Shift (±%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = hShift,
                        onValueChange = { hShift = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("H-Shift (±%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = resW.toIntOrNull()
                    val h = resH.toIntOrNull()
                    val lm = lumens.toIntOrNull()
                    val trMin = minTr.toDoubleOrNull()
                    val trMax = maxTr.toDoubleOrNull()
                    val vs = vShift.toDoubleOrNull() ?: 50.0
                    val hs = hShift.toDoubleOrNull() ?: 20.0
                    when {
                        name.isBlank() -> errorText = "Enter a projector name."
                        w == null || h == null || w < 320 || h < 240 -> errorText = "Enter valid pixel dimensions."
                        lm == null || lm < 100 -> errorText = "Enter valid ANSI lumens."
                        trMin == null || trMax == null || trMin <= 0.1 || trMax < trMin -> errorText = "Max throw ratio must be >= Min throw ratio."
                        else -> onConfirm(name, category, w, h, lm, trMin, trMax, vs.coerceIn(0.0, 120.0), hs.coerceIn(0.0, 100.0))
                    }
                },
                modifier = Modifier.testTag("confirm_custom_projector_button"),
            ) {
                Text("Save & Use")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AddCustomScreenDialog(
    unit: MeasurementUnit,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double, Double) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var widthStr by remember { mutableStateOf(if (unit == MeasurementUnit.IMPERIAL) "36.0" else "11.0") }
    var heightStr by remember { mutableStateOf(if (unit == MeasurementUnit.IMPERIAL) "12.0" else "3.6") }
    var gainStr by remember { mutableStateOf("1.0") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Screen", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Screen Preset Name") },
                    placeholder = { Text("e.g., Ballroom Main 36×12") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_screen_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Width (${unit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Height (${unit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = gainStr,
                    onValueChange = { gainStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Screen Gain (e.g. 1.0 matte, 1.3 high)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthStr.toDoubleOrNull()
                    val h = heightStr.toDoubleOrNull()
                    val g = gainStr.toDoubleOrNull() ?: 1.0
                    when {
                        name.isBlank() -> errorText = "Enter a screen name."
                        w == null || h == null || w <= 0.5 || h <= 0.5 -> errorText = "Enter positive screen dimensions."
                        else -> onConfirm(name, w, h, g)
                    }
                },
                modifier = Modifier.testTag("confirm_custom_screen_button"),
            ) {
                Text("Save & Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
