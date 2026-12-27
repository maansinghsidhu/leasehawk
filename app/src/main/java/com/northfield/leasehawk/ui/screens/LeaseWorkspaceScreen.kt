package com.northfield.leasehawk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.leasehawk.R
import com.northfield.leasehawk.domain.AiAuditResult
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.domain.ClauseSeverity
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseClause
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import com.northfield.leasehawk.domain.StateLeaseRules
import com.northfield.leasehawk.ui.components.LeaseTrueCostCanvas
import com.northfield.leasehawk.ui.state.LeaseHawkUiState
import com.northfield.leasehawk.ui.state.SeverityFilter
import com.northfield.leasehawk.ui.state.WorkspaceDestination
import com.northfield.leasehawk.ui.theme.TabularNumericStyle

@Composable
fun LeaseWorkspaceScreen(
    state: LeaseHawkUiState,
    onOpenScanSheet: () -> Unit,
    onLoadSample: (Int) -> Unit,
    onSelectLease: (String) -> Unit,
    onDeleteLease: (String) -> Unit,
    onToggleFee: (String, Boolean) -> Unit,
    onSelectFilter: (SeverityFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectClause: (String, Boolean) -> Unit,
    onSaveMarginNote: (String, String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
    onRunAiAudit: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenCompareSheet: () -> Unit,
    onOpenStateRulesSheet: () -> Unit,
    onRetryError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.isLoading && state.bundles.isEmpty() -> LoadingFolioState(modifier)
        state.errorMessage != null && state.bundles.isEmpty() -> {
            ErrorFolioState(message = state.errorMessage, onRetry = onRetryError, modifier = modifier)
        }
        state.activeBundle == null -> {
            EmptyFolioState(
                onOpenScanSheet = onOpenScanSheet,
                onLoadSample = { onLoadSample(0) },
                onOpenStateRules = onOpenStateRulesSheet,
                modifier = modifier,
            )
        }
        else -> PopulatedWorkspace(
            state = state,
            active = state.activeBundle,
            onOpenScanSheet = onOpenScanSheet,
            onSelectLease = onSelectLease,
            onDeleteLease = onDeleteLease,
            onToggleFee = onToggleFee,
            onSelectFilter = onSelectFilter,
            onSearchChange = onSearchChange,
            onSelectClause = onSelectClause,
            onSaveMarginNote = onSaveMarginNote,
            onToggleBookmark = onToggleBookmark,
            onRunAiAudit = onRunAiAudit,
            onExportCsv = onExportCsv,
            onExportPdf = onExportPdf,
            onOpenCompareSheet = onOpenCompareSheet,
            onOpenStateRulesSheet = onOpenStateRulesSheet,
            modifier = modifier,
        )
    }
}

@Composable
private fun PopulatedWorkspace(
    state: LeaseHawkUiState,
    active: LeaseAnalysisBundle,
    onOpenScanSheet: () -> Unit,
    onSelectLease: (String) -> Unit,
    onDeleteLease: (String) -> Unit,
    onToggleFee: (String, Boolean) -> Unit,
    onSelectFilter: (SeverityFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectClause: (String, Boolean) -> Unit,
    onSaveMarginNote: (String, String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
    onRunAiAudit: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenCompareSheet: () -> Unit,
    onOpenStateRulesSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitPane = maxWidth >= 700.dp
        if (isSplitPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                RedFlagRailPane(
                    state = state,
                    active = active,
                    isSplitPane = true,
                    onOpenScanSheet = onOpenScanSheet,
                    onSelectLease = onSelectLease,
                    onToggleFee = onToggleFee,
                    onSelectFilter = onSelectFilter,
                    onSearchChange = onSearchChange,
                    onSelectClause = { id -> onSelectClause(id, false) },
                    onOpenCompareSheet = onOpenCompareSheet,
                    onOpenStateRulesSheet = onOpenStateRulesSheet,
                    modifier = Modifier.weight(0.45f),
                )
                ClauseInspectorPane(
                    bundle = active,
                    clause = state.selectedClause,
                    aiAudit = state.activeAiAudit,
                    isAiRunning = state.isAiRunning,
                    appTier = state.appTier,
                    onSaveMarginNote = onSaveMarginNote,
                    onToggleBookmark = onToggleBookmark,
                    onRunAiAudit = onRunAiAudit,
                    onExportCsv = onExportCsv,
                    onExportPdf = onExportPdf,
                    onDeleteLease = { onDeleteLease(active.document.id) },
                    modifier = Modifier.weight(0.55f),
                )
            }
        } else if (state.destination == WorkspaceDestination.INSPECTOR) {
            ClauseInspectorPane(
                bundle = active,
                clause = state.selectedClause,
                aiAudit = state.activeAiAudit,
                isAiRunning = state.isAiRunning,
                appTier = state.appTier,
                onSaveMarginNote = onSaveMarginNote,
                onToggleBookmark = onToggleBookmark,
                onRunAiAudit = onRunAiAudit,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf,
                onDeleteLease = { onDeleteLease(active.document.id) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        } else {
            RedFlagRailPane(
                state = state,
                active = active,
                isSplitPane = false,
                onOpenScanSheet = onOpenScanSheet,
                onSelectLease = onSelectLease,
                onToggleFee = onToggleFee,
                onSelectFilter = onSelectFilter,
                onSearchChange = onSearchChange,
                onSelectClause = { id -> onSelectClause(id, true) },
                onOpenCompareSheet = onOpenCompareSheet,
                onOpenStateRulesSheet = onOpenStateRulesSheet,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun LoadingFolioState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = stringResource(R.string.loading_clauses), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ErrorFolioState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.error_open_lease_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.action_try_again)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyFolioState(
    onOpenScanSheet: () -> Unit,
    onLoadSample: () -> Unit,
    onOpenStateRules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.hero_overline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.hero_headline),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.hero_body_detailed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onOpenScanSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("btn_new_scan"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.cta_new_audit))
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onLoadSample,
                        modifier = Modifier.testTag("btn_load_sample_oakridge"),
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.cta_sample_lease))
                    }
                    OutlinedButton(
                        onClick = onOpenStateRules,
                        modifier = Modifier.testTag("btn_state_rules"),
                    ) {
                        Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.cta_state_caps))
                    }
                }
            }
        }
    }
}

