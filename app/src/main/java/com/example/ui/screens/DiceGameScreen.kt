package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.TavernMinigamesController
import com.example.model.DiceGameState
import com.example.model.GameConstants
import com.example.model.HudSnapshot
import com.example.ui.components.DreadUiButton
import com.example.ui.theme.DreadColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiceGameScreen(
    hud: HudSnapshot,
    tavernCtrl: TavernMinigamesController
) {
    val d: DiceGameState = hud.diceGame
    var showRules by remember { mutableStateOf(false) }
    var showSurrender by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showRules -> showRules = false
            showSurrender -> showSurrender = false
            d.phase == "bet" || d.phase == "gameover" -> tavernCtrl.exitDiceToTavern()
            else -> showSurrender = true
        }
    }

    val rollTransition = rememberInfiniteTransition(label = "diceRoll")
    val rollAngle by rollTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(110), RepeatMode.Reverse),
        label = "rollAngle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEB0A0C10))
            .safeDrawingPadding()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(DreadColors.WoodTop, DreadColors.WoodMid, DreadColors.WoodBottom)
                    )
                )
                .border(4.dp, DreadColors.WoodBorder, RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallWoodButton(
                    text = "📖 Reglas",
                    testTag = "dice_rules_btn",
                    containerColor = Color(0xFF4A2F1B),
                    borderColor = Color(0xFF9C7242)
                ) { showRules = true }

                Text(
                    text = "🎲 DADO MENTIROSO",
                    color = DreadColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                SmallWoodButton(
                    text = if (d.phase == "bet" || d.phase == "gameover") "← Salir" else "🏳️ Rendirse",
                    testTag = "dice_surrender_btn",
                    containerColor = Color(0xFF6B1E18),
                    borderColor = Color(0xFFB5493E)
                ) {
                    if (d.phase == "bet" || d.phase == "gameover") {
                        tavernCtrl.exitDiceToTavern()
                    } else {
                        showSurrender = true
                    }
                }
            }

            if (d.phase == "bet") {
                val bets = remember(hud.currentPort) { tavernCtrl.getPortBets() }
                Text(
                    text = "Apuesta de la mesa (Saldo: ${hud.gold} Oro · ${hud.rum} Ron)",
                    color = DreadColors.Parchment,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    bets.forEachIndexed { idx, b ->
                        val afford = tavernCtrl.canAffordBet(b)
                        Button(
                            onClick = { tavernCtrl.startDiceMatch(idx) },
                            enabled = afford,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(2.dp, DreadColors.Gold),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4A2F1B),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF2E1E12),
                                disabledContentColor = DreadColors.SilverText
                            ),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 110.dp, minHeight = 48.dp)
                                .testTag("dice_bet_$idx")
                        ) {
                            Text(b.label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            } else {
                // Bet pill
                val betTxt = d.bet?.let { "Apuesta: ${it.label} · Ganas el doble" } ?: ""
                Text(
                    text = betTxt,
                    color = DreadColors.Parchment,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                // Pirate area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x55000000))
                        .border(1.5.dp, Color(0xFF8B5A2B), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🏴‍☠️ El Pirata (${d.pirateDice.size} dados)",
                        color = DreadColors.Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = d.pirateMsg,
                        color = DreadColors.LightText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val revealed = d.phase == "reveal" || d.phase == "gameover"
                        val matchFace = d.revealInfo?.bid?.face
                        d.pirateDice.forEach { die ->
                            if (revealed) {
                                DieCard(
                                    value = die,
                                    highlighted = matchFace != null && (die == matchFace || die == 1),
                                    rollingAngle = if (d.rolling) rollAngle else 0f
                                )
                            } else {
                                PirateCupCard()
                            }
                        }
                    }
                }

                // Current bid banner
                val bidText = d.currentBid?.let { bid ->
                    val who = if (bid.by == "player") "Tú apostaste" else "El Pirata apostó"
                    "$who: ${bid.qty} × ${GameConstants.FACE_NAMES[bid.face] ?: bid.face}"
                } ?: "Sin apuesta aún · Abre la ronda"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x8817100A))
                        .border(1.5.dp, DreadColors.Gold, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(bidText, color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                }

                // Player dice area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x55000000))
                        .border(1.5.dp, Color(0xFF8B5A2B), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚓ Tus Dados (${d.playerDice.size})",
                        color = DreadColors.Emerald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val matchFace = d.revealInfo?.bid?.face
                        d.playerDice.forEach { die ->
                            DieCard(
                                value = die,
                                highlighted = d.phase == "reveal" && matchFace != null && (die == matchFace || die == 1),
                                rollingAngle = if (d.rolling) rollAngle else 0f
                            )
                        }
                    }
                }

                when (d.phase) {
                    "playerTurn" -> {
                        val validBid = tavernCtrl.isValidDiceBid(d.selQty, d.selFace, d.currentBid)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SmallWoodButton("-", "dice_qty_minus", Color(0xFF4A2F1B), DreadColors.Gold) {
                                    tavernCtrl.adjustDiceQty(-1)
                                }
                                Text(
                                    text = "${d.selQty}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                                SmallWoodButton("+", "dice_qty_plus", Color(0xFF4A2F1B), DreadColors.Gold) {
                                    tavernCtrl.adjustDiceQty(1)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (f in 1..6) {
                                    val sel = d.selFace == f
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) DreadColors.Gold else Color(0xFF3E2716))
                                            .border(2.dp, if (sel) Color.White else Color(0xFF9C7242), RoundedCornerShape(6.dp))
                                            .clickable { tavernCtrl.selectDiceFace(f) }
                                            .testTag("dice_face_$f"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (f == 1) "★" else "$f",
                                            color = if (sel) Color.Black else if (f == 1) Color(0xFFE74C3C) else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DreadUiButton(
                                    text = "Subir apuesta",
                                    testTag = "dice_raise_btn",
                                    containerColor = DreadColors.EmeraldBtn,
                                    enabled = validBid,
                                    onClick = { tavernCtrl.playerRaiseBid() },
                                    modifier = Modifier.weight(1f)
                                )
                                DreadUiButton(
                                    text = "¡Mentiroso!",
                                    testTag = "dice_liar_btn",
                                    containerColor = DreadColors.CrimsonDark,
                                    enabled = d.currentBid != null,
                                    onClick = { tavernCtrl.challengeDiceBid("player") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    "reveal" -> {
                        val rev = d.revealInfo
                        if (rev != null) {
                            val faceNm = GameConstants.FACE_NAMES[rev.bid.face] ?: ""
                            val verdict = if (rev.bidWasTrue) {
                                "¡Era verdad! Había ${rev.total} $faceNm. Pierde 1 dado quien dudó."
                            } else {
                                "¡Mentirosillo! Solo había ${rev.total} $faceNm (apostó ${rev.bid.qty}). Pierde 1 dado."
                            }
                            Text(verdict, color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
                            DreadUiButton(
                                text = "Continuar",
                                testTag = "dice_reveal_continue_btn",
                                containerColor = DreadColors.Orange,
                                onClick = { tavernCtrl.continueAfterReveal() }
                            )
                        }
                    }
                    "gameover" -> {
                        val sum = d.winSummary
                        if (sum != null) {
                            val unit = if (sum.type == "rum") "RON" else "ORO"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x99000000))
                                    .border(2.dp, if (sum.won) DreadColors.Gold else DreadColors.Crimson, RoundedCornerShape(8.dp))
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (sum.won) "🏆 ¡GANASTE +${sum.prize} $unit!" else "💀 PERDISTE ${sum.lost} $unit",
                                    color = if (sum.won) DreadColors.Gold else DreadColors.Crimson,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    textAlign = TextAlign.Center
                                )
                                sum.rumor?.let { rum ->
                                    Text(
                                        text = "👂 Rumor ganado: \"${rum.text}\"" + if (rum.marked) " (📍 Marcado en tu mapa)" else "",
                                        color = DreadColors.Parchment,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DreadUiButton(
                                        text = "Jugar otra vez",
                                        testTag = "dice_replay_btn",
                                        containerColor = DreadColors.EmeraldBtn,
                                        onClick = { tavernCtrl.openDiceGame() }
                                    )
                                    DreadUiButton(
                                        text = "Taberna",
                                        testTag = "dice_exit_btn",
                                        containerColor = DreadColors.Orange,
                                        onClick = { tavernCtrl.exitDiceToTavern() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showRules) {
            WoodDialog(
                title = "📜 REGLAS · DADO MENTIROSO",
                body = "• Cada jugador comienza con 5 dados ocultos.\n" +
                    "• Los Ases (★) son comodines y cuentan como cualquier cara (salvo al apostar directamente Ases).\n" +
                    "• Sube la cantidad o la cara en cada turno.\n" +
                    "• Si dudas de la apuesta anterior, grita ¡Mentiroso!. Quien falle pierde 1 dado.\n" +
                    "• Quien conserve dados gana el doble de lo apostado.",
                confirmText = "ENTENDIDO",
                confirmTag = "dice_rules_close_btn",
                onConfirm = { showRules = false }
            )
        }

        if (showSurrender) {
            WoodDialog(
                title = "🏳️ ¿ABANDONAR PARTIDA?",
                body = "Si te rindes ahora perderás la apuesta realizada.",
                confirmText = "SÍ, RENDIRSE",
                confirmTag = "dice_surrender_yes_btn",
                cancelText = "SEGUIR",
                cancelTag = "dice_surrender_no_btn",
                onConfirm = {
                    showSurrender = false
                    tavernCtrl.surrenderDiceConfirmed()
                },
                onCancel = { showSurrender = false }
            )
        }
    }
}

@Composable
private fun PirateCupCard() {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2B180C))
            .border(2.dp, Color(0xFF8B5A2B), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text("☠️", fontSize = 20.sp)
    }
}

@Composable
private fun DieCard(value: Int, highlighted: Boolean, rollingAngle: Float) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .rotate(rollingAngle)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF5ECD7))
            .border(2.5.dp, if (highlighted) DreadColors.Gold else Color(0xFF5D3A1A), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (value == 1) {
            Text("★", color = Color(0xFFC0392B), fontWeight = FontWeight.Bold, fontSize = 24.sp)
        } else {
            val dots = when (value) {
                2 -> listOf(0, 8)
                3 -> listOf(0, 4, 8)
                4 -> listOf(0, 2, 6, 8)
                5 -> listOf(0, 2, 4, 6, 8)
                else -> listOf(0, 2, 3, 5, 6, 8)
            }
            Column(
                modifier = Modifier.padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (r in 0..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (c in 0..2) {
                            val idx = r * 3 + c
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .alpha(if (idx in dots) 1f else 0f)
                                    .background(Color(0xFF2C1810))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmallWoodButton(
    text: String,
    testTag: String,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, borderColor),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = Color.White),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
fun WoodDialog(
    title: String,
    body: String,
    confirmText: String,
    confirmTag: String,
    cancelText: String? = null,
    cancelTag: String? = null,
    onConfirm: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(10.dp))
                .background(DreadColors.WoodMid)
                .border(3.dp, DreadColors.Gold, RoundedCornerShape(10.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
            Text(body, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DreadUiButton(
                    text = confirmText,
                    testTag = confirmTag,
                    containerColor = if (cancelText != null) DreadColors.CrimsonDark else DreadColors.EmeraldBtn,
                    onClick = onConfirm
                )
                if (cancelText != null && cancelTag != null && onCancel != null) {
                    DreadUiButton(
                        text = cancelText,
                        testTag = cancelTag,
                        containerColor = DreadColors.Orange,
                        onClick = onCancel
                    )
                }
            }
        }
    }
}
