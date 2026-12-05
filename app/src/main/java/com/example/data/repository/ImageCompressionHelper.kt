package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object ImageCompressionHelper {
    /**
     * Compresses an image selected via the zero-permission Android Photo Picker into a compact
     * JPEG Data URI (<= ~80 KB) suitable for direct Firestore persistence without Firebase Storage.
     */
    suspend fun compressUriToDataUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        quality: Int = 68
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val rawW = boundsOpts.outWidth.coerceAtLeast(1)
            val rawH = boundsOpts.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while (rawW / sampleSize > maxDimension * 2 || rawH / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))

            val scale = minOf(
                1f,
                maxDimension.toFloat() / decoded.width.coerceAtLeast(1),
                maxDimension.toFloat() / decoded.height.coerceAtLeast(1)
            )
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val resized = if (scale < 1f) Bitmap.createScaledBitmap(decoded, targetW, targetH, true) else decoded
            if (resized != decoded) decoded.recycle()

            val baos = ByteArrayOutputStream()
            var currentQuality = quality
            resized.compress(Bitmap.CompressFormat.JPEG, currentQuality, baos)
            while (baos.size() > 95_000 && currentQuality > 30) {
                baos.reset()
                currentQuality -= 10
                resized.compress(Bitmap.CompressFormat.JPEG, currentQuality, baos)
            }
            resized.recycle()

            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            Result.success("data:image/jpeg;base64,$b64")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
        return try {
            val payload = if (dataUri.startsWith("data:image")) {
                dataUri.substringAfter("base64,", "")
            } else {
                dataUri
            }
            if (payload.isBlank()) return null
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun readDisplayName(context: Context, uri: Uri): String {
        var name = "Document"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx) ?: name
            }
        }
        return name
    }

    /**
     * Generates a clean multi-line PDF report inside app cache for sharing or exporting.
     */
    suspend fun generateWorkPdfReport(
        context: Context,
        fileName: String,
        title: String,
        lines: List<String>
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val titlePaint = Paint().apply {
                color = Color.parseColor("#1565C0")
                textSize = 18f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 11f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = 48f
            canvas.drawText(title, 36f, y, titlePaint)
            y += 28f

            for (line in lines) {
                if (y > pageHeight - 48f) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(line.take(92), 36f, y, bodyPaint)
                y += 18f
            }
            document.finishPage(page)

            val outDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { document.writeTo(it) }
            document.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
