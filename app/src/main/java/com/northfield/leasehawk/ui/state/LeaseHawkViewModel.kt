package com.northfield.leasehawk.ui.state

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.northfield.leasehawk.data.ai.LeaseAiRepository
import com.northfield.leasehawk.data.billing.BillingUiState
import com.northfield.leasehawk.data.billing.EntitlementRepository
import com.northfield.leasehawk.data.db.LeaseRepository
import com.northfield.leasehawk.data.export.ExportArtifact
import com.northfield.leasehawk.data.export.LeaseDossierExporter
import com.northfield.leasehawk.data.ocr.LeaseDocumentExtractor
import com.northfield.leasehawk.data.prefs.PreferencesRepository
import com.northfield.leasehawk.data.prefs.ThemeMode
import com.northfield.leasehawk.data.prefs.UserPrefsSnapshot
import com.northfield.leasehawk.data.sync.CloudAccountState
import com.northfield.leasehawk.data.sync.CloudSyncRepository
import com.northfield.leasehawk.domain.AiAuditResult
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.domain.ClauseSeverity
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseAnalyzerEngine
import com.northfield.leasehawk.domain.LeaseClause
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

enum class WorkspaceDestination {
    FOLIO,
    INSPECTOR,
    PRO_SYNC,
}

enum class SeverityFilter(val label: String) {
    ALL("All"),
    CRITICAL("Critical"),
    WARNING("Warning"),
    INFO("Info"),
}

private data class LocalUiFlags(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val destination: WorkspaceDestination = WorkspaceDestination.FOLIO,
    val severityFilter: SeverityFilter = SeverityFilter.ALL,
    val selectedClauseId: String? = null,
    val searchQuery: String = "",
    val showScanSheet: Boolean = false,
    val showCompareSheet: Boolean = false,
    val showStateRulesSheet: Boolean = false,
    val isAiRunning: Boolean = false,
    val snackbarMessage: String? = null,
    val lastSharedPageImages: List<ByteArray> = emptyList(),
    val pendingShareArtifact: ExportArtifact? = null,
)

data class LeaseHawkUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val bundles: List<LeaseAnalysisBundle> = emptyList(),
    val activeBundle: LeaseAnalysisBundle? = null,
    val filteredClauses: List<LeaseClause> = emptyList(),
    val selectedClause: LeaseClause? = null,
    val destination: WorkspaceDestination = WorkspaceDestination.FOLIO,
    val severityFilter: SeverityFilter = SeverityFilter.ALL,
    val searchQuery: String = "",
    val appTier: AppTier = AppTier.FREE,
    val prefs: UserPrefsSnapshot = UserPrefsSnapshot(),
    val billingState: BillingUiState = BillingUiState(),
    val accountState: CloudAccountState = CloudAccountState(),
    val activeAiAudit: AiAuditResult? = null,
    val isAiRunning: Boolean = false,
    val showScanSheet: Boolean = false,
    val showCompareSheet: Boolean = false,
    val showStateRulesSheet: Boolean = false,
    val snackbarMessage: String? = null,
    val pendingShareArtifact: ExportArtifact? = null,
)

