package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assets.AssetSpriteManager
import com.example.game.WorldSimulation
import com.example.model.GameConstants
import com.example.model.GameState
import com.example.model.HudSnapshot
import com.example.ui.components.UiAssetIcon
import com.example.ui.screens.OceanRenderer.renderWorld
import com.example.ui.theme.DreadColors
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun OceanWorldCanvas(
    world: WorldSimulation,
    sprites: AssetSpriteManager,
    hud: HudSnapshot,
    onMinimapTap: () -> Unit
) {
    val safeInsets = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDir = LocalLayoutDirection.current
    val safeTopDp = safeInsets.calculateTopPadding().value
    val safeRightDp = safeInsets.calculateRightPadding(layoutDir).value
    val density = LocalDensity.current.density

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value
        val heightDp = maxHeight.value

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hud.state, widthDp, safeTopDp, safeRightDp) {
                    detectTapGestures { offset ->
                        if (hud.state == GameState.ROAMING) {
                            val tapXDp = offset.x / density
                            val tapYDp = offset.y / density
                            val mS = 150f * GameConstants.MINIMAP_SCALE
                            val mx = widthDp - mS / 2f - 10f - safeRightDp
                            val my = safeTopDp + mS / 2f + 10f
                            if (hypot(tapXDp - mx, tapYDp - my) <= mS / 2f + 12f) {
                                onMinimapTap()
                            }
                        }
                    }
                }
                .testTag("ocean_canvas")
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = hud.renderTick
            drawContext.transform.scale(density, density, Offset.Zero)
            renderWorld(
                world = world,
                sprites = sprites,
                w = widthDp,
                h = heightDp,
                safeTopDp = safeTopDp,
                safeRightDp = safeRightDp
            )
        }
    }
}

