package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R

private enum class ClinicTab(val labelRes: Int, val tag: String) {
    EDITOR(R.string.tab_editor, "nav_editor"),
    WEB_GITHUB(R.string.tab_web_github, "nav_web_github")
}

@Composable
fun ClinicPdfApp(
    viewModel: ClinicPdfViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(ClinicTab.EDITOR) }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onPdfPicked(uri)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.saveUpdatedPdf(uri)
    }

    val saveHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) viewModel.saveWebAsset("web/index.html", uri, "index.html")
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.LaunchShare -> {
                    context.startActivity(Intent.createChooser(event.intent, "Share file"))
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isWideLayout) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        ClinicTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            ClinicTab.EDITOR -> if (selected) Icons.Filled.Description else Icons.Outlined.Description
                                            ClinicTab.WEB_GITHUB -> if (selected) Icons.Filled.Language else Icons.Outlined.Language
                                        },
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideLayout) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.15f))
                        ClinicTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            ClinicTab.EDITOR -> if (selected) Icons.Filled.Description else Icons.Outlined.Description
                                            ClinicTab.WEB_GITHUB -> if (selected) Icons.Filled.Language else Icons.Outlined.Language
                                        },
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    label = "clinic_tab_crossfade",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        ClinicTab.EDITOR -> EditorScreen(
                            uiState = uiState,
                            isWideLayout = isWideLayout,
                            onUploadPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                            onLoadSample = { viewModel.loadSamplePrescription(announce = true) },
                            onSavePdf = { savePdfLauncher.launch(uiState.suggestedOutputFileName) },
                            onSharePdf = { viewModel.shareUpdatedPdf() },
                            onCenterNameChange = viewModel::updateCenterName,
                            onAddressChange = viewModel::updateAddress,
                            onToggleAutoApply = viewModel::toggleAutoApply,
                            onToggleHighlight = viewModel::toggleHighlightChanges,
                            onYOffsetChange = viewModel::updateYOffset,
                            onFontSizeChange = viewModel::updateFontSize,
                            onToggleAdvancedTuning = viewModel::toggleAdvancedTuning,
                            onResetPreset = viewModel::resetToDefaultPreset,
                            onApplyNow = viewModel::applyNow,
                            onShowAfterChange = viewModel::setShowAfter,
                            onHeaderZoomChange = viewModel::setHeaderZoom,
                            onSelectPage = viewModel::selectPage
                        )

                        ClinicTab.WEB_GITHUB -> WebGitHubScreen(
                            onSaveHtml = { saveHtmlLauncher.launch("index.html") },
                            onShareHtml = {
                                viewModel.shareWebAsset("web/index.html", "index.html", "text/html")
                            },
                            onShareWorkflow = {
                                viewModel.shareWebAsset("web/deploy-pages.yml", "deploy-pages.yml", "text/plain")
                            },
                            onShareReadme = {
                                viewModel.shareWebAsset("web/README.md", "README.md", "text/markdown")
                            }
                        )
                    }
                }
            }
        }
    }
}
