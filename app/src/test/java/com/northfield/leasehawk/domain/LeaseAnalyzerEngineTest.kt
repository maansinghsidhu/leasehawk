package com.northfield.leasehawk.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LeaseAnalyzerEngineTest {

    @Test
    fun `oakridge sample detects CA deposit cap breach, junk fees, and auto renewal trap`() {
        val sample = LeaseAnalyzerEngine.sampleLeases().first()
        val fixedStart = LocalDate.of(2026, 1, 1)
        val bundle = LeaseAnalyzerEngine.analyzeRawLease(
            rawText = sample.rawText,
            propertyName = sample.propertyName,
            stateCode = sample.stateCode,
            leaseStartDate = fixedStart,
        )

        // Base rent $2,450 -> 245_000 cents
        assertEquals(245_000L, bundle.summary.baseRentCents)
        // Security deposit $4,900 -> 2.0x in CA (AB 12 caps at 1.0x)
        assertEquals(2.0, bundle.summary.depositToRentRatio, 0.01)
        assertTrue(bundle.summary.depositExceedsStateCap)

        // Recurring fees: 45 + 65 + 18 + 125 = $253/mo (25_300 cents)
        assertEquals(25_300L, bundle.summary.recurringMandatoryFeesCents)
        // Move-in $350 / 12 months = 2917 cents
        assertEquals(2_917L, bundle.summary.amortizedMoveInFeesCents)
        assertEquals(245_000L + 25_300L + 2_917L, bundle.summary.effectiveMonthlyCostCents)

        // Risk index should be high due to deposit breach, repair shift, entry waiver, auto-renewal trap
        assertTrue(
            "Expected high risk index >= 60, got ${bundle.summary.leaseRiskIndex}",
            bundle.summary.leaseRiskIndex >= 60,
        )
        assertTrue(
            bundle.clauses.any {
                it.category == ClauseCategory.SECURITY_DEPOSIT && it.severity == ClauseSeverity.CRITICAL
            },
        )
        assertTrue(
            bundle.clauses.any {
                it.category == ClauseCategory.REPAIR_SHIFT && it.severity == ClauseSeverity.CRITICAL
            },
        )
        assertTrue(
            bundle.clauses.any {
                it.category == ClauseCategory.ENTRY_AND_PRIVACY && it.severity == ClauseSeverity.CRITICAL
            },
        )
    }

    @Test
    fun `toggling a mandatory fee off recomputes effective monthly rent immediately`() {
        val sample = LeaseAnalyzerEngine.sampleLeases().first()
        val initial = LeaseAnalyzerEngine.analyzeRawLease(
            rawText = sample.rawText,
            propertyName = sample.propertyName,
            stateCode = sample.stateCode,
        )
        val toggledFees = initial.fees.map { fee ->
            if (fee.id == "parking_fee") fee.copy(isIncludedInEffectiveRent = false) else fee
        }
        val updated = LeaseAnalyzerEngine.recomputeBundle(
            document = initial.document,
            fees = toggledFees,
            clauses = initial.clauses,
        )

        assertEquals(
            initial.summary.effectiveMonthlyCostCents - 12_500L,
            updated.summary.effectiveMonthlyCostCents,
        )
    }

    @Test
    fun `clean texas lease yields low risk index and no deposit breach`() {
        val clean = LeaseAnalyzerEngine.sampleLeases()[2]
        val bundle = LeaseAnalyzerEngine.analyzeRawLease(
            rawText = clean.rawText,
            propertyName = clean.propertyName,
            stateCode = clean.stateCode,
        )
        assertFalse(bundle.summary.depositExceedsStateCap)
        assertTrue("Expected low risk < 30, got ${bundle.summary.leaseRiskIndex}", bundle.summary.leaseRiskIndex < 30)
    }

    @Test
    fun `all 50 states plus DC are present in statutory lookup`() {
        assertEquals(51, StateLeaseRules.allRules.size)
        assertEquals(1.0, StateLeaseRules.findByCode("NY").maxDepositMonths!!, 0.001)
        assertEquals("CA", StateLeaseRules.findByCode("ZZ").stateCode)
    }
}