@Composable
private fun RedFlagRailPane(
    state: LeaseHawkUiState,
    active: LeaseAnalysisBundle,
    isSplitPane: Boolean,
    onOpenScanSheet: () -> Unit,
    onSelectLease: (String) -> Unit,
    onToggleFee: (String, Boolean) -> Unit,
    onSelectFilter: (SeverityFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectClause: (String) -> Unit,
    onOpenCompareSheet: () -> Unit,
    onOpenStateRulesSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.testTag("rail_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FolioSelectorBar(
                bundles = state.bundles,
                active = active,
                onSelectLease = onSelectLease,
                onOpenScanSheet = onOpenScanSheet,
                onOpenCompareSheet = onOpenCompareSheet,
                onOpenStateRulesSheet = onOpenStateRulesSheet,
            )
        }
        item {
            LeaseTrueCostCanvas(
                summary = active.summary,
                fees = active.fees,
                onToggleFee = onToggleFee,
            )
        }
        item { FolioDeadlineStrip(bundle = active) }
        item {
            val searchCd = stringResource(R.string.search_clauses_cd)
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_clauses_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = searchCd) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_clause_search"),
            )
        }
        item {
            SeverityFilterBar(
                selectedFilter = state.severityFilter,
                onSelectFilter = onSelectFilter,
            )
        }
        if (state.filteredClauses.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.empty_filtered_clauses),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            itemsIndexed(state.filteredClauses, key = { _, clause -> clause.id }) { index, clause ->
                RedFlagClauseRow(
                    clause = clause,
                    isSelected = isSplitPane && state.selectedClause?.id == clause.id,
                    onClick = { onSelectClause(clause.id) },
                    modifier = Modifier.testTag("clause_row_$index"),
                )
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolioSelectorBar(
    bundles: List<LeaseAnalysisBundle>,
    active: LeaseAnalysisBundle,
    onSelectLease: (String) -> Unit,
    onOpenScanSheet: () -> Unit,
    onOpenCompareSheet: () -> Unit,
    onOpenStateRulesSheet: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        bundles.forEach { bundle ->
            val selected = bundle.document.id == active.document.id
            FilterChip(
                selected = selected,
                onClick = { onSelectLease(bundle.document.id) },
                label = {
                    Text(
                        text = stringResource(
                            R.string.folio_chip_title,
                            bundle.document.propertyName,
                            bundle.document.stateCode,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
        OutlinedButton(onClick = onOpenScanSheet, modifier = Modifier.testTag("btn_new_scan")) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_new_audit))
        }
        OutlinedButton(onClick = onOpenCompareSheet, modifier = Modifier.testTag("btn_compare_leases")) {
            Icon(
                Icons.AutoMirrored.Filled.CompareArrows,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_compare))
        }
        OutlinedButton(onClick = onOpenStateRulesSheet, modifier = Modifier.testTag("btn_state_rules")) {
            Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_state_rules_short, active.stateRule.stateCode))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeverityFilterBar(
    selectedFilter: SeverityFilter,
    onSelectFilter: (SeverityFilter) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SeverityFilter.entries.forEach { filter ->
            val tag = when (filter) {
                SeverityFilter.ALL -> "filter_all"
                SeverityFilter.CRITICAL -> "filter_critical"
                SeverityFilter.WARNING -> "filter_warning"
                SeverityFilter.INFO -> "filter_info"
            }
            val labelRes = when (filter) {
                SeverityFilter.ALL -> R.string.filter_all
                SeverityFilter.CRITICAL -> R.string.filter_critical
                SeverityFilter.WARNING -> R.string.filter_warning
                SeverityFilter.INFO -> R.string.filter_info
            }
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag(tag),
            )
        }
    }
}

