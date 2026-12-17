package com.elfaria.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs

class ElfariaOverlayService : Service() {

    private val channelId = "elfaria_overlay_channel"
    private val notifId = 2026

    private val dialogueLines = listOf(
        "Assalomu alaykum! Sizga qanday yordam bera olaman?",
        "Men sizning yoningizdaman, bemalol ishlaringizni davom ettiring.",
        "Muhim havola yoki kunlik yozuv bo'lsa, 'Nusxa' bosib yozing va 'Saqlash'ni bosing.",
        "Libos yoki quvvatni yangilasangiz, men yanada tetik bo'laman!"
    )

    private var lineIndex = 0
    private var menuExpanded = false
    private var writeMode = false

    private lateinit var windowManager: WindowManager
    private lateinit var store: ElfariaStateStore
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (overlayView == null) {
            showOverlay()
        }
        bindOverlayViews()
        return START_STICKY
    }

    override fun onDestroy() {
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
            .setContentText("Menyuni ochish uchun Elfaria ustiga bosing")
            .setSmallIcon(R.drawable.elfaria_character)
            .build()
    }

    private fun updateWindowFocusable(focusable: Boolean) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        params.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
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
            y = 220
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        val charView = view.findViewById<ImageView>(R.id.ivElfariaCharacter)
        charView?.apply {
            rotationX = 0f
            rotationY = 0f
            rotation = 0f
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
        }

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
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val movedX = abs(event.rawX - initialTouchX)
                    val movedY = abs(event.rawY - initialTouchY)
                    if (movedX < 8f && movedY < 8f) {
                        menuExpanded = !menuExpanded
                        if (!menuExpanded) {
                            writeMode = false
                            updateWindowFocusable(false)
                        } else {
                            nextLine()
                        }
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
        val writeBar = view.findViewById<LinearLayout>(R.id.writeBar)
        val etInput = view.findViewById<EditText>(R.id.etOverlayInput)
        val btnCopy = view.findViewById<Button>(R.id.btnCopyBubble)
        val btnNextLine = view.findViewById<Button>(R.id.btnTranslateBubble)
        val btnFeed = view.findViewById<Button>(R.id.btnFeedOverlay)
        val btnOutfit = view.findViewById<Button>(R.id.btnOutfitOverlay)
        val btnSave = view.findViewById<Button>(R.id.btnLangOverlay)
        val btnHide = view.findViewById<Button>(R.id.btnHideOverlay)

        val bubbleBar = tvBubble?.parent as? LinearLayout
        val actionBar = btnFeed?.parent as? LinearLayout

        val panelVisibility = if (menuExpanded) View.VISIBLE else View.GONE
        bubbleBar?.visibility = panelVisibility
        actionBar?.visibility = panelVisibility
        tvOutfit?.visibility = panelVisibility
        writeBar?.visibility = if (menuExpanded && writeMode) View.VISIBLE else View.GONE

        tvBubble?.text = store.getLastMessage()
        tvOutfit?.text = "${store.emotionEmoji()}${store.getCurrentOutfit()}"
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
            writeMode = !writeMode
            updateWindowFocusable(writeMode)
            bindOverlayViews()
            if (writeMode) {
                etInput?.requestFocus()
            }
        }

        btnNextLine?.setOnClickListener {
            nextLine()
            bindOverlayViews()
        }

        btnSave?.setOnClickListener {
            val typed = etInput?.text?.toString()?.trim().orEmpty()
            if (typed.isEmpty()) {
                Toast.makeText(this, "Avval kerakli narsani yozing", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val result = store.runCommand(typed)
            etInput?.setText("")
            writeMode = false
            updateWindowFocusable(false)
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

        btnHide?.setOnClickListener {
            writeMode = false
            updateWindowFocusable(false)
            stopSelf()
        }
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
