package com.aurorapdf.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * One screen that serves all five tools. The mode comes from the intent,
 * files are picked with the Storage Access Framework, and the result is
 * saved with the system file picker — nothing is uploaded anywhere.
 *
 * v1.1: shows a preview of the picked file, a GREEN Run button, and a LARGE
 * result preview below Run, inside the app.
 */
class ToolActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_MERGE_PDF = "merge_pdf"
        const val MODE_COMPRESS_PDF = "compress_pdf"
        const val MODE_IMAGE_TO_PDF = "image_to_pdf"
        const val MODE_COMPRESS_IMAGE = "compress_image"
        const val MODE_RESIZE_IMAGE = "resize_image"
    }

    private lateinit var mode: String
    private var pickedUris: List<Uri> = emptyList()
    private var outputBytes: ByteArray? = null
    private var outputName: String = "aurora-output"
    private var outputMime: String = "application/pdf"
    private var previewBitmap: Bitmap? = null
    private var resultBitmap: Bitmap? = null

    private fun isPdfMode() = mode == MODE_MERGE_PDF || mode == MODE_COMPRESS_PDF

    private val pickMultiple = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pickedUris = uris
        findViewById<TextView>(R.id.fileListText).text =
            if (uris.isEmpty()) getString(R.string.no_file_picked)
            else uris.joinToString("\n") { it.lastPathSegment ?: it.toString() }
        clearResult()
        showPickedPreview()
    }

    private val pickSingle = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        pickedUris = if (uri == null) emptyList() else listOf(uri)
        findViewById<TextView>(R.id.fileListText).text =
            uri?.lastPathSegment ?: getString(R.string.no_file_picked)
        clearResult()
        showPickedPreview()
    }

    // "*/*" so both PDF and JPEG results can be saved from the same launcher.
    private val saveFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri == null || outputBytes == null) return@registerForActivityResult
        contentResolver.openOutputStream(uri)?.use { it.write(outputBytes!!) }
        Toast.makeText(this, getString(R.string.saved), Toast.LENGTH_SHORT).show()
        findViewById<TextView>(R.id.statusText).text = getString(R.string.saved)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tool)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_MERGE_PDF

        val titles = mapOf(
            MODE_MERGE_PDF to Pair(R.string.merge_pdf, R.string.merge_pdf_desc),
            MODE_COMPRESS_PDF to Pair(R.string.compress_pdf, R.string.compress_pdf_desc),
            MODE_IMAGE_TO_PDF to Pair(R.string.image_to_pdf, R.string.image_to_pdf_desc),
            MODE_COMPRESS_IMAGE to Pair(R.string.compress_image, R.string.compress_image_desc),
            MODE_RESIZE_IMAGE to Pair(R.string.resize_image, R.string.resize_image_desc)
        )
        val (titleRes, descRes) = titles[mode]!!
        findViewById<TextView>(R.id.toolTitle).text = getString(titleRes)
        findViewById<TextView>(R.id.toolDesc).text = getString(descRes)

        // Show only the options this tool needs.
        findViewById<LinearLayout>(R.id.optionsCompressImage).visibility =
            if (mode == MODE_COMPRESS_IMAGE) View.VISIBLE else View.GONE
        findViewById<LinearLayout>(R.id.optionsResize).visibility =
            if (mode == MODE_RESIZE_IMAGE) View.VISIBLE else View.GONE

        findViewById<Button>(R.id.pickButton).setOnClickListener {
            when (mode) {
                MODE_MERGE_PDF -> pickMultiple.launch(arrayOf("application/pdf"))
                MODE_IMAGE_TO_PDF -> pickMultiple.launch(arrayOf("image/*"))
                MODE_COMPRESS_PDF -> pickSingle.launch(arrayOf("application/pdf"))
                else -> pickSingle.launch(arrayOf("image/*"))
            }
        }

        findViewById<Button>(R.id.runButton).setOnClickListener { runTool() }

        findViewById<Button>(R.id.saveButton).setOnClickListener {
            if (outputBytes != null) saveFile.launch(outputName)
        }
    }

    override fun onDestroy() {
        previewBitmap?.recycle()
        resultBitmap?.recycle()
        super.onDestroy()
    }

    /** Preview of the picked file: first image, or the first page of a PDF. */
    private fun showPickedPreview() {
        val preview = findViewById<ImageView>(R.id.previewImage)
        val info = findViewById<TextView>(R.id.previewInfo)
        if (pickedUris.isEmpty()) {
            preview.visibility = View.GONE
            info.visibility = View.GONE
            return
        }
        Thread {
            try {
                val uri = pickedUris[0]
                val name = uri.lastPathSegment ?: ""
                val extra = if (pickedUris.size > 1) "  +${pickedUris.size - 1} more" else ""
                val bitmap: Bitmap?
                var pageCount = 0
                if (isPdfMode()) {
                    val pages = contentResolver.openInputStream(uri)?.use {
                        PdfUtils.renderPages(it, 0.9f)
                    } ?: emptyList()
                    pageCount = pages.size
                    bitmap = pages.firstOrNull()
                    pages.drop(1).forEach { it.recycle() }
                } else {
                    bitmap = contentResolver.openInputStream(uri)?.use {
                        decodeSampled(it, 1200)
                    }
                }
                val infoText = if (isPdfMode() && pageCount > 0) {
                    "$name • $pageCount pages$extra"
                } else {
                    "$name$extra"
                }
                runOnUiThread {
                    previewBitmap?.recycle()
                    previewBitmap = bitmap
                    if (bitmap != null) {
                        preview.setImageBitmap(bitmap)
                        preview.visibility = View.VISIBLE
                    } else {
                        preview.visibility = View.GONE
                    }
                    info.text = infoText
                    info.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                runOnUiThread {
                    preview.visibility = View.GONE
                    info.visibility = View.GONE
                }
            }
        }.start()
    }

    /** Decode an image stream scaled down so the preview stays light. */
    private fun decodeSampled(input: InputStream, maxSide: Int): Bitmap? {
        val bytes = input.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    /** First page of a PDF result, or the image result itself, as a bitmap. */
    private fun resultBitmap(bytes: ByteArray, isPdf: Boolean): Bitmap? {
        return if (isPdf) {
            val pages = PdfUtils.renderPages(ByteArrayInputStream(bytes), 1.0f)
            val first = pages.firstOrNull()
            pages.drop(1).forEach { it.recycle() }
            first
        } else {
            decodeSampled(ByteArrayInputStream(bytes), 1400)
        }
    }

    /** LARGE result preview below Run, inside the app. */
    private fun showResultPreview(bytes: ByteArray, isPdf: Boolean) {
        val preview = findViewById<ImageView>(R.id.resultPreview)
        val info = findViewById<TextView>(R.id.resultInfo)
        val save = findViewById<Button>(R.id.saveButton)
        Thread {
            val bitmap = try {
                resultBitmap(bytes, isPdf)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                resultBitmap?.recycle()
                resultBitmap = bitmap
                if (bitmap != null) {
                    preview.setImageBitmap(bitmap)
                    preview.visibility = View.VISIBLE
                } else {
                    preview.visibility = View.GONE
                }
                info.visibility = View.VISIBLE
                save.visibility = View.VISIBLE
            }
        }.start()
    }

    private fun clearResult() {
        outputBytes = null
        resultBitmap?.recycle()
        resultBitmap = null
        findViewById<ImageView>(R.id.resultPreview).visibility = View.GONE
        findViewById<TextView>(R.id.resultInfo).visibility = View.GONE
        findViewById<Button>(R.id.saveButton).visibility = View.GONE
    }

    private fun runTool() {
        if (pickedUris.isEmpty()) {
            Toast.makeText(this, getString(R.string.pick_a_file_first), Toast.LENGTH_SHORT).show()
            return
        }
        clearResult()
        val status = findViewById<TextView>(R.id.statusText)
        status.text = getString(R.string.working)
        Thread {
            try {
                val result: Pair<ByteArray, String> = when (mode) {
                    MODE_MERGE_PDF -> {
                        val streams = pickedUris.map { contentResolver.openInputStream(it)!! }
                        val bytes = PdfUtils.merge(streams)
                        streams.forEach { it.close() }
                        bytes to "aurora-merged.pdf"
                    }
                    MODE_COMPRESS_PDF -> {
                        val stream = contentResolver.openInputStream(pickedUris[0])!!
                        val bytes = PdfUtils.compress(stream)
                        stream.close()
                        bytes to "aurora-compressed.pdf"
                    }
                    MODE_IMAGE_TO_PDF -> {
                        val bitmaps = pickedUris.mapNotNull {
                            contentResolver.openInputStream(it)?.use { s -> ImageUtils.decode(s) }
                        }
                        val bytes = PdfUtils.imagesToPdf(bitmaps)
                        bitmaps.forEach { it.recycle() }
                        bytes to "aurora-images.pdf"
                    }
                    MODE_COMPRESS_IMAGE -> {
                        val targetKb = findViewById<EditText>(R.id.targetKbInput)
                            .text.toString().toIntOrNull() ?: 200
                        val bitmap = contentResolver.openInputStream(pickedUris[0])!!
                            .use { ImageUtils.decode(it)!! }
                        val bytes = ImageUtils.compressToKb(bitmap, targetKb)
                        bitmap.recycle()
                        bytes to "aurora-compressed.jpg"
                    }
                    else -> { // MODE_RESIZE_IMAGE
                        val width = findViewById<EditText>(R.id.widthInput)
                            .text.toString().toIntOrNull()
                        val height = findViewById<EditText>(R.id.heightInput)
                            .text.toString().toIntOrNull()
                        val bitmap = contentResolver.openInputStream(pickedUris[0])!!
                            .use { ImageUtils.decode(it)!! }
                        val resized = ImageUtils.resize(bitmap, width, height)
                        val out = ByteArrayOutputStream()
                        resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                        bitmap.recycle()
                        resized.recycle()
                        out.toByteArray() to "aurora-resized.jpg"
                    }
                }
                outputBytes = result.first
                outputName = result.second
                outputMime = if (outputName.endsWith(".pdf")) "application/pdf" else "image/jpeg"
                val isPdf = outputName.endsWith(".pdf")
                runOnUiThread {
                    status.text = getString(R.string.done_size, result.first.size / 1024)
                    showResultPreview(result.first, isPdf)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = getString(R.string.failed, e.message ?: "")
                }
            }
        }.start()
    }
}
