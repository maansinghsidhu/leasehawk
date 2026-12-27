package com.northfield.leasehawk.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.northfield.leasehawk.domain.AppTier
import com.northfield.leasehawk.state.FakeAiRepository
import com.northfield.leasehawk.state.FakeCloudSyncRepository
import com.northfield.leasehawk.state.FakeEntitlementRepository
import com.northfield.leasehawk.state.FakeLeaseRepository
import com.northfield.leasehawk.state.FakePreferencesRepository
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h915dp")
class LeaseHawkUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTestViewModel(): LeaseHawkViewModel {
        val prefs = FakePreferencesRepository()
        return LeaseHawkViewModel(
            leaseRepository = FakeLeaseRepository(),
            preferencesRepository = prefs,
            entitlementRepository = FakeEntitlementRepository(prefs),
            aiRepository = FakeAiRepository(),
            cloudSyncRepository = FakeCloudSyncRepository(),
            documentExtractor = null,
            dossierExporter = null,
        )
    }

    @Test
    fun coldStartEmptyStateLoadsSampleAndInspectsClause() {
        val vm = createTestViewModel()
        composeRule.setContent {
            LeaseHawkApp(
                viewModel = vm,
                activity = null,
                onPickDocument = {},
                onCapturePhoto = {},
            )
        }

        // Empty state renders primary CTA and sample button without login wall
        composeRule.onNodeWithTag("btn_new_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_load_sample_oakridge").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("canvas_risk_true_cost").fetchSemanticsNodes().isNotEmpty()
        }
        vm.dismissSnackbar()

        // Canvas metrics appear immediately after loading sample
        composeRule.onNodeWithTag("canvas_risk_true_cost").assertIsDisplayed()
        composeRule.onNodeWithTag("metric_effective_rent").assertIsDisplayed()
        composeRule.onNodeWithTag("metric_risk_index").assertIsDisplayed()

        // Scroll LazyColumn rail to filter critical clauses and open first clause into inspector
        composeRule.onNodeWithTag("rail_list").performScrollToNode(hasTestTag("filter_critical"))
        composeRule.onNodeWithTag("filter_critical").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_list").performScrollToNode(hasTestTag("clause_row_0"))
        composeRule.onNodeWithTag("clause_row_0").performClick()
        composeRule.waitForIdle()

        // Save margin note in inspector
        composeRule.onNodeWithTag("input_margin_note").performScrollTo().performTextInput("Request CA deposit cap")
        composeRule.onNodeWithTag("btn_save_margin_note").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.selectedClause?.userMarginNote == "Request CA deposit cap" &&
                composeRule.onAllNodesWithText("Margin note saved to folio.").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Margin note saved to folio.").assertIsDisplayed()
        assertEquals("Request CA deposit cap", vm.uiState.value.selectedClause?.userMarginNote)
    }

    @Test
    fun proPreviewEnablesAiAuditFlow() {
        val vm = createTestViewModel()
        composeRule.setContent {
            LeaseHawkApp(
                viewModel = vm,
                activity = null,
                onPickDocument = {},
                onCapturePhoto = {},
            )
        }

        composeRule.onNodeWithTag("btn_load_sample_oakridge").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("canvas_risk_true_cost").fetchSemanticsNodes().isNotEmpty()
        }
        vm.dismissSnackbar()

        composeRule.onNodeWithTag("nav_pro_sync").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("switch_pro_preview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("switch_pro_preview").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.appTier == AppTier.PRO &&
                composeRule.onAllNodes(hasText("LEASEHAWK PRO · ACTIVE")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_inspector").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("btn_run_ai_audit").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_run_ai_audit").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("card_ai_audit_result").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("card_ai_audit_result").performScrollTo().assertIsDisplayed()
    }
}
