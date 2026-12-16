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

class ElfariaOverlayService : Service() {

    private val channelId = "elfaria_overlay_channel"
    private val notifId = 2026

    private lateinit var windowManager: WindowManager
    private lateinit var store: ElfariaStateStore
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val animHandler = Handler(Looper.getMainLooper())
    private var animTick = 0

    private val breatheRunnable = object : Runnable {
        override fun run() {
            overlayView?.let { root ->
                val charView = root.findViewById<ImageView>(R.id.ivElfariaCharacter)
                animTick++
                val scale = if (animTick % 2 == 0) 1.025f else 0.99f
                charView?.animate()
                    ?.scaleX(scale)
                    ?.scaleY(scale)
                    ?.setDuration(750)
                    ?.start()
            }
            animHandler.postDelayed(this, 1500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = ElfariaStateStore(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(notifId, buildNotification())
        showOverlay()
        animHandler.post(breatheRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (overlayView == null) {
            showOverlay()
        }
        bindOverlayViews()
        return START_STICKY
    }

    override fun onDestroy() {
        animHandler.removeCallbacks(breatheRunnable)
        removeOverlay()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                channelId,
                "Elfaria Suzuvchi Yordamchi",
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
            .setContentTitle("Elfaria faol")
            .setContentText("Sizga ekran ustida hamrohlik qilmoqda")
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
            y = 180
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        val charView = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
        charView?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = kotlin.math.abs(event.rawX - initialTouchX)
                    val dy = kotlin.math.abs(event.rawY - initialTouchY)
                    if (dx < 8f && dy < 8f) {
                        val greet = "Assalomu alaykum! Quvvat: ${store.getHunger()}%. Sizga qanday yordam bera olaman?"
                        store.setLastMessage(greet)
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
        val btnLang = view.findViewById<Button>(R.id.btnLangOverlay)
        val btnHide = view.findViewById<Button>(R.id.btnHideOverlay)

        tvBubble?.text = store.getLastMessage()
        tvOutfit?.text = "${store.emotionEmoji()} ${store.getCurrentOutfit()}"
        btnLang?.text = store.getLangMode()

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
            cm.setPrimaryClip(ClipData.newPlainText("Elfaria Matn", txt))
            Toast.makeText(this, "Matn nusxalandi", Toast.LENGTH_SHORT).show()
        }

        btnTranslate?.setOnClickListener {
            val clip = readClipboard()
            val source = if (clip.isNotBlank()) clip else (tvBubble?.text?.toString() ?: "")
            val mode = store.getLangMode()
            val translated = store.translateOffline(source, mode)
            val resultText = "[$mode] $translated"
            store.setLastMessage(resultText)
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Elfaria Tarjima", translated))
            bindOverlayViews()
            Toast.makeText(this, "Tarjima qilindi va nusxalandi", Toast.LENGTH_SHORT).show()
        }

        btnFeed?.setOnClickListener {
            val msg = store.feed(20)
            bindOverlayViews()
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        btnOutfit?.setOnClickListener {
            val next = store.cycleOutfit()
            bindOverlayViews()
            Toast.makeText(this, "Libos: $next", Toast.LENGTH_SHORT).show()
        }

        btnLang?.setOnClickListener {
            val nextMode = store.cycleLangMode()
            bindOverlayViews()
            Toast.makeText(this, "Til: $nextMode", Toast.LENGTH_SHORT).show()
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
