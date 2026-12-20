package com.example.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.AppSettings
import com.example.domain.DefaultCatalog
import com.example.domain.HorizontalOvershootSide
import com.example.domain.MeasurementUnit
import com.example.domain.UnitFormatter
import com.example.pdf.PdfShareHelper
import com.example.ui.components.DimensionNumberField
import com.example.ui.components.SegmentedToggleRow
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.theme.TelemetryCaptionStyle
import com.example.ui.theme.TelemetryValueStyle
import com.example.ui.theme.ThrowMapTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.ProjectionViewModel
import com.example.ui.viewmodel.ThrowMapUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThrowMapApp(
    viewModel: ProjectionViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSaveSetupDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var isPreparingSharePdf by remember { mutableStateOf(false) }

    val emailContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val contactUri = activityResult.data?.data ?: return@rememberLauncherForActivityResult
        val picked = PdfShareHelper.readPickedContactEmail(context, contactUri)
        if (picked == null) {
            viewModel.showStatusMessage("Selected contact has no readable email — opening Share Sheet instead")
            isPreparingSharePdf = true
            viewModel.prepareFreshPdfForShare(
                onComplete = { isPreparingSharePdf = false },
                onReady = { pdfFile ->
                    showShareSheet = false
                    if (!PdfShareHelper.sharePdfWithSystemSheet(context, pdfFile, uiState.config, uiState.result, uiState.unit)) {
                        viewModel.showStatusMessage("No app available to share PDF")
                    }
                },
            )
            return@rememberLauncherForActivityResult
        }
        isPreparingSharePdf = true
        viewModel.prepareFreshPdfForShare(
            onComplete = { isPreparingSharePdf = false },
            onReady = { pdfFile ->
                showShareSheet = false
                val launched = PdfShareHelper.sharePdfToEmailContact(
                    context = context,
                    pdfFile = pdfFile,
                    config = uiState.config,
                    result = uiState.result,
                    unit = uiState.unit,
                    contact = picked,
                )
                if (!launched) {
                    viewModel.showStatusMessage("No email or sharing app available")
                }
            },
        )
    }

    val phoneContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val contactUri = activityResult.data?.data ?: return@rememberLauncherForActivityResult
        val picked = PdfShareHelper.readPickedContactPhone(context, contactUri)
        if (picked == null) {
            viewModel.showStatusMessage("Selected contact has no readable number — opening Share Sheet instead")
            isPreparingSharePdf = true
            viewModel.prepareFreshPdfForShare(
                onComplete = { isPreparingSharePdf = false },
                onReady = { pdfFile ->
                    showShareSheet = false
                    if (!PdfShareHelper.sharePdfWithSystemSheet(context, pdfFile, uiState.config, uiState.result, uiState.unit)) {
                        viewModel.showStatusMessage("No app available to share PDF")
                    }
                },
            )
            return@rememberLauncherForActivityResult
        }
        isPreparingSharePdf = true
        viewModel.prepareFreshPdfForShare(
            onComplete = { isPreparingSharePdf = false },
            onReady = { pdfFile ->
                showShareSheet = false
                val launched = PdfShareHelper.sharePdfToPhoneContact(
                    context = context,
                    pdfFile = pdfFile,
                    config = uiState.config,
                    result = uiState.result,
                    unit = uiState.unit,
                    contact = picked,
                )
                if (!launched) {
                    viewModel.showStatusMessage("No messaging or sharing app available")
                }
            },
        )
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    // Return to Calculator when pressing system back on Presets or Report tabs
    BackHandler(enabled = uiState.activeDestination != AppDestination.CALCULATOR) {
        viewModel.setDestination(AppDestination.CALCULATOR)
    }

    ThrowMapTheme(darkTheme = uiState.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = uiState.config.projectName.ifBlank { "Projection Blending Calculator" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        actions = {
                            // FT / M Instant Unit Switcher (48dp touch target)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = viewModel::toggleUnit)
                                    .testTag("unit_toggle_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                ) {
                                    Text(
                                        text = if (uiState.unit == MeasurementUnit.IMPERIAL) "FT" else "M",
                                        style = TelemetryValueStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showShareSheet = true },
                                modifier = Modifier.testTag("share_pdf_top_action"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = stringResource(R.string.action_share_contacts),
                                )
                            }
                            IconButton(
                                onClick = { showSaveSetupDialog = true },
                                modifier = Modifier.testTag("save_setup_action"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = stringResource(R.string.action_save_setup),
                                )
                            }
                            IconButton(
                                onClick = viewModel::toggleTheme,
                                modifier = Modifier.testTag("theme_toggle_action"),
                            ) {
                                Icon(
                                    imageVector = if (uiState.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = stringResource(R.string.action_toggle_theme),
                                )
                            }
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("settings_action"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.action_settings),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = uiState.activeDestination == dest
                                val icon = destinationIcon(dest, selected)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.setDestination(dest) },
                                    icon = { Icon(icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Spacer(Modifier.height(12.dp))
                            AppDestination.entries.forEach { dest ->
                                val selected = uiState.activeDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.setDestination(dest) },
                                    icon = { Icon(destinationIcon(dest, selected), contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (uiState.activeDestination) {
                            AppDestination.CALCULATOR -> CalculatorScreen(
                                uiState = uiState,
                                onDiagramTabChange = viewModel::setDiagramTab,
                                onSelectProjectorMarker = viewModel::selectProjectorMarker,
                                onToggleBlendHatch = viewModel::toggleBlendHatch,
                                onToggleCenterMarks = viewModel::toggleCenterMarks,
                                onTogglePixelGrid = viewModel::togglePixelGrid,
                                onScreenWidthChange = viewModel::updateScreenWidthDisplay,
                                onScreenHeightChange = viewModel::updateScreenHeightDisplay,
                                onScreenGainChange = viewModel::updateScreenGain,
                                onApplyScreenPreset = viewModel::applyScreenPreset,
                                onSelectProjectorSpec = viewModel::selectProjector,
                                onSelectLens = viewModel::selectLens,
                                onClearSpecificProjector = viewModel::clearSpecificProjector,
                                onSetGenericResolution = viewModel::setGenericResolution,
                                onSetGenericResWidth = viewModel::setGenericResWidth,
                                onSetGenericResHeight = viewModel::setGenericResHeight,
                                onSetGenericLumens = viewModel::setGenericLumens,
                                onOrientationChange = viewModel::setOrientation,
                                onColsChange = viewModel::setCols,
                                onRowsChange = viewModel::setRows,
                                onStackingModeChange = viewModel::setStackingMode,
                                onActiveThrowRatioChange = viewModel::setActiveThrowRatio,
                                onCustomThrowModeChange = viewModel::setCustomThrowInputMode,
                                onCustomThrowRatioChange = viewModel::setCustomThrowRatio,
                                onCustomThrowDistanceChange = viewModel::setCustomThrowDistanceDisplay,
                                onMountHeightChange = viewModel::updateMountHeightDisplay,
                                onOpenSettings = { showSettingsSheet = true },
                                onOpenPresetsTab = { viewModel.setDestination(AppDestination.PRESETS) },
                                onOpenReportTab = { viewModel.setDestination(AppDestination.REPORT) },
                                onSharePdf = { showShareSheet = true },
                            )

                            AppDestination.PRESETS -> PresetsScreen(
                                uiState = uiState,
                                onSelectProjector = { spec ->
                                    viewModel.selectProjector(spec)
                                    viewModel.setDestination(AppDestination.CALCULATOR)
                                },
                                onCreateProjector = { name, cat, w, h, lm, minTr, maxTr, vShift, hShift ->
                                    viewModel.createCustomProjector(name, cat, w, h, lm, minTr, maxTr, vShift, hShift)
                                },
                                onDeleteProjector = viewModel::deleteCustomProjector,
                                onApplyScreen = { preset ->
                                    viewModel.applyScreenPreset(preset)
                                    viewModel.setDestination(AppDestination.CALCULATOR)
                                },
                                onCreateScreen = { name, wDisp, hDisp, gain ->
                                    viewModel.createCustomScreen(name, wDisp, hDisp, gain)
                                },
                                onDeleteScreen = viewModel::deleteCustomScreen,
                                onLoadSetup = viewModel::loadSavedSetup,
                                onDeleteSetup = viewModel::deleteSavedSetup,
                            )

                            AppDestination.REPORT -> ReportScreen(
                                uiState = uiState,
                                suggestedFilename = viewModel.suggestedPdfFilename(),
                                onUpdateMetadata = viewModel::updateReportMetadata,
                                onRegeneratePreview = viewModel::regeneratePdfPreview,
                                onExportToUri = viewModel::exportPdfToUri,
                                onSharePdf = { showShareSheet = true },
                            )
                        }
                    }
                }
            }
        }

        if (showSaveSetupDialog) {
            var setupName by remember(uiState.config.projectName) { mutableStateOf(uiState.config.projectName) }
            AlertDialog(
                onDismissRequest = { showSaveSetupDialog = false },
                title = { Text("Save Current Rig Setup") },
                text = {
                    OutlinedTextField(
                        value = setupName,
                        onValueChange = { setupName = it },
                        label = { Text("Setup Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("save_setup_name_input"),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.saveCurrentSetup(setupName)
                            showSaveSetupDialog = false
                        },
                        modifier = Modifier.testTag("confirm_save_setup_button"),
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSaveSetupDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showShareSheet) {
            SharePdfBottomSheet(
                uiState = uiState,
                isPreparing = isPreparingSharePdf,
                onShareViaSystemSheet = {
                    if (isPreparingSharePdf) return@SharePdfBottomSheet
                    isPreparingSharePdf = true
                    viewModel.prepareFreshPdfForShare(
                        onComplete = { isPreparingSharePdf = false },
                        onReady = { pdfFile ->
                            showShareSheet = false
                            if (!PdfShareHelper.sharePdfWithSystemSheet(context, pdfFile, uiState.config, uiState.result, uiState.unit)) {
                                viewModel.showStatusMessage("No app available to share PDF")
                            }
                        },
                    )
                },
                onPickEmailContact = {
                    if (isPreparingSharePdf) return@SharePdfBottomSheet
                    try {
                        emailContactPickerLauncher.launch(PdfShareHelper.createEmailContactPickerIntent())
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showStatusMessage("Contacts app unavailable — use Share via Contacts & Apps")
                    }
                },
                onPickPhoneContact = {
                    if (isPreparingSharePdf) return@SharePdfBottomSheet
                    try {
                        phoneContactPickerLauncher.launch(PdfShareHelper.createPhoneContactPickerIntent())
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showStatusMessage("Contacts app unavailable — use Share via Contacts & Apps")
                    }
                },
                onDismiss = { if (!isPreparingSharePdf) showShareSheet = false },
            )
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                settings = uiState.settings,
                onSelectDefaultResolution = viewModel::updateDefaultResolutionSetting,
                onUpdateMinOverlap = viewModel::updateMinOverlapSetting,
                onToggleHorizontalOvershoot = viewModel::updateHorizontalOvershootEnabled,
                onSelectHorizontalOvershootSide = viewModel::updateHorizontalOvershootSide,
                onUpdateMaxBlend = viewModel::updateMaxBlendSetting,
                onToggleDoubleStackLumens = viewModel::updateDoubleStackLumens,
                onSelectUnit = viewModel::setUnit,
                onSelectDarkTheme = viewModel::setDarkTheme,
                onResetDefaults = viewModel::resetSettingsToDefaults,
                onDismiss = { showSettingsSheet = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    settings: AppSettings,
    onSelectDefaultResolution: (Int, Int) -> Unit,
    onUpdateMinOverlap: (Double) -> Unit,
    onToggleHorizontalOvershoot: (Boolean) -> Unit,
    onSelectHorizontalOvershootSide: (HorizontalOvershootSide) -> Unit,
    onUpdateMaxBlend: (Double) -> Unit,
    onToggleDoubleStackLumens: (Boolean) -> Unit,
    onSelectUnit: (MeasurementUnit) -> Unit,
    onSelectDarkTheme: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var resExpanded by remember { mutableStateOf(false) }

    val selectedResOption = remember(settings.defaultResWidth, settings.defaultResHeight) {
        DefaultCatalog.settingsResolutionOptions.firstOrNull {
            it.width == settings.defaultResWidth && it.height == settings.defaultResHeight
        }
    }
    val selectedResLabel = selectedResOption?.label
        ?: "${settings.defaultResWidth} × ${settings.defaultResHeight}"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = cs.primary,
                    )
                    Column {
                        Text(
                            text = "App Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Saved automatically across sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("settings_reset_defaults_button"),
                ) {
                    Text("Reset Defaults")
                }
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Default Projector Resolution
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DEFAULT PROJECTOR RESOLUTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                ExposedDropdownMenuBox(
                    expanded = resExpanded,
                    onExpandedChange = { resExpanded = !resExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedResLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Default Resolution", style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = resExpanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = cs.outline,
                            focusedContainerColor = cs.surfaceContainer,
                            unfocusedContainerColor = cs.surfaceContainer,
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("settings_default_resolution_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = resExpanded,
                        onDismissRequest = { resExpanded = false },
                    ) {
                        DefaultCatalog.settingsResolutionOptions.forEach { option ->
                            val isSystemDefault = option.width == 1920 && option.height == 1080
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = if (isSystemDefault) "${option.label} · Default" else option.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectDefaultResolution(option.width, option.height)
                                    resExpanded = false
                                },
                                modifier = Modifier.testTag("settings_res_option_${option.width}x${option.height}"),
                            )
                        }
                    }
                }
                Text(
                    text = "System default is 1920 × 1080. If a projector's native panel is smaller, PJ Blend selects its closest matching resolution.",
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Minimum Overlap Percentage
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MINIMUM OVERLAP PERCENTAGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                DimensionNumberField(
                    label = "Minimum Overlap Target (0–45%)",
                    value = settings.minOverlapPercent,
                    suffix = "%",
                    decimals = 1,
                    trimTrailingZeros = true,
                    onValueCommitted = onUpdateMinOverlap,
                    testTag = "settings_min_overlap_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15.0, 20.0, 25.0, 30.0, 35.0).forEach { preset ->
                        val selected = kotlin.math.abs(settings.minOverlapPercent - preset) < 0.05
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateMinOverlap(preset) },
                            label = {
                                Text(
                                    text = if (preset == 30.0) "${preset.toInt()}% (Default)" else "${preset.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("settings_overlap_preset_${preset.toInt()}"),
                        )
                    }
                }
                Text(
                    text = "Minimum horizontal blend overlap used to size the projector array (default 30%).",
                    style = TelemetryCaptionStyle,
                    color = cs.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Horizontal Overshoot
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HORIZONTAL OVERSHOOT",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Allow Horizontal Overshoot",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Caps blend seams at your maximum blend % and spills excess width past the screen edges to minimize blend regions.",
                            style = TelemetryCaptionStyle,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.horizontalOvershootEnabled,
                        onCheckedChange = onToggleHorizontalOvershoot,
                        modifier = Modifier.testTag("settings_horizontal_overshoot_switch"),
                    )
                }

                AnimatedVisibility(visible = settings.horizontalOvershootEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "MAXIMUM BLEND REGION",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                            val minAllowedLabel = "${settings.minOverlapPercent.toInt()}"
                            DimensionNumberField(
                                label = "Maximum Blend Region ($minAllowedLabel–45%)",
                                value = settings.maxBlendPercent,
                                suffix = "%",
                                decimals = 1,
                                trimTrailingZeros = true,
                                onValueCommitted = onUpdateMaxBlend,
                                testTag = "settings_max_blend_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val maxBlendPresets = remember(settings.minOverlapPercent) {
                                listOf(20.0, 25.0, 30.0, 35.0, 40.0).filter { it >= settings.minOverlapPercent - 0.05 }
                                    .ifEmpty { listOf(settings.minOverlapPercent) }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                maxBlendPresets.forEach { preset ->
                                    val selected = kotlin.math.abs(settings.maxBlendPercent - preset) < 0.05
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateMaxBlend(preset) },
                                        label = {
                                            Text(
                                                text = if (preset == 35.0) "${preset.toInt()}% (Default)" else "${preset.toInt()}%",
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        },
                                        modifier = Modifier.testTag("settings_max_blend_preset_${preset.toInt()}"),
                                    )
                                }
                            }
                            Text(
                                text = "When exact screen fit would exceed this blend %, PJ Blend caps overlap here and overshoots the remainder horizontally.",
                                style = TelemetryCaptionStyle,
                                color = cs.onSurfaceVariant,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "OVERSHOOT PLACEMENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                            SegmentedToggleRow(
                                options = HorizontalOvershootSide.entries,
                                selected = settings.horizontalOvershootSide,
                                labelOf = { it.shortLabel },
                                onSelect = onSelectHorizontalOvershootSide,
                                testTagPrefix = "settings_overshoot_side",
                            )
                            val placementHelp = when (settings.horizontalOvershootSide) {
                                HorizontalOvershootSide.BOTH_SIDES -> "Splits horizontal overshoot equally off the left and right edges, keeping the array centered."
                                HorizontalOvershootSide.LEFT_ONLY -> "Keeps the right edge flush with the screen and spills all horizontal overshoot off the left edge."
                                HorizontalOvershootSide.RIGHT_ONLY -> "Keeps the left edge flush with the screen and spills all horizontal overshoot off the right edge."
                            }
                            Text(
                                text = placementHelp,
                                style = TelemetryCaptionStyle,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Redundant / Stacked Lumens
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "REDUNDANT / STACKED LUMENS",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Double Lumens When Stacked / Side-by-Side",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = if (settings.doubleStackLumens) {
                                "ON — Doubles per-zone lumens (2×) for brightness stacking."
                            } else {
                                "OFF (Default) — Calculates 1× single-projector lumens only, keeping the second unit as hot-backup redundancy."
                            },
                            style = TelemetryCaptionStyle,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.doubleStackLumens,
                        onCheckedChange = onToggleDoubleStackLumens,
                        modifier = Modifier.testTag("settings_double_stack_lumens_switch"),
                    )
                }
            }

            HorizontalDivider(color = cs.outlineVariant)

            // Measurement Units
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "MEASUREMENT UNITS",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                SegmentedToggleRow(
                    options = MeasurementUnit.entries,
                    selected = settings.unit,
                    labelOf = { unit ->
                        if (unit == MeasurementUnit.IMPERIAL) "Imperial (ft)" else "Metric (m)"
                    },
                    onSelect = onSelectUnit,
                    testTagPrefix = "settings_unit",
                )
            }

            // Theme
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "APPEARANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                SegmentedToggleRow(
                    options = listOf(true, false),
                    selected = settings.darkTheme,
                    labelOf = { isDark -> if (isDark) "Dark Studio" else "Light" },
                    onSelect = onSelectDarkTheme,
                    testTagPrefix = "settings_theme",
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_done_button"),
            ) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharePdfBottomSheet(
    uiState: ThrowMapUiState,
    isPreparing: Boolean,
    onShareViaSystemSheet: () -> Unit,
    onPickEmailContact: () -> Unit,
    onPickPhoneContact: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cfg = uiState.config
    val res = uiState.result
    val unit = uiState.unit
    val screenLabel = "${UnitFormatter.formatLengthCompact(cfg.screenWidthMeters, unit)} × ${
        UnitFormatter.formatLengthCompact(cfg.screenHeightMeters, unit)
    }"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.share_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface,
                )
                Text(
                    text = stringResource(R.string.share_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            // Compact spec preview strip
            Surface(
                shape = MaterialTheme.shapes.small,
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = cfg.projectName.ifBlank { "Projection Spec" },
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$screenLabel · ${cfg.cols}×${cfg.rows} (${res.totalProjectors} proj) · ${res.compositeResWidth}×${res.compositeResHeight} px",
                        style = TelemetryCaptionStyle,
                        color = cs.primary,
                    )
                }
            }

            if (isPreparing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = cs.primary,
                    )
                    Text(
                        text = "Preparing 2-page PDF report…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            ShareDestinationOptionCard(
                icon = Icons.Default.Share,
                title = stringResource(R.string.share_option_direct_title),
                subtitle = stringResource(R.string.share_option_direct_desc),
                emphasized = true,
                enabled = !isPreparing,
                testTag = "share_via_system_sheet_option",
                onClick = onShareViaSystemSheet,
            )

            ShareDestinationOptionCard(
                icon = Icons.Default.Email,
                title = stringResource(R.string.share_option_email_contact_title),
                subtitle = stringResource(R.string.share_option_email_contact_desc),
                emphasized = false,
                enabled = !isPreparing,
                testTag = "share_email_contact_option",
                onClick = onPickEmailContact,
            )

            ShareDestinationOptionCard(
                icon = Icons.Default.Contacts,
                title = stringResource(R.string.share_option_message_contact_title),
                subtitle = stringResource(R.string.share_option_message_contact_desc),
                emphasized = false,
                enabled = !isPreparing,
                testTag = "share_message_contact_option",
                onClick = onPickPhoneContact,
            )

            TextButton(
                onClick = onDismiss,
                enabled = !isPreparing,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("share_sheet_cancel_button"),
            ) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun ShareDestinationOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    emphasized: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = if (emphasized) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainer,
        border = BorderStroke(1.dp, if (emphasized) cs.primary else cs.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (emphasized) cs.primary else cs.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (emphasized) cs.primary else cs.onSurfaceVariant,
            )
        }
    }
}

private fun destinationIcon(dest: AppDestination, selected: Boolean) = when (dest) {
    AppDestination.CALCULATOR -> if (selected) Icons.Filled.Calculate else Icons.Outlined.Calculate
    AppDestination.PRESETS -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
    AppDestination.REPORT -> if (selected) Icons.Filled.Description else Icons.Outlined.Description
}
