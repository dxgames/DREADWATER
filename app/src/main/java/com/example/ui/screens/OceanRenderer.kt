package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.assets.AssetSpriteManager
import com.example.game.MathUtils
import com.example.game.WorldSimulation
import com.example.model.GameConstants
import com.example.model.GameState
import com.example.ui.theme.DreadColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object OceanRenderer {

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }

    private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    fun DrawScope.renderWorld(
        world: WorldSimulation,
        sprites: AssetSpriteManager,
        w: Float,
        h: Float,
        safeTopDp: Float,
        safeRightDp: Float
    ) {
        val camX: Float
        val camY: Float
        var shakeX = 0f
        var shakeY = 0f

        if (world.gameState == GameState.MENU || world.gameState == GameState.LOADING) {
            camX = -w / 2f
            camY = -h / 2f
        } else {
            val be = world.battleEnemy
            if (be != null && be.type == "kraken" && be.resurrect > 0) {
                val mag = 3f + 5f * (1f - be.resurrect / 600f)
                shakeX = ((Math.random().toFloat() - 0.5f) * 2f) * mag
                shakeY = ((Math.random().toFloat() - 0.5f) * 2f) * mag
            }
            camX = world.player.gX - w / 2f + shakeX
            camY = world.player.gY - h / 2f + shakeY
        }

        // Ocean background
        drawRect(color = DreadColors.OceanBlue, size = Size(w, h))

        // Waves
        world.waves.forEach { wv ->
            val sx = ((wv.x - camX % w) + w * 2f) % w
            val sy = ((wv.y - camY % h) + h * 2f) % h
            val len = 20f + sin(world.gameTime * 2.0 + wv.offset).toFloat() * 5f
            drawLine(
                color = Color.White.copy(alpha = 0.25f),
                start = Offset(sx, sy),
                end = Offset(sx + len, sy),
                strokeWidth = 3f
            )
        }

        val activeKraken = world.battleEnemy?.takeIf { it.type == "kraken" }

        // World space drawing
        withTransform({
            translate(-camX, -camY)
        }) {
            // 1. Ports
            if (world.gameState != GameState.BATTLE) {
                GameConstants.PORTS.forEach { pt ->
                    val spriteKey = when (pt.type) {
                        "home" -> "portHome"
                        "small" -> "portSmall"
                        "med" -> "portMed"
                        else -> "portBig"
                    }
                    drawSprite(sprites, world.gameTime, spriteKey, pt.x, pt.y, pt.radius * 2f, 0f, isStatic = true)
                    labelPaint.textSize = 14f
                    labelPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(pt.name, pt.x, pt.y + pt.radius + 18f, labelPaint)
                }

                // 2. Islands
                world.islands.forEach { i ->
                    drawSprite(sprites, world.gameTime, "island", i.x, i.y, i.radius * 2f, 0f, isStatic = true)
                }

                // 3. Treasure Sites
                world.treasureSites.forEach { t ->
                    drawSprite(sprites, world.gameTime, "island", t.x, t.y, t.radius * 2f, 0f, isStatic = true)
                    if (t.active) {
                        labelPaint.textSize = 36f
                        labelPaint.color = android.graphics.Color.RED
                        drawContext.canvas.nativeCanvas.drawText("X", t.x, t.y + 12f, labelPaint)
                    }
                }

                // 4. Wrecks
                world.wrecks.forEach { wr ->
                    if (wr.alpha > 0.02f) {
                        drawSprite(
                            sprites, world.gameTime, "wreck", wr.x, wr.y,
                            65f * wr.scale, wr.angle, isStatic = false, alpha = wr.alpha
                        )
                        if (wr.state == "uninspected") {
                            emojiPaint.textSize = 14f
                            emojiPaint.alpha = (wr.alpha * 255).toInt().coerceIn(0, 255)
                            drawContext.canvas.nativeCanvas.drawText("💀", wr.x, wr.y - 34f, emojiPaint)
                            emojiPaint.alpha = 255
                        }
                    }
                }

                // 5. Rocks
                world.rocks.forEach { r ->
                    drawSprite(sprites, world.gameTime, "rock", r.x, r.y, r.size * 2.2f, 0f, isStatic = true)
                }

                // 6. Enemies (non-kraken)
                world.enemies.forEach { e ->
                    val k = when (e.type) {
                        "hunter" -> "hunter"
                        "big" -> "shipBig"
                        "med" -> "shipMed"
                        "ghost" -> "ghost"
                        else -> "shipSmall"
                    }
                    val eAlpha = if (e.type == "ghost") {
                        0.45f + 0.35f * absSin(world.gameTime * 3.0)
                    } else 1f
                    drawSprite(sprites, world.gameTime, k, e.x, e.y, e.size * 2.4f, e.angle, isStatic = false, alpha = eAlpha)
                }

                // 7. Roaming sinking ships
                world.roamingSinkingShips.forEach { s ->
                    if (s.alpha > 0.02f) {
                        val k = when (s.type) {
                            "hunter" -> "hunter"
                            "big" -> "shipBig"
                            "med" -> "shipMed"
                            else -> "shipSmall"
                        }
                        drawSprite(
                            sprites, world.gameTime, k, s.x, s.y,
                            s.size * 2.4f * s.scale, s.angle, isStatic = false, alpha = s.alpha
                        )
                    }
                }
            } else {
                // Arena battle enemy
                val be = world.battleEnemy
                if (be != null && be.type != "kraken") {
                    val k = when (be.type) {
                        "hunter" -> "hunter"
                        "big" -> "shipBig"
                        "med" -> "shipMed"
                        "ghost" -> "ghost"
                        else -> "shipSmall"
                    }
                    val a = if (be.type == "ghost") 0.5f + 0.35f * absSin(world.gameTime * 3.0) else 1f
                    drawSprite(sprites, world.gameTime, k, be.x, be.y, be.size * 2.4f, be.angle, isStatic = false, alpha = a)
                }
                val se = world.sinkingEnemy
                if (se != null && se.alpha > 0.02f) {
                    val k = when (se.type) {
                        "hunter" -> "hunter"
                        "big" -> "shipBig"
                        "med" -> "shipMed"
                        "ghost" -> "ghost"
                        "kraken" -> "krakenHeadDead"
                        else -> "shipSmall"
                    }
                    drawSprite(
                        sprites, world.gameTime, k, se.x, se.y,
                        se.size * 2.4f * se.scale, se.angle, isStatic = (se.type == "kraken"), alpha = se.alpha
                    )
                }
            }

            // 8. Kraken Battle Entities
            if (activeKraken != null) {
                activeKraken.tentacles.forEach { t ->
                    if (t.state == "idle") return@forEach
                    val (tipX, tipY) = world.krakenTentacleTip(activeKraken, t)
                    val armColor = if (t.state == "slam") Color(0xFFE74C3C) else Color(0xFF8E44AD)
                    drawLine(
                        color = armColor.copy(alpha = 0.75f),
                        start = Offset(activeKraken.x, activeKraken.y),
                        end = Offset(tipX, tipY),
                        strokeWidth = if (t.state == "slam") 12f else 9f,
                        cap = StrokeCap.Round
                    )
                    val tk = if (t.state == "slam") "krakenTentacleRed" else "krakenTentacle"
                    val tSize = if (t.state == "slam") 62f else 54f
                    val armAngle = atan2(tipY - activeKraken.y, tipX - activeKraken.x)
                    drawSprite(sprites, world.gameTime, tk, tipX, tipY, tSize, armAngle, isStatic = true)
                    if (t.state == "telegraph") {
                        val pulse = (t.t % 12) / 12f
                        drawCircle(
                            color = Color(0xFFE74C3C).copy(alpha = 0.35f + 0.35f * pulse),
                            radius = 38f,
                            center = Offset(t.tx, t.ty),
                            style = Stroke(width = 3f)
                        )
                    }
                }
                if (world.krakenGrabbed) {
                    drawLine(
                        color = Color(0xFF8E44AD).copy(alpha = 0.85f),
                        start = Offset(activeKraken.x, activeKraken.y),
                        end = Offset(world.player.gX, world.player.gY),
                        strokeWidth = 14f,
                        cap = StrokeCap.Round
                    )
                    drawSprite(
                        sprites, world.gameTime, "krakenTentacleRed",
                        world.player.gX, world.player.gY, 64f,
                        atan2(world.player.gY - activeKraken.y, world.player.gX - activeKraken.x),
                        isStatic = true
                    )
                }
                if (activeKraken.resurrect > 0) {
                    drawSprite(sprites, world.gameTime, "krakenHeadRoar", activeKraken.x, activeKraken.y, 128f, 0f, isStatic = true)
                    for (i in 0 until 8) {
                        val ang = world.gameTime.toFloat() * 3f + i * 0.78f
                        val rad = 60f + ((world.gameTime.toFloat() * 40f + i * 18f) % 45f)
                        drawCircle(
                            color = Color(0x99AEF3FF),
                            radius = 4f + (i % 3) * 2f,
                            center = Offset(activeKraken.x + cos(ang) * rad, activeKraken.y + sin(ang) * rad)
                        )
                    }
                } else {
                    drawSprite(sprites, world.gameTime, "krakenHead", activeKraken.x, activeKraken.y, 118f, 0f, isStatic = true)
                }
            }

            // 9. Wake & Explosions
            world.wakeParticles.forEach { p ->
                if (p.life > 0f) {
                    drawCircle(
                        color = Color.White.copy(alpha = p.life.coerceIn(0f, 1f)),
                        radius = p.size / 2f,
                        center = Offset(p.x, p.y)
                    )
                }
            }
            world.explosions.forEach { e ->
                if (e.life > 0f) {
                    drawRect(
                        color = e.color.copy(alpha = e.life.coerceIn(0f, 1f)),
                        topLeft = Offset(e.x - e.size / 2f, e.y - e.size / 2f),
                        size = Size(e.size, e.size)
                    )
                }
            }

            // 10. Projectiles
            world.projectiles.forEach { b ->
                val ballKey = "uiCannonball"
                val hasBall = sprites.get(ballKey) != null
                if (b.hostile) {
                    if (hasBall) {
                        drawSprite(
                            sprites, world.gameTime, ballKey, b.x, b.y, 18f,
                            atan2(b.vy, b.vx), isStatic = true,
                            colorFilter = ColorFilter.tint(Color(0xFFFF4D2D), BlendMode.Modulate)
                        )
                    } else {
                        drawCircle(color = DreadColors.Crimson, radius = 6f, center = Offset(b.x, b.y))
                        drawCircle(color = DreadColors.Gold, radius = 3f, center = Offset(b.x, b.y))
                    }
                } else {
                    if (hasBall) {
                        drawSprite(sprites, world.gameTime, ballKey, b.x, b.y, 14f, atan2(b.vy, b.vx), isStatic = true)
                    } else {
                        drawCircle(color = Color(0xFF111111), radius = 5f, center = Offset(b.x, b.y))
                    }
                }
            }

            // 11. Player Ship
            if (world.gameState != GameState.MENU && world.gameState != GameState.LOADING) {
                val skinKey = world.getPlayerSpriteKey()
                val basePSize = if (world.player.equippedSkin == "kraken" || world.player.equippedSkin == "abismo") 76f else 65f
                val isPlayerSinking = world.gameState == GameState.SINKING && world.player.hp <= 0f
                val pAlpha = if (isPlayerSinking) 0.55f else 1f
                val pSize = if (isPlayerSinking) basePSize * 0.8f else basePSize
                drawSprite(sprites, world.gameTime, skinKey, world.player.gX, world.player.gY, pSize, world.player.angle, isStatic = false, alpha = pAlpha)
            }
        }

        // 12. Night & Ultratumba Atmosphere
        val dark = world.darkness()
        if (dark > 0.01f && world.gameState != GameState.MENU && world.gameState != GameState.LOADING) {
            drawRect(color = Color(0xFF040814).copy(alpha = 0.56f * dark), size = Size(w, h))
            val px = world.player.gX - camX
            val py = world.player.gY - camY
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFDC96).copy(alpha = 0.22f * dark), Color.Transparent),
                    center = Offset(px, py),
                    radius = 120f
                ),
                center = Offset(px, py),
                radius = 120f
            )
            if (world.ultratumba) {
                val hasGhost = world.enemies.any { it.type == "ghost" } || world.battleEnemy?.type == "ghost"
                drawRect(color = Color(0xFF0A4B23).copy(alpha = if (hasGhost) 0.18f else 0.10f), size = Size(w, h))
                for (i in 0 until 4) {
                    val fx = ((world.gameTime.toFloat() * (14f + i * 5f) + i * 270f) % (w + 300f)) - 150f
                    val fy = ((i * 190f + sin(world.gameTime * 0.4 + i).toFloat() * 40f) % h + h) % h
                    drawOval(
                        color = Color(0xFF8CFFAF).copy(alpha = 0.07f),
                        topLeft = Offset(fx - 130f, fy - 42f),
                        size = Size(260f, 84f)
                    )
                }
                for (i in 0 until 5) {
                    val lx = ((w * 0.18f + i * 190f + sin(world.gameTime * 0.9 + i * 2).toFloat() * 70f) % w + w) % w
                    val ly = ((h * 0.25f + i * 95f + cos(world.gameTime * 1.1 + i).toFloat() * 50f) % h + h) % h
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF96FFB9).copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(lx, ly),
                            radius = 22f
                        ),
                        center = Offset(lx, ly),
                        radius = 22f
                    )
                }
                val mx = w * 0.32f
                val my = 85f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF82FFAA).copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(mx, my),
                        radius = 65f
                    ),
                    center = Offset(mx, my),
                    radius = 65f
                )
                drawCircle(color = Color(0xFFC8FFDC).copy(alpha = 0.9f), radius = 24f, center = Offset(mx, my))
                drawCircle(color = Color(0xFF82D2A0).copy(alpha = 0.38f), radius = 4.5f, center = Offset(mx - 6f, my - 5f))
                drawCircle(color = Color(0xFF82D2A0).copy(alpha = 0.38f), radius = 6f, center = Offset(mx + 7f, my + 4f))
                drawCircle(color = Color(0xFF82D2A0).copy(alpha = 0.38f), radius = 3f, center = Offset(mx - 4f, my + 9f))
            }
        }

        // 13. Storm Weather
        val stormZone = world.storm?.zone
        if (stormZone != null && world.gameState != GameState.MENU && world.gameState != GameState.LOADING) {
            val zMul = when (stormZone) {
                "eye" -> 1.0f
                "strong" -> 0.72f
                else -> 0.40f
            }
            val rainColor = when (stormZone) {
                "eye" -> Color(0xFFA0D2FF).copy(alpha = 0.42f)
                "strong" -> Color(0xFFAAFAFF).copy(alpha = 0.32f)
                else -> Color(0xFFB4DCF5).copy(alpha = 0.22f)
            }
            drawRect(color = Color(0xFF0A1624).copy(alpha = 0.56f * zMul), size = Size(w, h))
            val n = (65 * zMul).toInt()
            for (i in 0 until n) {
                val rx = ((i * 97f + world.gameTime.toFloat() * 340f) % (w + 60f)) - 30f
                val ry = ((i * 73f + world.gameTime.toFloat() * 760f) % (h + 60f)) - 30f
                drawLine(
                    color = rainColor,
                    start = Offset(rx, ry),
                    end = Offset(rx - 9f, ry + 26f),
                    strokeWidth = 1.6f
                )
            }
            if (stormZone == "eye" && ((world.gameTime * 60.0).toInt() % 110) < 3) {
                drawRect(color = Color(0xFFDCEBFF).copy(alpha = 0.35f), size = Size(w, h))
            }
        }

        // 14. Seagulls above weather/night tint
        if (world.gameState != GameState.BATTLE) {
            withTransform({ translate(-camX, -camY) }) {
                world.seagulls.forEach { g ->
                    if (g.x > camX - 60f && g.x < camX + w + 60f && g.y > camY - 60f && g.y < camY + h + 60f) {
                        drawSprite(sprites, world.gameTime, "gull", g.x, g.y, g.size, g.angle, isStatic = true)
                    }
                }
            }
        }

        // 15. Kraken Boss Bar
        if (activeKraken != null) {
            val bw = min(w - 40f, 340f)
            val bx = (w - bw) / 2f
            val by = safeTopDp + 14f
            drawRect(color = Color(0xB2000000), topLeft = Offset(bx - 4f, by - 4f), size = Size(bw + 8f, 26f))
            val hpRatio = (activeKraken.hp / activeKraken.maxHp).coerceIn(0f, 1f)
            drawRect(
                color = if (activeKraken.phase == 2) Color(0xFF9B59B6) else Color(0xFFE74C3C),
                topLeft = Offset(bx, by),
                size = Size(bw * hpRatio, 18f)
            )
            drawRect(color = Color.White, topLeft = Offset(bx, by), size = Size(bw, 18f), style = Stroke(width = 2f))
            labelPaint.textSize = 13f
            labelPaint.color = android.graphics.Color.WHITE
            drawContext.canvas.nativeCanvas.drawText("KRAKEN", w / 2f, by + 13f, labelPaint)
        }

        // 16. Destination Pointer Arrow
        val dest = world.destination
        if (dest != null && world.gameState == GameState.ROAMING) {
            val d = MathUtils.dist(world.player.gX, world.player.gY, dest.x, dest.y)
            if (d > 200f) {
                val aa = atan2(dest.y - world.player.gY, dest.x - world.player.gX)
                val distR = min(w, h) / 2f - 45f
                val ax = w / 2f + cos(aa) * distR
                val ay = h / 2f + sin(aa) * distR
                if (sprites.get("uiArrow") != null) {
                    drawSprite(sprites, world.gameTime, "uiArrow", ax, ay, 48f, aa - (PI / 4f).toFloat(), isStatic = true)
                } else {
                    withTransform({
                        translate(ax, ay)
                        rotate((aa * 180f / PI).toFloat())
                    }) {
                        val path = Path().apply {
                            moveTo(15f, 0f)
                            lineTo(-10f, -10f)
                            lineTo(-10f, 10f)
                            close()
                        }
                        drawPath(path, color = DreadColors.Gold)
                    }
                }
            }
        }

        // 17. Minimap (top right in ROAMING / PORT)
        if (world.gameState == GameState.ROAMING || world.gameState == GameState.PORT) {
            drawMinimap(world, sprites, w, safeTopDp, safeRightDp)
        }
    }

    private fun DrawScope.drawMinimap(
        world: WorldSimulation,
        sprites: AssetSpriteManager,
        w: Float,
        safeTopDp: Float,
        safeRightDp: Float
    ) {
        val mS = 150f * GameConstants.MINIMAP_SCALE
        val mx = w - mS / 2f - 10f - safeRightDp
        val my = safeTopDp + mS / 2f + 10f
        val mapRange = 2600f
        val scale = (mS / 2f) / mapRange
        val rad = mS / 2f

        val clipPath = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(mx - rad, my - rad, mx + rad, my + rad))
        }

        withTransform({ clipPath(clipPath) }) {
            val bgEntry = sprites.get("minimap")
            if (bgEntry != null) {
                drawImage(
                    image = bgEntry.bitmap,
                    dstOffset = IntOffset((mx - rad).roundToInt(), (my - rad).roundToInt()),
                    dstSize = IntSize(mS.roundToInt(), mS.roundToInt()),
                    filterQuality = FilterQuality.None
                )
            } else {
                drawCircle(color = DreadColors.MapOcean.copy(alpha = 0.85f), radius = rad, center = Offset(mx, my))
            }

            fun onMini(wx: Float, wy: Float, color: Color, radius: Float, alpha: Float = 1f) {
                val dx = (wx - world.player.gX) * scale
                val dy = (wy - world.player.gY) * scale
                if (kotlin.math.hypot(dx, dy) < rad - 4f) {
                    drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(mx + dx, my + dy))
                }
            }

            world.islands.forEach { onMini(it.x, it.y, Color(0xFF95A5A6), 3.5f) }
            world.rocks.forEach { onMini(it.x, it.y, Color(0xFF7F8C8D), 2f) }
            world.treasureSites.forEach { t ->
                if (t.active) {
                    if (t.missionLoot) {
                        val pulse = 0.5f + 0.5f * sin(world.gameTime * 6.0).toFloat()
                        val dx = (t.x - world.player.gX) * scale
                        val dy = (t.y - world.player.gY) * scale
                        if (kotlin.math.hypot(dx, dy) < rad - 4f) {
                            drawCircle(
                                color = DreadColors.Gold.copy(alpha = 0.55f + 0.45f * pulse),
                                radius = 7f,
                                center = Offset(mx + dx, my + dy),
                                style = Stroke(width = 2f)
                            )
                        }
                    }
                    onMini(t.x, t.y, Color.Red, 4.5f)
                }
            }
            world.wrecks.forEach { wr ->
                if (wr.state != "sinking") onMini(wr.x, wr.y, Color(0xFFD35400), 3.5f)
            }
            world.rumorMark?.let { rm ->
                val dx = (rm.x - world.player.gX) * scale
                val dy = (rm.y - world.player.gY) * scale
                if (kotlin.math.hypot(dx, dy) < rad - 4f) {
                    drawCircle(
                        color = DreadColors.Gold,
                        radius = 6f,
                        center = Offset(mx + dx, my + dy),
                        style = Stroke(width = 2f)
                    )
                }
            }
            GameConstants.PORTS.forEach { pt ->
                onMini(pt.x, pt.y, DreadColors.Emerald, 5f)
            }
            world.enemies.forEach { e ->
                val col = when (e.type) {
                    "ghost" -> DreadColors.Emerald
                    "hunter" -> Color(0xFFE91E63)
                    "big" -> Color(0xFFE74C3C)
                    else -> Color(0xFFE67E22)
                }
                val a = if (e.type == "ghost") {
                    if (((world.gameTime * 4.0).toInt() % 2) == 0) 0.9f else 0.1f
                } else 1f
                onMini(e.x, e.y, col, if (e.type == "ghost") 4.5f else 3f, a)
            }
            world.storm?.let { st ->
                val sx = mx + (st.x - world.player.gX) * scale
                val sy = my + (st.y - world.player.gY) * scale
                drawRect(color = Color(0x47B4B9BE), topLeft = Offset(mx - rad, my - rad), size = Size(mS, mS))
                drawCircle(color = Color(0x618C919B), radius = st.strongR * scale, center = Offset(sx, sy))
                drawCircle(color = Color(0x8C5F646E), radius = st.eyeR * scale, center = Offset(sx, sy))
            }
            drawCircle(color = Color.White, radius = 3.5f, center = Offset(mx, my))
        }

        if (sprites.get("minimap") == null) {
            drawCircle(color = DreadColors.Gold, radius = rad, center = Offset(mx, my), style = Stroke(width = 3f))
        }
        labelPaint.textSize = 10f
        labelPaint.color = android.graphics.Color.WHITE
        drawContext.canvas.nativeCanvas.drawText("⏸ toca = pausa", mx, my + rad + 12f, labelPaint)
    }

    private fun DrawScope.drawSprite(
        sprites: AssetSpriteManager,
        gameTime: Double,
        key: String,
        x: Float,
        y: Float,
        size: Float,
        angle: Float,
        isStatic: Boolean,
        alpha: Float = 1f,
        colorFilter: ColorFilter? = null
    ) {
        val entry = sprites.get(key)
        if (entry == null) {
            drawCircle(color = Color(0xFFE67E22).copy(alpha = alpha), radius = size * 0.35f, center = Offset(x, y))
            return
        }
        val frames = sprites.animFrames[key] ?: 1
        val step = sprites.animSteps[key] ?: 0.36
        val frameIdx = if (frames > 1) ((gameTime / step).toInt() % frames) else 0
        val fw = entry.width / frames
        val fh = entry.height

        var drawW = size * (fw.toFloat() / fh.toFloat())
        var drawH = size
        var ox = -drawW / 2f
        var oy = -drawH / 2f

        if ((key == "player" || entry.isSkin) && frames == 1) {
            val pEntry = sprites.get("player")
            val pBBox = pEntry?.bbox
            val tBBox = entry.bbox
            if (pBBox != null && pEntry != null && tBBox != null) {
                val targetW = size * (pBBox.w.toFloat() / pEntry.width.toFloat())
                val targetH = size * (pBBox.h.toFloat() / pEntry.height.toFloat())
                val s = max(targetW / tBBox.w.toFloat(), targetH / tBBox.h.toFloat())
                drawW = fw * s
                drawH = fh * s
                ox = -(tBBox.x + tBBox.w / 2f) * s
                oy = -(tBBox.y + tBBox.h / 2f) * s
            }
        }

        val rotDeg = if (isStatic) (angle * 180f / PI).toFloat() else ((angle + PI) * 180f / PI).toFloat()

        withTransform({
            translate(x, y)
            rotate(rotDeg)
        }) {
            drawImage(
                image = entry.bitmap,
                srcOffset = IntOffset(frameIdx * fw, 0),
                srcSize = IntSize(fw, fh),
                dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()),
                dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                alpha = alpha.coerceIn(0f, 1f),
                colorFilter = colorFilter,
                filterQuality = FilterQuality.None
            )
        }
    }

    private fun absSin(v: Double): Float {
        val s = sin(v).toFloat()
        return if (s < 0f) -s else s
    }
}
