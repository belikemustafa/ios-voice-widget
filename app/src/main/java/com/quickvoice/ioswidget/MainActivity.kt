package com.quickvoice.ioswidget

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Minimal iOS-styled companion screen (only shown if opened from the app drawer).
 * Lets the user grant Microphone access, pin the 1x1 widget in one tap,
 * and open their Recordings folder.
 */
class MainActivity : Activity() {

    companion object {
        private const val REQ_MIC = 101
    }

    private lateinit var statusText: TextView
    private lateinit var micButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dp = resources.displayMetrics.density
        fun Int.dp() = (this * dp).toInt()

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#000000"))
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.dp(), 56.dp(), 24.dp(), 32.dp())
        }

        val title = TextView(this).apply {
            text = "Voice Memos Widget"
            textSize = 28f
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "1×1 silent one-tap recorder for Pixel. Recordings are saved as .m4a files in your Recordings folder."
            textSize = 15f
            setTextColor(Color.parseColor("#8E8E93"))
            setPadding(0, 8.dp(), 0, 24.dp())
        }

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#1C1C1E"))
            cornerRadius = 18.dp().toFloat()
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(20.dp(), 20.dp(), 20.dp(), 20.dp())
        }

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16.dp())
        }

        micButton = createIosButton("Grant Microphone Access", "#FF3B30", dp) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQ_MIC
            )
        }

        val pinButton = createIosButton("Add 1×1 Widget to Home Screen", "#2C2C2E", dp) {
            val mgr = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, VoiceWidgetProvider::class.java)
            if (mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
            }
        }

        val openFilesButton = createIosButton("Open Recordings Folder", "#2C2C2E", dp) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "audio/*")
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
            }
        }

        val tipText = TextView(this).apply {
            text = "Tip: Long-press your home screen → Widgets → Voice Memos Widget (1×1). Tap once to start recording silently; tap again to stop."
            textSize = 13f
            setTextColor(Color.parseColor("#8E8E93"))
            setPadding(0, 20.dp(), 0, 0)
        }

        card.addView(statusText)
        card.addView(micButton)
        card.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 12.dp()) })
        card.addView(pinButton)
        card.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 12.dp()) })
        card.addView(openFilesButton)

        container.addView(title)
        container.addView(subtitle)
        container.addView(card)
        container.addView(tipText)

        root.addView(container)
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
    }

    private fun refreshStatus() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            statusText.text = "Microphone: Ready ✓\nNotifications: Off by default"
            micButton.visibility = View.GONE
        } else {
            statusText.text = "Microphone permission is needed once before tapping the widget."
            micButton.visibility = View.VISIBLE
        }
    }

    private fun createIosButton(
        label: String,
        hexColor: String,
        dp: Float,
        onClick: () -> Unit
    ): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor(hexColor))
            cornerRadius = 14f * dp
        }
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = bg
            gravity = Gravity.CENTER
            setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (14 * dp).toInt())
            setOnClickListener { onClick() }
        }
    }
}
