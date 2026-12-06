package com.aurorapdf.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Bangla Tools tab: Roman Bangla (Avro) → বাংলা, and Bijoy → Unicode. */
class BanglaActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bangla)

        val input = findViewById<EditText>(R.id.banglaInput)
        val output = findViewById<TextView>(R.id.banglaOutput)

        findViewById<Button>(R.id.convertAvroButton).setOnClickListener {
            output.text = AvroConverter.romanToBangla(input.text.toString())
        }
        findViewById<Button>(R.id.convertBijoyButton).setOnClickListener {
            output.text = AvroConverter.bijoyToUnicode(input.text.toString())
        }
        findViewById<Button>(R.id.copyButton).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("bangla", output.text))
            Toast.makeText(this, getString(R.string.copied), Toast.LENGTH_SHORT).show()
        }
    }
}
