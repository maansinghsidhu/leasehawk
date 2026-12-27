package com.northfield.leasehawk.data.export

import android.content.Context
import android.content.Intent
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
            val pageWidth = 612
            val pageHeight = 792
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var y = 48f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(23, 25, 28)
                textSize = 20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 83, 9)
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(40, 44, 52)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 64, 175)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val rulePaint = Paint().apply {
                color = Color.rgb(214, 206, 192)
                strokeWidth = 1.2f
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNumber += 1
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawWrapped(text: String, paint: Paint, indent: Float = 42f, lineHeight: Float = 15f) {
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

            canvas.drawText("LEASEHAWK AUDIT & EVIDENCE DOSSIER", 42f, y, accentPaint)
            y += 22f
            canvas.drawText(bundle.document.propertyName, 42f, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Jurisdiction: ${bundle.stateRule.stateName} (${bundle.stateRule.stateCode}) | Notice Opt-Out: ${bundle.summary.noticeDeadlineIso}",
                42f,
                y,
                bodyPaint,
            )
            y += 14f
            canvas.drawLine(42f, y, pageWidth - 42f, y, rulePaint)
            y += 20f

            val base = LeaseImportSanitizer.formatDollars(bundle.summary.baseRentCents)
            val effective = LeaseImportSanitizer.formatDollars(bundle.summary.effectiveMonthlyCostCents)
            val delta = LeaseImportSanitizer.formatDollars(bundle.summary.hiddenFeeMonthlyDeltaCents)
            canvas.drawText(
                "Base Rent: $base/mo   |   Effective True Cost: $effective/mo (+$delta/mo, +${bundle.summary.hiddenFeePremiumPct}%)",
                42f,
                y,
                monoPaint,
            )
            y += 16f
            canvas.drawText(
                "Risk Index: ${bundle.summary.leaseRiskIndex}/100   |   Deposit Ratio: ${bundle.summary.depositToRentRatio}x   |   Break Fee: ${LeaseImportSanitizer.formatDollars(bundle.summary.earlyTerminationExposureCents)}",
                42f,
                y,
                monoPaint,
            )
            y += 20f

            if (aiAudit != null) {
                canvas.drawText("AI EXECUTIVE SUMMARY", 42f, y, accentPaint)
                y += 15f
                drawWrapped(aiAudit.summaryVerdict, bodyPaint)
                y += 10f
            }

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

            pdf.finishPage(page)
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
