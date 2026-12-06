package com.aurorapdf.app

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/**
 * AuroraPDF home screen: one beautiful card per tool.
 * Everything is offline — no account, no upload, no ads.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        openTool(R.id.cardMerge, ToolActivity.MODE_MERGE_PDF)
        openTool(R.id.cardCompressPdf, ToolActivity.MODE_COMPRESS_PDF)
        openTool(R.id.cardImageToPdf, ToolActivity.MODE_IMAGE_TO_PDF)
        openTool(R.id.cardCompressImage, ToolActivity.MODE_COMPRESS_IMAGE)
        openTool(R.id.cardResizeImage, ToolActivity.MODE_RESIZE_IMAGE)

        findViewById<LinearLayout>(R.id.cardBangla).setOnClickListener {
            startActivity(Intent(this, BanglaActivity::class.java))
        }
    }

    private fun openTool(viewId: Int, mode: String) {
        findViewById<LinearLayout>(viewId).setOnClickListener {
            val intent = Intent(this, ToolActivity::class.java)
            intent.putExtra(ToolActivity.EXTRA_MODE, mode)
            startActivity(intent)
        }
    }
}
