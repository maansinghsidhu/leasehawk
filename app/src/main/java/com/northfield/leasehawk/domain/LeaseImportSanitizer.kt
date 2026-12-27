package com.northfield.leasehawk.domain

import kotlinx.serialization.json.Json

object LeaseImportSanitizer {
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB cap for text/JSON backups
    const val MAX_PDF_BYTES = 18 * 1024 * 1024 // 18 MB cap for PDF / image payloads
    const val MAX_RAW_TEXT_CHARS = 150_000
    const val MAX_BACKUP_LEASES = 50
    const val MAX_BACKUP_CLAUSES = 600
    const val MAX_BACKUP_FEES = 500

    private val jsonCodec = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    /**
     * Escapes spreadsheet formula prefixes (=, +, -, @, \t, \r) so exported CSV cells
     * cannot trigger CSV/Excel formula injection when opened by tenants or advisors.
     */
    fun sanitizeCsvCell(rawValue: String): String {
        val cleaned = rawValue.replace("\r\n", " ").replace('\n', ' ').trim()
        val firstChar = cleaned.firstOrNull()
        val neutralized = if (firstChar != null && firstChar in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$cleaned"
        } else {
            cleaned
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun exportToCsv(bundle: LeaseAnalysisBundle): String {
        val header = listOf(
            "Type",
            "Category",
            "Severity",
            "Title",
            "MonthlyImpactUSD",
            "Summary",
            "MarginNote",
        ).joinToString(",") { sanitizeCsvCell(it) }

        val summaryText = "Base ${formatDollars(bundle.summary.baseRentCents)} | " +
            "Hidden +${formatDollars(bundle.summary.hiddenFeeMonthlyDeltaCents)}/mo | " +
            "Notice ${bundle.summary.noticeDeadlineIso}"
        val summaryRow = listOf(
            "SUMMARY",
            bundle.stateRule.stateCode,
            "RISK_${bundle.summary.leaseRiskIndex}",
            bundle.document.propertyName,
            formatDollars(bundle.summary.effectiveMonthlyCostCents),
            summaryText,
            "",
        ).joinToString(",") { sanitizeCsvCell(it) }

        val feeRows = bundle.fees.map { fee ->
            listOf(
                if (fee.isOneTimeMoveIn) "ONE_TIME_FEE" else "RECURRING_FEE",
                "HIDDEN_FEES",
                if (fee.isIncludedInEffectiveRent) "ACTIVE" else "EXCLUDED",
                fee.name,
                formatDollars(fee.monthlyAmountCents),
                fee.sourceExcerpt,
                "",
            ).joinToString(",") { sanitizeCsvCell(it) }
        }

        val clauseRows = bundle.clauses.map { clause ->
            listOf(
                "CLAUSE",
                clause.category.name,
                clause.severity.name,
                clause.title,
                formatDollars(clause.estimatedMonthlyImpactCents),
                clause.plainEnglishSummary,
                clause.userMarginNote,
            ).joinToString(",") { sanitizeCsvCell(it) }
        }

        return (listOf(header, summaryRow) + feeRows + clauseRows).joinToString("\n")
    }

    fun exportToPlainChecklist(bundle: LeaseAnalysisBundle): String = buildString {
        appendLine("LEASEHAWK AUDIT CHECKLIST - ${bundle.document.propertyName} (${bundle.stateRule.stateName})")
        appendLine("Base Rent: ${formatDollars(bundle.summary.baseRentCents)}/mo")
        val effStr = formatDollars(bundle.summary.effectiveMonthlyCostCents)
        appendLine("Effective Monthly Cost: $effStr/mo (+${bundle.summary.hiddenFeePremiumPct}%)")
        val depStr = "${bundle.summary.depositToRentRatio}x rent (Cap breach: ${bundle.summary.depositExceedsStateCap})"
        appendLine("Security Deposit Ratio: $depStr")
        appendLine("Lease Risk Index: ${bundle.summary.leaseRiskIndex}/100")
        val noticeStr = "${bundle.summary.noticeDeadlineIso} (${bundle.summary.daysUntilNoticeDeadline} days remaining)"
        appendLine("Opt-Out Notice Deadline: $noticeStr")
        appendLine()
        appendLine("RED FLAGS & OBLIGATIONS:")
        bundle.clauses.forEachIndexed { idx, clause ->
            appendLine("${idx + 1}. [${clause.severity.label}] ${clause.title}")
            appendLine("   Plain English: ${clause.plainEnglishSummary}")
            if (clause.suggestedRedline.isNotBlank()) {
                appendLine("   Counter-Offer: ${clause.suggestedRedline}")
            }
            if (clause.userMarginNote.isNotBlank()) {
                appendLine("   Margin Note: ${clause.userMarginNote}")
            }
        }
        appendLine()
        appendLine("Note: Informational lease audit only — not legal advice. Verify with a qualified attorney.")
    }

    fun encodeBackupJson(payload: LeaseBackupPayload): String {
        return jsonCodec.encodeToString(LeaseBackupPayload.serializer(), payload)
    }

    fun decodeBoundedBackupJson(rawJson: String): Result<LeaseBackupPayload> {
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Backup exceeds 2 MB safety limit."))
        }
        return runCatching {
            val decoded = jsonCodec.decodeFromString(LeaseBackupPayload.serializer(), rawJson)
            require(decoded.leases.size <= MAX_BACKUP_LEASES) {
                "Backup exceeds $MAX_BACKUP_LEASES leases limit."
            }
            require(decoded.clauses.size <= MAX_BACKUP_CLAUSES) {
                "Backup exceeds $MAX_BACKUP_CLAUSES clauses limit."
            }
            require(decoded.fees.size <= MAX_BACKUP_FEES) {
                "Backup exceeds $MAX_BACKUP_FEES fee items limit."
            }
            decoded
        }
    }

    fun formatDollars(cents: Long): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val whole = absCents / 100
        val rem = absCents % 100
        val prefix = if (negative) "-$" else "$"
        return if (rem == 0L) "$prefix$whole" else "$prefix$whole.${rem.toString().padStart(2, '0')}"
    }
}
