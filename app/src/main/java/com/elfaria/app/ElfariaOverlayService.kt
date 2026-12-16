package com.elfaria.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class ElfariaOverlayService : Service() {

    private val channelId = "elfaria_overlay_channel"
    private val notifId = 2026

    private val dialogueLines = listOf(
        "Assalomu alaykum! Sizga qanday yordam bera olaman?",
        "Men sizning yoningizdaman, bemalol ishlaringizni davom ettiring.",
        "Bugun juda chiroyli kayfiyatdasiz, sizga hamrohlik qilishdan xursandman.",
        "Muhim havola yoki kunlik yozuv bo'lsa, 'Saqlash' tugmasini bosing.",
        "Kerakli matnni nusxalash uchun 'Nusxa' tugmasidan foydalanishingiz mumkin.",
        "Libos yoki quvvatni yangilasangiz, men yanada tetik bo'laman!"
    )

    private var lineIndex = 0

    private lateinit var windowManager: WindowManager
    private lateinit var store: ElfariaStateStore
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val animHandler = Handler(Looper.getMainLooper())
    private var phase = 0.0
    private var vx = 6
    private var isDragging = false

    private val shimeji3DRunnable = object : Runnable {
        override fun run() {
            val view = overlayView
            val params = layoutParams
            if (view != null && params != null && !isDragging) {
                val density = resources.displayMetrics.density
                val metrics = resources.displayMetrics
                val maxX = (metrics.widthPixels - (150 * density).toInt()).coerceAtLeast(20)

                phase += 0.22
                val wave = sin(phase)
                val depthWave = cos(phase * 0.75)

                params.x += vx
                if (params.x <= 0) {
                    params.x = 0
                    vx = abs(vx)
                } else if (params.x >= maxX) {
                    params.x = maxX
                    vx = -abs(vx)
                }

                val baseY = (200 * density).toInt()
                params.y = (baseY + (wave * 18 * density).toInt()).coerceAtLeast(40)

                try {
                    windowManager.updateViewLayout(view, params)
                } catch (_: Exception) {
                }

                val charView = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
                val ringBack = view.findViewById<View>(R.id.ring3DBack)
                val shadowFloor = view.findViewById<View>(R.id.shadow3DFloor)

                val facingTilt = if (vx >= 0) 16f else -16f
                val rotY = (facingTilt + wave * 22.0).toFloat()
                val rotX = (depthWave * 12.0).toFloat()
                val scale = 1.0f + (depthWave * 0.05).toFloat()

                charView?.apply {
                    cameraDistance = 15000f * density
                    animate()
                        .rotationY(rotY)
                        .rotationX(rotX)
                        .scaleX(scale)
                        .scaleY(scale)
                        .setDuration(110)
                        .start()
                }

                ringBack?.apply {
                    cameraDistance = 15000f * density
                    animate()
                        .rotation(phase.toFloat() * 20f)
                        .rotationY(-rotY * 0.65f)
                        .scaleX(1.06f + (wave * 0.08).toFloat())
                        .scaleY(1.06f + (wave * 0.08).toFloat())
                        .setDuration(110)
                        .start()
                }

                shadowFloor?.apply {
                    val shadowScale = (1.0 - (wave * 0.16)).toFloat().coerceIn(0.75f, 1.2f)
                    animate()
                        .scaleX(shadowScale)
                        .translationX(-rotY * 0.4f)
                        .setDuration(110)
                        .start()
                }
            }
            animHandler.postDelayed(this, 110)
        }
    }

    private fun nextLine(): String {
        val text = dialogueLines[lineIndex % dialogueLines.size]
        lineIndex = (lineIndex + 1) % dialogueLines.size
        store.setLastMessage(text)
        return text
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = ElfariaStateStore(this)
        nextLine()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(notifId, buildNotification())
        showOverlay()
        animHandler.post(shimeji3DRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        nextLine()
        if (overlayView == null) {
            showOverlay()
        }
        bindOverlayViews()
        return START_STICKY
    }

    override fun onDestroy() {
        animHandler.removeCallbacks(shimeji3DRunnable)
        removeOverlay()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                channelId,
                "Elfaria Shimeji 3D",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("Elfaria 3D Shimeji faol")
            .setContentText(store.getLastMessage())
            .setSmallIcon(R.drawable.elfaria_character)
            .build()
    }

    private fun showOverlay() {
        if (overlayView != null) return

        val inflater = LayoutInflater.from(this)
        val view = inflater.inflate(R.layout.overlay_elfaria, null)

        val typeFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            typeFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 200
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        val charView = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
        charView?.setOnTouchListener { v, event ->
            val density = resources.displayMetrics.density
            v.cameraDistance = 15000f * density
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isDragging = true
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    v.animate().rotationY(360f).scaleX(1.12f).scaleY(1.12f).setDuration(350).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()
                    v.rotationY = (dx / 4f).coerceIn(-40f, 40f)
                    v.rotationX = (-dy / 5f).coerceIn(-25f, 25f)
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    val movedX = abs(event.rawX - initialTouchX)
                    val movedY = abs(event.rawY - initialTouchY)
                    v.rotationY = 0f
                    v.rotationX = 0f
                    v.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
                    if (movedX < 8f && movedY < 8f) {
                        nextLine()
                        bindOverlayViews()
                    }
                    true
                }
                else -> false
            }
        }

        overlayView = view
        layoutParams = params
        windowManager.addView(view, params)
        bindOverlayViews()
    }

    private fun bindOverlayViews() {
        val view = overlayView ?: return
        val tvBubble = view.findViewById<TextView>(R.id.tvBubbleText)
        val tvOutfit = view.findViewById<TextView>(R.id.tvElfariaOutfitTag)
        val ivChar = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
        val btnCopy = view.findViewById<Button>(R.id.btnCopyBubble)
        val btnTranslate = view.findViewById<Button>(R.id.btnTranslateBubble)
        val btnFeed = view.findViewById<Button>(R.id.btnFeedOverlay)
        val btnOutfit = view.findViewById<Button>(R.id.btnOutfitOverlay)
        val btnSave = view.findViewById<Button>(R.id.btnLangOverlay)
        val btnHide = view.findViewById<Button>(R.id.btnHideOverlay)

        tvBubble?.text = store.getLastMessage()
        tvOutfit?.text = "${store.emotionEmoji()} ${store.getCurrentOutfit()}"
        btnSave?.text = "Saqlash"

        val avatarPath = store.getAvatarPath()
        if (avatarPath.isNotBlank() && File(avatarPath).exists()) {
            val bmp = BitmapFactory.decodeFile(avatarPath)
            if (bmp != null) {
                ivChar?.setImageBitmap(bmp)
            } else {
                ivChar?.setImageResource(R.drawable.elfaria_character)
            }
        } else {
            ivChar?.setImageResource(R.drawable.elfaria_character)
        }

        btnCopy?.setOnClickListener {
            val txt = tvBubble?.text?.toString().orEmpty()
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Elfaria", txt))
            Toast.makeText(this, "Nusxalandi", Toast.LENGTH_SHORT).show()
        }

        btnTranslate?.setOnClickListener {
            val target = readClipboard().ifBlank { tvBubble?.text?.toString().orEmpty() }
            val result = store.runCommand(target)
            nextLine()
            bindOverlayViews()
            Toast.makeText(this, result, Toast.LENGTH_SHORT).show()
        }

        btnFeed?.setOnClickListener {
            store.feed(20)
            nextLine()
            bindOverlayViews()
            Toast.makeText(this, store.getLastMessage(), Toast.LENGTH_SHORT).show()
        }

        btnOutfit?.setOnClickListener {
            store.cycleOutfit()
            nextLine()
            bindOverlayViews()
            Toast.makeText(this, store.getLastMessage(), Toast.LENGTH_SHORT).show()
        }

        btnSave?.setOnClickListener {
            val target = readClipboard().ifBlank { tvBubble?.text?.toString().orEmpty() }
            val result = store.runCommand(target)
            nextLine()
            bindOverlayViews()
            Toast.makeText(this, result, Toast.LENGTH_SHORT).show()
        }

        btnHide?.setOnClickListener {
            stopSelf()
        }
    }

    private fun readClipboard(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this)?.toString()?.trim() ?: ""
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        layoutParams = null
    }
}
