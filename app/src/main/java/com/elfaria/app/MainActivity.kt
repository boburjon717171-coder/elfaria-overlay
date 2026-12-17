package com.elfaria.app

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val requestOverlayCode = 1001
    private val requestGalleryCode = 1002

    private lateinit var store: ElfariaStateStore
    private lateinit var ivHeaderElfaria: ImageView
    private lateinit var tvStatusSummary: TextView
    private lateinit var etCommand: EditText
    private lateinit var tvActivePreview: TextView
    private lateinit var linksContainer: LinearLayout
    private lateinit var notesContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = ElfariaStateStore(this)

        ivHeaderElfaria = findViewById(R.id.ivHeaderElfaria)
        tvStatusSummary = findViewById(R.id.tvStatusSummary)
        etCommand = findViewById(R.id.etCommand)
        tvActivePreview = findViewById(R.id.tvActivePreview)
        linksContainer = findViewById(R.id.linksContainer)
        notesContainer = findViewById(R.id.notesContainer)

        val btnStartOverlay: Button = findViewById(R.id.btnStartOverlay)
        val btnFeed: Button = findViewById(R.id.btnFeed)
        val btnChangeOutfit: Button = findViewById(R.id.btnChangeOutfit)
        val btnCheckGallery: Button = findViewById(R.id.btnCheckGallery)
        val btnSaveLink: Button = findViewById(R.id.btnSaveLink)
        val btnRunCommand: Button = findViewById(R.id.btnRunCommand)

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
                toast("Saqlash uchun yozuv kiriting.")
                return@setOnClickListener
            }
            val res = store.runCommand(raw)
            etCommand.setText("")
            toast(res)
            refreshUI(res)
            notifyOverlay()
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
                    val msg = "Elfaria uchun yangi rasm saqlandi!"
                    toast(msg)
                    refreshUI(msg)
                    notifyOverlay()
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
        val msg = "Elfaria ekran ustiga chiqarildi!"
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

    private fun recallItem(itemText: String) {
        val cleanValue = itemText.replace(Regex("^\\[[^\\]]+\\]\\s*"), "")
        etCommand.setText(cleanValue)
        tvActivePreview.text = "Qayta olindi:\n$cleanValue"
        toast("Yozuv maydonga qayta olindi")
    }

    private fun populateList(container: LinearLayout, items: List<String>) {
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val padH = (12 * density).toInt()
        val padV = (10 * density).toInt()
        val gap = (8 * density).toInt()

        items.take(12).forEach { entry ->
            val btn = TextView(this).apply {
                text = entry
                setTextColor(Color.parseColor("#E6EEFF"))
                textSize = 13f
                setBackgroundColor(Color.parseColor("#101627"))
                setPadding(padH, padV, padH, padV)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = gap
                }
                setOnClickListener {
                    recallItem(entry)
                }
            }
            container.addView(btn)
        }
    }

    private fun refreshUI(latestEvent: String? = null) {
        val avatarPath = store.getAvatarPath()
        val hasCustomAvatar = avatarPath.isNotBlank() && File(avatarPath).exists()
        if (hasCustomAvatar) {
            val bmp = BitmapFactory.decodeFile(avatarPath)
            if (bmp != null) {
                ivHeaderElfaria.setImageBitmap(bmp)
            } else {
                ivHeaderElfaria.setImageResource(R.drawable.elfaria_character)
            }
        } else {
            ivHeaderElfaria.setImageResource(R.drawable.elfaria_character)
        }

        val avatarStatus = if (hasCustomAvatar) "Haqiqiy rasm ulangan" else "Standart rasm ulangan"

        tvStatusSummary.text =
            "Holat: ${store.emotionEmoji()} ${store.getMood()} | Quvvat: ${store.getHunger()}%\n" +
            "Libos: ${store.getCurrentOutfit()} | $avatarStatus"

        if (!latestEvent.isNullOrBlank()) {
            tvActivePreview.text = latestEvent
        }

        populateList(linksContainer, store.getLinks())
        populateList(notesContainer, store.getNotes())
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    cd ~/elfaria-app
cat << 'EOF' >> app/src/main/java/com/elfaria/app/MainActivity.kt
}
