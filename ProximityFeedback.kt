package com.example.runnerble

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Vibration + bip de plus en plus rapides en se rapprochant (niveaux 0..5). */
class ProximityFeedback(ctx: Context) {
    var vibrate = true
    var beep = true

    private val intervals = longArrayOf(0, 2000, 1200, 700, 400, 180)
    private val handler = Handler(Looper.getMainLooper())
    private var level = 0
    private var running = false

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private var tone: ToneGenerator? = null

    private val pulse = object : Runnable {
        override fun run() {
            val delay = intervals.getOrElse(level) { 0L }
            if (!running || delay == 0L) { running = false; return }
            doPulse()
            handler.postDelayed(this, delay)
        }
    }

    private fun doPulse() {
        if (vibrate) {
            val v = vibrator
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION") v.vibrate(60)
                }
            }
        }
        if (beep) {
            if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
        }
    }

    fun setLevel(newLevel: Int) {
        level = newLevel
        val wants = intervals.getOrElse(newLevel) { 0L } > 0L
        if (wants && !running) { running = true; handler.post(pulse) }
        else if (!wants) { running = false; handler.removeCallbacks(pulse) }
    }

    fun stop() {
        running = false
        handler.removeCallbacks(pulse)
        tone?.release(); tone = null
        vibrator?.cancel()
    }
}
