package com.aurorapdf.app

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayOutputStream

/**
 * One screen that serves all five tools. The mode comes from the intent,
 * files are picked with the Storage Access Framework, and the result is
 * saved with the system file picker — nothing is uploaded anywhere.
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

    private val pickMultiple = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pickedUris = uris
        findViewById<TextView>(R.id.fileListText).text =
            if (uris.isEmpty()) getString(R.string.no_file_picked)
            else uris.joinToString("\n") { it.lastPathSegment ?: it.toString() }
    }

    private val pickSingle = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        pickedUris = if (uri == null) emptyList() else listOf(uri)
        findViewById<TextView>(R.id.fileListText).text =
            uri?.lastPathSegment ?: getString(R.string.no_file_picked)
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
    }

    private fun runTool() {
        if (pickedUris.isEmpty()) {
            Toast.makeText(this, getString(R.string.pick_a_file_first), Toast.LENGTH_SHORT).show()
            return
        }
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
                runOnUiThread {
                    status.text = getString(R.string.done_size, result.first.size / 1024)
                    saveFile.launch(outputName)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = getString(R.string.failed, e.message ?: "")
                }
            }
        }.start()
    }
}
