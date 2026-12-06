package com.aurorapdf.app

import android.app.Dialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout

/**
 * AuroraPDF home screen (v1.1, Design D): pill header, six cinematic pill
 * cards in a 2-per-row grid, glassy icons sitting low in each card.
 * Tapping anywhere on the header opens the donate popup.
 * Everything is offline — no account, no upload, no ads.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var glowOverlay: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        glowOverlay = findViewById(R.id.glowOverlay)

        // Header tap (anywhere on the banner, heart included) opens donate.
        val header = findViewById<ConstraintLayout>(R.id.headerBanner)
        addPressAnimation(header)
        header.setOnClickListener {
            pulseGlow()
            showDonatePopup()
        }

        bindTool(R.id.cardMerge, ToolActivity.MODE_MERGE_PDF)
        bindTool(R.id.cardCompressPdf, ToolActivity.MODE_COMPRESS_PDF)
        bindTool(R.id.cardImageToPdf, ToolActivity.MODE_IMAGE_TO_PDF)
        bindTool(R.id.cardCompressImage, ToolActivity.MODE_COMPRESS_IMAGE)
        bindTool(R.id.cardResizeImage, ToolActivity.MODE_RESIZE_IMAGE)

        val banglaCard = findViewById<LinearLayout>(R.id.cardBangla)
        addPressAnimation(banglaCard)
        banglaCard.setOnClickListener {
            pulseGlow()
            startActivity(Intent(this, BanglaActivity::class.java))
        }
    }

    private fun bindTool(viewId: Int, mode: String) {
        val card = findViewById<LinearLayout>(viewId)
        addPressAnimation(card)
        card.setOnClickListener {
            pulseGlow()
            val intent = Intent(this, ToolActivity::class.java)
            intent.putExtra(ToolActivity.EXTRA_MODE, mode)
            startActivity(intent)
        }
    }

    /** Press feedback: shrink to 95% while held, spring back on release. */
    private fun addPressAnimation(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false // let the click listener still fire
        }
    }

    /** Subtle glow pulse spreading across the dark background on each tap. */
    private fun pulseGlow() {
        glowOverlay.animate().cancel()
        glowOverlay.alpha = 0f
        glowOverlay.animate().alpha(0.5f).setDuration(180).withEndAction {
            glowOverlay.animate().alpha(0f).setDuration(450).start()
        }.start()
    }

    /** Animated donate popup (scale + fade): "Please Donate" + his real bKash QR.
     *
     * The QR is loaded from res/raw/donate_qr_b64.txt — a base64 copy of the
     * exact file app/src/main/res/drawable/donate_qr.jpg (his real bKash QR,
     * 01905539483, byte-identical). The GitHub connector cannot push binary
     * files, so the .jpg is not in the repo yet; the base64 copy keeps the
     * build working until it is uploaded. Never use a generated/sample QR.
     */
    private fun showDonatePopup() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_donate)
        dialog.setCancelable(true)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val attrs = dialog.window?.attributes
        attrs?.windowAnimations = R.style.DonatePopupAnimation
        dialog.window?.attributes = attrs
        try {
            val base64 = resources.openRawResource(R.raw.donate_qr_b64)
                .bufferedReader().readText()
            val qrBytes = Base64.decode(base64, Base64.DEFAULT)
            val qrBitmap = BitmapFactory.decodeByteArray(qrBytes, 0, qrBytes.size)
            dialog.findViewById<ImageView>(R.id.donateQrImage).setImageBitmap(qrBitmap)
        } catch (e: Exception) {
            // If the QR cannot be decoded, the popup still opens with the
            // title and message; the image area stays blank.
        }
        dialog.findViewById<Button>(R.id.donateCloseButton).setOnClickListener {
            dialog.dismiss()
        }
        dialog.show()
    }
}
