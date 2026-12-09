package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.TavernMinigamesController
import com.example.model.CaptainGameState
import com.example.model.GameConstants
import com.example.model.HudSnapshot
import com.example.ui.components.DreadUiButton
import com.example.ui.theme.DreadColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptainGameScreen(
    hud: HudSnapshot,
    tavernCtrl: TavernMinigamesController
) {
    val cg: CaptainGameState = hud.captainGame
    var showRules by remember { mutableStateOf(false) }
    var showSurrender by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showRules -> showRules = false
            showSurrender -> showSurrender = false
            cg.phase == "betSelect" || cg.phase == "over" -> tavernCtrl.exitCaptainToTavern()
            else -> showSurrender = true
        }
    }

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
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(DreadColors.WoodTop, DreadColors.WoodMid, DreadColors.WoodBottom)
                    )
                )
                .border(4.dp, DreadColors.WoodBorder, RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallWoodButton("📖 Reglas", "captain_rules_btn", Color(0xFF4A2F1B), Color(0xFF9C7242)) {
                    showRules = true
                }
                Text(
                    text = "🃏 LA QUILLA BAJA",
                    color = DreadColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                SmallWoodButton(
                    text = if (cg.phase == "betSelect" || cg.phase == "over") "← Salir" else "🏳️ Rendirse",
                    testTag = "captain_surrender_btn",
                    containerColor = Color(0xFF6B1E18),
                    borderColor = Color(0xFFB5493E)
                ) {
                    if (cg.phase == "betSelect" || cg.phase == "over") {
                        tavernCtrl.exitCaptainToTavern()
                    } else {
                        showSurrender = true
                    }
                }
            }

            if (cg.phase == "betSelect") {
                val bets = remember(hud.currentPort) { tavernCtrl.getPortBets() }
                Text(
                    text = "3 jugadores · Sobreviven 3 naipes · Gana 3× tu apuesta\n(Saldo: ${hud.gold} Oro · ${hud.rum} Ron)",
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
                            onClick = { tavernCtrl.startCaptainMatch(idx) },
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
                                .testTag("captain_bet_$idx")
                        ) {
                            Text(b.label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            } else {
                // Status + Players Strip
                val survivorIds = remember(cg.slots) { cg.slots.filter { it.alive }.map { it.def.id }.toSet() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Ronda ${cg.round} · Mazo: ${cg.deckSize}",
                        color = DreadColors.Parchment,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Apuesta: ${cg.bet?.label ?: ""}",
                        color = DreadColors.Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cg.players.forEachIndexed { i, pl ->
                        val activeTurn = cg.turn == i && cg.phase != "over"
                        val score = pl.bets.filterKeys { it in survivorIds }.values.sum()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (activeTurn) Color(0x77F1C40F) else Color(0x55000000))
                                .border(
                                    1.5.dp,
                                    if (activeTurn) DreadColors.Gold else Color(0xFF8B5A2B),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${pl.token.icon} ${pl.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "Puntos: $score",
                                color = DreadColors.Parchment,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x8817100A))
                        .border(1.5.dp, DreadColors.Gold, RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cg.message,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // 6 Color Slots Grid
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val humanBetMode = !cg.busy && cg.turn == 0 && (cg.phase == "initBet" || (cg.phase == "turn" && cg.turnStep == "bet"))
                    val specialTargetMode = !cg.busy && cg.turn == 0 && cg.phase == "turn" && cg.turnStep == "play" && cg.selectedSpecialIdx != null

                    cg.slots.forEach { slot ->
                        val isElim = cg.elimCandidateId == slot.def.id
                        val clickableSlot = slot.alive && (
                            (humanBetMode && slot.bets < 4) || specialTargetMode
                        )
                        val slotBorder = when {
                            isElim -> DreadColors.Crimson
                            specialTargetMode && slot.alive -> DreadColors.Gold
                            humanBetMode && slot.alive && slot.bets < 4 -> DreadColors.Emerald
                            else -> Color(0xFF8B5A2B)
                        }

                        // Build ordered tokens sitting on this slot
                        val slotCoins = mutableListOf<String>()
                        cg.players.forEach { pl ->
                            val cnt = pl.bets[slot.def.id] ?: 0
                            repeat(cnt) { slotCoins.add(pl.token.icon) }
                        }

                        Column(
                            modifier = Modifier
                                .width(92.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(slot.def.color)
                                .border(2.5.dp, slotBorder, RoundedCornerShape(8.dp))
                                .alpha(if (slot.alive) 1f else 0.35f)
                                .clickable(enabled = clickableSlot) {
                                    if (specialTargetMode) {
                                        tavernCtrl.captainTargetSlot(slot.def.id)
                                    } else {
                                        tavernCtrl.captainTurnBetHuman(slot.def.id)
                                    }
                                }
                                .padding(6.dp)
                                .testTag("captain_slot_${slot.def.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${slot.def.suit} ${slot.def.name}",
                                color = slot.def.textColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = if (!slot.alive) "✖" else (slot.value?.toString() ?: "—"),
                                color = if (!slot.alive) DreadColors.Crimson else slot.def.textColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (k in 0..3) {
                                    Text(
                                        text = slotCoins.getOrNull(k) ?: "○",
                                        color = slot.def.textColor.copy(alpha = if (k < slotCoins.size) 1f else 0.45f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Player Hand or Game Over
                if (cg.phase == "over") {
                    val sum = cg.winSummary
                    if (sum != null) {
                        val unit = if (sum.type == "rum") "RON" else "ORO"
                        val title = when {
                            sum.soloWin -> "🏆 ¡GANASTE SOLO! +${sum.prize} $unit"
                            sum.humanWon -> "🤝 ¡EMPATE GANADOR! +${sum.prize} $unit"
                            else -> "💀 GANÓ ${cg.winners.joinToString(" y ")} (-${sum.lost} $unit)"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x99000000))
                                .border(2.dp, if (sum.humanWon) DreadColors.Gold else DreadColors.Crimson, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                color = if (sum.humanWon) DreadColors.Gold else DreadColors.Crimson,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                            val scoreLine = cg.players.mapIndexed { i, p -> "${p.name}: ${sum.scores.getOrElse(i) { 0 }}" }.joinToString(" · ")
                            Text(scoreLine, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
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
                                    testTag = "captain_replay_btn",
                                    containerColor = DreadColors.EmeraldBtn,
                                    onClick = { tavernCtrl.openCaptainGame() }
                                )
                                DreadUiButton(
                                    text = "Taberna",
                                    testTag = "captain_exit_btn",
                                    containerColor = DreadColors.Orange,
                                    onClick = { tavernCtrl.exitCaptainToTavern() }
                                )
                            }
                        }
                    }
                } else {
                    val human = cg.players.firstOrNull()
                    if (human != null) {
                        val aliveIds = cg.slots.filter { it.alive }.map { it.def.id }.toSet()
                        val hasUsable = tavernCtrl.captainHasUsableCard(human)
                        Text(
                            text = "Tu mano (${human.hand.size}):",
                            color = DreadColors.Parchment,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            human.hand.forEachIndexed { idx, card ->
                                val canPlay = !cg.busy && cg.phase == "turn" && cg.turn == 0 && cg.turnStep == "play"
                                val isSelected = cg.selectedSpecialIdx == idx
                                val isNum = card.kind == "num"
                                val dead = isNum && (card.colorId !in aliveIds)
                                val colorDef = GameConstants.CAPTAIN_COLORS.find { it.id == card.colorId }
                                val bg = if (isNum && colorDef != null) colorDef.color else Color(0xFF4A2F1B)
                                val fg = if (isNum && colorDef != null) colorDef.textColor else DreadColors.Gold

                                Column(
                                    modifier = Modifier
                                        .width(74.dp)
                                        .defaultMinSize(minHeight = 78.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(bg)
                                        .border(
                                            2.5.dp,
                                            if (isSelected) DreadColors.Gold else Color(0xFFD5B887),
                                            RoundedCornerShape(7.dp)
                                        )
                                        .alpha(if (dead && hasUsable) 0.45f else 1f)
                                        .clickable(enabled = canPlay && (!dead || !hasUsable)) {
                                            tavernCtrl.captainSelectHumanCard(idx)
                                        }
                                        .padding(6.dp)
                                        .testTag("captain_hand_card_$idx"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (isNum) {
                                        Text(colorDef?.suit ?: "", color = fg, fontSize = 13.sp)
                                        Text("${card.value}", color = fg, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        Text(
                                            text = if (dead) "⛔" else (colorDef?.name ?: ""),
                                            color = fg,
                                            fontSize = 9.sp,
                                            maxLines = 1
                                        )
                                    } else {
                                        Text(card.icon, fontSize = 20.sp)
                                        Text(card.title, color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 9.sp, textAlign = TextAlign.Center)
                                        Text(card.desc, color = Color.White, fontSize = 8.sp, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showRules) {
            WoodDialog(
                title = "📜 REGLAS · LA QUILLA BAJA",
                body = "• Mesa de 6 naipes (Negro, Blanco, Gris, Rojo, Azul, Morado).\n" +
                    "• Cada turno: 1) Apuesta 1 ficha en un naipe activo (máx. 4) y 2) Juega 1 carta.\n" +
                    "• Al llenarse los 6 naipes activos, cae el de menor valor (empates rompen jugando más cartas).\n" +
                    "• Especiales: ❓ Misterio (1-7 al azar), 💀 Calavera (0), 🧭 Brújula (mezcla valores).\n" +
                    "• Sobreviven 3 naipes. Gana quien tenga más fichas en los sobrevivientes (premio 3×).",
                confirmText = "ENTENDIDO",
                confirmTag = "captain_rules_close_btn",
                onConfirm = { showRules = false }
            )
        }

        if (showSurrender) {
            WoodDialog(
                title = "🏳️ ¿ABANDONAR PARTIDA?",
                body = "Si abandonas la mesa perderás la apuesta realizada.",
                confirmText = "SÍ, ABANDONAR",
                confirmTag = "captain_surrender_yes_btn",
                cancelText = "SEGUIR",
                cancelTag = "captain_surrender_no_btn",
                onConfirm = {
                    showSurrender = false
                    tavernCtrl.surrenderCaptainConfirmed()
                },
                onCancel = { showSurrender = false }
            )
        }
    }
}
