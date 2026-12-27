package com.northfield.leasehawk.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object LeaseAnalyzerEngine {

    private val rentRegex = Regex(
        """(?i)(?:base\s+rent|monthly\s+rent|rent\s+shall\s+be|rent\s+of)\s*[:$]?\s*\$\s*([0-9][0-9,]*(?:\.[0-9]{2})?)""",
    )
    private val genericDollarRegex = Regex("""\$\s*([0-9][0-9,]*(?:\.[0-9]{2})?)""")
    private val depositRegex = Regex(
        """(?i)(?:security\s+deposit|damage\s+deposit)\s*(?:of|is|:)?\s*\$\s*([0-9][0-9,]*(?:\.[0-9]{2})?)""",
    )
    private val termMonthsRegex = Regex("""(?i)(\d{1,2})\s*[- ]?(?:month|mo)\s+(?:lease|term)""")
    private val noticeDaysRegex = Regex(
        """(?i)(\d{2,3})\s*[- ]?days?\s*(?:prior\s+)?(?:written\s+)?notice(?:\s+prior\s+to\s+expiration|\s+to\s+vacate|\s+of\s+non[- ]?renewal)?""",
    )
    private val earlyTermMonthsRegex = Regex(
        """(?i)(?:early\s+termination|break\s+lease|liquidated\s+damages)[^.\n]{0,90}?(\d+(?:\.\d+)?)\s*months?\s*(?:of\s+)?rent""",
    )
    private val lateFeeFlatRegex = Regex(
        """(?i)late\s+fee[^.\n]{0,80}?\$\s*([0-9][0-9,]*(?:\.[0-9]{2})?)""",
    )
    private val lateFeePctRegex = Regex("""(?i)late\s+fee[^.\n]{0,60}?(\d{1,2})\s*%""")

    private val feeDefinitions = listOf(
        FeePattern(
            id = "valet_trash",
            label = "Valet Trash Fee",
            regex = Regex("""(?i)(?:valet\s+trash|doorstep\s+trash)[^.\n]{0,60}?\$\s*([0-9]+(?:\.[0-9]{2})?)"""),
            isOneTime = false,
        ),
        FeePattern(
            id = "amenity_tech",
            label = "Amenity / Tech Package",
            regex = Regex("""(?i)(?:amenity\s+fee|tech(?:nology)?\s+package|community\s+fee|smart\s+home\s+fee)[^.\n]{0,60}?\$\s*([0-9]+(?:\.[0-9]{2})?)"""),
            isOneTime = false,
        ),
        FeePattern(
            id = "pet_rent",
            label = "Monthly Pet Rent",
            regex = Regex("""(?i)pet\s+rent[^.\n]{0,50}?\$\s*([0-9]+(?:\.[0-9]{2})?)"""),
            isOneTime = false,
        ),
        FeePattern(
            id = "parking_fee",
            label = "Mandatory Parking Fee",
            regex = Regex("""(?i)(?:assigned\s+parking|garage\s+fee|parking\s+fee)[^.\n]{0,50}?\$\s*([0-9]+(?:\.[0-9]{2})?)"""),
            isOneTime = false,
        ),
        FeePattern(
            id = "pest_admin",
            label = "Pest / Utility Billing Fee",
            regex = Regex("""(?i)(?:pest\s+control|utility\s+admin|rubs\s+admin|billing\s+fee)[^.\n]{0,50}?\$\s*([0-9]+(?:\.[0-9]{2})?)"""),
            isOneTime = false,
        ),
        FeePattern(
            id = "move_in_admin",
            label = "Move-In / Admin Fee",
            regex = Regex("""(?i)(?:non[- ]?refundable\s+)?(?:move[- ]?in\s+fee|administrative\s+fee|lease\s+prep\s+fee)[^.\n]{0,60}?\$\s*([0-9][0-9,]*(?:\.[0-9]{2})?)"""),
            isOneTime = true,
        ),
    )

    fun analyzeRawLease(
        rawText: String,
        propertyName: String,
        stateCode: String,
        sourceType: String = "TEXT",
        leaseStartDate: LocalDate = LocalDate.now(),
        leaseEndDateOverride: LocalDate? = null,
        existingLeaseId: String? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): LeaseAnalysisBundle {
        val cleanedText = rawText.trim().take(LeaseImportSanitizer.MAX_RAW_TEXT_CHARS)
        val normalizedState = StateLeaseRules.findByCode(stateCode)
        val leaseId = existingLeaseId ?: UUID.randomUUID().toString()

        val baseRentCents = extractCents(rentRegex, cleanedText)
            ?: extractCents(genericDollarRegex, cleanedText)
            ?: 210_000L
        val depositCents = extractCents(depositRegex, cleanedText) ?: baseRentCents
        val termMonths = (termMonthsRegex.find(cleanedText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 12)
            .coerceIn(1, 60)
        val noticeDays = (noticeDaysRegex.find(cleanedText)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: normalizedState.defaultNoticeDays).coerceIn(7, 180)
        val earlyTermMonths = earlyTermMonthsRegex.find(cleanedText)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            ?: if (cleanedText.contains("early termination", ignoreCase = true) ||
                cleanedText.contains("remaining rent", ignoreCase = true)
            ) {
                2.0
            } else {
                1.5
            }

        val hasAutoRenewalTrap = cleanedText.contains("automatic", ignoreCase = true) &&
            (cleanedText.contains("renew", ignoreCase = true) || cleanedText.contains("extend", ignoreCase = true))

        val endDate = leaseEndDateOverride ?: leaseStartDate.plusMonths(termMonths.toLong())
        val fees = extractFees(cleanedText)
        val document = LeaseDocument(
            id = leaseId,
            propertyName = propertyName.ifBlank { "Untitled Lease Folio" },
            stateCode = normalizedState.stateCode,
            baseRentCents = baseRentCents,
            securityDepositCents = depositCents,
            leaseTermMonths = termMonths,
            noticePeriodDays = noticeDays,
            earlyTerminationMonths = earlyTermMonths,
            leaseStartIso = leaseStartDate.toString(),
            leaseEndIso = endDate.toString(),
            hasAutoRenewalTrap = hasAutoRenewalTrap,
            rawText = cleanedText,
            sourceType = sourceType,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )

        val clauses = extractClauses(document, fees, normalizedState)
        val summary = computeFinancialSummary(document, fees, clauses, normalizedState, leaseStartDate)
        return LeaseAnalysisBundle(
            document = document,
            fees = fees,
            clauses = clauses,
            summary = summary,
            stateRule = normalizedState,
        )
    }

    fun recomputeBundle(
        document: LeaseDocument,
        fees: List<MandatoryFeeItem>,
        clauses: List<LeaseClause>,
        today: LocalDate = LocalDate.now(),
    ): LeaseAnalysisBundle {
        val stateRule = StateLeaseRules.findByCode(document.stateCode)
        val summary = computeFinancialSummary(document, fees, clauses, stateRule, today)
        return LeaseAnalysisBundle(
            document = document,
            fees = fees,
            clauses = clauses,
            summary = summary,
            stateRule = stateRule,
        )
    }

    fun computeFinancialSummary(
        document: LeaseDocument,
        fees: List<MandatoryFeeItem>,
        clauses: List<LeaseClause>,
        stateRule: StateLeaseRule,
        today: LocalDate = LocalDate.now(),
    ): LeaseFinancialSummary {
        val activeFees = fees.filter { it.isIncludedInEffectiveRent }
        val recurringFees = activeFees.filter { !it.isOneTimeMoveIn }.sumOf { it.monthlyAmountCents }
        val oneTimeTotal = activeFees.filter { it.isOneTimeMoveIn }.sumOf { it.monthlyAmountCents }
        val termMonths = document.leaseTermMonths.coerceAtLeast(1)
        val amortizedMoveIn = (oneTimeTotal.toDouble() / termMonths.toDouble()).roundToLong()

        val effectiveMonthly = document.baseRentCents + recurringFees + amortizedMoveIn
        val hiddenDelta = effectiveMonthly - document.baseRentCents
        val premiumPct = if (document.baseRentCents > 0L) {
            (hiddenDelta.toDouble() / document.baseRentCents.toDouble()) * 100.0
        } else {
            0.0
        }

        val depositRatio = if (document.baseRentCents > 0L) {
            document.securityDepositCents.toDouble() / document.baseRentCents.toDouble()
        } else {
            0.0
        }
        val capMonths = stateRule.maxDepositMonths
        val exceedsCap = capMonths != null && depositRatio > (capMonths + 0.01)

        val earlyTermExposure = (document.baseRentCents * document.earlyTerminationMonths).roundToLong()

        val clauseScore = clauses.sumOf { it.severity.weight }
        val depositScore = if (exceedsCap) 18 else 0
        val renewalScore = if (document.hasAutoRenewalTrap && document.noticePeriodDays >= 60) 14 else 0
        val feeScore = if (premiumPct >= 10.0) 12 else if (premiumPct >= 5.0) 6 else 0
        val rawRisk = (clauseScore + depositScore + renewalScore + feeScore).coerceIn(0, 100)

        val endDate = runCatching { LocalDate.parse(document.leaseEndIso) }.getOrElse { today.plusMonths(12) }
        val deadlineDate = endDate.minusDays(document.noticePeriodDays.toLong())
        val daysRemaining = ChronoUnit.DAYS.between(today, deadlineDate)

        return LeaseFinancialSummary(
            baseRentCents = document.baseRentCents,
            recurringMandatoryFeesCents = recurringFees,
            amortizedMoveInFeesCents = amortizedMoveIn,
            totalOneTimeMoveInCents = oneTimeTotal,
            effectiveMonthlyCostCents = effectiveMonthly,
            hiddenFeeMonthlyDeltaCents = hiddenDelta,
            hiddenFeePremiumPct = (premiumPct * 10.0).roundToInt() / 10.0,
            depositToRentRatio = (depositRatio * 100.0).roundToInt() / 100.0,
            depositExceedsStateCap = exceedsCap,
            earlyTerminationExposureCents = earlyTermExposure,
            leaseRiskIndex = rawRisk,
            daysUntilNoticeDeadline = daysRemaining,
            noticeDeadlineIso = deadlineDate.toString(),
        )
    }

    private fun extractFees(rawText: String): List<MandatoryFeeItem> {
        val found = mutableListOf<MandatoryFeeItem>()
        for (pattern in feeDefinitions) {
            val match = pattern.regex.find(rawText) ?: continue
            val cents = parseDollarToCents(match.groupValues[1]) ?: continue
            if (cents > 0L) {
                found += MandatoryFeeItem(
                    id = pattern.id,
                    name = pattern.label,
                    monthlyAmountCents = cents,
                    isOneTimeMoveIn = pattern.isOneTime,
                    isIncludedInEffectiveRent = true,
                    sourceExcerpt = match.value.trim(),
                )
            }
        }
        return found
    }

    private fun extractClauses(
        doc: LeaseDocument,
        fees: List<MandatoryFeeItem>,
        stateRule: StateLeaseRule,
    ): List<LeaseClause> {
        val clauses = mutableListOf<LeaseClause>()
        val text = doc.rawText

        // 1. Security deposit check against state statute
        val capMonths = stateRule.maxDepositMonths
        val ratio = if (doc.baseRentCents > 0L) doc.securityDepositCents.toDouble() / doc.baseRentCents else 0.0
        if (capMonths != null && ratio > capMonths + 0.01) {
            clauses += LeaseClause(
                id = "${doc.id}_deposit_cap",
                leaseId = doc.id,
                category = ClauseCategory.SECURITY_DEPOSIT,
                severity = ClauseSeverity.CRITICAL,
                title = "Security Deposit Exceeds ${stateRule.stateCode} Statutory Cap",
                verbatimExcerpt = findSentence(text, "deposit") ?: "Security deposit of $${doc.securityDepositCents / 100}",
                plainEnglishSummary = "Your deposit is ${"%.2f".format(ratio)}x monthly rent, exceeding ${stateRule.stateName}'s ${capMonths}x statutory cap.",
                estimatedMonthlyImpactCents = ((doc.securityDepositCents - (doc.baseRentCents * capMonths).roundToLong()) / doc.leaseTermMonths.coerceAtLeast(1)),
                statutoryReference = stateRule.statuteSummary,
                suggestedRedline = "Cap security deposit at $${((doc.baseRentCents * capMonths) / 100.0).roundToLong()} (${capMonths}x rent) per ${stateRule.stateName} law.",
            )
        } else {
            clauses += LeaseClause(
                id = "${doc.id}_deposit_info",
                leaseId = doc.id,
                category = ClauseCategory.SECURITY_DEPOSIT,
                severity = ClauseSeverity.INFO,
                title = "Security Deposit & ${stateRule.depositReturnDays}-Day Return Rule",
                verbatimExcerpt = findSentence(text, "deposit") ?: "Security deposit recorded at $${doc.securityDepositCents / 100}.",
                plainEnglishSummary = "Deposit ratio is ${"%.2f".format(ratio)}x rent. Landlord must account for deductions within ${stateRule.depositReturnDays} days.",
                statutoryReference = stateRule.statuteSummary,
                suggestedRedline = "Confirm move-in inspection checklist is signed on Day 1 and interest/escrow disclosures are attached.",
            )
        }

        // 2. Auto-renewal trap check
        if (doc.hasAutoRenewalTrap || doc.noticePeriodDays >= 60) {
            val isTrap = doc.hasAutoRenewalTrap && doc.noticePeriodDays >= 45
            clauses += LeaseClause(
                id = "${doc.id}_auto_renewal",
                leaseId = doc.id,
                category = ClauseCategory.AUTO_RENEWAL,
                severity = if (isTrap) ClauseSeverity.CRITICAL else ClauseSeverity.WARNING,
                title = if (isTrap) "${doc.noticePeriodDays}-Day Auto-Renewal Lock-In Trap" else "${doc.noticePeriodDays}-Day Non-Renewal Notice Window",
                verbatimExcerpt = findSentence(text, "renew") ?: findSentence(text, "notice") ?: "${doc.noticePeriodDays} days prior written notice required.",
                plainEnglishSummary = if (isTrap) {
                    "Missing the ${doc.noticePeriodDays}-day opt-out window automatically locks you into another full term instead of month-to-month."
                } else {
                    "Requires ${doc.noticePeriodDays} days advance written notice before lease expiration."
                },
                statutoryReference = if (stateRule.autoRenewalDisclosureRequired) "${stateRule.stateName} mandates conspicuous auto-renewal notice." else "Set calendar reminder prior to deadline.",
                suggestedRedline = "Amend renewal clause to convert automatically to month-to-month with 30 days' mutual notice instead of full-term auto-renewal.",
            )
        }

        // 3. Mandatory junk fees
        if (fees.isNotEmpty()) {
            val monthlyTotal = fees.filter { !it.isOneTimeMoveIn }.sumOf { it.monthlyAmountCents }
            val moveInTotal = fees.filter { it.isOneTimeMoveIn }.sumOf { it.monthlyAmountCents }
            clauses += LeaseClause(
                id = "${doc.id}_junk_fees",
                leaseId = doc.id,
                category = ClauseCategory.HIDDEN_FEES,
                severity = if (monthlyTotal >= 7_500L || fees.size >= 3) ClauseSeverity.WARNING else ClauseSeverity.INFO,
                title = "${fees.size} Mandatory Add-On Fee(s) Above Base Rent",
                verbatimExcerpt = fees.joinToString(" | ") { "${it.name}: $${it.monthlyAmountCents / 100}" },
                plainEnglishSummary = "Adds $${monthlyTotal / 100}/mo in recurring fees plus $${moveInTotal / 100} one-time move-in charges.",
                estimatedMonthlyImpactCents = monthlyTotal + (moveInTotal / doc.leaseTermMonths.coerceAtLeast(1)),
                suggestedRedline = "Waive non-optional admin/amenity package fees or roll all recurring mandatory fees into stated base rent.",
            )
        }

        // 4. Repair & habitability shift
        if (text.contains("as-is", ignoreCase = true) ||
            (text.contains("tenant", ignoreCase = true) && text.contains("all repairs", ignoreCase = true)) ||
            text.contains("plumbing and hvac", ignoreCase = true) ||
            text.contains("first $", ignoreCase = true)
        ) {
            clauses += LeaseClause(
                id = "${doc.id}_repair_shift",
                leaseId = doc.id,
                category = ClauseCategory.REPAIR_SHIFT,
                severity = ClauseSeverity.CRITICAL,
                title = "Landlord-to-Tenant Repair Liability Shift",
                verbatimExcerpt = findSentence(text, "repair") ?: findSentence(text, "as-is") ?: "Tenant responsible for repairs and maintenance.",
                plainEnglishSummary = "Shifts structural, appliance, or deductible repair costs onto the tenant, which often conflicts with implied warranty of habitability.",
                suggestedRedline = "Strike tenant repair deductible/HVAC obligations; landlord remains responsible for structural, plumbing, electrical, and appliance repairs not caused by tenant negligence.",
            )
        }

        // 5. Unilateral landlord entry
        if (text.contains("enter at any time", ignoreCase = true) ||
            text.contains("without prior notice", ignoreCase = true) ||
            text.contains("without notice", ignoreCase = true)
        ) {
            clauses += LeaseClause(
                id = "${doc.id}_entry_privacy",
                leaseId = doc.id,
                category = ClauseCategory.ENTRY_AND_PRIVACY,
                severity = ClauseSeverity.CRITICAL,
                title = "No-Notice Landlord Entry Waiver",
                verbatimExcerpt = findSentence(text, "enter") ?: findSentence(text, "notice") ?: "Landlord may enter premises without prior notice.",
                plainEnglishSummary = "Permits landlord entry without advance notice, undermining statutory quiet enjoyment and privacy protections (typically 24–48 hours).",
                suggestedRedline = "Require at least 24 hours' written notice prior to entry during reasonable daytime hours, except in bona fide emergencies.",
            )
        }

        // 6. Early termination penalty
        if (text.contains("early termination", ignoreCase = true) ||
            text.contains("liquidated damages", ignoreCase = true) ||
            text.contains("remaining rent", ignoreCase = true)
        ) {
            clauses += LeaseClause(
                id = "${doc.id}_early_term",
                leaseId = doc.id,
                category = ClauseCategory.EARLY_TERMINATION,
                severity = if (doc.earlyTerminationMonths >= 2.0) ClauseSeverity.WARNING else ClauseSeverity.INFO,
                title = "Early Termination Penalty (${doc.earlyTerminationMonths}x Rent)",
                verbatimExcerpt = findSentence(text, "termination") ?: findSentence(text, "liquidated") ?: "Early break fee equals ${doc.earlyTerminationMonths} months' rent.",
                plainEnglishSummary = "Breaking the lease early triggers an immediate $${((doc.baseRentCents * doc.earlyTerminationMonths) / 100.0).roundToLong()} obligation.",
                suggestedRedline = "Cap early termination buyout at 1 month's rent with 30 days' notice, or terminate liability once landlord re-rents unit.",
            )
        }

        // 7. Excessive late fees
        val flatLateCents = extractCents(lateFeeFlatRegex, text)
        val pctLate = lateFeePctRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if ((flatLateCents != null && flatLateCents >= 10_000L) || (pctLate != null && pctLate >= 8)) {
            clauses += LeaseClause(
                id = "${doc.id}_late_fee",
                leaseId = doc.id,
                category = ClauseCategory.LATE_FEES,
                severity = ClauseSeverity.WARNING,
                title = "Aggressive Day-1 / Compounding Late Fee",
                verbatimExcerpt = findSentence(text, "late") ?: "Late fee triggered immediately after due date.",
                plainEnglishSummary = "Excessive late penalty without a standard 5-day grace period may be unenforceable as a disguised penalty.",
                suggestedRedline = "Add a 5-day grace period and cap any late fee at the lesser of 5% of base rent or $50.",
            )
        }

        // 8. Arbitration / Jury / Class Waiver
        if (text.contains("arbitration", ignoreCase = true) ||
            text.contains("waives trial by jury", ignoreCase = true) ||
            text.contains("waive jury", ignoreCase = true)
        ) {
            clauses += LeaseClause(
                id = "${doc.id}_legal_waiver",
                leaseId = doc.id,
                category = ClauseCategory.LEGAL_WAIVER,
                severity = ClauseSeverity.WARNING,
                title = "Mandatory Arbitration & Jury Trial Waiver",
                verbatimExcerpt = findSentence(text, "arbitration") ?: findSentence(text, "jury") ?: "Disputes subject to binding arbitration.",
                plainEnglishSummary = "Limits your right to pursue small claims or court remedies in security deposit or habitability disputes.",
                suggestedRedline = "Carve out small-claims court actions and statutory habitability/deposit claims from mandatory arbitration.",
            )
        }

        return clauses.sortedByDescending { it.severity.weight }
    }

    private fun findSentence(text: String, keyword: String): String? {
        return text.split(Regex("""(?<=[.!?])\s+|\n+"""))
            .firstOrNull { it.contains(keyword, ignoreCase = true) }
            ?.trim()
            ?.take(220)
    }

    private fun extractCents(regex: Regex, text: String): Long? {
        val raw = regex.find(text)?.groupValues?.getOrNull(1) ?: return null
        return parseDollarToCents(raw)
    }

    private fun parseDollarToCents(raw: String): Long? {
        val normalized = raw.replace(",", "").trim()
        val value = normalized.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong()
    }

    fun sampleLeases(): List<SampleLeaseTemplate> = listOf(
        SampleLeaseTemplate(
            propertyName = "Oakridge Commons #4B",
            stateCode = "CA",
            rawText = """
                RESIDENTIAL LEASE AGREEMENT — OAKRIDGE COMMONS #4B
                Base Rent: $2,450.00 per month for a 12-month lease term.
                Security Deposit: $4,900.00 due prior to move-in.
                Mandatory Fees: Valet trash $45.00/mo, Amenity fee $65.00/mo, Pest control $18.00/mo, Assigned parking $125.00/mo, Move-in administrative fee $350.00 non-refundable.
                Notice & Renewal: This agreement shall automatically renew for an additional 12-month term unless Tenant delivers 60 days prior written notice of non-renewal.
                Early Termination: Liquidated damages of 2 months rent required to break lease early.
                Repairs: Tenant accepts premises as-is and pays the first $150 of all repairs including plumbing and HVAC servicing.
                Entry: Landlord may enter at any time without prior notice for inspection or marketing.
                Late Fee: A $150.00 late fee applies on the 2nd of the month plus 10% compounding penalty.
            """.trimIndent(),
        ),
        SampleLeaseTemplate(
            propertyName = "Harborview Lofts #1208",
            stateCode = "NY",
            rawText = """
                HARBORVIEW LOFTS LEASE CONTRACT
                Monthly Rent: $3,200.00 for a 12-month term.
                Security Deposit: $3,200.00 held in segregated New York bank account.
                Mandatory Fees: Technology package $55.00/mo, Pet rent $50.00/mo, Move-in fee $250.00.
                Notice: Tenant must provide 45 days prior written notice before lease expiration; otherwise tenancy continues month-to-month.
                Disputes: Tenant waives trial by jury and agrees to binding arbitration for non-small-claims matters.
            """.trimIndent(),
        ),
        SampleLeaseTemplate(
            propertyName = "Cedar Creek Duplex",
            stateCode = "TX",
            rawText = """
                CEDAR CREEK RESIDENTIAL LEASE
                Base Rent: $1,850.00 per month for a 12-month lease.
                Security Deposit: $1,850.00 refundable within 30 days.
                Mandatory Fees: Utility admin fee $12.00/mo.
                Notice: 30 days prior written notice required before move-out.
                Repairs: Landlord maintains roof, foundation, plumbing, and HVAC systems; 24-hour advance notice required for non-emergency entry.
            """.trimIndent(),
        ),
    )
}

data class SampleLeaseTemplate(
    val propertyName: String,
    val stateCode: String,
    val rawText: String,
)

private data class FeePattern(
    val id: String,
    val label: String,
    val regex: Regex,
    val isOneTime: Boolean,
)
