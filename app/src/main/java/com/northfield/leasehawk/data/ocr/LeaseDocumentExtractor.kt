package com.northfield.leasehawk.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

data class ExtractedLeasePayload(
    val extractedText: String,
    val pageImagesJpeg: List<ByteArray>,
    val sourceType: String,
)

class LeaseDocumentExtractor(private val context: Context) {

    suspend fun extractFromUri(uri: Uri): Result<ExtractedLeasePayload> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            when {
                mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf") -> extractFromPdfUri(uri)
                mime.startsWith("image/") -> extractFromImageUri(uri)
                mime.startsWith("text/") -> extractFromTextUri(uri)
                else -> extractFromImageUri(uri)
            }
        }
    }

    suspend fun extractFromBitmap(
        bitmap: Bitmap,
        sourceType: String = "CAMERA_OCR",
    ): Result<ExtractedLeasePayload> = withContext(Dispatchers.IO) {
        runCatching {
            val scaled = scaleBitmapForOcr(bitmap)
            val ocrText = runMlKitOcr(scaled)
            val jpeg = bitmapToJpeg(scaled)
            require(ocrText.isNotBlank()) {
                "No readable lease text detected in photo. Try flatter lighting or paste text."
            }
            ExtractedLeasePayload(
                extractedText = ocrText.take(LeaseImportSanitizer.MAX_RAW_TEXT_CHARS),
                pageImagesJpeg = listOf(jpeg),
                sourceType = sourceType,
            )
        }
    }

    private fun extractFromTextUri(uri: Uri): ExtractedLeasePayload {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            readBoundedBytes(stream, LeaseImportSanitizer.MAX_IMPORT_BYTES).toString(Charsets.UTF_8)
        }.orEmpty()
        require(raw.isNotBlank()) { "Shared text document was empty." }
        return ExtractedLeasePayload(
            extractedText = raw.take(LeaseImportSanitizer.MAX_RAW_TEXT_CHARS),
            pageImagesJpeg = emptyList(),
            sourceType = "SHARED_TEXT",
        )
    }

    private suspend fun extractFromImageUri(uri: Uri): ExtractedLeasePayload {
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            readBoundedBytes(it, LeaseImportSanitizer.MAX_PDF_BYTES)
        } ?: error("Unable to open selected image.")
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("Unsupported image file format.")
        val scaled = scaleBitmapForOcr(bitmap)
        val ocrText = runMlKitOcr(scaled)
        if (ocrText.isBlank()) {
            error("No legible lease text found in image.")
        }
        return ExtractedLeasePayload(
            extractedText = ocrText.take(LeaseImportSanitizer.MAX_RAW_TEXT_CHARS),
            pageImagesJpeg = listOf(bitmapToJpeg(scaled)),
            sourceType = "IMAGE_OCR",
        )
    }

    private suspend fun extractFromPdfUri(uri: Uri): ExtractedLeasePayload {
        val tempFile = File.createTempFile("leasehawk_import_", ".pdf", context.cacheDir)
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use {
                readBoundedBytes(it, LeaseImportSanitizer.MAX_PDF_BYTES)
            } ?: error("Unable to read selected PDF.")
            require(bytes.isNotEmpty()) { "Selected PDF is empty." }
            tempFile.writeBytes(bytes)

            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            return pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderPdfPages(renderer, bytes)
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun renderPdfPages(renderer: PdfRenderer, rawBytes: ByteArray): ExtractedLeasePayload {
        val maxPages = renderer.pageCount.coerceAtMost(8)
        val combinedText = StringBuilder()
        val renderedJpegs = mutableListOf<ByteArray>()
        for (index in 0 until maxPages) {
            renderer.openPage(index).use { page ->
                val width = (page.width * 2).coerceIn(720, 1650)
                val height = (page.height * 2).coerceIn(960, 2200)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val pageText = runCatching { runMlKitOcr(bmp) }.getOrDefault("")
                if (pageText.isNotBlank()) {
                    combinedText.appendLine("--- Page ${index + 1} ---")
                    combinedText.appendLine(pageText)
                }
                if (index < 4) {
                    renderedJpegs += bitmapToJpeg(scaleBitmapForOcr(bmp, 1280))
                }
                bmp.recycle()
            }
        }
        val finalText = combinedText.toString().ifBlank { extractAsciiFallbackFromPdfBytes(rawBytes) }
        require(finalText.isNotBlank()) {
            "Could not extract text from PDF. If encrypted, paste the lease text instead."
        }
        return ExtractedLeasePayload(
            extractedText = finalText.take(LeaseImportSanitizer.MAX_RAW_TEXT_CHARS),
            pageImagesJpeg = renderedJpegs,
            sourceType = "PDF_OCR",
        )
    }

    private suspend fun runMlKitOcr(bitmap: Bitmap): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognizer.process(image).await().text.orEmpty().trim()
    }

    private fun extractAsciiFallbackFromPdfBytes(bytes: ByteArray): String {
        val raw = bytes.toString(Charsets.ISO_8859_1)
        return Regex("""\(([^()]{4,180})\)""").findAll(raw)
            .map { it.groupValues[1].replace("\\(", "(").replace("\\)", ")") }
            .filter { seg ->
                val alphaRatio = seg.count { it.isLetterOrDigit() || it == ' ' || it == '$' }
                alphaRatio > seg.length * 0.65
            }
            .take(400)
            .joinToString(" ")
            .trim()
    }

    private fun scaleBitmapForOcr(source: Bitmap, maxDim: Int = 1800): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDim) return source
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (source.width * ratio).toInt().coerceAtLeast(1)
        val h = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun bitmapToJpeg(bitmap: Bitmap): ByteArray {
        return ByteArrayOutputStream().use { baos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 78, baos)
            baos.toByteArray()
        }
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }
}