class LeaseHawkViewModel(
    private val leaseRepository: LeaseRepository,
    private val preferencesRepository: PreferencesRepository,
    private val entitlementRepository: EntitlementRepository,
    private val aiRepository: LeaseAiRepository,
    private val cloudSyncRepository: CloudSyncRepository,
    private val documentExtractor: LeaseDocumentExtractor?,
    private val dossierExporter: LeaseDossierExporter?,
    private val onWidgetSyncRequested: suspend () -> Unit = {},
) : ViewModel() {

    private val localFlags = MutableStateFlow(LocalUiFlags())
    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val uiState: StateFlow<LeaseHawkUiState> = combine(
        leaseRepository.observeBundles(),
        preferencesRepository.observePreferences(),
        entitlementRepository.currentTier,
        entitlementRepository.billingState,
        cloudSyncRepository.accountState,
        localFlags,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val bundles = values[0] as List<LeaseAnalysisBundle>
        val prefs = values[1] as UserPrefsSnapshot
        val tier = values[2] as AppTier
        val billing = values[3] as BillingUiState
        val account = values[4] as CloudAccountState
        val flags = values[5] as LocalUiFlags

        val activeBundle = bundles.firstOrNull { it.document.id == prefs.activeLeaseId }
            ?: bundles.firstOrNull()

        val filteredClauses = activeBundle?.clauses.orEmpty().filter { clause ->
            val matchesSeverity = when (flags.severityFilter) {
                SeverityFilter.ALL -> true
                SeverityFilter.CRITICAL -> clause.severity == ClauseSeverity.CRITICAL
                SeverityFilter.WARNING -> clause.severity == ClauseSeverity.WARNING
                SeverityFilter.INFO -> clause.severity == ClauseSeverity.INFO
            }
            val q = flags.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                clause.title.contains(q, ignoreCase = true) ||
                clause.plainEnglishSummary.contains(q, ignoreCase = true) ||
                clause.verbatimExcerpt.contains(q, ignoreCase = true)
            matchesSeverity && matchesQuery
        }

        val selectedClause = filteredClauses.firstOrNull { it.id == flags.selectedClauseId }
            ?: activeBundle?.clauses?.firstOrNull { it.id == flags.selectedClauseId }
            ?: filteredClauses.firstOrNull()
            ?: activeBundle?.clauses?.firstOrNull()

        val aiAudit = activeBundle?.document?.aiAuditJson?.let { raw ->
            runCatching { jsonCodec.decodeFromString(AiAuditResult.serializer(), raw) }.getOrNull()
        }

        LeaseHawkUiState(
            isLoading = flags.isLoading,
            errorMessage = flags.errorMessage,
            bundles = bundles,
            activeBundle = activeBundle,
            filteredClauses = filteredClauses,
            selectedClause = selectedClause,
            destination = flags.destination,
            severityFilter = flags.severityFilter,
            searchQuery = flags.searchQuery,
            appTier = tier,
            prefs = prefs,
            billingState = billing,
            accountState = account,
            activeAiAudit = aiAudit,
            isAiRunning = flags.isAiRunning,
            showScanSheet = flags.showScanSheet,
            showCompareSheet = flags.showCompareSheet,
            showStateRulesSheet = flags.showStateRulesSheet,
            snackbarMessage = flags.snackbarMessage,
            pendingShareArtifact = flags.pendingShareArtifact,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LeaseHawkUiState(),
    )

    init {
        entitlementRepository.startConnection()
        cloudSyncRepository.refreshAuthState()
    }

    fun selectDestination(destination: WorkspaceDestination) {
        localFlags.update { it.copy(destination = destination) }
    }

    fun setSeverityFilter(filter: SeverityFilter) {
        localFlags.update { it.copy(severityFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        localFlags.update { it.copy(searchQuery = query) }
    }

    fun selectClause(clauseId: String, jumpToInspector: Boolean = false) {
        localFlags.update {
            it.copy(
                selectedClauseId = clauseId,
                destination = if (jumpToInspector) WorkspaceDestination.INSPECTOR else it.destination,
            )
        }
    }

    fun setScanSheetVisible(visible: Boolean) {
        localFlags.update { it.copy(showScanSheet = visible, errorMessage = null) }
    }

    fun setCompareSheetVisible(visible: Boolean) {
        localFlags.update { it.copy(showCompareSheet = visible) }
    }

    fun setStateRulesSheetVisible(visible: Boolean) {
        localFlags.update { it.copy(showStateRulesSheet = visible) }
    }

    fun dismissSnackbar() {
        localFlags.update { it.copy(snackbarMessage = null, errorMessage = null) }
    }

    fun clearPendingShareArtifact() {
        localFlags.update { it.copy(pendingShareArtifact = null) }
    }

    fun selectActiveLease(leaseId: String) {
        viewModelScope.launch {
            preferencesRepository.setActiveLeaseId(leaseId)
            localFlags.update { it.copy(selectedClauseId = null) }
            onWidgetSyncRequested()
        }
    }

    fun analyzeAndSaveLease(
        propertyName: String,
        stateCode: String,
        rawText: String,
        sourceType: String = "TEXT",
    ) {
        if (rawText.isBlank()) {
            localFlags.update { it.copy(errorMessage = "Paste lease text or load a sample before analyzing.") }
            return
        }
        viewModelScope.launch {
            localFlags.update { it.copy(isLoading = true, errorMessage = null) }
            val bundle = LeaseAnalyzerEngine.analyzeRawLease(
                rawText = rawText,
                propertyName = propertyName,
                stateCode = stateCode,
                sourceType = sourceType,
            )
            leaseRepository.saveBundle(bundle)
            preferencesRepository.setActiveLeaseId(bundle.document.id)
            preferencesRepository.setDefaultStateCode(bundle.document.stateCode)
            onWidgetSyncRequested()
            localFlags.update {
                it.copy(
                    isLoading = false,
                    showScanSheet = false,
                    selectedClauseId = bundle.clauses.firstOrNull()?.id,
                    destination = WorkspaceDestination.FOLIO,
                    snackbarMessage = "Audited ${bundle.document.propertyName}: " +
                        "Risk ${bundle.summary.leaseRiskIndex}/100.",
                )
            }
        }
    }

    fun loadSampleLease(index: Int = 0) {
        val sample = LeaseAnalyzerEngine.sampleLeases().getOrElse(index) {
            LeaseAnalyzerEngine.sampleLeases().first()
        }
        analyzeAndSaveLease(
            propertyName = sample.propertyName,
            stateCode = sample.stateCode,
            rawText = sample.rawText,
            sourceType = "SAMPLE",
        )
    }

    fun importUriDocument(uri: Uri, stateCode: String) {
        val extractor = documentExtractor ?: return
        viewModelScope.launch {
            localFlags.update { it.copy(isLoading = true, errorMessage = null) }
            extractor.extractFromUri(uri)
                .onSuccess { payload ->
                    val nameHint = uri.lastPathSegment
                        ?.substringAfterLast('/')
                        ?.substringBeforeLast('.')
                        ?.take(42)
                        ?: "Imported Lease Folio"
                    val bundle = LeaseAnalyzerEngine.analyzeRawLease(
                        rawText = payload.extractedText,
                        propertyName = nameHint,
                        stateCode = stateCode,
                        sourceType = payload.sourceType,
                    )
                    leaseRepository.saveBundle(bundle)
                    preferencesRepository.setActiveLeaseId(bundle.document.id)
                    onWidgetSyncRequested()
                    localFlags.update {
                        it.copy(
                            isLoading = false,
                            showScanSheet = false,
                            lastSharedPageImages = payload.pageImagesJpeg,
                            selectedClauseId = bundle.clauses.firstOrNull()?.id,
                            snackbarMessage = "Extracted ${bundle.clauses.size} clauses from ${payload.sourceType}.",
                        )
                    }
                }
                .onFailure { err ->
                    localFlags.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Failed to read lease document.",
                        )
                    }
                }
        }
    }

    fun importCameraBitmap(bitmap: Bitmap, stateCode: String) {
        val extractor = documentExtractor ?: return
        viewModelScope.launch {
            localFlags.update { it.copy(isLoading = true, errorMessage = null) }
            extractor.extractFromBitmap(bitmap)
                .onSuccess { payload ->
                    val bundle = LeaseAnalyzerEngine.analyzeRawLease(
                        rawText = payload.extractedText,
                        propertyName = "Scanned Lease Photo",
                        stateCode = stateCode,
                        sourceType = payload.sourceType,
                    )
                    leaseRepository.saveBundle(bundle)
                    preferencesRepository.setActiveLeaseId(bundle.document.id)
                    onWidgetSyncRequested()
                    localFlags.update {
                        it.copy(
                            isLoading = false,
                            showScanSheet = false,
                            lastSharedPageImages = payload.pageImagesJpeg,
                            selectedClauseId = bundle.clauses.firstOrNull()?.id,
                            snackbarMessage = "Photo OCR complete: Risk ${bundle.summary.leaseRiskIndex}/100.",
                        )
                    }
                }
                .onFailure { err ->
                    localFlags.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Camera OCR could not detect text.",
                        )
                    }
                }
        }
    }

    fun toggleFeeIncluded(feeId: String, included: Boolean) {
        val leaseId = uiState.value.activeBundle?.document?.id ?: return
        viewModelScope.launch {
            leaseRepository.toggleFeeIncluded(leaseId, feeId, included)
            onWidgetSyncRequested()
        }
    }

    fun saveClauseMarginNote(clauseId: String, note: String) {
        viewModelScope.launch {
            leaseRepository.updateMarginNote(clauseId, note)
            localFlags.update { it.copy(snackbarMessage = "Margin note saved to folio.") }
        }
    }

    fun toggleClauseBookmark(clauseId: String, bookmarked: Boolean) {
        viewModelScope.launch {
            leaseRepository.toggleClauseBookmark(clauseId, bookmarked)
        }
    }

    fun deleteActiveLease(leaseId: String) {
        viewModelScope.launch {
            leaseRepository.deleteLease(leaseId)
            onWidgetSyncRequested()
            localFlags.update { it.copy(snackbarMessage = "Lease folio removed.") }
        }
    }

    fun runProAiAudit() {
        val state = uiState.value
        val bundle = state.activeBundle ?: return
        if (state.appTier != AppTier.PRO) {
            localFlags.update {
                it.copy(
                    destination = WorkspaceDestination.PRO_SYNC,
                    snackbarMessage = "Unlock LeaseHawk Pro (or enable Pro Preview) for Gemini 2.5 Flash AI Audit.",
                )
            }
            return
        }
        viewModelScope.launch {
            localFlags.update { it.copy(isAiRunning = true, errorMessage = null) }
            val result = aiRepository.runClauseAudit(bundle, localFlags.value.lastSharedPageImages)
            val encoded = jsonCodec.encodeToString(AiAuditResult.serializer(), result)
            leaseRepository.saveAiAudit(bundle.document.id, encoded)
            localFlags.update {
                it.copy(
                    isAiRunning = false,
                    snackbarMessage = if (result.generatedByLiveModel) {
                        "Gemini 2.5 Flash audit complete."
                    } else {
                        "Offline Pro clause audit & landlord redlines generated."
                    },
                )
            }
        }
    }

    fun exportCsv() {
        val exporter = dossierExporter ?: return
        val bundle = uiState.value.activeBundle ?: return
        viewModelScope.launch {
            runCatching { exporter.exportCsv(bundle) }
                .onSuccess { artifact ->
                    localFlags.update {
                        it.copy(
                            pendingShareArtifact = artifact,
                            snackbarMessage = "CSV checklist exported: ${artifact.label}",
                        )
                    }
                }
                .onFailure { err ->
                    localFlags.update { it.copy(errorMessage = err.localizedMessage) }
                }
        }
    }

    fun exportBrandedPdfDossier() {
        val exporter = dossierExporter ?: return
        val state = uiState.value
        val bundle = state.activeBundle ?: return
        if (state.appTier != AppTier.PRO) {
            localFlags.update {
                it.copy(
                    destination = WorkspaceDestination.PRO_SYNC,
                    snackbarMessage = "Branded PDF Audit Dossier is a Pro feature. Toggle Pro Preview or upgrade.",
                )
            }
            return
        }
        viewModelScope.launch {
            runCatching { exporter.exportBrandedPdfDossier(bundle, state.activeAiAudit) }
                .onSuccess { artifact ->
                    localFlags.update {
                        it.copy(
                            pendingShareArtifact = artifact,
                            snackbarMessage = "PDF Dossier generated: ${artifact.label}",
                        )
                    }
                }
                .onFailure { err ->
                    localFlags.update { it.copy(errorMessage = err.localizedMessage) }
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setDefaultStateCode(code: String) {
        viewModelScope.launch { preferencesRepository.setDefaultStateCode(code) }
    }

    fun setProPreviewEnabled(enabled: Boolean) {
        viewModelScope.launch { entitlementRepository.setProPreviewEnabled(enabled) }
    }

    fun purchasePlan(activity: Activity, productId: String) {
        entitlementRepository.launchPurchase(activity, productId)
    }

    fun restorePurchases() {
        entitlementRepository.restorePurchases()
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch { cloudSyncRepository.signInWithGoogle(activity) }
    }

    fun signOut() {
        viewModelScope.launch { cloudSyncRepository.signOut() }
    }

    fun syncToCloud() {
        val state = uiState.value
        if (state.appTier != AppTier.PRO) {
            localFlags.update { it.copy(snackbarMessage = "Cloud backup sync requires LeaseHawk Pro.") }
            return
        }
        viewModelScope.launch {
            cloudSyncRepository.syncBundlesToCloud(state.bundles)
                .onSuccess { count ->
                    localFlags.update { it.copy(snackbarMessage = "Synced $count lease folio(s) to Firestore.") }
                }
                .onFailure { err ->
                    localFlags.update { it.copy(snackbarMessage = err.localizedMessage ?: "Cloud sync unavailable.") }
                }
        }
    }
}
