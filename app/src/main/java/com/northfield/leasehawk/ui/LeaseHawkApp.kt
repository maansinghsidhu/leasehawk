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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.leasehawk.R
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.ui.screens.CompareLeasesSheet
import com.northfield.leasehawk.ui.screens.LeaseWorkspaceScreen
import com.northfield.leasehawk.ui.screens.ProAndSyncScreen
import com.northfield.leasehawk.ui.screens.ScanOrPasteLeaseSheet
import com.northfield.leasehawk.ui.screens.StateRulesSheet
import com.northfield.leasehawk.ui.state.LeaseHawkUiState
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel
import com.northfield.leasehawk.ui.state.WorkspaceDestination
import com.northfield.leasehawk.ui.theme.LeaseHawkTheme

@OptIn(ExperimentalComposeUiApi::class)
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
            snackbarHostState.currentSnackbarData?.dismiss()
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
            topBar = { LeaseHawkTopBar(appTier = state.appTier) },
            bottomBar = {
                LeaseHawkBottomNav(
                    destination = state.destination,
                    onSelectDestination = viewModel::selectDestination,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LeaseHawkMainContent(state = state, viewModel = viewModel, activity = activity)
            }
            LeaseHawkModalSheets(
                state = state,
                viewModel = viewModel,
                onPickDocument = onPickDocument,
                onCapturePhoto = onCapturePhoto,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaseHawkTopBar(appTier: AppTier) {
    val isPro = appTier == AppTier.PRO
    TopAppBar(
        title = {
            Column {
                Text(text = stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = stringResource(if (isPro) R.string.app_subtitle_pro else R.string.app_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        actions = {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (isPro) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.padding(end = 12.dp),
            ) {
                Text(
                    text = stringResource(if (isPro) R.string.tier_badge_pro else R.string.tier_badge_free),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPro) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

@Composable
private fun LeaseHawkBottomNav(
    destination: WorkspaceDestination,
    onSelectDestination: (WorkspaceDestination) -> Unit,
) {
    val folioLabel = stringResource(R.string.nav_folio)
    val inspectorLabel = stringResource(R.string.nav_inspector)
    val proSyncLabel = stringResource(R.string.nav_pro_sync)
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        NavigationBarItem(
            selected = destination == WorkspaceDestination.FOLIO,
            onClick = { onSelectDestination(WorkspaceDestination.FOLIO) },
            icon = { Icon(Icons.Default.AccountBalance, contentDescription = folioLabel) },
            label = { Text(folioLabel) },
            modifier = Modifier.testTag("nav_folio"),
        )
        NavigationBarItem(
            selected = destination == WorkspaceDestination.INSPECTOR,
            onClick = { onSelectDestination(WorkspaceDestination.INSPECTOR) },
            icon = { Icon(Icons.Default.Gavel, contentDescription = inspectorLabel) },
            label = { Text(inspectorLabel) },
            modifier = Modifier.testTag("nav_inspector"),
        )
        NavigationBarItem(
            selected = destination == WorkspaceDestination.PRO_SYNC,
            onClick = { onSelectDestination(WorkspaceDestination.PRO_SYNC) },
            icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = proSyncLabel) },
            label = { Text(proSyncLabel) },
            modifier = Modifier.testTag("nav_pro_sync"),
        )
    }
}

@Composable
private fun LeaseHawkMainContent(
    state: LeaseHawkUiState,
    viewModel: LeaseHawkViewModel,
    activity: Activity?,
) {
    when (state.destination) {
        WorkspaceDestination.FOLIO,
        WorkspaceDestination.INSPECTOR,
        -> {
            LeaseWorkspaceScreen(
                state = state,
                onOpenScanSheet = { viewModel.setScanSheetVisible(true) },
                onLoadSample = viewModel::loadSampleLease,
                onSelectLease = viewModel::selectActiveLease,
                onDeleteLease = viewModel::deleteActiveLease,
                onToggleFee = viewModel::toggleFeeIncluded,
                onSelectFilter = viewModel::setSeverityFilter,
                onSearchChange = viewModel::setSearchQuery,
                onSelectClause = viewModel::selectClause,
                onSaveMarginNote = viewModel::saveClauseMarginNote,
                onToggleBookmark = viewModel::toggleClauseBookmark,
                onRunAiAudit = viewModel::runProAiAudit,
                onExportCsv = viewModel::exportCsv,
                onExportPdf = viewModel::exportBrandedPdfDossier,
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
                    if (activity != null) viewModel.purchasePlan(activity, productId)
                },
                onRestorePurchases = viewModel::restorePurchases,
                onToggleProPreview = viewModel::setProPreviewEnabled,
                onSignInGoogle = { if (activity != null) viewModel.signInWithGoogle(activity) },
                onSignOut = viewModel::signOut,
                onSyncCloud = viewModel::syncToCloud,
                onSetThemeMode = viewModel::setThemeMode,
                onSetDynamicColor = viewModel::setDynamicColor,
                onOpenStateRules = { viewModel.setStateRulesSheetVisible(true) },
            )
        }
    }
}

@Composable
private fun LeaseHawkModalSheets(
    state: LeaseHawkUiState,
    viewModel: LeaseHawkViewModel,
    onPickDocument: (stateCode: String) -> Unit,
    onCapturePhoto: (stateCode: String) -> Unit,
) {
    if (state.showScanSheet) {
        ScanOrPasteLeaseSheet(
            defaultStateCode = state.prefs.defaultStateCode,
            errorMessage = state.errorMessage,
            onDismiss = { viewModel.setScanSheetVisible(false) },
            onAnalyzeText = { name, code, text -> viewModel.analyzeAndSaveLease(name, code, text) },
            onPickDocument = onPickDocument,
            onCapturePhoto = onCapturePhoto,
            onLoadSample = viewModel::loadSampleLease,
        )
    }
    if (state.showCompareSheet) {
        CompareLeasesSheet(
            bundles = state.bundles,
            onSelectLease = viewModel::selectActiveLease,
            onDismiss = { viewModel.setCompareSheetVisible(false) },
        )
    }
    if (state.showStateRulesSheet) {
        StateRulesSheet(
            selectedStateCode = state.prefs.defaultStateCode,
            onSelectDefaultState = viewModel::setDefaultStateCode,
            onDismiss = { viewModel.setStateRulesSheetVisible(false) },
        )
    }
}