@Composable
fun SailingHudOverlay(
    hud: HudSnapshot,
    sprites: AssetSpriteManager,
    onTurnLeft: (Boolean) -> Unit,
    onTurnRight: (Boolean) -> Unit,
    onToggleAnchor: () -> Unit,
    onFire: (Float) -> Unit,
    onUseRepairKit: () -> Unit,
    onStealCargo: () -> Unit,
    onContextAction: () -> Unit
) {
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(safePadding)
    ) {
        // Top-left HUD
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // HP bar
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(25.dp)
                    .background(Color(0x88000000), RoundedCornerShape(4.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(4.dp))
            ) {
                val frac = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .background(DreadColors.Crimson)
                )
            }

            // Gold, Rum, Maps, Day/Night pill
            Row(
                modifier = Modifier
                    .background(Color(0x88000000), RoundedCornerShape(5.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UiAssetIcon(sprites, "uiGold", fallbackEmoji = "🪙", contentDescription = "Oro", size = 18.dp)
                Text(
                    text = "${hud.gold}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text("|", color = DreadColors.SilverText, fontSize = 14.sp)
                UiAssetIcon(sprites, "uiRum", fallbackEmoji = "🍾", contentDescription = "Ron", size = 18.dp)
                Text(
                    text = "${hud.rum}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text("|", color = DreadColors.SilverText, fontSize = 14.sp)
                UiAssetIcon(sprites, "uiMap", fallbackEmoji = "🗺️", contentDescription = "Mapas", size = 18.dp)
                Text(
                    text = "${hud.mapCount}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                val timeKey = when {
                    hud.isUltratumba -> "uiUltratumba"
                    hud.isNight -> "uiNight"
                    else -> "uiDay"
                }
                val timeEmoji = if (hud.isNight) "🌙" else "☀️"
                UiAssetIcon(sprites, timeKey, fallbackEmoji = timeEmoji, contentDescription = "Momento del día", size = 18.dp)
            }

            // Repair kit button
            if (hud.repairKits > 0) {
                val cooling = hud.repairKitCdSec > 0
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x8C000000))
                        .border(2.dp, if (cooling) Color(0xFF7F8C8D) else DreadColors.Emerald, RoundedCornerShape(8.dp))
                        .alpha(if (cooling) 0.48f else 1f)
                        .clickable(onClick = onUseRepairKit)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("repair_kit_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UiAssetIcon(sprites, "uiRepairKit", fallbackEmoji = "🧰", contentDescription = "Kit de reparación", size = 18.dp)
                    Text(
                        text = if (cooling) "${hud.repairKits} (${hud.repairKitCdSec}s)" else "${hud.repairKits}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }

        // Center-top floating pop messages
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            hud.popMessages.forEach { msg ->
                Text(
                    text = msg.text,
                    style = TextStyle(
                        color = msg.color,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        shadow = Shadow(Color.Black, Offset(2f, 2f), 0f)
                    )
                )
            }
        }

        // Context Action button (Enter Port, Dig, Inspect, Forcejear, Fight)
        if (hud.actionLabel != null) {
            Button(
                onClick = onContextAction,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DreadColors.Gold,
                    contentColor = Color.Black
                ),
                border = androidx.compose.foundation.BorderStroke(3.dp, Color.White),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 132.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .shadow(4.dp, RoundedCornerShape(8.dp))
                    .testTag("context_action_button")
            ) {
                Text(
                    text = hud.actionLabel.uppercase(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }

        // Bottom Controls Row
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Left: Anchor + Steer Left/Right
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(65.dp)
                        .clip(CircleShape)
                        .background(
                            if (hud.isSailing) Color(0x992ECC71) else Color(0x992980B9)
                        )
                        .border(
                            2.dp,
                            if (hud.isSailing) DreadColors.Emerald else Color.White.copy(alpha = 0.65f),
                            CircleShape
                        )
                        .clickable(onClick = onToggleAnchor)
                        .testTag("anchor_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hud.isSailing) "⛵" else "⚓",
                        fontSize = 28.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HoldDirectionalButton(
                        sprites = sprites,
                        rotateRight = false,
                        testTag = "turn_left_button",
                        contentDescription = "Girar a la izquierda",
                        onHoldChanged = onTurnLeft
                    )
                    HoldDirectionalButton(
                        sprites = sprites,
                        rotateRight = true,
                        testTag = "turn_right_button",
                        contentDescription = "Girar a la derecha",
                        onHoldChanged = onTurnRight
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Right: Steal Cargo + Cannon Controls
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hud.showStealCargo) {
                    Button(
                        onClick = onStealCargo,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DreadColors.CrimsonDark.copy(alpha = 0.92f),
                            contentColor = DreadColors.Gold
                        ),
                        border = androidx.compose.foundation.BorderStroke(2.dp, DreadColors.Gold),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("steal_cargo_button")
                    ) {
                        Text("🏴‍☠️ ROBAR CARGAMENTO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (hud.showFireControls) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hud.hasFrontCannon) {
                            FireCircleButton(
                                sprites = sprites,
                                key = "uiBtnFireBow",
                                fallbackEmoji = "⬆️",
                                reloading = hud.isReloading,
                                testTag = "fire_front_button",
                                contentDescription = "Disparar cañón de proa",
                                onClick = { onFire(0f) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FireCircleButton(
                                sprites = sprites,
                                key = "uiBtnFire",
                                fallbackEmoji = "⬅️",
                                flipX = true,
                                reloading = hud.isReloading,
                                testTag = "fire_left_button",
                                contentDescription = "Disparar por babor",
                                onClick = { onFire((-PI / 2).toFloat()) }
                            )
                            FireCircleButton(
                                sprites = sprites,
                                key = "uiBtnFire",
                                fallbackEmoji = "➡️",
                                reloading = hud.isReloading,
                                testTag = "fire_right_button",
                                contentDescription = "Disparar por estribor",
                                onClick = { onFire((PI / 2).toFloat()) }
                            )
                        }
                        if (hud.hasRearCannon) {
                            FireCircleButton(
                                sprites = sprites,
                                key = "uiBtnFireBow",
                                fallbackEmoji = "⬇️",
                                rotateDeg = 180f,
                                reloading = hud.isReloading,
                                testTag = "fire_rear_button",
                                contentDescription = "Disparar cañón de popa",
                                onClick = { onFire(PI.toFloat()) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldDirectionalButton(
    sprites: AssetSpriteManager,
    rotateRight: Boolean,
    testTag: String,
    contentDescription: String,
    onHoldChanged: (Boolean) -> Unit
) {
    val bmp = sprites.get("uiBtnDir")?.bitmap
    androidx.compose.runtime.DisposableEffect(testTag) {
        onDispose { onHoldChanged(false) }
    }
    Box(
        modifier = Modifier
            .size(65.dp)
            .clip(CircleShape)
            .background(Color(0x66000000))
            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            .pointerInput(testTag) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }
                        onHoldChanged(anyPressed)
                    }
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(48.dp)
                    .rotate(if (rotateRight) 180f else 0f)
            )
        } else {
            Text(
                text = if (rotateRight) "➡️" else "⬅️",
                fontSize = 26.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun FireCircleButton(
    sprites: AssetSpriteManager,
    key: String,
    fallbackEmoji: String,
    reloading: Boolean,
    testTag: String,
    contentDescription: String,
    flipX: Boolean = false,
    rotateDeg: Float = 0f,
    onClick: () -> Unit
) {
    val bmp = sprites.get(key)?.bitmap
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color(0x73000000))
            .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            .alpha(if (reloading) 0.4f else 1f)
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = if (flipX) -1f else 1f,
                        rotationZ = rotateDeg
                    )
            )
        } else {
            Text(fallbackEmoji, fontSize = 22.sp, color = Color.White)
        }
    }
}
