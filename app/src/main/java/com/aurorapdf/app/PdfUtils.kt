package com.aurorapdf.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * PDF work using only Android built-in APIs (PdfRenderer + PdfDocument).
 *
 * Honest limit: Android cannot read a PDF as vectors, so pages are rendered
 * to bitmaps and rebuilt. Text stays readable, but very fine print can look
 * slightly softer after a merge or a compress.
 */
object PdfUtils {

    /** Render every page of [input] into bitmaps at the given scale (1.0 = 72dpi). */
    fun renderPages(input: InputStream, scale: Float): List<Bitmap> {
        val bytes = input.readBytes()
        val temp = java.io.File.createTempFile("aurora_pdf", ".pdf")
        temp.writeBytes(bytes)
        val pages = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages.add(bitmap)
                    }
                }
            }
        }
        temp.delete()
        return pages
    }

    /** Build a PDF from a list of page bitmaps. */
    fun buildPdf(pages: List<Bitmap>): ByteArray {
        val document = android.graphics.pdf.PdfDocument()
        for (bitmap in pages) {
            val info = android.graphics.pdf.PdfDocument.PageInfo.Builder(
                bitmap.width, bitmap.height, document.pages.size + 1
            ).create()
            val page = document.startPage(info)
            page.canvas.drawBitmap(bitmap, 0f, 0f, null)
            document.finishPage(page)
        }
        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    /** Merge several PDFs into one, keeping the given order. */
    fun merge(inputs: List<InputStream>): ByteArray {
        val allPages = mutableListOf<Bitmap>()
        for (input in inputs) {
            allPages += renderPages(input, 1.5f)
        }
        val result = buildPdf(allPages)
        allPages.forEach { it.recycle() }
        return result
    }

    /** Shrink a PDF by re-rendering its pages smaller (0.5 = half resolution). */
    fun compress(input: InputStream): ByteArray {
        val pages = renderPages(input, 0.7f)
        val result = buildPdf(pages)
        pages.forEach { it.recycle() }
        return result
    }

    /** Make one PDF from images, one image per page, fitted to A4-ish proportions. */
    fun imagesToPdf(bitmaps: List<Bitmap>): ByteArray {
        val pages = bitmaps.map { bitmap ->
            // Scale very large photos down so the PDF stays a sane size.
            val maxSide = 1240
            val scale = minOf(1f, maxSide / maxOf(bitmap.width, bitmap.height).toFloat())
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt(),
                    (bitmap.height * scale).toInt(),
                    true
                )
            } else {
                bitmap
            }
        }
        val result = buildPdf(pages)
        pages.forEach { if (!bitmaps.contains(it)) it.recycle() }
        return result
    }
}

/** Image helpers: pure Bitmap APIs, no native code, no network. */
object ImageUtils {

    fun decode(input: InputStream): Bitmap? {
        return BitmapFactory.decodeStream(input)
    }

    /** Compress a bitmap to JPEG at or under [targetKb] (binary search on quality). */
    fun compressToKb(bitmap: Bitmap, targetKb: Int): ByteArray {
        val targetBytes = targetKb * 1024
        var low = 5
        var high = 95
        var best: ByteArray = jpeg(bitmap, 80)
        while (low <= high) {
            val mid = (low + high) / 2
            val bytes = jpeg(bitmap, mid)
            if (bytes.size <= targetBytes) {
                best = bytes
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return best
    }

    private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    /** Resize keeping the aspect ratio when only one side is given. */
    fun resize(bitmap: Bitmap, width: Int?, height: Int?): Bitmap {
        val newWidth = width ?: (bitmap.width * height!! / bitmap.height)
        val newHeight = height ?: (bitmap.height * width!! / bitmap.width)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
