package com.elfaria.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var store: ElfariaStateStore
    private lateinit var tvStatusSummary: TextView
    private lateinit var tvConsoleLog: TextView

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val res = store.addNote("Galereya fayli belgilandi: $uri")
                appendLog(res)
                updateSummary()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = ElfariaStateStore(this)
        tvStatusSummary = findViewById(R.id.tvStatusSummary)
        tvConsoleLog = findViewById(R.id.tvConsoleLog)

        val btnStartOverlay = findViewById<Button>(R.id.btnStartOverlay)
        val btnFeed = findViewById<Button>(R.id.btnFeed)
        val btnChangeOutfit = findViewById<Button>(R.id.btnChangeOutfit)
        val btnCheckGallery = findViewById<Button>(R.id.btnCheckGallery)
        val etCommand = findViewById<EditText>(R.id.etCommand)
        val btnRunCommand = findViewById<Button>(R.id.btnRunCommand)

        btnStartOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                appendLog("Ekran ustidan ishlash ruxsatini yoqing va qayta bosing.")
            } else {
                val serviceIntent = Intent(this, ElfariaOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                appendLog("Elfaria ekran ustiga chiqarildi! Sizga hamrohlik qilishga tayyor.")
            }
        }

        btnFeed.setOnClickListener {
            appendLog(store.feed(25))
            updateSummary()
        }

        btnChangeOutfit.setOnClickListener {
            val next = store.cycleOutfit()
            appendLog("Siz uchun \"$next\" libosi tanlandi.")
            updateSummary()
        }

        btnCheckGallery.setOnClickListener {
            pickMediaLauncher.launch("*/*")
        }

        btnRunCommand.setOnClickListener {
            val cmd = etCommand.text.toString()
            if (cmd.isNotBlank()) {
                val result = store.runCommand(cmd)
                appendLog("> $cmd\n$result")
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Elfaria natija", result))
                etCommand.text.clear()
                updateSummary()
            }
        }

        updateSummary()
        val recentNotes = store.getNotes().take(5)
        if (recentNotes.isNotEmpty()) {
            tvConsoleLog.text = "Oxirgi yozuvlar:\n" + recentNotes.joinToString("\n")
        }
    }

    private fun updateSummary() {
        val outfitsText = store.getOutfits().joinToString(", ")
        tvStatusSummary.text =
            "Qahramon: Elfaria ${store.emotionEmoji()} | Libos: ${store.getCurrentOutfit()} | Tarjima: ${store.getLangMode()}\n" +
            "Quvvat: ${store.getHunger()}% | Garderob: $outfitsText"
    }

    private fun appendLog(line: String) {
        val current = tvConsoleLog.text.toString()
        tvConsoleLog.text = "$line\n\n$current".take(2500)
    }
}
