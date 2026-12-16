package com.elfaria.app

import android.app.Activity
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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val requestOverlayCode = 1001
    private val requestGalleryCode = 1002

    private lateinit var store: ElfariaStateStore
    private lateinit var tvStatusSummary: TextView
    private lateinit var etTranslateInput: EditText
    private lateinit var btnSwitchLang: Button
    private lateinit var tvTranslationOutput: TextView
    private lateinit var etCommand: EditText
    private lateinit var tvConsoleLog: TextView

    private var lastTranslatedText: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = ElfariaStateStore(this)

        tvStatusSummary = findViewById(R.id.tvStatusSummary)
        etTranslateInput = findViewById(R.id.etTranslateInput)
        btnSwitchLang = findViewById(R.id.btnSwitchLang)
        tvTranslationOutput = findViewById(R.id.tvTranslationOutput)
        etCommand = findViewById(R.id.etCommand)
        tvConsoleLog = findViewById(R.id.tvConsoleLog)

        val btnStartOverlay: Button = findViewById(R.id.btnStartOverlay)
        val btnFeed: Button = findViewById(R.id.btnFeed)
        val btnChangeOutfit: Button = findViewById(R.id.btnChangeOutfit)
        val btnCheckGallery: Button = findViewById(R.id.btnCheckGallery)
        val btnTranslateNow: Button = findViewById(R.id.btnTranslateNow)
        val btnTranslateClipboard: Button = findViewById(R.id.btnTranslateClipboard)
        val btnCopyResult: Button = findViewById(R.id.btnCopyResult)
        val btnSaveLink: Button = findViewById(R.id.btnSaveLink)
        val btnRunCommand: Button = findViewById(R.id.btnRunCommand)
        val btnCopyLatestNote: Button = findViewById(R.id.btnCopyLatestNote)

        btnStartOverlay.setOnClickListener {
            ensureOverlayAndStart()
        }

        btnFeed.setOnClickListener {
            val reply = store.feed(20)
            toast(reply)
            refreshUI(reply)
            notifyOverlay()
        }

        btnChangeOutfit.setOnClickListener {
            val next = store.cycleOutfit()
            val reply = "Siz uchun \"$next\" libosini kiydim."
            toast(reply)
            refreshUI(reply)
            notifyOverlay()
        }

        btnCheckGallery.setOnClickListener {
            openGalleryPicker()
        }

        btnSwitchLang.setOnClickListener {
            val mode = store.cycleLangMode()
            btnSwitchLang.text = "Til: $mode"
            val reply = "Tarjima yo'nalishi $mode etib o'zgartirildi."
            toast(reply)
            refreshUI(reply)
            notifyOverlay()
        }

        btnTranslateNow.setOnClickListener {
            val text = etTranslateInput.text.toString().trim()
            if (text.isEmpty()) {
                toast("Avval tarjima qilinadigan matn kiriting.")
                return@setOnClickListener
            }
            val mode = store.getLangMode()
            val translated = store.translateOffline(text, mode)
            lastTranslatedText = translated
            tvTranslationOutput.text = "[$mode]\n$translated"
            store.setLastMessage("[$mode] $translated")
            refreshUI("Matn tarjima qilindi ($mode).")
            notifyOverlay()
        }

        btnTranslateClipboard.setOnClickListener {
            val clipText = readClipboardText()
            if (clipText.isBlank()) {
                toast("Buferda nusxalangan matn topilmadi.")
                return@setOnClickListener
            }
            etTranslateInput.setText(clipText)
            val mode = store.getLangMode()
            val translated = store.translateOffline(clipText, mode)
            lastTranslatedText = translated
            tvTranslationOutput.text = "[$mode] Buferdan:\n$translated"
            store.setLastMessage("[$mode] $translated")
            refreshUI("Buferdagi matn tarjima qilindi.")
            notifyOverlay()
        }

        btnCopyResult.setOnClickListener {
            val toCopy = if (lastTranslatedText.isNotBlank()) lastTranslatedText else store.getLastMessage()
            copyToClipboard("Elfaria Tarjima", toCopy)
            toast("Natija buferga nusxalandi.")
        }

        btnSaveLink.setOnClickListener {
            val raw = etCommand.text.toString().trim()
            if (raw.isEmpty()) {
                toast("Saqlash uchun havola kiriting.")
                return@setOnClickListener
            }
            val res = store.addLink(raw)
            etCommand.setText("")
            toast(res)
            refreshUI(res)
            notifyOverlay()
        }

        btnRunCommand.setOnClickListener {
            val raw = etCommand.text.toString().trim()
            if (raw.isEmpty()) {
                toast("Kunlik yozuv yoki buyruq kiriting.")
                return@setOnClickListener
            }
            val res = store.runCommand(raw)
            etCommand.setText("")
            toast(res)
            refreshUI(res)
            notifyOverlay()
        }

        btnCopyLatestNote.setOnClickListener {
            val latestLink = store.getLinks().firstOrNull()
            val latestNote = store.getNotes().firstOrNull()
            val chosen = latestNote ?: latestLink ?: store.getLastMessage()
            copyToClipboard("Elfaria Yozuv", chosen)
            toast("Oxirgi yozuv buferga nusxalandi.")
        }

        refreshUI()
    }

    override fun onResume() {
        super.onResume()
        refreshUI()
    }

    private fun openGalleryPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            startActivityForResult(intent, requestGalleryCode)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_PICK).apply {
                type = "image/*"
            }
            startActivityForResult(fallback, requestGalleryCode)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestOverlayCode) {
            if (canDrawOverlay()) {
                startElfariaOverlay()
            } else {
                toast("Ekran ustidan ishlash ruxsatini yoqing.")
            }
            return
        }

        if (requestCode == requestGalleryCode && resultCode == Activity.RESULT_OK) {
            val uri: Uri? = data?.data
            if (uri != null) {
                val savedPath = saveUriToInternalAvatar(uri)
                if (savedPath != null) {
                    store.setAvatarPath(savedPath)
                    val msg = "Elfaria uchun haqiqiy rasm muvaffaqiyatli o'rnatildi!"
                    toast(msg)
                    refreshUI(msg)
                    notifyOverlay()
                } else {
                    val msg = store.addNote("Galereya rasmiga havola: $uri")
                    toast("Rasm saqlandi.")
                    refreshUI(msg)
                }
            }
        }
    }

    private fun saveUriToInternalAvatar(uri: Uri): String? {
        return try {
            val input = contentResolver.openInputStream(uri) ?: return null
            val outFile = File(filesDir, "elfaria_custom_avatar.webp")
            input.use { inp ->
                FileOutputStream(outFile).use { out ->
                    inp.copyTo(out)
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        } catch (_: Exception) {
            null
        }
    }

    private fun canDrawOverlay(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun ensureOverlayAndStart() {
        if (canDrawOverlay()) {
            startElfariaOverlay()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, requestOverlayCode)
        }
    }

    private fun startElfariaOverlay() {
        val intent = Intent(this, ElfariaOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        val msg = "Elfaria ekran ustiga chiqarildi! Sizga hamrohlik qilishga tayyor."
        store.setLastMessage(msg)
        refreshUI(msg)
    }

    private fun notifyOverlay() {
        if (!canDrawOverlay()) return
        val intent = Intent(this, ElfariaOverlayService::class.java).apply {
            action = "ACTION_REFRESH_OVERLAY"
        }
        try {
            startService(intent)
        } catch (_: Exception) {
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun readClipboardText(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this)?.toString()?.trim() ?: ""
    }

    private fun refreshUI(latestEvent: String? = null) {
        val mode = store.getLangMode()
        btnSwitchLang.text = "Til: $mode"

        val avatarStatus = if (store.getAvatarPath().isNotBlank() && File(store.getAvatarPath()).exists()) {
            "Haqiqiy rasm ulangan"
        } else {
            "Standart anime ko'rinish"
        }

        tvStatusSummary.text =
            "Holat: ${store.emotionEmoji()} ${store.getMood()} | Quvvat: ${store.getHunger()}%\n" +
            "Libos: ${store.getCurrentOutfit()} | Tarjima: $mode\n" +
            "Tasvir: $avatarStatus"

        val recentLinks = store.getLinks().take(3)
        val recentNotes = store.getNotes().take(4)

        val sb = StringBuilder()
        if (!latestEvent.isNullOrBlank()) {
            sb.append("Xabar: $latestEvent\n\n")
        }
        sb.append("Saqlangan havolalar:\n")
        recentLinks.forEach { sb.append("• $it\n") }
        sb.append("\nKunlik yozuvlar:\n")
        recentNotes.forEach { sb.append("• $it\n") }

        tvConsoleLog.text = sb.toString().trim()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
