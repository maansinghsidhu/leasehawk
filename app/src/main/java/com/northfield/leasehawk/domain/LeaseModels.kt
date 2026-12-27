package com.northfield.leasehawk.domain

import kotlinx.serialization.Serializable

@Serializable
enum class ClauseSeverity(val weight: Int, val label: String) {
    CRITICAL(weight = 22, label = "Critical"),
    WARNING(weight = 11, label = "Warning"),
    INFO(weight = 3, label = "Info"),
}

@Serializable
enum class ClauseCategory(val title: String) {
    RENT_AND_ESCALATION("Rent & Escalation"),
    SECURITY_DEPOSIT("Security Deposit"),
    HIDDEN_FEES("Mandatory Add-On Fees"),
    AUTO_RENEWAL("Auto-Renewal & Notice"),
    EARLY_TERMINATION("Early Termination"),
    REPAIR_SHIFT("Repair & Habitability"),
    ENTRY_AND_PRIVACY("Landlord Entry & Privacy"),
    LATE_FEES("Late Fees & Penalties"),
    LEGAL_WAIVER("Arbitration & Waivers"),
}

@Serializable
enum class AppTier {
    FREE,
    PRO,
}

@Serializable
data class StateLeaseRule(
    val stateCode: String,
    val stateName: String,
    val maxDepositMonths: Double?,
    val depositReturnDays: Int,
    val defaultNoticeDays: Int,
    val autoRenewalDisclosureRequired: Boolean,
    val statuteSummary: String,
)

@Serializable
data class MandatoryFeeItem(
    val id: String,
    val name: String,
    val monthlyAmountCents: Long,
    val isOneTimeMoveIn: Boolean,
    val isIncludedInEffectiveRent: Boolean = true,
    val sourceExcerpt: String = "",
)

@Serializable
data class LeaseClause(
    val id: String,
    val leaseId: String,
    val category: ClauseCategory,
    val severity: ClauseSeverity,
    val title: String,
    val verbatimExcerpt: String,
    val plainEnglishSummary: String,
    val estimatedMonthlyImpactCents: Long = 0L,
    val statutoryReference: String = "",
    val suggestedRedline: String = "",
    val userMarginNote: String = "",
    val isBookmarked: Boolean = false,
)

@Serializable
data class LeaseDocument(
    val id: String,
    val propertyName: String,
    val stateCode: String,
    val baseRentCents: Long,
    val securityDepositCents: Long,
    val leaseTermMonths: Int,
    val noticePeriodDays: Int,
    val earlyTerminationMonths: Double,
    val leaseStartIso: String,
    val leaseEndIso: String,
    val hasAutoRenewalTrap: Boolean,
    val rawText: String,
    val sourceType: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val aiAuditJson: String? = null,
)

@Serializable
data class LeaseFinancialSummary(
    val baseRentCents: Long,
    val recurringMandatoryFeesCents: Long,
    val amortizedMoveInFeesCents: Long,
    val totalOneTimeMoveInCents: Long,
    val effectiveMonthlyCostCents: Long,
    val hiddenFeeMonthlyDeltaCents: Long,
    val hiddenFeePremiumPct: Double,
    val depositToRentRatio: Double,
    val depositExceedsStateCap: Boolean,
    val earlyTerminationExposureCents: Long,
    val leaseRiskIndex: Int,
    val daysUntilNoticeDeadline: Long,
    val noticeDeadlineIso: String,
)

@Serializable
data class AiRedFlagItem(
    val clauseTitle: String,
    val severity: String,
    val hiddenFeeMonthlyUsd: Double = 0.0,
    val explanation: String,
    val landlordRepairShift: Boolean = false,
    val politeCounterOfferRedline: String,
)

@Serializable
data class AiAuditResult(
    val summaryVerdict: String,
    val overallRiskScore: Int,
    val detectedJunkFeeTotalMonthlyUsd: Double,
    val redFlags: List<AiRedFlagItem>,
    val landlordNegotiationEmail: String,
    val generatedByLiveModel: Boolean = false,
)

data class LeaseAnalysisBundle(
    val document: LeaseDocument,
    val fees: List<MandatoryFeeItem>,
    val clauses: List<LeaseClause>,
    val summary: LeaseFinancialSummary,
    val stateRule: StateLeaseRule,
)

@Serializable
data class LeaseBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val leases: List<LeaseDocument>,
    val fees: List<MandatoryFeeItem>,
    val clauses: List<LeaseClause>,
)
