package com.example.game

import com.example.model.PlayerState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object MathUtils {
    fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float = hypot(x2 - x1, y2 - y1)

    fun fmtDist(d: Float): String {
        return if (d < 1000f) {
            "${d.roundToInt()} m"
        } else {
            val km = (d / 1000f)
            String.format("%.1f km", km).replace('.', ',')
        }
    }

    fun normAngle(ang: Float): Float {
        var a = ang
        val twoPi = (2.0 * PI).toFloat()
        while (a > PI) a -= twoPi
        while (a < -PI) a += twoPi
        return a
    }

    fun turnToward(currentAngle: Float, wantAngle: Float, maxTurn: Float): Float {
        val d = normAngle(wantAngle - currentAngle)
        return currentAngle + max(-maxTurn, min(maxTurn, d))
    }

    fun playerBowHits(player: PlayerState, tx: Float, ty: Float): Boolean {
        val dx = tx - player.gX
        val dy = ty - player.gY
        val d = hypot(dx, dy).coerceAtLeast(1f)
        val forwardX = sin(player.angle)
        val forwardY = -cos(player.angle)
        return (dx / d) * forwardX + (dy / d) * forwardY > 0.75f
    }
}
