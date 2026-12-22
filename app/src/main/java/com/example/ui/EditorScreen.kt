package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pdf.PdfPatchConfig
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@Composable
fun EditorScreen(
    uiState: ClinicPdfUiState,
    isWideLayout: Boolean,
    onUploadPdf: () -> Unit,
    onLoadSample: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onCenterNameChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onToggleAutoApply: (Boolean) -> Unit,
    onToggleHighlight: (Boolean) -> Unit,
    onYOffsetChange: (Float) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleAdvancedTuning: () -> Unit,
    onResetPreset: () -> Unit,
    onApplyNow: () -> Unit,
    onShowAfterChange: (Boolean) -> Unit,
    onHeaderZoomChange: (Boolean) -> Unit,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1080.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeroUploadBanner(
                uiState = uiState,
                onUploadPdf = onUploadPdf,
                onLoadSample = onLoadSample
            )

            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(0.46f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CenterDetailsCard(
                            uiState = uiState,
                            onCenterNameChange = onCenterNameChange,
                            onAddressChange = onAddressChange,
                            onToggleAutoApply = onToggleAutoApply,
                            onToggleHighlight = onToggleHighlight,
                            onYOffsetChange = onYOffsetChange,
                            onFontSizeChange = onFontSizeChange,
                            onToggleAdvancedTuning = onToggleAdvancedTuning,
                            onResetPreset = onResetPreset,
                            onApplyNow = onApplyNow
                        )
                        ExportActionBar(
                            uiState = uiState,
                            onSavePdf = onSavePdf,
                            onSharePdf = onSharePdf
                        )
                    }
                    PdfPreviewCard(
                        uiState = uiState,
                        onShowAfterChange = onShowAfterChange,
                        onHeaderZoomChange = onHeaderZoomChange,
                        onSelectPage = onSelectPage,
                        modifier = Modifier.weight(0.54f)
                    )
                }
            } else {
                PdfPreviewCard(
                    uiState = uiState,
                    onShowAfterChange = onShowAfterChange,
                    onHeaderZoomChange = onHeaderZoomChange,
                    onSelectPage = onSelectPage
                )

                ExportActionBar(
                    uiState = uiState,
                    onSavePdf = onSavePdf,
                    onSharePdf = onSharePdf
                )

                CenterDetailsCard(
                    uiState = uiState,
                    onCenterNameChange = onCenterNameChange,
                    onAddressChange = onAddressChange,
                    onToggleAutoApply = onToggleAutoApply,
                    onToggleHighlight = onToggleHighlight,
                    onYOffsetChange = onYOffsetChange,
                    onFontSizeChange = onFontSizeChange,
                    onToggleAdvancedTuning = onToggleAdvancedTuning,
                    onResetPreset = onResetPreset,
                    onApplyNow = onApplyNow
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeroUploadBanner(
    uiState: ClinicPdfUiState,
    onUploadPdf: () -> Unit,
    onLoadSample: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(primary, Color(0xFF0E807D), secondary.copy(alpha = 0.92f))
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (uiState.config.autoApplyOnUpload) "AUTO-REPLACE ON" else "MANUAL MODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ClinicPDF Auto-Updater",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Upload any prescription PDF — Center Name & Address update automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }

                // File status chip + actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onUploadPdf,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = primary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("upload_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = "Upload PDF",
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload PDF", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = onLoadSample,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("load_sample_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = "Load sample prescription PDF",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sample", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (uiState.fileName != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF99F6E4),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (uiState.isSampleFile) {
                                "Loaded attached sample • ${uiState.pageCount.coerceAtLeast(1)} pages"
                            } else {
                                "${uiState.fileName} • ${uiState.pageCount.coerceAtLeast(1)} pages"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPreviewCard(
    uiState: ClinicPdfUiState,
    onShowAfterChange: (Boolean) -> Unit,
    onHeaderZoomChange: (Boolean) -> Unit,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Top segmented Before / After switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = uiState.engineMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentedTab(
                    label = "After (Updated)",
                    selected = uiState.showAfter,
                    onClick = { onShowAfterChange(true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("after_toggle")
                )
                SegmentedTab(
                    label = "Before (Original)",
                    selected = !uiState.showAfter,
                    onClick = { onShowAfterChange(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("before_toggle")
                )
            }

            // Zoom & Page chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.headerZoom,
                        onClick = { onHeaderZoomChange(true) },
                        label = { Text("Header Zoom") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ZoomIn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("header_zoom_chip")
                    )
                    FilterChip(
                        selected = !uiState.headerZoom,
                        onClick = { onHeaderZoomChange(false) },
                        label = { Text("Full Page") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("full_page_chip")
                    )
                }

                if (uiState.pageCount > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSelectPage(uiState.currentPage - 1) },
                            enabled = uiState.currentPage > 0,
                            modifier = Modifier.testTag("prev_page_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Previous page"
                            )
                        }
                        Text(
                            text = "${uiState.currentPage + 1}/${uiState.pageCount}",
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelMedium
                        )
                        IconButton(
                            onClick = { onSelectPage(uiState.currentPage + 1) },
                            enabled = uiState.currentPage < uiState.pageCount - 1,
                            modifier = Modifier.testTag("next_page_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Next page"
                            )
                        }
                    }
                }
            }

            // Preview Stage
            val stageShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (uiState.headerZoom && uiState.currentPage == 0) {
                            Modifier.heightIn(min = 135.dp)
                        } else {
                            Modifier.aspectRatio(0.71f)
                        }
                    )
                    .clip(stageShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, stageShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = uiState.previewState,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "pdf_preview_content"
                ) { state ->
                    when (state) {
                        PreviewUiState.Empty -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Upload a PDF to preview",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Center Name & Address will update immediately",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        PreviewUiState.Loading -> {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.padding(28.dp)
                            )
                        }

                        is PreviewUiState.Error -> {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        is PreviewUiState.Ready -> {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = if (uiState.showAfter) {
                                    "Updated prescription PDF preview showing ${uiState.config.centerName} and ${uiState.config.address}"
                                } else {
                                    "Original prescription PDF preview"
                                },
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                            )
                        }
                    }
                }
            }

            if (uiState.lastPatchedAtLabel != null && uiState.patchedBytes != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.lastPatchedAtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f KB", uiState.patchedBytes.size / 1024f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        shadowElevation = if (selected) 1.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExportActionBar(
    uiState: ClinicPdfUiState,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onSavePdf,
            enabled = uiState.hasPatchedOutput && !uiState.isPatching,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("save_pdf_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Save updated PDF",
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save PDF", style = MaterialTheme.typography.labelLarge)
        }

        FilledTonalButton(
            onClick = onSharePdf,
            enabled = uiState.hasPatchedOutput && !uiState.isPatching,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("share_pdf_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = "Share updated PDF",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share PDF", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CenterDetailsCard(
    uiState: ClinicPdfUiState,
    onCenterNameChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onToggleAutoApply: (Boolean) -> Unit,
    onToggleHighlight: (Boolean) -> Unit,
    onYOffsetChange: (Float) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleAdvancedTuning: () -> Unit,
    onResetPreset: () -> Unit,
    onApplyNow: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Replacement Details",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Saved as default for every upload",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onResetPreset,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_preset_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Reset defaults",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            OutlinedTextField(
                value = uiState.config.centerName,
                onValueChange = onCenterNameChange,
                label = { Text("Center Name") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.LocalHospital,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("center_name_input")
            )

            OutlinedTextField(
                value = uiState.config.address,
                onValueChange = onAddressChange,
                label = { Text("Address") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("address_input")
            )

            // Auto-apply switch row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-apply on upload",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Change immediately when a PDF is picked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.config.autoApplyOnUpload,
                        onCheckedChange = onToggleAutoApply,
                        modifier = Modifier.testTag("auto_apply_switch")
                    )
                }
            }

            if (!uiState.config.autoApplyOnUpload && uiState.hasDocument) {
                Button(
                    onClick = onApplyNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("apply_now_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Apply Update Now")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Expandable Fine-Tune Position section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleAdvancedTuning)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Fine-Tune Position & Highlight",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = if (uiState.showAdvancedTuning) {
                        Icons.Outlined.ExpandLess
                    } else {
                        Icons.Outlined.ExpandMore
                    },
                    contentDescription = if (uiState.showAdvancedTuning) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(
                visible = uiState.showAdvancedTuning,
                enter = fadeIn(animationSpec = spring()),
                exit = fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Vertical Offset (Y)", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = String.format(Locale.US, "%+.1f pt", uiState.config.yOffsetPt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = uiState.config.yOffsetPt,
                        onValueChange = onYOffsetChange,
                        valueRange = -15f..15f,
                        steps = 59
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Font Size", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = String.format(Locale.US, "%.2f pt", uiState.config.fontSize),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = uiState.config.fontSize,
                        onValueChange = onFontSizeChange,
                        valueRange = 5.5f..10.5f,
                        steps = 19
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tint updated area (verification mode)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(
                            checked = uiState.config.highlightChanges,
                            onCheckedChange = onToggleHighlight
                        )
                    }

                    Text(
                        text = "Defaults calibrated to EONbt A4 PDF: x=${PdfPatchConfig().xLeft}pt, Center y=${PdfPatchConfig().centerBaselineY}pt, Address y=${PdfPatchConfig().addressBaselineY}pt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