@Composable
private fun FolioDeadlineStrip(bundle: LeaseAnalysisBundle) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.deadline_strip_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val daysLeft = bundle.summary.daysUntilNoticeDeadline.coerceAtLeast(0)
                Text(
                    text = stringResource(
                        R.string.deadline_days_left,
                        daysLeft,
                        bundle.summary.noticeDeadlineIso,
                    ),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumericStyle),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.deposit_ratio_overline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.deposit_ratio_value, bundle.summary.depositToRentRatio),
                    style = MaterialTheme.typography.titleSmall.merge(TabularNumericStyle),
                    color = if (bundle.summary.depositExceedsStateCap) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                )
            }
        }
    }
}

@Composable
private fun RedFlagClauseRow(
    clause: LeaseClause,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val railColor: Color = when (clause.severity) {
        ClauseSeverity.CRITICAL -> MaterialTheme.colorScheme.error
        ClauseSeverity.WARNING -> MaterialTheme.colorScheme.primary
        ClauseSeverity.INFO -> MaterialTheme.colorScheme.tertiary
    }
    val bgColor = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(railColor),
            )
            Column(modifier = Modifier.weight(1f).padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.clause_header_tag,
                            clause.severity.label.uppercase(),
                            clause.category.title,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = railColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (clause.isBookmarked) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = stringResource(R.string.cd_bookmarked),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = clause.title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = clause.plainEnglishSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClauseInspectorPane(
    bundle: LeaseAnalysisBundle,
    clause: LeaseClause?,
    aiAudit: AiAuditResult?,
    isAiRunning: Boolean,
    appTier: AppTier,
    onSaveMarginNote: (String, String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
    onRunAiAudit: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onDeleteLease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        DeleteFolioDialog(
            propertyName = bundle.document.propertyName,
            onConfirm = {
                confirmDelete = false
                onDeleteLease()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InspectorActionCard(
            bundle = bundle,
            isAiRunning = isAiRunning,
            appTier = appTier,
            onRunAiAudit = onRunAiAudit,
            onExportCsv = onExportCsv,
            onExportPdf = onExportPdf,
            onRequestDelete = { confirmDelete = true },
        )

        if (aiAudit != null) {
            AiAuditResultCard(aiAudit = aiAudit)
        }
        if (clause != null) {
            ClauseDetailCard(
                clause = clause,
                onSaveMarginNote = onSaveMarginNote,
                onToggleBookmark = onToggleBookmark,
            )
        }
        Text(
            text = stringResource(R.string.legal_disclaimer_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorActionCard(
    bundle: LeaseAnalysisBundle,
    isAiRunning: Boolean,
    appTier: AppTier,
    onRunAiAudit: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.inspector_folio_header,
                            bundle.stateRule.stateName.uppercase(),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = bundle.document.propertyName, style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_folio),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onRunAiAudit,
                    enabled = !isAiRunning,
                    modifier = Modifier.testTag("btn_run_ai_audit"),
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (appTier == AppTier.PRO) {
                                R.string.btn_run_gemini_ai
                            } else {
                                R.string.btn_ai_audit_pro_gate
                            },
                        ),
                    )
                }
                OutlinedButton(onClick = onExportCsv, modifier = Modifier.testTag("btn_export_csv")) {
                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_csv_checklist))
                }
                OutlinedButton(onClick = onExportPdf, modifier = Modifier.testTag("btn_export_pdf")) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (appTier == AppTier.PRO) R.string.btn_pdf_dossier else R.string.btn_pdf_pro_gate,
                        ),
                    )
                }
            }
            if (isAiRunning) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DeleteFolioDialog(
    propertyName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_title)) },
        text = { Text(stringResource(R.string.dialog_delete_body, propertyName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ClauseDetailCard(
    clause: LeaseClause,
    onSaveMarginNote: (String, String) -> Unit,
    onToggleBookmark: (String, Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ClauseDetailHeader(clause = clause, onToggleBookmark = onToggleBookmark)
            Text(text = clause.title, style = MaterialTheme.typography.headlineSmall)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.clause_excerpt_overline),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.clause_quoted_excerpt, clause.verbatimExcerpt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(text = stringResource(R.string.clause_plain_meaning), style = MaterialTheme.typography.titleSmall)
            Text(
                text = clause.plainEnglishSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ClauseStatutoryAndRedlineBoxes(clause = clause)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ClauseNoteEditor(clause = clause, onSaveMarginNote = onSaveMarginNote)
        }
    }
}

@Composable
private fun ClauseDetailHeader(
    clause: LeaseClause,
    onToggleBookmark: (String, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(
                R.string.clause_header_tag,
                clause.severity.label.uppercase(),
                clause.category.title,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        val bookmarkCd = stringResource(
            if (clause.isBookmarked) R.string.cd_remove_bookmark else R.string.cd_bookmark_clause,
        )
        IconButton(
            onClick = { onToggleBookmark(clause.id, !clause.isBookmarked) },
            modifier = Modifier.testTag("btn_bookmark_clause"),
        ) {
            Icon(
                imageVector = if (clause.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = bookmarkCd,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ClauseStatutoryAndRedlineBoxes(clause: LeaseClause) {
    if (clause.statutoryReference.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.clause_statute_note, clause.statutoryReference),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
    if (clause.suggestedRedline.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.clause_redline_overline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = clause.suggestedRedline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ClauseNoteEditor(
    clause: LeaseClause,
    onSaveMarginNote: (String, String) -> Unit,
) {
    var noteDraft by rememberSaveable(clause.id, clause.userMarginNote) {
        mutableStateOf(clause.userMarginNote)
    }
    OutlinedTextField(
        value = noteDraft,
        onValueChange = { noteDraft = it },
        label = { Text(stringResource(R.string.clause_margin_note_label)) },
        placeholder = { Text(stringResource(R.string.clause_margin_note_placeholder)) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("input_margin_note"),
        minLines = 2,
        maxLines = 4,
    )
    Button(
        onClick = { onSaveMarginNote(clause.id, noteDraft) },
        modifier = Modifier.testTag("btn_save_margin_note"),
    ) {
        Text(stringResource(R.string.btn_save_margin_note))
    }
}

@Composable
private fun AiAuditResultCard(aiAudit: AiAuditResult) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_ai_audit_result"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(
                    if (aiAudit.generatedByLiveModel) {
                        R.string.ai_card_overline_live
                    } else {
                        R.string.ai_card_overline_fallback
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = aiAudit.summaryVerdict,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(text = stringResource(R.string.ai_card_email_title), style = MaterialTheme.typography.titleSmall)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = aiAudit.landlordNegotiationEmail,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScanOrPasteLeaseSheet(
    defaultStateCode: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onAnalyzeText: (propertyName: String, stateCode: String, rawText: String) -> Unit,
    onPickDocument: (stateCode: String) -> Unit,
    onCapturePhoto: (stateCode: String) -> Unit,
    onLoadSample: (Int) -> Unit,
) {
    var propertyName by rememberSaveable { mutableStateOf("") }
    var stateCode by rememberSaveable { mutableStateOf(defaultStateCode) }
    var rawText by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stringResource(R.string.sheet_new_audit_title), style = MaterialTheme.typography.headlineSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { onPickDocument(stateCode) }, modifier = Modifier.testTag("btn_pick_pdf")) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_import_pdf_image))
                }
                OutlinedButton(onClick = { onCapturePhoto(stateCode) }, modifier = Modifier.testTag("btn_camera_ocr")) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_scan_photo))
                }
                TextButton(onClick = { onLoadSample(0) }, modifier = Modifier.testTag("btn_sheet_sample")) {
                    Text(stringResource(R.string.btn_use_sample_lease))
                }
            }
            LeaseSheetTextFields(
                propertyName = propertyName,
                stateCode = stateCode,
                rawText = rawText,
                onPropertyChange = { propertyName = it },
                onStateChange = { stateCode = it.uppercase().take(2) },
                onRawTextChange = { rawText = it },
            )
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val defaultPropertyName = stringResource(R.string.default_property_name)
            Button(
                onClick = {
                    onAnalyzeText(
                        propertyName.ifBlank { defaultPropertyName },
                        stateCode.ifBlank { defaultStateCode },
                        rawText,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_analyze_lease"),
            ) {
                Text(stringResource(R.string.btn_analyze_offline))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LeaseSheetTextFields(
    propertyName: String,
    stateCode: String,
    rawText: String,
    onPropertyChange: (String) -> Unit,
    onStateChange: (String) -> Unit,
    onRawTextChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = propertyName,
            onValueChange = onPropertyChange,
            label = { Text(stringResource(R.string.field_property_label)) },
            placeholder = { Text(stringResource(R.string.field_property_placeholder)) },
            singleLine = true,
            modifier = Modifier
                .weight(1.7f)
                .testTag("input_property_name"),
        )
        OutlinedTextField(
            value = stateCode,
            onValueChange = onStateChange,
            label = { Text(stringResource(R.string.field_state_label)) },
            singleLine = true,
            modifier = Modifier
                .weight(0.7f)
                .testTag("select_state_code"),
        )
    }
    OutlinedTextField(
        value = rawText,
        onValueChange = onRawTextChange,
        label = { Text(stringResource(R.string.field_lease_text_label)) },
        placeholder = { Text(stringResource(R.string.field_lease_text_placeholder)) },
        minLines = 5,
        maxLines = 9,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("input_lease_text"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareLeasesSheet(
    bundles: List<LeaseAnalysisBundle>,
    onSelectLease: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = stringResource(R.string.sheet_compare_title), style = MaterialTheme.typography.headlineSmall)
            if (bundles.isEmpty()) {
                Text(stringResource(R.string.sheet_compare_empty))
            } else {
                bundles.forEach { bundle ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectLease(bundle.document.id)
                                onDismiss()
                            },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.folio_chip_title,
                                        bundle.document.propertyName,
                                        bundle.document.stateCode,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = stringResource(R.string.compare_risk_label, bundle.summary.leaseRiskIndex),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val eff = LeaseImportSanitizer.formatDollars(bundle.summary.effectiveMonthlyCostCents)
                            val base = LeaseImportSanitizer.formatDollars(bundle.summary.baseRentCents)
                            val ratio = bundle.summary.depositToRentRatio
                            Text(
                                text = stringResource(R.string.compare_effective_line, eff, base, ratio),
                                style = MaterialTheme.typography.bodySmall.merge(TabularNumericStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.btn_close))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateRulesSheet(
    selectedStateCode: String,
    onSelectDefaultState: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            StateLeaseRules.allRules
        } else {
            StateLeaseRules.allRules.filter {
                it.stateName.contains(q, ignoreCase = true) || it.stateCode.contains(q, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_state_rules_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.field_filter_state_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(filtered, key = { _, rule -> rule.stateCode }) { _, rule ->
                    val isDefault = rule.stateCode == selectedStateCode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDefault) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectDefaultState(rule.stateCode)
                                onDismiss()
                            },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.state_rule_row_title,
                                    rule.stateName,
                                    rule.stateCode,
                                    rule.depositReturnDays,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = rule.statuteSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
