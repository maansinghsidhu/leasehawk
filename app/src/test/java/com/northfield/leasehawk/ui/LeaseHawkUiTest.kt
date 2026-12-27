package com.northfield.leasehawk.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.northfield.leasehawk.state.FakeAiRepository
import com.northfield.leasehawk.state.FakeCloudSyncRepository
import com.northfield.leasehawk.state.FakeEntitlementRepository
import com.northfield.leasehawk.state.FakeLeaseRepository
import com.northfield.leasehawk.state.FakePreferencesRepository
import com.northfield.leasehawk.ui.state.LeaseHawkViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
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
        composeRule.waitForIdle()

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
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Margin note saved to folio.").assertIsDisplayed()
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
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_pro_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_pro_preview").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_inspector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_run_ai_audit").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_ai_audit_result").performScrollTo().assertIsDisplayed()
    }
}
