package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assets.AssetSpriteManager
import com.example.game.MathUtils
import com.example.game.WorldSimulation
import com.example.model.BattleResultInfo
import com.example.model.GameConstants
import com.example.model.HudSnapshot
import com.example.ui.components.DreadUiButton
import com.example.ui.components.UiAssetIcon
import com.example.ui.theme.DreadColors
import kotlin.math.floor

@Composable
fun MapScreen(
    world: WorldSimulation,
    hud: HudSnapshot,
    onResume: () -> Unit,
    onMainMenu: () -> Unit,
    onSetDestination: (Float, Float, String?) -> Unit,
    onClearDestination: () -> Unit
) {
    BackHandler { onResume() }

    var camX by remember { mutableFloatStateOf(world.player.gX) }
    var camY by remember { mutableFloatStateOf(world.player.gY) }
    var zoom by remember { mutableFloatStateOf(0.03f) }

    val mapPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textSize = 26f
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF20F1923))
            .safeDrawingPadding()
            .padding(12.dp)
    ) {
        val isWide = maxWidth >= 600.dp

        val mapCanvas: @Composable (Modifier) -> Unit = { mod ->
            Canvas(
                modifier = mod
                    .clip(RoundedCornerShape(8.dp))
                    .background(DreadColors.MapOcean)
                    .border(3.dp, DreadColors.Gold, RoundedCornerShape(8.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            camX -= pan.x / zoom
                            camY -= pan.y / zoom
                            zoom = (zoom * gestureZoom).coerceIn(0.008f, 0.15f)
                        }
                    }
                    .pointerInput(hud.renderTick) {
                        detectTapGestures { pos ->
                            val wx = (pos.x - size.width / 2f) / zoom + camX
                            val wy = (pos.y - size.height / 2f) / zoom + camY
                            val snap = 25f / zoom
                            var bestX = wx
                            var bestY = wy
                            var bestLabel: String? = null
                            var bestD = snap

                            GameConstants.PORTS.forEach { p ->
                                val d = MathUtils.dist(wx, wy, p.x, p.y)
                                if (d < bestD) {
                                    bestD = d; bestX = p.x; bestY = p.y; bestLabel = p.name
                                }
                            }
                            world.treasureSites.forEach { t ->
                                if (t.active) {
                                    val d = MathUtils.dist(wx, wy, t.x, t.y)
                                    if (d < bestD) {
                                        bestD = d; bestX = t.x; bestY = t.y; bestLabel = "Tesoro"
                                    }
                                }
                            }
                            world.wrecks.forEach { wr ->
                                if (wr.state != "sinking") {
                                    val d = MathUtils.dist(wx, wy, wr.x, wr.y)
                                    if (d < bestD) {
                                        bestD = d; bestX = wr.x; bestY = wr.y; bestLabel = "Naufragio"
                                    }
                                }
                            }
                            world.rumorMark?.let { rm ->
                                val d = MathUtils.dist(wx, wy, rm.x, rm.y)
                                if (d < bestD) {
                                    bestD = d; bestX = rm.x; bestY = rm.y; bestLabel = "Rumor"
                                }
                            }
                            world.huntTargetEnemy()?.let { he ->
                                val d = MathUtils.dist(wx, wy, he.x, he.y)
                                if (d < bestD) {
                                    bestX = he.x; bestY = he.y; bestLabel = "Objetivo de caza"
                                }
                            }
                            onSetDestination(bestX, bestY, bestLabel)
                        }
                    }
                    .testTag("navigation_map_canvas")
            ) {
                val mw = size.width
                val mh = size.height
                val toMx: (Float) -> Float = { wx -> (wx - camX) * zoom + mw / 2f }
                val toMy: (Float) -> Float = { wy -> (wy - camY) * zoom + mh / 2f }

                val grid = 10000f
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                val sxStart = (floor((camX - mw / 2f / zoom) / grid) * grid)
                val sxEnd = camX + mw / 2f / zoom
                var gx = sxStart
                while (gx <= sxEnd) {
                    val sx = toMx(gx)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, mh),
                        strokeWidth = 2f,
                        pathEffect = dashEffect
                    )
                    gx += grid
                }
                val syStart = (floor((camY - mh / 2f / zoom) / grid) * grid)
                val syEnd = camY + mh / 2f / zoom
                var gy = syStart
                while (gy <= syEnd) {
                    val sy = toMy(gy)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, sy),
                        end = Offset(mw, sy),
                        strokeWidth = 2f,
                        pathEffect = dashEffect
                    )
                    gy += grid
                }

                // Ports
                GameConstants.PORTS.forEach { pt ->
                    val px = toMx(pt.x)
                    val py = toMy(pt.y)
                    if (px in -80f..(mw + 80f) && py in -80f..(mh + 80f)) {
                        drawCircle(color = DreadColors.Emerald, radius = 12f, center = Offset(px, py))
                        drawCircle(color = Color.White, radius = 12f, center = Offset(px, py), style = Stroke(width = 3f))
                        mapPaint.color = android.graphics.Color.WHITE
                        mapPaint.textSize = 26f
                        drawContext.canvas.nativeCanvas.drawText(pt.name, px, py + 34f, mapPaint)
                    }
                }

                // Treasures
                world.treasureSites.forEach { t ->
                    if (t.active) {
                        val tx = toMx(t.x); val ty = toMy(t.y)
                        mapPaint.color = android.graphics.Color.RED
                        mapPaint.textSize = 36f
                        drawContext.canvas.nativeCanvas.drawText("X", tx, ty + 12f, mapPaint)
                    }
                }

                // Wrecks
                world.wrecks.forEach { wr ->
                    if (wr.state != "sinking") {
                        val wx = toMx(wr.x); val wy = toMy(wr.y)
                        mapPaint.textSize = 28f
                        drawContext.canvas.nativeCanvas.drawText("💀", wx, wy + 10f, mapPaint)
                    }
                }

                // Rumor mark
                world.rumorMark?.let { rm ->
                    val rx = toMx(rm.x); val ry = toMy(rm.y)
                    drawCircle(color = DreadColors.Gold, radius = 16f, center = Offset(rx, ry), style = Stroke(width = 4f))
                    mapPaint.color = android.graphics.Color.rgb(241, 196, 15)
                    mapPaint.textSize = 24f
                    drawContext.canvas.nativeCanvas.drawText("?", rx, ry + 8f, mapPaint)
                }

                // Hunt target
                world.huntTargetEnemy()?.let { he ->
                    val hx = toMx(he.x); val hy = toMy(he.y)
                    drawCircle(color = DreadColors.Gold, radius = 18f, center = Offset(hx, hy), style = Stroke(width = 4f))
                    mapPaint.textSize = 22f
                    drawContext.canvas.nativeCanvas.drawText("⚔️", hx, hy - 22f, mapPaint)
                }

                // Destination
                world.destination?.let { d ->
                    val dx = toMx(d.x); val dy = toMy(d.y)
                    drawCircle(
                        color = DreadColors.Gold,
                        radius = 20f,
                        center = Offset(dx, dy),
                        style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                    )
                    mapPaint.color = android.graphics.Color.rgb(241, 196, 15)
                    mapPaint.textSize = 24f
                    drawContext.canvas.nativeCanvas.drawText("📍 DESTINO", dx, dy - 26f, mapPaint)
                }

                // Player
                val plx = toMx(world.player.gX)
                val ply = toMy(world.player.gY)
                drawCircle(color = Color.White, radius = 11f, center = Offset(plx, ply))
                drawCircle(color = Color.Black, radius = 11f, center = Offset(plx, ply), style = Stroke(width = 3f))
            }
        }

        val optionsPanel: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "PAUSA / NAVEGACIÓN",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = DreadColors.Gold,
                        shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                    ),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Toca para marcar destino · Arrastra para mover · Pellizca para zoom",
                    color = DreadColors.SilverText,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                DreadUiButton(
                    text = "▶ REANUDAR",
                    testTag = "map_resume_button",
                    containerColor = DreadColors.EmeraldBtn,
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth()
                )
                DreadUiButton(
                    text = "🏠 MENÚ PRINCIPAL",
                    testTag = "map_main_menu_button",
                    containerColor = DreadColors.Crimson,
                    onClick = onMainMenu,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hud.hasDestination) {
                    DreadUiButton(
                        text = "❌ QUITAR DESTINO",
                        testTag = "map_clear_dest_button",
                        containerColor = DreadColors.CrimsonDark,
                        onClick = onClearDestination,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                mapCanvas(
                    Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                )
                optionsPanel(Modifier.widthIn(min = 210.dp, max = 250.dp))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                mapCanvas(
                    Modifier
                        .fillMaxWidth(0.92f)
                        .weight(1f, fill = false)
                        .aspectRatio(1f)
                )
                optionsPanel(Modifier.fillMaxWidth(0.9f))
            }
        }
    }
}

