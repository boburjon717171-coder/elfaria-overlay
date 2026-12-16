package com.elfaria.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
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
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class ElfariaOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var store: ElfariaStateStore

    private val handler = Handler(Looper.getMainLooper())
    private val periodicTask = object : Runnable {
        override fun run() {
            refreshBubble(store.tickHungerAndTime())
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = ElfariaStateStore(this)
        startForegroundNotification()
        setupOverlay()
        handler.postDelayed(periodicTask, 45_000L)
    }

    private fun startForegroundNotification() {
        val channelId = "elfaria_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Elfaria Ekran Hamrohi",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("Elfaria ekranda faol")
            .setContentText("Kiyim: ${store.getCurrentOutfit()} • Quvvat: ${store.getHunger()}%")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()

        startForeground(101, notification)
    }

    private fun setupOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_elfaria, null)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 260
        }

        val tvBubble = overlayView.findViewById<TextView>(R.id.tvBubble)
        val layoutQuick = overlayView.findViewById<LinearLayout>(R.id.layoutQuickActions)
        val btnFeed = overlayView.findViewById<Button>(R.id.btnQuickFeed)
        val btnOutfit = overlayView.findViewById<Button>(R.id.btnQuickOutfit)
        val btnHide = overlayView.findViewById<Button>(R.id.btnQuickHide)
        val avatarContainer = overlayView.findViewById<LinearLayout>(R.id.avatarContainer)

        refreshBubble("Qalaysan? Bugun kuning qanday o'tyapti?")

        btnFeed.setOnClickListener {
            refreshBubble(store.feed(30))
        }

        btnOutfit.setOnClickListener {
            val next = store.cycleOutfit()
            refreshBubble("Kiyim almashtirildi: $next ✨")
        }

        btnHide.setOnClickListener {
            overlayView.alpha = if (overlayView.alpha < 0.5f) 1.0f else 0.25f
            refreshBubble(if (overlayView.alpha < 0.5f) "Yashirin rejimda turibman..." else "Qaytdim! Qalaysan?")
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        avatarContainer.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY - dy).coerceAtLeast(0)
                    windowManager.updateViewLayout(overlayView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        layoutQuick.visibility =
                            if (layoutQuick.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                        tvBubble.visibility = View.VISIBLE
                        refreshBubble(
                            "Elfaria [${store.getCurrentOutfit()}] • Quvvat ${store.getHunger()}% ${store.emotionEmoji()}"
                        )
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(overlayView, params)
    }

    private fun refreshBubble(message: String) {
        val tvBubble = overlayView.findViewById<TextView>(R.id.tvBubble)
        val tvEmotion = overlayView.findViewById<TextView>(R.id.tvEmotionBadge)
        val tvOutfitShort = overlayView.findViewById<TextView>(R.id.tvOutfitShort)

        tvBubble.text = message
        tvEmotion.text = store.emotionEmoji()
        tvOutfitShort.text = store.getCurrentOutfit()
    }

    override fun onDestroy() {
        handler.removeCallbacks(periodicTask)
        if (::overlayView.isInitialized && overlayView.isAttachedToWindow) {
            windowManager.removeView(overlayView)
        }
        super.onDestroy()
    }
}
