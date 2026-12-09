package com.example.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.webkit.JavascriptInterface

class HapticController(context: Context) {

    private val appContext = context.applicationContext

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun hasVibrator(): Boolean = vibrator?.hasVibrator() == true

    fun vibrateOnce(durationMs: Long) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val safeDuration = durationMs.coerceIn(1L, MAX_SINGLE_DURATION_MS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(
                VibrationEffect.createOneShot(safeDuration, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(safeDuration)
        }
    }

    fun vibratePattern(timings: LongArray) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator() || timings.isEmpty()) return
        val safeTimings = LongArray(timings.size.coerceAtMost(MAX_PATTERN_STEPS)) { index ->
            timings[index].coerceIn(0L, MAX_SINGLE_DURATION_MS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createWaveform(safeTimings, -1))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(safeTimings, -1)
        }
    }

    fun vibrateTestPulse() {
        vibratePattern(longArrayOf(0L, 60L, 45L, 120L))
    }

    fun cancel() {
        vibrator?.cancel()
    }

    companion object {
        private const val MAX_SINGLE_DURATION_MS = 5000L
        private const val MAX_PATTERN_STEPS = 32
    }
}

class DreadwaterHapticsBridge(
    private val hapticController: HapticController,
    private val isAllowedOrigin: () -> Boolean,
) {
    @JavascriptInterface
    fun vibrate(durationMs: Long) {
        if (!isAllowedOrigin()) return
        if (durationMs <= 0L) {
            hapticController.cancel()
        } else {
            hapticController.vibrateOnce(durationMs)
        }
    }

    @JavascriptInterface
    fun vibratePattern(patternCsv: String) {
        if (!isAllowedOrigin()) return
        val parts = patternCsv.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .toLongArray()
        if (parts.isEmpty()) {
            hapticController.cancel()
        } else {
            // Prepend 0ms initial delay if the web Vibration API array starts with vibrate duration
            val waveform = LongArray(parts.size + 1)
            waveform[0] = 0L
            for (i in parts.indices) {
                waveform[i + 1] = parts[i]
            }
            hapticController.vibratePattern(waveform)
        }
    }

    @JavascriptInterface
    fun cancel() {
        if (!isAllowedOrigin()) return
        hapticController.cancel()
    }
}
