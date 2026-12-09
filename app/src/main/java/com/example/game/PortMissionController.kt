package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.model.*
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class PortMissionController(
    private val getPlayer: () -> PlayerState,
    private val getCurrentPort: () -> PortDef?,
    private val isNightNow: () -> Boolean,
    private val isUltratumbaNow: () -> Boolean,
    private val onSfx: (String) -> Unit,
    private val onShowMsg: (String, Color) -> Unit,
    private val onSaveSilent: () -> Unit,
    private val onSpawnHuntTarget: (Mission) -> Unit,
    private val onAddMissionTreasureSite: (Float, Float) -> Unit,
    private val onClearMissionTreasureSites: () -> Unit,
    private val onRemoveHuntEnemy: (Int) -> Unit,
    private val onSetDestination: (Destination?) -> Unit,
    private val onStartBounty: () -> Unit,
    private val onExitPort: () -> Unit,
    private val onSetKrakenEvent: () -> Unit,
    private val onAddRumorWreck: (Float, Float) -> Unit,
    private val onSetRumorMark: (RumorMark?) -> Unit,
    private val onEmit: () -> Unit
) {
    var activeMission: Mission? = null
    var offeredMissions: MutableList<Mission> = mutableListOf()
    var portSubScreen: PortSubScreen = PortSubScreen.MAIN
    var portMsg: String? = null
    var portMsgColor: Color = Color(0xFFF39C12)
    var dialogState: DialogModalState = DialogModalState()

    private var huntIdCounter = 0
    private val portSkinStockCache = mutableMapOf<String, List<String>>()

    fun portRumPrice(): Int = when (getCurrentPort()?.type) {
        "small" -> 8
        "big" -> 12
        else -> 10
    }

    fun portRepairPrice(): Int = if (getCurrentPort()?.type == "small") 2 else 1

    fun renderPortMenu(screen: PortSubScreen, msg: String? = null, col: Color = Color(0xFFF39C12)) {
        portSubScreen = screen
        portMsg = msg
        portMsgColor = col
        if (screen == PortSubScreen.MISSIONS && activeMission == null && offeredMissions.isEmpty()) {
            offeredMissions = mutableListOf(genMission(), genMission())
        }
        onEmit()
    }

    private fun rollRandomMissionLoot(baseGold: Int): MissionLoot {
        val gold = ((baseGold * (1.1 + Random.nextDouble() * 1.1)) / 10.0).roundToInt() * 10
        val rum = Random.nextInt(3, 14)
        val maps = if (Random.nextDouble() < 0.2) 1 else 0
        return MissionLoot(gold, rum, maps)
    }

    fun formatLootSummary(l: MissionLoot): String =
        "+${l.gold} ORO, +${l.rum} RON${if (l.maps > 0) ", +${l.maps} MAPA" else ""}"

    fun getMissionTargetPort(m: Mission? = activeMission): String? {
        if (m == null) return null
        return when (m.kind) {
            "cargamento", "pasajero" -> m.dest
            "botin" -> m.returnPort
            "caza" -> m.originPort
            else -> null
        }
    }

    fun missionText(m: Mission): String {
        val dTxt = if (m.dist > 0) " (${MathUtils.fmtDist(m.dist.toFloat())})" else ""
        return when (m.kind) {
            "cargamento" -> "📦 Lleva ${m.itemName} a ${m.dest}$dTxt"
            "caza" -> if (m.sunk) {
                "⚔️ Cobra la caza de \"${m.name}\" en ${m.originPort}"
            } else {
                "⚔️ Caza a \"${m.name}\" (barco ${if (m.ship == "big") "grande" else "mediano"})$dTxt"
            }
            "botin" -> if (m.collected) {
                "💎 Entrega ${m.itemName} en ${m.returnPort}"
            } else {
                "💎 Recupera ${m.itemName} en la isla y llévalo a ${m.returnPort}$dTxt"
            }
            else -> "🧑‍✈️ Lleva a ${m.name} a ${m.dest}$dTxt"
        }
    }

    private fun genMission(): Mission {
        val p = getPlayer()
        val cur = getCurrentPort()
        val originName = cur?.name ?: p.spawnPort
        val ox = cur?.x ?: p.gX
        val oy = cur?.y ?: p.gY
        val others = GameConstants.PORTS.filter { it.name != originName }
        val dest = others.random()
        val d = MathUtils.dist(ox, oy, dest.x, dest.y).roundToInt()
        val r = Random.nextDouble()
        return when {
            r < 0.3 -> {
                val itemName = GameConstants.CARGO_ITEMS.random()
                val reward = (((60 + d * 0.015 + Random.nextDouble() * 40) / 10.0).roundToInt() * 10)
                Mission(
                    kind = "cargamento",
                    originPort = originName,
                    dest = dest.name,
                    dist = d,
                    itemName = itemName,
                    reward = reward,
                    stolenLoot = rollRandomMissionLoot(reward)
                )
            }
            r < 0.55 -> {
                val ship = if (Random.nextDouble() < 0.6) "med" else "big"
                val huntDist = 1200 + Random.nextInt(3300)
                val base = if (ship == "big") 320 else 180
                val reward = (((base + huntDist * 0.08) / 10.0).roundToInt() * 10)
                Mission(
                    kind = "caza",
                    originPort = originName,
                    ship = ship,
                    name = GameConstants.HUNT_NAMES.random(),
                    targetId = ++huntIdCounter,
                    dist = huntDist,
                    reward = reward
                )
            }
            r < 0.75 -> {
                val itemName = GameConstants.TREASURE_ITEMS.random()
                val baseLoot = (((180 + d * 0.025 + Random.nextDouble() * 120) / 10.0).roundToInt() * 10)
                val reward = baseLoot + (((100 + d * 0.01) / 10.0).roundToInt() * 10)
                Mission(
                    kind = "botin",
                    originPort = originName,
                    returnPort = dest.name,
                    dist = d,
                    itemName = itemName,
                    reward = reward,
                    stolenLoot = rollRandomMissionLoot(baseLoot),
                    collected = false
                )
            }
            else -> {
                val reward = (((70 + d * 0.017 + Random.nextDouble() * 40) / 10.0).roundToInt() * 10)
                Mission(
                    kind = "pasajero",
                    originPort = originName,
                    dest = dest.name,
                    dist = d,
                    name = GameConstants.PASSENGER_NAMES.random(),
                    reward = reward
                )
            }
        }
    }

    fun canCompleteMission(): Boolean {
        val m = activeMission ?: return false
        val port = getCurrentPort() ?: return false
        if (port.name != getMissionTargetPort(m)) return false
        return when (m.kind) {
            "cargamento", "pasajero" -> true
            "botin" -> m.collected
            "caza" -> m.sunk
            else -> false
        }
    }

    fun completeMission(screen: PortSubScreen) {
        val m = activeMission ?: return
        val port = getCurrentPort() ?: return
        val targetPort = getMissionTargetPort(m)
        if (port.name != targetPort) {
            val tp = GameConstants.PORTS.find { it.name == targetPort }
            if (tp != null && m.kind != "caza") {
                if (m.kind == "botin" && !m.collected && m.siteX != null && m.siteY != null) {
                    onSetDestination(Destination(m.siteX!!, m.siteY!!))
                } else {
                    onSetDestination(Destination(tp.x, tp.y))
                }
            }
            val hint = when (m.kind) {
                "cargamento" -> "📍 Debes entregar ${m.itemName} en $targetPort."
                "pasajero" -> "📍 Debes llevar a ${m.name} hasta $targetPort."
                "botin" -> if (m.collected) "📍 Debes entregar ${m.itemName} en $targetPort." else "📍 Primero recoge ${m.itemName} en la isla y llévalo a $targetPort."
                else -> "📍 Debes ir a $targetPort para terminar esta misión."
            }
            renderPortMenu(screen, hint, Color(0xFFF1C40F))
            return
        }
        if (!canCompleteMission()) {
            val reason = when (m.kind) {
                "botin" -> "Primero recoge ${m.itemName} en la isla del tesoro"
                "caza" -> "Aún no has hundido a \"${m.name}\""
                else -> "Aún no cumples el objetivo de la misión"
            }
            renderPortMenu(screen, reason, Color(0xFFE67E22))
            return
        }
        activeMission = null
        onSetDestination(null)
        getPlayer().gold += m.reward
        onShowMsg("✅ ¡MISIÓN COMPLETA! +${m.reward} ORO", Color(0xFF2ECC71))
        onSfx("coin")
        renderPortMenu(screen, "✅ ¡Trabajo terminado! +${m.reward} ORO", Color(0xFF2ECC71))
    }

    fun acceptMission(i: Int) {
        val m = offeredMissions.getOrNull(i) ?: return
        if (activeMission != null) {
            renderPortMenu(PortSubScreen.MISSIONS, "Ya tienes una misión activa", Color(0xFFE67E22))
            return
        }
        val p = getPlayer()
        val port = getCurrentPort()
        m.originPort = port?.name ?: p.spawnPort
        if (m.kind == "cargamento" || m.kind == "botin") {
            m.deadline = GameConstants.MISSION_DEADLINE_FRAMES
            m.warned1Day = false
        }
        if (m.kind == "caza") {
            onSpawnHuntTarget(m)
        }
        if (m.kind == "botin") {
            val a = Random.nextFloat() * (2f * Math.PI.toFloat())
            val d = 1200f + Random.nextFloat() * 800f
            val sx = p.gX + cos(a) * d
            val sy = p.gY + sin(a) * d
            onAddMissionTreasureSite(sx, sy)
            m.siteX = sx
            m.siteY = sy
            onSetDestination(Destination(sx, sy))
        }
        if (m.kind == "cargamento" || m.kind == "pasajero") {
            val tp = GameConstants.PORTS.find { it.name == m.dest }
            if (tp != null) onSetDestination(Destination(tp.x, tp.y))
        }
        activeMission = m
        offeredMissions.clear()
        onExitPort()
        onShowMsg("📜 Misión aceptada: ${missionText(m)}", Color(0xFFF1C40F))
        onSfx("coin")
    }

    fun stealMission() {
        val m = activeMission ?: return
        if (m.kind != "cargamento" && !(m.kind == "botin" && m.collected)) return
        val loot = m.stolenLoot ?: rollRandomMissionLoot(m.reward)
        val p = getPlayer()
        p.gold += loot.gold
        p.rum += loot.rum
        if (loot.maps > 0) p.mapCount += loot.maps
        activeMission = null
        onSetDestination(null)
        onShowMsg("🏴‍☠️ ¡Robaste ${m.itemName}! (${formatLootSummary(loot)}) ¡Ahora te cazan!", Color(0xFFE67E22))
        onSfx("coin")
        onStartBounty()
        onEmit()
    }

    fun abandonMission() {
        val m = activeMission ?: return
        if (m.kind == "caza") onRemoveHuntEnemy(m.targetId)
        if (m.kind == "botin") onClearMissionTreasureSites()
        activeMission = null
        onSetDestination(null)
        renderPortMenu(PortSubScreen.MISSIONS, "Misión abandonada", Color(0xFFE67E22))
    }

    // =====================================================================
    // TIENDA, ASTILLERO, TABERNA & SKINS
    // =====================================================================
    fun buyRepairKit() {
        val p = getPlayer()
        if (p.repairKits >= 3) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Ya llevas el máximo (3 kits)", Color(0xFFF39C12))
            return
        }
        if (p.gold < 200) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= 200
        p.repairKits++
        onSfx("coin")
        renderPortMenu(PortSubScreen.SHIPYARD, "¡Kit de reparación comprado! (🧰 x${p.repairKits})", Color(0xFF2ECC71))
    }

    fun buyUpgrade(k: String) {
        val spec = GameConstants.UPGRADE_CONFIGS[k] ?: return
        val p = getPlayer()
        val u = p.upgrades
        val curLv = when (k) {
            "sails" -> u.sails
            "hull" -> u.hull
            "cannons" -> u.cannons
            "blades" -> u.blades
            "resistance" -> u.resistance
            else -> 0
        }
        if (curLv >= spec.max) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Ya está al máximo", Color(0xFFF39C12))
            return
        }
        if (p.gold < spec.cost) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= spec.cost
        when (k) {
            "sails" -> u.sails++
            "hull" -> u.hull++
            "cannons" -> u.cannons++
            "blades" -> u.blades++
            "resistance" -> u.resistance++
        }
        onSfx("coin")
        renderPortMenu(PortSubScreen.SHIPYARD, "¡Mejora instalada!", Color(0xFF2ECC71))
    }

    fun buyWeapon(pos: String) {
        val p = getPlayer()
        if (p.gold < 1100) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= 1100
        if (pos == "front") p.upgrades.frontCannon = true else p.upgrades.rearCannon = true
        onSfx("coin")
        renderPortMenu(PortSubScreen.SHIPYARD, "¡Cañón instalado!", Color(0xFF2ECC71))
    }

    fun buyRum() {
        val p = getPlayer()
        val price = portRumPrice()
        if (p.gold < price) {
            renderPortMenu(PortSubScreen.TAVERN, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= price
        p.rum += 5
        onSfx("coin")
        renderPortMenu(PortSubScreen.TAVERN, "¡Ron!", Color(0xFF2ECC71))
    }

    fun buyMap() {
        val p = getPlayer()
        if (p.gold < 1000) {
            renderPortMenu(PortSubScreen.TAVERN, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= 1000
        p.mapCount++
        onSfx("coin")
        renderPortMenu(PortSubScreen.TAVERN, "¡Mapa comprado! Busca la X en tu minimapa", Color(0xFF2ECC71))
    }

    fun repairShip() {
        val p = getPlayer()
        if (p.hp >= p.maxHp) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Tu barco está intacto", Color(0xFFF39C12))
            return
        }
        val cost = ((p.maxHp - p.hp) * portRepairPrice()).toInt()
        if (p.gold < cost) {
            renderPortMenu(PortSubScreen.SHIPYARD, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= cost
        p.hp = p.maxHp
        onSfx("coin")
        renderPortMenu(PortSubScreen.SHIPYARD, "¡Barco reparado!", Color(0xFF2ECC71))
    }

    fun restInPort() {
        val p = getPlayer()
        val port = getCurrentPort() ?: return
        p.savedPosX = p.gX
        p.savedPosY = p.gY
        p.spawnPort = port.name
        onSaveSilent()
        val note = if (activeMission != null) {
            "✔ Checkpoint guardado (las misiones activas se cancelan si sales del juego)"
        } else {
            "✔ Checkpoint guardado aquí"
        }
        renderPortMenu(PortSubScreen.MAIN, note, Color(0xFF2ECC71))
    }

    fun talkDialog() {
        val port = getCurrentPort()
        val pool = if (port?.name == "Desesperanza") {
            GameConstants.POOR_QUOTES
        } else if (port != null && Random.nextDouble() < 0.4) {
            GameConstants.PORT_ADVICE
        } else {
            GameConstants.PORT_QUOTES
        }
        dialogState = DialogModalState(visible = true, text = "\"${pool.random()}\"", pendingRumor = null)
        onEmit()
    }

    fun rumorDialog() {
        val p = getPlayer()
        if (p.gold < 100) {
            renderPortMenu(PortSubScreen.TAVERN, "Oro insuficiente (100G)", Color(0xFFE74C3C))
            return
        }
        p.gold -= 100
        onSfx("coin")
        val rumor = if (Random.nextDouble() < 0.05) {
            GameConstants.RUMORS.first { it.kraken }
        } else {
            GameConstants.RUMORS.filter { !it.kraken }.random()
        }
        dialogState = DialogModalState(visible = true, text = "\"${rumor.text}\"", pendingRumor = rumor)
        renderPortMenu(PortSubScreen.TAVERN, portMsg, portMsgColor)
    }

    fun acceptRumor() {
        val r = dialogState.pendingRumor
        dialogState = DialogModalState()
        if (r != null && r.kraken) {
            onSetKrakenEvent()
            onSfx("ghost")
            onSaveSilent()
            onEmit()
            return
        }
        if (r?.loc != null && r.near != null) {
            val p = GameConstants.PORTS.find { it.name == r.near }
            if (p != null) {
                val a = Random.nextFloat() * (2f * Math.PI.toFloat())
                val d = 1200f + Random.nextFloat() * 800f
                val x = p.x + cos(a) * d
                val y = p.y + sin(a) * d
                if (r.loc == "wreck") {
                    onAddRumorWreck(x, y)
                    onSetRumorMark(RumorMark(x, y, fake = false))
                    onShowMsg("📍 Naufragio marcado en el minimapa", Color(0xFFF1C40F))
                } else {
                    onSetRumorMark(RumorMark(x, y, fake = true))
                    onShowMsg("📍 Lugar marcado en el minimapa", Color(0xFFF1C40F))
                }
            }
        }
        onEmit()
    }

    fun closeDialog() {
        dialogState = DialogModalState()
        onEmit()
    }

    private fun isSkinEligibleForPort(s: ShipSkin, port: PortDef?): Boolean {
        if (port == null || port.type == "home" || s.secret || s.price <= 0) return false
        if (s.reqBigPort && port.type != "big") return false
        if (s.reqNight && !isNightNow()) return false
        if (s.reqUltratumba && !isUltratumbaNow()) return false
        return true
    }

    fun getPortSkinStock(port: PortDef?): List<String> {
        if (port == null || port.type == "home") return emptyList()
        val key = "${port.name}_${port.type}_${if (isNightNow()) "N" else "D"}_${if (isUltratumbaNow()) "U" else "0"}"
        portSkinStockCache[key]?.let { return it }

        val eligible = GameConstants.SHIP_SKINS.filter { isSkinEligibleForPort(it, port) }
        val chosen = mutableListOf<ShipSkin>()
        val owned = getPlayer().ownedSkins

        if (port.type == "big" && isNightNow() && isUltratumbaNow()) {
            eligible.find { it.id == "espectral" && it.id !in owned }?.let { chosen.add(it) }
        }
        if (port.type == "big" && isNightNow() && chosen.size < 2) {
            val noc = eligible.find { it.id == "nocturno" && it.id !in owned }
            if (noc != null && Random.nextDouble() < 0.75) chosen.add(noc)
        }
        val pool = eligible.filter { it !in chosen }.toMutableList()
        while (chosen.size < 2 && pool.isNotEmpty()) {
            val idx = Random.nextInt(pool.size)
            chosen.add(pool.removeAt(idx))
        }
        val ids = chosen.map { it.id }
        portSkinStockCache[key] = ids
        return ids
    }

    fun getSkinLockLabel(s: ShipSkin): String {
        val port = getCurrentPort()
        if (s.reqUltratumba && (port == null || port.type != "big" || !isNightNow() || !isUltratumbaNow())) {
            return "🌫️ Ultratumba (P. Grande)"
        }
        if (s.reqNight && (port == null || port.type != "big" || !isNightNow())) {
            return "🌙 Noche (P. Grande)"
        }
        if (s.reqBigPort && (port == null || port.type != "big")) {
            return "🏰 Solo P. Grande"
        }
        if (port?.type == "home") return "🚫 No disponible aquí"
        return "🔒 Otro puerto"
    }

    fun lockedSkinHint(id: String) {
        val s = GameConstants.SHIP_SKINS.find { it.id == id } ?: return
        val port = getCurrentPort()
        val msg = when {
            port?.type == "home" -> "En Desesperanza no venden estilos de barco."
            s.reqUltratumba -> "Solo se consigue de noche en puertos grandes durante una Noche de Ultratumba."
            s.reqNight -> "Solo se vende de noche en puertos grandes."
            s.reqBigPort -> "Solo está disponible en puertos grandes."
            else -> "Este estilo no llegó a este puerto. Prueba en otro."
        }
        renderPortMenu(PortSubScreen.STYLES, msg, Color(0xFFF39C12))
    }

    fun buyShipSkin(id: String) {
        val s = GameConstants.SHIP_SKINS.find { it.id == id } ?: return
        if (s.secret) return
        val p = getPlayer()
        if (id in p.ownedSkins) {
            equipShipSkin(id)
            return
        }
        if (id !in getPortSkinStock(getCurrentPort())) {
            lockedSkinHint(id)
            return
        }
        if (p.gold < s.price) {
            renderPortMenu(PortSubScreen.STYLES, "Oro insuficiente", Color(0xFFE74C3C))
            return
        }
        p.gold -= s.price
        p.ownedSkins.add(id)
        p.equippedSkin = id
        onSaveSilent()
        onSfx("coin")
        renderPortMenu(PortSubScreen.STYLES, "🎨 ¡Estilo \"${s.name}\" comprado y equipado!", Color(0xFF2ECC71))
    }

    fun equipShipSkin(id: String) {
        val s = GameConstants.SHIP_SKINS.find { it.id == id } ?: return
        val p = getPlayer()
        if (id !in p.ownedSkins) return
        p.equippedSkin = id
        onSaveSilent()
        onSfx("coin")
        val dmgNote = if (id == "original" && p.hp < p.maxHp * 0.5f) " (repara el casco para lucirlo)" else ""
        renderPortMenu(PortSubScreen.STYLES, "⚓ Estilo \"${s.name}\" equipado.$dmgNote", Color(0xFF2ECC71))
    }
}