@Composable
fun ResultScreen(
    result: BattleResultInfo,
    sprites: AssetSpriteManager,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.9f)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val title = when {
                result.win -> "¡VICTORIA!"
                result.escaped -> "¡ESCAPASTE!"
                else -> "DERROTA..."
            }
            val titleColor = when {
                result.win -> DreadColors.Gold
                result.escaped -> DreadColors.Emerald
                else -> DreadColors.Crimson
            }
            Text(
                text = title,
                style = MaterialTheme.typography.displayLarge.copy(
                    color = titleColor,
                    shadow = Shadow(Color.Black, Offset(3f, 3f), 0f)
                ),
                textAlign = TextAlign.Center
            )

            val sub = when {
                result.win -> result.winMsg
                result.escaped -> "Escapaste de ${result.whoEscaped ?: "los enemigos"}."
                else -> "Te han hundido. Despiertas en el último puerto..."
            }
            Text(
                text = sub,
                color = Color.White,
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            )

            if (result.win) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("+${result.gold}", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        UiAssetIcon(sprites, "uiGold", fallbackEmoji = "🪙", contentDescription = "Oro", size = 20.dp)
                        Text("· +${result.rum}", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        UiAssetIcon(sprites, "uiRum", fallbackEmoji = "🍾", contentDescription = "Ron", size = 20.dp)
                    }
                    if (result.maps > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "+${result.maps} ${if (result.maps > 1) "MAPAS" else "MAPA"}",
                                color = DreadColors.PurpleLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            UiAssetIcon(sprites, "uiMap", fallbackEmoji = "🗺️", contentDescription = "Mapa", size = 20.dp)
                        }
                    }
                }
            } else if (!result.escaped) {
                Text(
                    text = "-${result.lostGold} ORO perdidos",
                    color = DreadColors.Crimson,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Spacer(Modifier.height(6.dp))
            DreadUiButton(
                text = "CONTINUAR",
                testTag = "result_continue_button",
                containerColor = DreadColors.Orange,
                onClick = onContinue
            )
        }
    }
}
