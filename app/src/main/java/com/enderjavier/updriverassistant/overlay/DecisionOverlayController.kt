package com.enderjavier.updriverassistant.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.getSystemService
import com.enderjavier.updriverassistant.domain.Recommendation
import com.enderjavier.updriverassistant.domain.DecisionResult

class DecisionOverlayController(private val context: Context) {
    private val windowManager = context.getSystemService<WindowManager>()
    private var labelView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var hideRunnable: Runnable? = null

    fun show(result: DecisionResult) {
        Log.d("UpDriverOverlay", "Overlay -> ${result.recommendation} (${result.score})")

        // Request overlay permission if not granted
        if (Settings.canDrawOverlays(context) != true) {
            Toast.makeText(context, "Permite Overlay en Ajustes para mostrar la recomendación", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }

        val wm = windowManager ?: return
        // Auto-hide previously shown overlay if any
        hideRunnable?.let { handler.removeCallbacks(it) }
        val view = labelView ?: TextView(context).also {
            it.setPadding(28, 18, 28, 18)
            it.textSize = 15f
            it.setTextColor(0xFFFFFFFF.toInt())
            it.setBackgroundColor(0xCC1C1B1F.toInt())

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
            }

            wm.addView(it, params)
            labelView = it
        }

        val label = when (result.recommendation) {
            Recommendation.TAKE -> "TOMAR"
            Recommendation.REVIEW -> "REVISAR"
            Recommendation.DISCARD -> "DESCARTAR"
        }
        val clpPerKm = result.payoutPerKm.toInt()
        val effectiveKm = String.format(java.util.Locale.US, "%.1f", result.effectiveKm)
        view.text = "$label  |  $clpPerKm CLP/km  |  $effectiveKm km  |  ${result.score}"

        when (result.recommendation) {
            Recommendation.TAKE -> view.setBackgroundColor(0xCC1F7A5C.toInt())
            Recommendation.REVIEW -> view.setBackgroundColor(0xCCAD7A00.toInt())
            Recommendation.DISCARD -> view.setBackgroundColor(0xCCA63D40.toInt())
        }

        // Auto-hide after a short duration to avoid obstructing UI for too long
        val autoHideMs = 3500L
        val runnable = Runnable { hide() }
        hideRunnable = runnable
        handler.postDelayed(runnable, autoHideMs)
    }

    fun hide() {
        Log.d("UpDriverOverlay", "Hide overlay")
        val wm = windowManager ?: return
        val view = labelView ?: return
        wm.removeView(view)
        labelView = null
    }
}
