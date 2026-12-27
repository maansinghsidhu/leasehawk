package com.northfield.leasehawk.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.northfield.leasehawk.domain.AiAuditResult
import com.northfield.leasehawk.domain.LeaseAnalysisBundle
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportArtifact(
    val file: File,
    val contentUri: Uri,
    val mimeType: String,
    val label: String,
)

class LeaseDossierExporter(private val context: Context) {

    private fun exportsDir(): File = File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeSlug(name: String): String {
        return name.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "lease-folio" }
            .take(40)
    }

    suspend fun exportCsv(bundle: LeaseAnalysisBundle): ExportArtifact = withContext(Dispatchers.IO) {
        val file = File(exportsDir(), "${safeSlug(bundle.document.propertyName)}-checklist.csv")
        file.writeText(LeaseImportSanitizer.exportToCsv(bundle), Charsets.UTF_8)
        ExportArtifact(
            file = file,
            contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
            mimeType = "text/csv",
            label = file.name,
        )
    }

    suspend fun exportChecklistText(bundle: LeaseAnalysisBundle): ExportArtifact = withContext(Dispatchers.IO) {
        val file = File(exportsDir(), "${safeSlug(bundle.document.propertyName)}-checklist.txt")
        file.writeText(LeaseImportSanitizer.exportToPlainChecklist(bundle), Charsets.UTF_8)
        ExportArtifact(
            file = file,
            contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
            mimeType = "text/plain",
            label = file.name,
        )
    }

    suspend fun exportBrandedPdfDossier(
        bundle: LeaseAnalysisBundle,
        aiAudit: AiAuditResult? = null,
    ): ExportArtifact = withContext(Dispatchers.IO) {
        val file = File(exportsDir(), "${safeSlug(bundle.document.propertyName)}-audit-dossier.pdf")
        val pdf = PdfDocument()
        try {
            val writer = PdfPageWriter(pdf)
            writer.writeHeader(bundle)
            if (aiAudit != null) {
                writer.writeAiSummary(aiAudit)
            }
            writer.writeClauses(bundle)
            writer.finishCurrentPage()
            FileOutputStream(file).use { out -> pdf.writeTo(out) }
        } finally {
            pdf.close()
        }

        ExportArtifact(
            file = file,
            contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
            mimeType = "application/pdf",
            label = file.name,
        )
    }

    fun createShareIntent(artifact: ExportArtifact, subject: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, artifact.contentUri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

private class PdfPageWriter(private val pdf: PdfDocument) {
    private val pageWidth = 612
    private val pageHeight = 792
    private var pageNumber = 1
    private var page: PdfDocument.Page = pdf.startPage(
        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create(),
    )
    private var canvas: Canvas = page.canvas
    private var y = 48f

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(23, 25, 28)
        textSize = 20f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(180, 83, 9)
        textSize = 11f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 44, 52)
        textSize = 10.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(30, 64, 175)
        textSize = 10.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val rulePaint = Paint().apply {
        color = Color.rgb(214, 206, 192)
        strokeWidth = 1.2f
    }

    fun writeHeader(bundle: LeaseAnalysisBundle) {
        canvas.drawText("LEASEHAWK AUDIT & EVIDENCE DOSSIER", 42f, y, accentPaint)
        y += 22f
        canvas.drawText(bundle.document.propertyName, 42f, y, titlePaint)
        y += 18f
        val stateLine = "Jurisdiction: ${bundle.stateRule.stateName} (${bundle.stateRule.stateCode}) | " +
            "Opt-Out: ${bundle.summary.noticeDeadlineIso}"
        canvas.drawText(stateLine, 42f, y, bodyPaint)
        y += 14f
        canvas.drawLine(42f, y, pageWidth - 42f, y, rulePaint)
        y += 20f

        val base = LeaseImportSanitizer.formatDollars(bundle.summary.baseRentCents)
        val eff = LeaseImportSanitizer.formatDollars(bundle.summary.effectiveMonthlyCostCents)
        val delta = LeaseImportSanitizer.formatDollars(bundle.summary.hiddenFeeMonthlyDeltaCents)
        val breakFee = LeaseImportSanitizer.formatDollars(bundle.summary.earlyTerminationExposureCents)
        canvas.drawText(
            "Base: $base/mo | True Cost: $eff/mo (+$delta/mo, +${bundle.summary.hiddenFeePremiumPct}%)",
            42f,
            y,
            monoPaint,
        )
        y += 16f
        canvas.drawText(
            "Risk: ${bundle.summary.leaseRiskIndex}/100 | Deposit: ${bundle.summary.depositToRentRatio}x | " +
                "Break Fee: $breakFee",
            42f,
            y,
            monoPaint,
        )
        y += 20f
    }

    fun writeAiSummary(aiAudit: AiAuditResult) {
        canvas.drawText("AI EXECUTIVE SUMMARY", 42f, y, accentPaint)
        y += 15f
        drawWrapped(aiAudit.summaryVerdict, bodyPaint)
        y += 10f
    }

    fun writeClauses(bundle: LeaseAnalysisBundle) {
        canvas.drawText("FLAGGED CLAUSES & COUNTER-OFFER REDLINES", 42f, y, accentPaint)
        y += 16f
        bundle.clauses.forEachIndexed { index, clause ->
            ensureSpace(64f)
            drawWrapped("${index + 1}. [${clause.severity.label.uppercase()}] ${clause.title}", accentPaint)
            drawWrapped("Excerpt: ${clause.verbatimExcerpt}", bodyPaint, indent = 54f)
            drawWrapped("Impact: ${clause.plainEnglishSummary}", bodyPaint, indent = 54f)
            if (clause.suggestedRedline.isNotBlank()) {
                drawWrapped("Counter-Offer: ${clause.suggestedRedline}", bodyPaint, indent = 54f)
            }
            if (clause.userMarginNote.isNotBlank()) {
                drawWrapped("Margin Note: ${clause.userMarginNote}", monoPaint, indent = 54f)
            }
            y += 8f
        }
        ensureSpace(32f)
        y += 6f
        drawWrapped(
            "Disclaimer: Informational lease analysis only — not legal advice. " +
                "Verify statutory limits and AI suggestions with a qualified attorney.",
            bodyPaint,
        )
    }

    fun finishCurrentPage() {
        pdf.finishPage(page)
    }

    private fun ensureSpace(needed: Float) {
        if (y + needed > pageHeight - 48f) {
            pdf.finishPage(page)
            pageNumber += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 48f
        }
    }

    private fun drawWrapped(text: String, paint: Paint, indent: Float = 42f, lineHeight: Float = 15f) {
        val maxWidth = pageWidth - indent - 42f
        val words = text.split(Regex("""\s+"""))
        var line = StringBuilder()
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), indent, y, paint)
                y += lineHeight
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) {
            ensureSpace(lineHeight)
            canvas.drawText(line.toString(), indent, y, paint)
            y += lineHeight
        }
    }
}
