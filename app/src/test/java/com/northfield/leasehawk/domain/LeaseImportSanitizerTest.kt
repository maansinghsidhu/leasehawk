package com.northfield.leasehawk.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaseImportSanitizerTest {

    @Test
    fun `sanitizeCsvCell neutralizes spreadsheet formula prefixes`() {
        assertEquals("\"'=cmd|' /C calc'!A0\"", LeaseImportSanitizer.sanitizeCsvCell("=cmd|' /C calc'!A0"))
        assertEquals("\"'+SUM(A1:A2)\"", LeaseImportSanitizer.sanitizeCsvCell("+SUM(A1:A2)"))
        assertEquals("\"'-100\"", LeaseImportSanitizer.sanitizeCsvCell("-100"))
        assertEquals("\"'@malicious\"", LeaseImportSanitizer.sanitizeCsvCell("@malicious"))
        assertEquals("\"Normal \"\"quoted\"\" text\"", LeaseImportSanitizer.sanitizeCsvCell("Normal \"quoted\" text"))
    }

    @Test
    fun `decodeBoundedBackupJson rejects oversized payloads and excessive lease counts`() {
        val hugeString = "x".repeat(LeaseImportSanitizer.MAX_IMPORT_BYTES + 64)
        val oversized = LeaseImportSanitizer.decodeBoundedBackupJson(hugeString)
        assertTrue(oversized.isFailure)

        val tooManyLeases = (1..55).map { idx ->
            LeaseDocument(
                id = "id_$idx",
                propertyName = "Unit $idx",
                stateCode = "CA",
                baseRentCents = 200_000L,
                securityDepositCents = 200_000L,
                leaseTermMonths = 12,
                noticePeriodDays = 30,
                earlyTerminationMonths = 1.0,
                leaseStartIso = "2026-01-01",
                leaseEndIso = "2027-01-01",
                hasAutoRenewalTrap = false,
                rawText = "Base rent $2000",
                sourceType = "TEXT",
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            )
        }
        val payloadJson = LeaseImportSanitizer.encodeBackupJson(
            LeaseBackupPayload(
                exportedAtEpochMs = 1L,
                leases = tooManyLeases,
                fees = emptyList(),
                clauses = emptyList(),
            ),
        )
        val result = LeaseImportSanitizer.decodeBoundedBackupJson(payloadJson)
        assertTrue(result.isFailure)
    }

    @Test
    fun `exportToCsv includes sanitized margin notes and effective rent summary`() {
        val sample = LeaseAnalyzerEngine.sampleLeases().first()
        val bundle = LeaseAnalyzerEngine.analyzeRawLease(
            rawText = sample.rawText,
            propertyName = "=EvilProperty",
            stateCode = "CA",
        )
        val csv = LeaseImportSanitizer.exportToCsv(bundle)
        assertTrue(csv.contains("\"'=EvilProperty\""))
        assertTrue(csv.contains("SUMMARY"))
    }
}
