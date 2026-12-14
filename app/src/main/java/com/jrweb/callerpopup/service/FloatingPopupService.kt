package com.jrweb.callerpopup.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class FloatingPopupService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
    }

    private fun startForegroundNotification() {
        val channelId = "jrweb_caller_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "نمایش اطلاعات تماس JRweb",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("یادداشت تماس JRweb فعال است")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .build()
        startForeground(101, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        removeOverlay()

        val name = intent.getStringExtra("CUSTOMER_NAME") ?: "مشتری"
        val phone = intent.getStringExtra("CUSTOMER_PHONE") ?: ""
        val tagName = intent.getStringExtra("TAG_NAME") ?: ""
        val tagColorHex = intent.getStringExtra("TAG_COLOR") ?: "#4A148C"
        val fieldsText = intent.getStringExtra("FIELDS_TEXT") ?: ""

        showOverlay(name, phone, tagName, tagColorHex, fieldsText)
        return START_NOT_STICKY
    }

    private fun showOverlay(
        name: String,
        phone: String,
        tagName: String,
        tagColorHex: String,
        fieldsText: String
    ) {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val parsedColor = try {
            Color.parseColor(tagColorHex)
        } catch (e: Exception) {
            Color.parseColor("#4A148C")
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 36, 44, 36)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 36f
                setStroke(10, parsedColor)
            }
            elevation = 24f
        }

        val headerBadge = TextView(this).apply {
            text = "    "
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(24, 10, 24, 10)
            background = GradientDrawable().apply {
                setColor(parsedColor)
                cornerRadius = 20f
            }
        }
        container.addView(headerBadge)

        val titleView = TextView(this).apply {
            text = " ()"
            setTextColor(Color.parseColor("#1A0D36"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 20, 0, 12)
        }
        container.addView(titleView)

        if (fieldsText.isNotBlank()) {
            val detailsView = TextView(this).apply {
                text = fieldsText
                setTextColor(Color.parseColor("#222222"))
                textSize = 15f
                setLineSpacing(8f, 1.1f)
                setPadding(0, 8, 0, 24)
            }
            container.addView(detailsView)
        }

        val closeBtn = Button(this).apply {
            text = "بستن پنجره"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(parsedColor)
                cornerRadius = 24f
            }
            setOnClickListener {
                removeOverlay()
                stopSelf()
            }
        }
        container.addView(closeBtn)

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.90).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }

        overlayView = container
        windowManager?.addView(overlayView, params)
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {}
            overlayView = null
        }
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}
