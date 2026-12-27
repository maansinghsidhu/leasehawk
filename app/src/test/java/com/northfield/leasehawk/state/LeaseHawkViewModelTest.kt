package com.northfield.leasehawk.state

import android.app.Activity
import app.cash.turbine.test
import com.northfield.leasehawk.data.ai.FirebaseLeaseAiRepository
import com.northfield.leasehawk.data.ai.LeaseAiRepository
import com.northfield.leasehawk.data.billing.BillingUiState
import com.northfield.leasehawk.data.billing.EntitlementRepository
import com.northfield.leasehawk.data.db.LeaseRepository
import com.northfield.leasehawk.data.prefs.PreferencesRepository
import com.northfield.leasehawk.data.prefs.ThemeMode
import com.northfield.leasehawk.data.prefs.UserPrefsSnapshot
import com.northfield.leasehawk.data.sync.CloudAccountState
import com.northfield.leasehawk.data.sync.CloudSyncRepository
import com.northfield.leasehawk.domain.AiAuditResult
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseAnalyzerEngine
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel
import com.northfield.leasehawk.ui.state.SeverityFilter
import com.northfield.leasehawk.ui.state.WorkspaceDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LeaseHawkViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `analyzing lease, filtering clauses, saving note, and running pro AI audit updates state`() = runTest {
        val leaseRepo = FakeLeaseRepository()
        val prefsRepo = FakePreferencesRepository()
        val entitlementRepo = FakeEntitlementRepository(prefsRepo)
        val aiRepo = FakeAiRepository()
        val syncRepo = FakeCloudSyncRepository()

        val viewModel = LeaseHawkViewModel(
            leaseRepository = leaseRepo,
            preferencesRepository = prefsRepo,
            entitlementRepository = entitlementRepo,
            aiRepository = aiRepo,
            cloudSyncRepository = syncRepo,
            documentExtractor = null,
            dossierExporter = null,
        )

        viewModel.uiState.test {
            awaitItem() // initial
            viewModel.loadSampleLease(0)
            advanceUntilIdle()

            val populated = expectMostRecentItem()
            assertNotNull(populated.activeBundle)
            assertTrue(populated.filteredClauses.isNotEmpty())
            assertEquals(AppTier.FREE, populated.appTier)

            // Filter by critical only
            viewModel.setSeverityFilter(SeverityFilter.CRITICAL)
            advanceUntilIdle()
            val criticalState = expectMostRecentItem()
            assertTrue(criticalState.filteredClauses.all { it.severity.name == "CRITICAL" })

            // Save margin note
            val firstClause = criticalState.filteredClauses.first()
            viewModel.saveClauseMarginNote(firstClause.id, "Strike deposit excess before signing")
            advanceUntilIdle()
            val notedState = expectMostRecentItem()
            assertEquals(
                "Strike deposit excess before signing",
                notedState.activeBundle!!.clauses.first { it.id == firstClause.id }.userMarginNote,
            )

            // Free user trying AI audit gets routed to PRO_SYNC
            viewModel.runProAiAudit()
            advanceUntilIdle()
            val redirected = expectMostRecentItem()
            assertEquals(WorkspaceDestination.PRO_SYNC, redirected.destination)

            // Enable Pro Preview and run AI audit
            viewModel.setProPreviewEnabled(true)
            advanceUntilIdle()
            viewModel.runProAiAudit()
            advanceUntilIdle()
            val proAudited = expectMostRecentItem()
            assertEquals(AppTier.PRO, proAudited.appTier)
            assertNotNull(proAudited.activeAiAudit)

            cancelAndIgnoreRemainingEvents()
        }
    }
}

class FakeLeaseRepository : LeaseRepository {
    private val bundlesFlow = MutableStateFlow<List<LeaseAnalysisBundle>>(emptyList())

    override fun observeBundles(): Flow<List<LeaseAnalysisBundle>> = bundlesFlow

    override suspend fun saveBundle(bundle: LeaseAnalysisBundle) {
        bundlesFlow.update { current ->
            listOf(bundle) + current.filterNot { it.document.id == bundle.document.id }
        }
    }

    override suspend fun deleteLease(leaseId: String) {
        bundlesFlow.update { current -> current.filterNot { it.document.id == leaseId } }
    }

