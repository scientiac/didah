package com.didah.app.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object Haptics {
  private fun vibrator(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

  private fun pulse(context: Context, durationMs: Long, amplitude: Int) {
    val v = vibrator(context) ?: return
    if (!v.hasVibrator()) return
    try {
      v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
    } catch (_: Throwable) {
      // Ignore if device blocks vibration
    }
  }

  /** Crisp light click for taps, tiles, and key presses. */
  fun click(context: Context) {
    pulse(context, durationMs = 20L, amplitude = 190)
  }

  /** Stronger thump for misses, unlocks, and long-press actions. */
  fun heavy(context: Context) {
    pulse(context, durationMs = 45L, amplitude = 255)
  }
}
