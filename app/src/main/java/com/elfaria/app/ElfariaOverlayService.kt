package com.elfaria.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.abs

class ElfariaOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var store: ElfariaStateStore
    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var floatAnimator: ValueAnimator? = null
    private var breathAnimatorSet: AnimatorSet? = null

    private val handler = Handler(Looper.getMainLooper())
    private var currentSourceText = "Assalomu alaykum! Bugun sizga qanday yordam bera olaman?"

    private val idleTicker = object : Runnable {
        override fun run() {
            val view = overlayView
            val p = params
            if (view != null && p != null && view.isAttachedToWindow) {
                val tvBubble = view.findViewById<TextView>(R.id.tvBubbleText)
                val clips = listOf(
                    "Assalomu alaykum! Sizga qanday yordam bera olaman?",
                    "Matnni nusxa olsangiz, darhol tarjima qilib beraman.",
                    "Quvvatingiz: ${store.getHunger()}%. Men doim yoningizdaman!",
                    "Bugun ${store.getLangMode()} rejimida tarjima qilishga tayyorman."
                )
                val nextMsg = clips.random()
                currentSourceText = nextMsg
                tvBubble.text = nextMsg
                animateTalkBounce(view.findViewById(R.id.ivElfariaCharacter))
            }
            handler.postDelayed(this, 14000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = ElfariaStateStore(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        showOverlay()
        handler.postDelayed(idleTicker, 14000L)
    }

    private fun startForegroundNotification() {
        val channelId = "elfaria_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Elfaria Ekrandagi Hamroh",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("Elfaria")
            .setContentText("Sizga hamrohlik qilmoqda...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()

        startForeground(1001, notification)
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

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            typeFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 260
        }

        val tvBubble = view.findViewById<TextView>(R.id.tvBubbleText)
        val tvOutfitTag = view.findViewById<TextView>(R.id.tvElfariaOutfitTag)
        val ivCharacter = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
        val btnCopy = view.findViewById<Button>(R.id.btnCopyBubble)
        val btnTranslate = view.findViewById<Button>(R.id.btnTranslateBubble)
        val btnFeed = view.findViewById<Button>(R.id.btnFeedOverlay)
        val btnOutfit = view.findViewById<Button>(R.id.btnOutfitOverlay)
        val btnLang = view.findViewById<Button>(R.id.btnLangOverlay)
        val btnHide = view.findViewById<Button>(R.id.btnHideOverlay)

        currentSourceText = store.getLastMessage()
        tvBubble.text = currentSourceText
        tvOutfitTag.text = store.getCurrentOutfit()
        btnLang.text = store.getLangMode()

        startCharacterAnimation(ivCharacter)

        btnCopy.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Elfaria matn", tvBubble.text.toString())
            clipboard.setPrimaryClip(clip)
            tvBubble.text = "Matn buferga nusxalandi!"
            animateTalkBounce(ivCharacter)
        }

        btnTranslate.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            val textToTranslate = if (!clipText.isNullOrEmpty() && clipText != tvBubble.text.toString()) {
                currentSourceText = clipText
                clipText
            } else {
                currentSourceText
            }
            val translated = store.translateOffline(textToTranslate, store.getLangMode())
            tvBubble.text = translated
            store.setLastMessage(translated)
            animateTalkBounce(ivCharacter)
        }

        btnFeed.setOnClickListener {
            val msg = store.feed(20)
            currentSourceText = msg
            tvBubble.text = msg
            tvOutfitTag.text = store.getCurrentOutfit()
            animateTalkBounce(ivCharacter)
        }

        btnOutfit.setOnClickListener {
            val next = store.cycleOutfit()
            val msg = "Siz uchun \"$next\" libosini kiydim."
            currentSourceText = msg
            tvBubble.text = msg
            tvOutfitTag.text = next
            animateTalkBounce(ivCharacter)
        }

        btnLang.setOnClickListener {
            val nextLang = store.cycleLangMode()
            btnLang.text = nextLang
            val msg = "Tarjima rejimi: $nextLang"
            currentSourceText = msg
            tvBubble.text = msg
            animateTalkBounce(ivCharacter)
        }

        btnHide.setOnClickListener {
            stopSelf()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    layoutParams.x = (initialX + dx).coerceAtLeast(0)
                    layoutParams.y = (initialY + dy).coerceAtLeast(0)
                    if (view.isAttachedToWindow) {
                        windowManager.updateViewLayout(view, layoutParams)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val msg = "Sizni eshitaman! Nimada yordam bera olaman?"
                        currentSourceText = msg
                        tvBubble.text = msg
                        animateTalkBounce(ivCharacter)
                    }
                    true
                }
                else -> false
            }
        }

        ivCharacter.setOnTouchListener(dragListener)
        tvBubble.setOnTouchListener(dragListener)

        windowManager.addView(view, layoutParams)
        overlayView = view
        params = layoutParams
    }

    private fun startCharacterAnimation(target: View) {
        floatAnimator?.cancel()
        breathAnimatorSet?.cancel()

        floatAnimator = ValueAnimator.ofFloat(0f, -8f, 0f).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                target.translationY = anim.animatedValue as Float
            }
            start()
        }

        val scaleX = ObjectAnimator.ofFloat(target, View.SCALE_X, 1.0f, 1.04f, 1.0f).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
        }
        val scaleY = ObjectAnimator.ofFloat(target, View.SCALE_Y, 1.0f, 1.03f, 1.0f).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
        }

        breathAnimatorSet = AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            start()
        }
    }

    private fun animateTalkBounce(target: View) {
        val jump = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, target.translationY, target.translationY - 12f, target.translationY).apply {
            duration = 360L
            interpolator = AccelerateDecelerateInterpolator()
        }
        jump.start()
    }

    override fun onDestroy() {
        handler.removeCallbacks(idleTicker)
        floatAnimator?.cancel()
        breathAnimatorSet?.cancel()
        overlayView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        overlayView = null
        super.onDestroy()
    }
}
