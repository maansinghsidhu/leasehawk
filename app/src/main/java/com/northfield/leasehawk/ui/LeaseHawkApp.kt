package com.northfield.leasehawk.ui

import android.app.Activity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.ui.screens.CompareLeasesSheet
import com.northfield.leasehawk.ui.screens.LeaseWorkspaceScreen
import com.northfield.leasehawk.ui.screens.ProAndSyncScreen
import com.northfield.leasehawk.ui.screens.ScanOrPasteLeaseSheet
import com.northfield.leasehawk.ui.screens.StateRulesSheet
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel
import com.northfield.leasehawk.ui.state.WorkspaceDestination
import com.northfield.leasehawk.ui.theme.LeaseHawkTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun LeaseHawkApp(
    viewModel: LeaseHawkViewModel,
    activity: Activity?,
    onPickDocument: (stateCode: String) -> Unit,
    onCapturePhoto: (stateCode: String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    LeaseHawkTheme(
        themeMode = state.prefs.themeMode,
        useDynamicColor = state.prefs.useDynamicColor,
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "LeaseHawk",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = if (state.appTier == AppTier.PRO) "Editorial Lease Folio · PRO" else "Editorial Lease Folio",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    actions = {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (state.appTier == AppTier.PRO) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Text(
                                text = if (state.appTier == AppTier.PRO) "PRO" else "FREE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.appTier == AppTier.PRO) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    NavigationBarItem(
                        selected = state.destination == WorkspaceDestination.FOLIO,
                        onClick = { viewModel.selectDestination(WorkspaceDestination.FOLIO) },
                        icon = { Icon(Icons.Default.AccountBalance, contentDescription = "Folio") },
                        label = { Text("Folio") },
                        modifier = Modifier.testTag("nav_folio"),
                    )
                    NavigationBarItem(
                        selected = state.destination == WorkspaceDestination.INSPECTOR,
                        onClick = { viewModel.selectDestination(WorkspaceDestination.INSPECTOR) },
                        icon = { Icon(Icons.Default.Gavel, contentDescription = "Inspector") },
                        label = { Text("Inspector") },
                        modifier = Modifier.testTag("nav_inspector"),
                    )
                    NavigationBarItem(
                        selected = state.destination == WorkspaceDestination.PRO_SYNC,
                        onClick = { viewModel.selectDestination(WorkspaceDestination.PRO_SYNC) },
                        icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = "Pro & Sync") },
                        label = { Text("Pro & Sync") },
                        modifier = Modifier.testTag("nav_pro_sync"),
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (state.destination) {
                    WorkspaceDestination.FOLIO,
                    WorkspaceDestination.INSPECTOR,
                    -> {
                        LeaseWorkspaceScreen(
                            state = state,
                            onOpenScanSheet = { viewModel.setScanSheetVisible(true) },
                            onLoadSample = { index -> viewModel.loadSampleLease(index) },
                            onSelectLease = { id -> viewModel.selectActiveLease(id) },
                            onDeleteLease = { id -> viewModel.deleteActiveLease(id) },
                            onToggleFee = { feeId, included -> viewModel.toggleFeeIncluded(feeId, included) },
                            onSelectFilter = { filter -> viewModel.setSeverityFilter(filter) },
                            onSearchChange = { query -> viewModel.setSearchQuery(query) },
                            onSelectClause = { id, jump -> viewModel.selectClause(id, jump) },
                            onSaveMarginNote = { id, note -> viewModel.saveClauseMarginNote(id, note) },
                            onToggleBookmark = { id, mark -> viewModel.toggleClauseBookmark(id, mark) },
                            onRunAiAudit = { viewModel.runProAiAudit() },
                            onExportCsv = { viewModel.exportCsv() },
                            onExportPdf = { viewModel.exportBrandedPdfDossier() },
                            onOpenCompareSheet = { viewModel.setCompareSheetVisible(true) },
                            onOpenStateRulesSheet = { viewModel.setStateRulesSheetVisible(true) },
                            onRetryError = { viewModel.setScanSheetVisible(true) },
                        )
                    }
                    WorkspaceDestination.PRO_SYNC -> {
                        ProAndSyncScreen(
                            state = state,
                            activity = activity,
                            onPurchasePlan = { productId ->
                                if (activity != null) {
                                    viewModel.purchasePlan(activity, productId)
                                }
                            },
                            onRestorePurchases = { viewModel.restorePurchases() },
                            onToggleProPreview = { enabled -> viewModel.setProPreviewEnabled(enabled) },
                            onSignInGoogle = {
                                if (activity != null) {
                                    viewModel.signInWithGoogle(activity)
                                }
                            },
                            onSignOut = { viewModel.signOut() },
                            onSyncCloud = { viewModel.syncToCloud() },
                            onSetThemeMode = { mode -> viewModel.setThemeMode(mode) },
                            onSetDynamicColor = { enabled -> viewModel.setDynamicColor(enabled) },
                            onOpenStateRules = { viewModel.setStateRulesSheetVisible(true) },
                        )
                    }
                }
            }

            if (state.showScanSheet) {
                ScanOrPasteLeaseSheet(
                    defaultStateCode = state.prefs.defaultStateCode,
                    errorMessage = state.errorMessage,
                    onDismiss = { viewModel.setScanSheetVisible(false) },
                    onAnalyzeText = { name, stateCode, text ->
                        viewModel.analyzeAndSaveLease(name, stateCode, text)
                    },
                    onPickDocument = onPickDocument,
                    onCapturePhoto = onCapturePhoto,
                    onLoadSample = { index -> viewModel.loadSampleLease(index) },
                )
            }

            if (state.showCompareSheet) {
                CompareLeasesSheet(
                    bundles = state.bundles,
                    onSelectLease = { id -> viewModel.selectActiveLease(id) },
                    onDismiss = { viewModel.setCompareSheetVisible(false) },
                )
            }

            if (state.showStateRulesSheet) {
                StateRulesSheet(
                    selectedStateCode = state.prefs.defaultStateCode,
                    onSelectDefaultState = { code -> viewModel.setDefaultStateCode(code) },
                    onDismiss = { viewModel.setStateRulesSheetVisible(false) },
                )
            }
        }
    }
}
