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

    private lateinit var windowManager: WindowManager
    private lateinit var store: ElfariaStateStore
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val animHandler = Handler(Looper.getMainLooper())
    private var phase = 0.0

    private val motion3DRunnable = object : Runnable {
        override fun run() {
            overlayView?.let { root ->
                val density = resources.displayMetrics.density
                val charView = root.findViewById<ImageView>(R.id.ivElfariaCharacter)
                val ringBack = root.findViewById<View>(R.id.ring3DBack)
                val shadowFloor = root.findViewById<View>(R.id.shadow3DFloor)

                phase += 0.24
                val wave = sin(phase)
                val depthWave = cos(phase * 0.7)

                val rotY = (wave * 24.0).toFloat()
                val rotX = (depthWave * 11.0).toFloat()
                val floatY = (wave * 8.5 * density).toFloat()
                val scale = 1.0f + (depthWave * 0.05).toFloat()

                charView?.apply {
                    cameraDistance = 14000f * density
                    animate()
                        .rotationY(rotY)
                        .rotationX(rotX)
                        .translationY(floatY)
                        .scaleX(scale)
                        .scaleY(scale)
                        .setDuration(120)
                        .start()
                }

                ringBack?.apply {
                    cameraDistance = 14000f * density
                    animate()
                        .rotation(phase.toFloat() * 18f)
                        .rotationY(-rotY * 0.7f)
                        .scaleX(1.05f + (wave * 0.08).toFloat())
                        .scaleY(1.05f + (wave * 0.08).toFloat())
                        .alpha(0.28f + ((wave + 1.0) * 0.1).toFloat())
                        .setDuration(120)
                        .start()
                }

                shadowFloor?.apply {
                    val shadowScale = (1.0 - (wave * 0.16)).toFloat().coerceIn(0.75f, 1.2f)
                    animate()
                        .scaleX(shadowScale)
                        .translationX(-rotY * 0.45f)
                        .alpha(0.45f - (wave * 0.12).toFloat())
                        .setDuration(120)
                        .start()
                }
            }
            animHandler.postDelayed(this, 120)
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
        animHandler.post(motion3DRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (overlayView == null) {
            showOverlay()
        }
        bindOverlayViews()
        return START_STICKY
    }

    override fun onDestroy() {
        animHandler.removeCallbacks(motion3DRunnable)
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
            .setContentTitle("Elfaria 3D faol")
            .setContentText("Sizga ekran ustida 3D hamrohlik qilmoqda")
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
        charView?.setOnTouchListener { v, event ->
            val density = resources.displayMetrics.density
            v.cameraDistance = 14000f * density
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    v.animate().rotationY(28f).rotationX(-12f).scaleX(1.12f).scaleY(1.12f).setDuration(120).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()
                    v.rotationY = (dx / 4.5f).coerceIn(-36f, 36f)
                    v.rotationX = (-dy / 6f).coerceIn(-22f, 22f)
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val movedX = abs(event.rawX - initialTouchX)
                    val movedY = abs(event.rawY - initialTouchY)
                    v.animate().rotationY(0f).rotationX(0f).scaleX(1f).scaleY(1f).setDuration(220).start()
                    if (movedX < 8f && movedY < 8f) {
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
        btnLang?.text = "Saqlash"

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
            val target = readClipboard().ifBlank { tvBubble?.text?.toString().orEmpty() }
            val result = store.runCommand(target)
            bindOverlayViews()
            Toast.makeText(this, result, Toast.LENGTH_SHORT).show()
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
            val target = readClipboard().ifBlank { tvBubble?.text?.toString().orEmpty() }
            val result = store.runCommand(target)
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
