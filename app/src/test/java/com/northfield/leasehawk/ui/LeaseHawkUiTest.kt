package com.northfield.leasehawk.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        composeRule.onNodeWithTag("btn_load_sample_oakridge").performClick()

        // Canvas metrics appear immediately after loading sample
        composeRule.onNodeWithTag("canvas_risk_true_cost").assertIsDisplayed()
        composeRule.onNodeWithTag("metric_effective_rent").assertIsDisplayed()
        composeRule.onNodeWithTag("metric_risk_index").assertIsDisplayed()

        // Filter critical clauses and open first clause into inspector
        composeRule.onNodeWithTag("filter_critical").performClick()
        composeRule.onNodeWithTag("clause_row_0").performClick()

        // Save margin note in inspector
        composeRule.onNodeWithTag("input_margin_note").performTextInput("Request CA deposit cap")
        composeRule.onNodeWithTag("btn_save_margin_note").performClick()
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

        composeRule.onNodeWithTag("btn_load_sample_oakridge").performClick()
        composeRule.onNodeWithTag("nav_pro_sync").performClick()
        composeRule.onNodeWithTag("switch_pro_preview").performClick()
        composeRule.onNodeWithTag("nav_inspector").performClick()
        composeRule.onNodeWithTag("btn_run_ai_audit").performClick()
        composeRule.onNodeWithTag("card_ai_audit_result").assertIsDisplayed()
    }
}
