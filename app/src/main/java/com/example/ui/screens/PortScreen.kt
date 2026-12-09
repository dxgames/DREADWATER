package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assets.AssetSpriteManager
import com.example.game.PortMissionController
import com.example.model.GameConstants
import com.example.model.HudSnapshot
import com.example.model.PortSubScreen
import com.example.ui.components.DreadUiButton
import com.example.ui.components.PortOptionRow
import com.example.ui.components.UiAssetIcon
import com.example.ui.theme.DreadColors
import kotlin.math.roundToInt

@Composable
fun PortScreen(
    hud: HudSnapshot,
    portCtrl: PortMissionController,
    sprites: AssetSpriteManager,
    onExitPort: () -> Unit,
    onOpenDice: () -> Unit,
    onOpenCaptain: () -> Unit
) {
    val port = hud.currentPort ?: return
    val sub = hud.portSubScreen

    BackHandler {
        when {
            hud.dialog.visible -> portCtrl.closeDialog()
            sub == PortSubScreen.GAMES -> portCtrl.renderPortMenu(PortSubScreen.TAVERN)
            sub != PortSubScreen.MAIN -> portCtrl.renderPortMenu(PortSubScreen.MAIN)
            else -> onExitPort()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .shadow(16.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(DreadColors.SlateDark)
                .border(4.dp, DreadColors.PurplePort, RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val title = when (sub) {
                PortSubScreen.MAIN -> port.name.uppercase()
                PortSubScreen.TAVERN -> "TABERNA DE ${port.name.uppercase()}"
                PortSubScreen.GAMES -> "JUEGOS DE TABERNA"
                PortSubScreen.MISSIONS -> "TABLÓN DE MISIONES"
                PortSubScreen.SHIPYARD -> "ASTILLERO DE ${port.name.uppercase()}"
                PortSubScreen.STYLES -> "ESTILOS DE BARCO"
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(color = DreadColors.Gold),
                textAlign = TextAlign.Center
            )

            // Stats row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UiAssetIcon(sprites, "uiGold", fallbackEmoji = "🪙", contentDescription = "Oro", size = 18.dp)
                Text("${hud.gold}", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("|", color = DreadColors.SilverText)
                UiAssetIcon(sprites, "uiRum", fallbackEmoji = "🍾", contentDescription = "Ron", size = 18.dp)
                Text("${hud.rum}", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("| ❤️ ${hud.hp.roundToInt()}/${hud.maxHp.roundToInt()}", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            if (hud.portMsg != null) {
                Text(
                    text = hud.portMsg,
                    color = hud.portMsgColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            when (sub) {
                PortSubScreen.MAIN -> PortMainContent(hud, portCtrl, onExitPort)
                PortSubScreen.TAVERN -> PortTavernContent(hud, portCtrl, sprites)
                PortSubScreen.GAMES -> PortGamesContent(portCtrl, onOpenDice, onOpenCaptain)
                PortSubScreen.MISSIONS -> PortMissionsContent(hud, portCtrl)
                PortSubScreen.SHIPYARD -> PortShipyardContent(hud, portCtrl, sprites)
                PortSubScreen.STYLES -> PortStylesContent(hud, portCtrl, sprites)
            }
        }

        // Dialog Modal (Talk / Rumor)
        if (hud.dialog.visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(0.86f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DreadColors.SlateDark)
                        .border(4.dp, DreadColors.Gold, RoundedCornerShape(10.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UiAssetIcon(
                        sprites = sprites,
                        spriteKey = "uiFirstMate",
                        assetPathFallback = "images/UI/primer-oficial.png",
                        fallbackEmoji = "🦜",
                        contentDescription = "Primer oficial",
                        size = 48.dp
                    )
                    Text(
                        text = hud.dialog.text,
                        color = Color.White,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        textAlign = TextAlign.Center
                    )
                    if (hud.dialog.pendingRumor != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DreadUiButton(
                                text = "ACEPTAR",
                                testTag = "dialog_accept_button",
                                containerColor = DreadColors.EmeraldBtn,
                                onClick = { portCtrl.acceptRumor() }
                            )
                            DreadUiButton(
                                text = "CERRAR",
                                testTag = "dialog_close_button",
                                containerColor = DreadColors.Crimson,
                                onClick = { portCtrl.closeDialog() }
                            )
                        }
                    } else {
                        DreadUiButton(
                            text = "CERRAR",
                            testTag = "dialog_close_button",
                            containerColor = DreadColors.Crimson,
                            onClick = { portCtrl.closeDialog() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortMainContent(
    hud: HudSnapshot,
    portCtrl: PortMissionController,
    onExitPort: () -> Unit
) {
    val active = hud.activeMission
    if (active != null && portCtrl.getMissionTargetPort(active) == hud.currentPort?.name) {
        val ready = portCtrl.canCompleteMission()
        PortOptionRow(
            testTag = "port_complete_mission_row",
            backgroundColor = if (ready) DreadColors.EmeraldBtn else DreadColors.Orange,
            borderColor = Color.White,
            onClick = { portCtrl.completeMission(PortSubScreen.MAIN) }
        ) {
            Text(
                text = if (ready) "✅ ENTREGAR MISIÓN (+${active.reward} ORO)" else "📜 MISIÓN ACTIVA",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(if (ready) "COBRAR" else "VER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }

    PortOptionRow("port_tavern_btn", onClick = { portCtrl.renderPortMenu(PortSubScreen.TAVERN) }) {
        Text("🍺 TABERNA", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Entrar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("port_missions_btn", onClick = { portCtrl.renderPortMenu(PortSubScreen.MISSIONS) }) {
        Text("📜 TABLÓN DE MISIONES", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Ver >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("port_shipyard_btn", onClick = { portCtrl.renderPortMenu(PortSubScreen.SHIPYARD) }) {
        Text("🔧 ASTILLERO", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Entrar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("port_styles_btn", onClick = { portCtrl.renderPortMenu(PortSubScreen.STYLES) }) {
        Text("🎨 ESTILOS DE BARCO", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Personalizar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("port_talk_btn", onClick = { portCtrl.talkDialog() }) {
        Text("🗣️ Hablar con local", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Gratis", color = DreadColors.Emerald, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("port_rest_btn", onClick = { portCtrl.restInPort() }) {
        Text("🛌 Descansar (Guardar)", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Gratis", color = DreadColors.Emerald, fontWeight = FontWeight.Bold)
    }

    Spacer(Modifier.height(4.dp))
    DreadUiButton(
        text = "ZARPAR",
        testTag = "port_exit_button",
        containerColor = DreadColors.Orange,
        onClick = onExitPort
    )
}

@Composable
private fun PortTavernContent(
    hud: HudSnapshot,
    portCtrl: PortMissionController,
    sprites: AssetSpriteManager
) {
    val rumPrice = portCtrl.portRumPrice()
    PortOptionRow("tavern_buy_rum_btn", onClick = { portCtrl.buyRum() }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UiAssetIcon(sprites, "uiRum", fallbackEmoji = "🍾", contentDescription = "Ron", size = 18.dp)
            Text("Comprar Ron (+5)", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text("${rumPrice}G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("tavern_rumor_btn", onClick = { portCtrl.rumorDialog() }) {
        Text("👂 Escuchar Rumor", color = Color.White, fontWeight = FontWeight.Bold)
        Text("100G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("tavern_games_btn", onClick = { portCtrl.renderPortMenu(PortSubScreen.GAMES) }) {
        Text("🎲 Jugar", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Entrar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    if (hud.currentPort?.type != "small") {
        PortOptionRow("tavern_map_btn", onClick = { portCtrl.buyMap() }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UiAssetIcon(sprites, "uiMap", fallbackEmoji = "🗺️", contentDescription = "Mapa", size = 18.dp)
                Text("Mapa del Tesoro", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text("1000G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.height(4.dp))
    DreadUiButton("VOLVER", "tavern_back_btn", containerColor = DreadColors.Orange, onClick = { portCtrl.renderPortMenu(PortSubScreen.MAIN) })
}

@Composable
private fun PortGamesContent(
    portCtrl: PortMissionController,
    onOpenDice: () -> Unit,
    onOpenCaptain: () -> Unit
) {
    Text(
        text = "🎲 Elige una mesa para apostar tu oro o tu ron:",
        color = DreadColors.SilverText,
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
    PortOptionRow("games_dice_btn", onClick = onOpenDice) {
        Text("🎲 Dado Mentiroso", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Jugar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("games_captain_btn", onClick = onOpenCaptain) {
        Text("🃏 La Quilla Baja", color = Color.White, fontWeight = FontWeight.Bold)
        Text("Jugar >", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(4.dp))
    DreadUiButton("VOLVER", "games_back_btn", containerColor = DreadColors.Orange, onClick = { portCtrl.renderPortMenu(PortSubScreen.TAVERN) })
}

@Composable
private fun PortMissionsContent(
    hud: HudSnapshot,
    portCtrl: PortMissionController
) {
    val active = hud.activeMission
    if (active != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF233240))
                .border(2.dp, DreadColors.Gold, RoundedCornerShape(6.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MISIÓN EN CURSO", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(portCtrl.missionText(active), color = Color.White, fontSize = 13.sp)
                Text("Recompensa: ${active.reward} ORO", color = DreadColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val dl = active.deadline
                if (dl != null) {
                    val remDays = kotlin.math.max(0, kotlin.math.ceil(dl / (GameConstants.DAY_FRAMES + GameConstants.NIGHT_FRAMES).toDouble()).toInt())
                    Text(
                        "⏳ Tiempo restante: $remDays día${if (remDays == 1) "" else "s"}",
                        color = DreadColors.Amber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
        val canSteal = active.kind == "cargamento" || (active.kind == "botin" && active.collected)
        if (canSteal) {
            PortOptionRow(
                testTag = "mission_steal_btn",
                backgroundColor = DreadColors.CrimsonDark,
                borderColor = DreadColors.Gold,
                onClick = { portCtrl.stealMission() }
            ) {
                Text("🏴‍☠️ Robar ${active.itemName}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Quedárselo", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (portCtrl.getMissionTargetPort(active) == hud.currentPort?.name) {
            val ready = portCtrl.canCompleteMission()
            PortOptionRow(
                testTag = "mission_complete_btn",
                backgroundColor = if (ready) DreadColors.EmeraldBtn else DreadColors.Orange,
                borderColor = Color.White,
                onClick = { portCtrl.completeMission(PortSubScreen.MISSIONS) }
            ) {
                Text(if (ready) "✅ ENTREGAR MISIÓN" else "📍 ENTREGAR AQUÍ", color = Color.White, fontWeight = FontWeight.Bold)
                Text("+${active.reward}G", color = Color.White, fontWeight = FontWeight.Bold)
            }
        } else {
            val targetName = portCtrl.getMissionTargetPort(active) ?: "destino"
            PortOptionRow("mission_hint_btn", onClick = { portCtrl.completeMission(PortSubScreen.MISSIONS) }) {
                Text("📍 Entregar en $targetName", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Ir allí", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        PortOptionRow(
            testTag = "mission_abandon_btn",
            backgroundColor = Color(0xFF7B241C),
            borderColor = DreadColors.Crimson,
            onClick = { portCtrl.abandonMission() }
        ) {
            Text("❌ Abandonar misión", color = Color.White, fontWeight = FontWeight.Bold)
            Text("Cancelar", color = DreadColors.SilverText, fontWeight = FontWeight.Bold)
        }
    } else {
        hud.offeredMissions.forEachIndexed { idx, m ->
            PortOptionRow("accept_mission_${idx}_btn", onClick = { portCtrl.acceptMission(idx) }) {
                Text(
                    text = portCtrl.missionText(m),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text("+${m.reward}G", color = DreadColors.Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    DreadUiButton("VOLVER", "missions_back_btn", containerColor = DreadColors.Orange, onClick = { portCtrl.renderPortMenu(PortSubScreen.MAIN) })
}

@Composable
private fun PortShipyardContent(
    hud: HudSnapshot,
    portCtrl: PortMissionController,
    sprites: AssetSpriteManager
) {
    val repCost = ((hud.maxHp - hud.hp) * portCtrl.portRepairPrice()).toInt()
    PortOptionRow("shipyard_repair_btn", onClick = { portCtrl.repairShip() }) {
        Text("🛠️ Reparar Casco", color = Color.White, fontWeight = FontWeight.Bold)
        Text(if (repCost > 0) "${repCost}G" else "Full", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }
    PortOptionRow("shipyard_kit_btn", onClick = { portCtrl.buyRepairKit() }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UiAssetIcon(sprites, "uiRepairKit", fallbackEmoji = "🧰", contentDescription = "Kit de reparación", size = 18.dp)
            Text("Kit de Reparación (${hud.repairKits}/3)", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text(if (hud.repairKits >= 3) "LLENO" else "200G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
    }

    val portType = hud.currentPort?.type ?: "small"
    val u = hud.upgrades
    if (portType != "home") {
        val showKeys = when (portType) {
            "med" -> listOf("sails", "hull", "cannons", "blades")
            "big" -> listOf("sails", "hull", "cannons", "blades", "resistance")
            else -> listOf("sails", "hull", "cannons")
        }
        showKeys.forEach { k ->
            val spec = GameConstants.UPGRADE_CONFIGS[k] ?: return@forEach
            val lv = when (k) {
                "sails" -> u.sails
                "hull" -> u.hull
                "cannons" -> u.cannons
                "blades" -> u.blades
                else -> u.resistance
            }
            val maxed = lv >= spec.max
            PortOptionRow(
                testTag = "shipyard_upgrade_${k}_btn",
                backgroundColor = if (maxed) DreadColors.EmeraldBtn else DreadColors.SlateMid,
                onClick = { portCtrl.buyUpgrade(k) }
            ) {
                if (k == "cannons") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UiAssetIcon(sprites, "uiCannon", assetPathFallback = "images/UI/canon.png", fallbackEmoji = "💣", contentDescription = "Cañón", size = 18.dp)
                        Text("${spec.label} (Nv.$lv/${spec.max})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                } else {
                    Text("${spec.icon} ${spec.label} (Nv.$lv/${spec.max})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Text(if (maxed) "MÁX" else "${spec.cost}G", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        if (portType == "big") {
            if (!u.frontCannon) {
                PortOptionRow("shipyard_front_cannon_btn", onClick = { portCtrl.buyWeapon("front") }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UiAssetIcon(sprites, "uiCannon", assetPathFallback = "images/UI/canon.png", fallbackEmoji = "💣", contentDescription = "Cañón Proa", size = 18.dp)
                        Text("Cañón Proa", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text("1100G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
                }
            }
            if (!u.rearCannon) {
                PortOptionRow("shipyard_rear_cannon_btn", onClick = { portCtrl.buyWeapon("rear") }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UiAssetIcon(sprites, "uiCannon", assetPathFallback = "images/UI/canon.png", fallbackEmoji = "💣", contentDescription = "Cañón Popa", size = 18.dp)
                        Text("Cañón Popa", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text("1100G", color = DreadColors.Gold, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    DreadUiButton("VOLVER", "shipyard_back_btn", containerColor = DreadColors.Orange, onClick = { portCtrl.renderPortMenu(PortSubScreen.MAIN) })
}

@Composable
private fun PortStylesContent(
    hud: HudSnapshot,
    portCtrl: PortMissionController,
    sprites: AssetSpriteManager
) {
    val stock = hud.portSkinStock
    GameConstants.SHIP_SKINS.forEach { s ->
        val owned = s.id in hud.ownedSkins
        val equipped = hud.equippedSkin == s.id
        if (s.secret && !owned) return@forEach
        val inStock = !owned && !s.secret && (s.id in stock)

        val rightTxt = when {
            equipped -> "EQUIPADO"
            owned -> "USAR"
            inStock -> "${s.price}G"
            else -> portCtrl.getSkinLockLabel(s)
        }
        val bgColor = when {
            equipped -> DreadColors.EmeraldEquipped
            owned -> DreadColors.EmeraldBtn
            else -> DreadColors.SlateMid
        }
        val borderColor = when {
            equipped -> DreadColors.Gold
            owned -> DreadColors.Emerald
            inStock -> Color(0xFF7F8C8D)
            else -> Color(0xFF566573)
        }

        val thumbBmp = remember(s.spriteKey, s.path) {
            sprites.get(s.spriteKey)?.bitmap ?: sprites.loadSingleSync(s.path)
        }

        PortOptionRow(
            testTag = "skin_option_${s.id}",
            backgroundColor = bgColor,
            borderColor = borderColor,
            enabled = true,
            onClick = {
                when {
                    owned -> portCtrl.equipShipSkin(s.id)
                    inStock -> portCtrl.buyShipSkin(s.id)
                    else -> portCtrl.lockedSkinHint(s.id)
                }
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x59000000))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbBmp != null) {
                        Image(
                            bitmap = thumbBmp,
                            contentDescription = s.name,
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Column {
                    Text(s.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(s.rarity, color = s.color, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = rightTxt,
                color = if (equipped) DreadColors.Gold else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    DreadUiButton("VOLVER", "styles_back_btn", containerColor = DreadColors.Orange, onClick = { portCtrl.renderPortMenu(PortSubScreen.MAIN) })
}