    override suspend fun toggleFeeIncluded(leaseId: String, feeId: String, included: Boolean) {
        bundlesFlow.update { current ->
            current.map { bundle ->
                if (bundle.document.id != leaseId) {
                    bundle
                } else {
                    val newFees = bundle.fees.map {
                        if (it.id == feeId) it.copy(isIncludedInEffectiveRent = included) else it
                    }
                    LeaseAnalyzerEngine.recomputeBundle(bundle.document, newFees, bundle.clauses)
                }
            }
        }
    }

    override suspend fun updateMarginNote(clauseId: String, note: String) {
        bundlesFlow.update { current ->
            current.map { bundle ->
                val newClauses = bundle.clauses.map {
                    if (it.id == clauseId) it.copy(userMarginNote = note) else it
                }
                bundle.copy(clauses = newClauses)
            }
        }
    }

    override suspend fun toggleClauseBookmark(clauseId: String, bookmarked: Boolean) {
        bundlesFlow.update { current ->
            current.map { bundle ->
                val newClauses = bundle.clauses.map {
                    if (it.id == clauseId) it.copy(isBookmarked = bookmarked) else it
                }
                bundle.copy(clauses = newClauses)
            }
        }
    }

    override suspend fun saveAiAudit(leaseId: String, aiJson: String) {
        bundlesFlow.update { current ->
            current.map { bundle ->
                if (bundle.document.id == leaseId) {
                    bundle.copy(document = bundle.document.copy(aiAuditJson = aiJson))
                } else {
                    bundle
                }
            }
        }
    }
}

class FakePreferencesRepository : PreferencesRepository {
    val state = MutableStateFlow(UserPrefsSnapshot())
    override fun observePreferences(): Flow<UserPrefsSnapshot> = state
    override suspend fun readSnapshot(): UserPrefsSnapshot = state.value
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setDynamicColor(enabled: Boolean) = state.update { it.copy(useDynamicColor = enabled) }
    override suspend fun setDefaultStateCode(code: String) = state.update { it.copy(defaultStateCode = code) }
    override suspend fun setProPreviewEnabled(enabled: Boolean) = state.update { it.copy(proPreviewEnabled = enabled) }
    override suspend fun setActiveLeaseId(leaseId: String?) = state.update { it.copy(activeLeaseId = leaseId) }
    override suspend fun setLastSyncEpoch(epochMs: Long) = state.update { it.copy(lastSyncEpochMs = epochMs) }
}

class FakeEntitlementRepository(
    private val prefsRepo: FakePreferencesRepository,
) : EntitlementRepository {
    override val billingState: StateFlow<BillingUiState> = MutableStateFlow(BillingUiState())
    override val proPreviewEnabled: Flow<Boolean> =
        combine(prefsRepo.state, billingState) { p, _ -> p.proPreviewEnabled }
    override val currentTier: Flow<AppTier> = combine(prefsRepo.state, billingState) { p, b ->
        if (b.hasLivePlayPurchase || p.proPreviewEnabled) AppTier.PRO else AppTier.FREE
    }

    override fun startConnection() = Unit
    override fun refreshEntitlements() = Unit
    override fun launchPurchase(activity: Activity, productId: String) = Unit
    override fun restorePurchases() = Unit
    override suspend fun setProPreviewEnabled(enabled: Boolean) = prefsRepo.setProPreviewEnabled(enabled)
    override fun clearStatusMessage() = Unit
}

class FakeAiRepository : LeaseAiRepository {
    override suspend fun runClauseAudit(
        bundle: LeaseAnalysisBundle,
        pageImagesJpeg: List<ByteArray>,
    ): AiAuditResult = FirebaseLeaseAiRepository.deterministicFallbackAudit(bundle)
}

class FakeCloudSyncRepository : CloudSyncRepository {
    override val accountState: StateFlow<CloudAccountState> = MutableStateFlow(CloudAccountState())
    override fun refreshAuthState() = Unit
    override suspend fun signInWithGoogle(activity: Activity) = Unit
    override suspend fun signOut() = Unit
    override suspend fun syncBundlesToCloud(bundles: List<LeaseAnalysisBundle>): Result<Int> {
        return Result.success(bundles.size)
    }
}
