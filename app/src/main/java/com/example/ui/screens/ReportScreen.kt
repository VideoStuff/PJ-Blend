package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.StudioSectionCard
import com.example.ui.viewmodel.PdfPreviewState
import com.example.ui.viewmodel.ThrowMapUiState

@Composable
fun ReportScreen(
    uiState: ThrowMapUiState,
    suggestedFilename: String,
    onUpdateMetadata: (projectName: String?, venueName: String?, preparedBy: String?, notes: String?) -> Unit,
    onRegeneratePreview: () -> Unit,
    onExportToUri: (android.net.Uri) -> Unit,
    onSharePdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Primary Export Action Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { createPdfLauncher.launch(suggestedFilename) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_pdf_button"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_save_pdf))
                    }
                    FilledTonalButton(
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("share_pdf_button"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_share_pdf))
                    }
                }
            }

            // Report Header Metadata Form
            item {
                StudioSectionCard(
                    title = "Report Title Block & Notes",
                    icon = Icons.Default.Description,
                    trailing = {
                        FilledTonalButton(
                            onClick = onRegeneratePreview,
                            modifier = Modifier.testTag("refresh_pdf_preview_button"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Render PDF")
                        }
                    },
                ) {
                    OutlinedTextField(
                        value = uiState.config.projectName,
                        onValueChange = { onUpdateMetadata(it, null, null, null) },
                        label = { Text("Project / Show Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("report_project_name_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.config.venueName,
                            onValueChange = { onUpdateMetadata(null, it, null, null) },
                            label = { Text("Venue / Client") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = uiState.config.preparedBy,
                            onValueChange = { onUpdateMetadata(null, null, it, null) },
                            label = { Text("Prepared By") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = uiState.config.engineeringNotes,
                        onValueChange = { onUpdateMetadata(null, null, null, it) },
                        label = { Text("Engineering & Rigging Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Live In-App Vector PDF Preview
            when (val pdfState = uiState.pdfPreviewState) {
                is PdfPreviewState.Idle,
                is PdfPreviewState.Generating,
                -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier.padding(36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = stringResource(R.string.report_generating),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is PdfPreviewState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Could not render PDF preview", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                Text(pdfState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                Button(onClick = onRegeneratePreview) { Text("Retry") }
                            }
                        }
                    }
                }

                is PdfPreviewState.Ready -> {
                    itemsIndexed(pdfState.pages) { idx, bitmap ->
                        val pageTitle = when (idx) {
                            0 -> "PAGE 1 OF ${pdfState.pages.size} · DIAGRAMS & EXECUTIVE SUMMARY"
                            1 -> "PAGE 2 OF ${pdfState.pages.size} · OPTICAL SPECS & RIGGING SCHEDULE"
                            else -> "PAGE ${idx + 1} OF ${pdfState.pages.size}"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                tonalElevation = 2.dp,
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "PDF Report Page ${idx + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
