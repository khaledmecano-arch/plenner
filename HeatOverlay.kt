package com.example.runnerble

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat

/*
 * Mode "chaud / froid" : plus le signal BLE est fort, plus c'est chaud.
 * Le RSSI est bruite (corps, murs, orientation) : on le lisse et on ajoute
 * une hysteresis pour que l'affichage ne saute pas. Ce n'est PAS une distance exacte.
 */

data class Proximity(val level: Int, val label: String, val rssi: Int, val heat: Float)

class ProximityEngine(private val onUpdate: (Proximity) -> Unit) {
    // Seuils (dBm) par niveau 0..5 — a ajuster apres des tests reels sur ta valise
    private val thr = intArrayOf(-999, -92, -85, -75, -65, -55)
    private val labels = arrayOf("Glacial", "Froid", "Tiède", "Chaud", "Très chaud", "Brûlant !")
    private val hyst = 2.0
    private val alpha = 0.35
    private var ema: Double? = null
    private var level = 0

    fun feed(rssi: Int) {
        val e = ema?.let { it + alpha * (rssi - it) } ?: rssi.toDouble()
        ema = e
        while (level < thr.lastIndex && e >= thr[level + 1] + hyst) level++
        while (level > 0 && e < thr[level] - hyst) level--
        onUpdate(Proximity(level, labels[level], e.toInt(), level / thr.lastIndex.toFloat()))
    }

    fun reset() { ema = null; level = 0 }
}

class HeatView(ctx: Context) : View(ctx) {
    private val cold = ContextCompat.getColor(ctx, R.color.heat_cold)
    private val hot = ContextCompat.getColor(ctx, R.color.heat_hot)
    private val eval = ArgbEvaluator()
    private val bg = Paint()
    private val suitcase = try {
        BitmapFactory.decodeResource(resources, R.drawable.bg_runner)
    } catch (_: Exception) { null }   // au cas ou l'image n'a pas ete ajoutee au module
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 88f; isFakeBoldText = true
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 42f
    }

    private var shownHeat = 0f
    private var label = "Recherche…"
    private var rssi: Int? = null
    private var anim: ValueAnimator? = null

    /** Peut etre appelee depuis n'importe quel thread (callback BLE). */
    fun update(p: Proximity) = post {
        label = p.label; rssi = p.rssi
        anim?.cancel()
        anim = ValueAnimator.ofFloat(shownHeat, p.heat).apply {
            duration = 450; interpolator = DecelerateInterpolator()
            addUpdateListener { shownHeat = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun showLost() = post { label = "Hors de portée"; rssi = null; shownHeat = 0f; invalidate() }

    override fun onDraw(c: Canvas) {
        bg.color = eval.evaluate(shownHeat, cold, hot) as Int
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)

        suitcase?.let { bmp ->
            val w = width * 0.55f
            val h = w * bmp.height / bmp.width
            val left = (width - w) / 2f
            val top = height * 0.12f
            c.drawBitmap(bmp, null, RectF(left, top, left + w, top + h), null)
        }

        val cx = width / 2f
        val cy = height * 0.68f
        c.drawText(label, cx, cy, big)
        rssi?.let { c.drawText("$it dBm", cx, cy + 70f, small) }
        c.drawText(
            "Marche dans la pièce : plus c'est rouge, plus tu es près",
            cx, height * 0.90f, small.apply { textSize = 34f }
        )
    }
}
