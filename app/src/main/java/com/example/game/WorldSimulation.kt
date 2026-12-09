package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class WorldSimulation(
    private val onShowMsg: (String, Color) -> Unit,
    private val onSfx: (String) -> Unit,
    private val onVibrate: (Long) -> Unit,
    private val onPlayMusic: (String?) -> Unit,
    private val onPlayDayNightMusic: () -> Unit,
    private val onSaveSilent: () -> Unit,
    private val onStateChanged: (GameState) -> Unit,
    private val onBattleResult: (BattleResultInfo) -> Unit
) {
    val player = PlayerState()
    var gameState: GameState = GameState.MENU
    var gameTime: Double = 0.0
    var dayClock: Int = 0
    var wasNight: Boolean = false
    var paused: Boolean = false

    var hunterCD: Long = 0L
    var ghostCD: Long = 0L
    var krakenCD: Long = 0L
    var resolving: Boolean = false
    var lastBattleType: String? = null
    var lostGold: Int = 0

    var krakenDefeated: Boolean = false
    var krakenWins: Int = 0
    var krakenActive: Boolean = false
    var krakenEventActive: Boolean = false
    var krakenOverlapRolled: Boolean = false
    var circleTurn: Float = 0f
    var circleStartX: Float = 0f
    var circleStartY: Float = 0f
    var prevPAngle: Float = 0f
    var circleInit: Boolean = false
    var krakenGrabbed: Boolean = false
    var krakenGrabTaps: Int = 0
    var krakenGrabTimer: Int = 0
    var krakenGrabNeed: Int = 12

    var ultratumba: Boolean = false
    var ultratumbaTimer: Int = 0

    var storm: StormState? = null
    var stormTimer: Int = 9000 + Random.nextInt(6000)

    var repairKitCD: Int = 0
    var skirmishCD: Int = 12000

    val enemies = mutableListOf<EnemyShip>()
    val rocks = mutableListOf<Rock>()
    val islands = mutableListOf<Island>()
    val projectiles = mutableListOf<Projectile>()
    val wakeParticles = mutableListOf<WakeParticle>()
    val explosions = mutableListOf<ExplosionParticle>()
    val wrecks = mutableListOf<Wreck>()
    val roamingSinkingShips = mutableListOf<SinkingShip>()
    val treasureSites = mutableListOf<TreasureSite>()
    val seagulls = mutableListOf<Seagull>()
    val waves = List(60) {
        WaveDot(Random.nextFloat() * 1920f, Random.nextFloat() * 1080f, Random.nextFloat() * 100f)
    }

    var battleEnemy: EnemyShip? = null
    var sinkingEnemy: SinkingShip? = null
    var currentPort: PortDef? = null
    var destination: Destination? = null
    var rumorMark: RumorMark? = null
    val visitedPorts = mutableListOf<String>()
    var bounty: BountyState? = null

    var keyLeft: Boolean = false
    var keyRight: Boolean = false
    var currentAction: ContextAction? = null

    // Callback hooks wired by ViewModel
    var getActiveMission: () -> Mission? = { null }
    var setActiveMission: (Mission?) -> Unit = {}
    var onReturnToPort: (PortDef, Boolean) -> Unit = { _, _ -> }

    init {
        repeat(14) {
            val g = Seagull()
            spawnGull(g)
            seagulls.add(g)
        }
    }

    fun darkness(): Float {
        val total = GameConstants.DAY_FRAMES + GameConstants.NIGHT_FRAMES
        val p = ((dayClock % total) + total) % total
        val tw = min(1200, min(GameConstants.DAY_FRAMES / 4, GameConstants.NIGHT_FRAMES / 4)).toFloat()
        val half = tw / 2f
        if (p >= GameConstants.DAY_FRAMES - half && p < GameConstants.DAY_FRAMES + half) {
            val u = (p - (GameConstants.DAY_FRAMES - half)) / tw
            return (0.5f - 0.5f * cos(PI * u).toFloat())
        }
        if (p >= total - half || p < half) {
            val u = ((p + half) % total) / tw
            return (0.5f + 0.5f * cos(PI * u).toFloat())
        }
        return if (p < GameConstants.DAY_FRAMES) 0f else 1f
    }

    fun isNight(): Boolean = darkness() > 0.6f

    fun getStormZone(x: Float, y: Float): String? {
        val s = storm ?: return null
        val d = MathUtils.dist(x, y, s.x, s.y)
        if (d < s.eyeR) return "eye"
        if (d < s.strongR) return "strong"
        return "far"
    }

    fun isPlayerStopped(): Boolean =
        !player.isSailing && abs(player.speed) < 0.05f && hypot(player.bounceX, player.bounceY) < 0.05f

    fun openSeaFighters(): List<EnemyShip> =
        enemies.filter { it.ai == "approach" || (it.ai == "skirmish" && it.threeWay) || (it.chase && it.ai == "flee" && it.fleeFrom == null) }

    fun inOpenSeaFight(): Boolean = gameState == GameState.ROAMING && openSeaFighters().isNotEmpty()

    private fun canJoinFight(e: EnemyShip): Boolean = openSeaFighters().count { it !== e } < 2

    private fun battleTrackFor(type: String): String = when (type) {
        "big" -> "battleBig"
        "med" -> "battleMed"
        else -> "battleSmall"
    }

    fun updateCombatMusic() {
        if (gameState != GameState.ROAMING) return
        if (enemies.any { it.type == "ghost" }) { onPlayMusic("ghost"); return }
        if (enemies.any { it.type == "hunter" }) { onPlayMusic("hunter"); return }
        val f = openSeaFighters()
        val want = when {
            f.size >= 2 -> "battleBig"
            f.size == 1 -> battleTrackFor(f[0].type)
            else -> null
        }
        if (want != null) onPlayMusic(want) else onPlayDayNightMusic()
    }

    fun spawnExplosion(x: Float, y: Float, color: Color) {
        repeat(20) {
            explosions.add(
                ExplosionParticle(
                    x = x,
                    y = y,
                    vx = (Random.nextFloat() - 0.5f) * 8f,
                    vy = (Random.nextFloat() - 0.5f) * 8f,
                    size = (Random.nextInt(8) + 4).toFloat(),
                    life = 1.5f,
                    color = color
                )
            )
        }
    }

    private fun spawnGull(g: Seagull) {
        val a = Random.nextFloat() * (2f * PI.toFloat())
        val d = 400f + Random.nextFloat() * 1200f
        g.x = player.gX + sin(a) * d
        g.y = player.gY + cos(a) * d
        g.angle = Random.nextFloat() * (2f * PI.toFloat())
        g.cruise = 1.1f + Random.nextFloat() * 0.8f
        g.size = 18f + Random.nextFloat() * 8f
        g.state = "wander"
        g.timer = gullTimer("wander")
        g.offA = Random.nextFloat() * (2f * PI.toFloat())
        g.offD = 140f + Random.nextFloat() * 120f
        g.circR = 170f + Random.nextFloat() * 90f
        g.circDir = if (Random.nextBoolean()) 1 else -1
    }

    private fun gullState(g: Seagull): String {
        val roll = Random.nextFloat()
        val stopped = player.speed < 1f || gameState == GameState.PORT
        val near = MathUtils.dist(g.x, g.y, player.gX, player.gY) < 700f
        return when {
            roll < 0.34f -> "wander"
            roll < 0.58f -> "flock"
            roll < 0.78f -> "follow"
            roll < 0.90f && stopped && near -> "circle"
            roll < 0.90f -> "wander"
            else -> "flee"
        }
    }

    private fun gullTimer(s: String): Float = when (s) {
        "wander" -> (4f + Random.nextFloat() * 5f) * 60f
        "flock" -> (5f + Random.nextFloat() * 5f) * 60f
        "follow" -> (6f + Random.nextFloat() * 4f) * 60f
        "circle" -> (8f + Random.nextFloat() * 6f) * 60f
        else -> (2f + Random.nextFloat() * 2f) * 60f
    }

    fun getPlayerSpriteKey(): String {
        if (player.equippedSkin == "original" && player.hp < player.maxHp * 0.5f) {
            return "shipDamaged"
        }
        val skin = GameConstants.SHIP_SKINS.find { it.id == player.equippedSkin } ?: return "player"
        if (skin.id == "kraken") return "skin_kraken_sheet"
        if (skin.id == "abismo") {
            val f = ((gameTime / 0.6).toInt()) % 8
            return "skin_abismo_f$f"
        }
        return skin.spriteKey
    }

    private fun pushOut(x: Float, y: Float, minD: Float, keepD: Float, spd: Float): Boolean {
        if (MathUtils.dist(player.gX, player.gY, x, y) >= minD) return false
        val a = atan2(player.gY - y, player.gX - x)
        player.gX = x + cos(a) * keepD
        player.gY = y + sin(a) * keepD
        player.speed = spd
        return true
    }

    private fun collideObstacles(o: EnemyShip) {
        fun hit(x: Float, y: Float, r: Float) {
            val minR = r + max(0f, o.size - 18f)
            val d = MathUtils.dist(o.x, o.y, x, y)
            if (d >= minR) return
            val a = if (d > 0.001f) atan2(o.y - y, o.x - x) else Random.nextFloat() * (2f * PI.toFloat())
            o.x = x + cos(a) * minR
            o.y = y + sin(a) * minR
            val tangent = if (abs(MathUtils.normAngle(a - o.angle)) < abs(MathUtils.normAngle(a + PI.toFloat() - o.angle))) a else a + PI.toFloat()
            o.angle = tangent
            o.wanderA = tangent
        }
        islands.forEach { hit(it.x, it.y, it.radius - 15f) }
        treasureSites.forEach { hit(it.x, it.y, it.radius - 15f) }
        GameConstants.PORTS.forEach { hit(it.x, it.y, it.radius + 10f) }
        rocks.forEach { hit(it.x, it.y, it.size - 12f) }
    }

    fun startBounty() {
        if (Random.nextDouble() < 0.25) {
            bounty = BountyState(20000, "hunter")
            val existing = enemies.find { it.type == "hunter" }
            if (existing == null) {
                val a = Random.nextFloat() * (2f * PI.toFloat())
                enemies.add(
                    EnemyShip(
                        x = player.gX + cos(a) * 2400f,
                        y = player.gY + sin(a) * 2400f,
                        angle = Random.nextFloat() * (2f * PI.toFloat()),
                        hp = 500f, maxHp = 500f, size = 25f, type = "hunter",
                        reload = 50f, canFlee = false, speed = 2.0f, bounty = true
                    )
                )
            } else {
                existing.bounty = true
            }
            onShowMsg("⚠️ ¡EL CAZADOR TE BUSCA! Robaste... y él lo sabe.", Color(0xFFC0392B))
            onPlayMusic("hunter")
            onSfx("cannon")
        } else {
            bounty = BountyState(20000, "big")
            val n = if (Random.nextBoolean()) 1 else 2
            repeat(n) {
                val a = Random.nextFloat() * (2f * PI.toFloat())
                val d = 1500f + Random.nextFloat() * 500f
                enemies.add(
                    EnemyShip(
                        x = player.gX + cos(a) * d,
                        y = player.gY + sin(a) * d,
                        angle = Random.nextFloat() * (2f * PI.toFloat()),
                        hp = 150f, maxHp = 150f, size = 30f, type = "big",
                        reload = 60f, canFlee = false, speed = 1.0f,
                        ai = "approach", aiTimer = 3600f, bounty = true
                    )
                )
            }
            onShowMsg(
                "⚠️ ¡Te buscan! ${if (n == 1) "Un barco grande" else "Dos barcos grandes"} te cazan como represalia.",
                Color(0xFFC0392B)
            )
            onSfx("cannon")
        }
    }

    fun spawnHuntTarget(m: Mission) {
        val a = Random.nextFloat() * (2f * PI.toFloat())
        val d = if (m.dist > 0) m.dist.toFloat() else (1500f + Random.nextFloat() * 500f)
        val hp = if (m.ship == "big") 150f else 100f
        val size = if (m.ship == "big") 30f else 25f
        val spd = if (m.ship == "big") 1.0f else 1.2f
        enemies.add(
            EnemyShip(
                x = player.gX + cos(a) * d,
                y = player.gY + sin(a) * d,
                angle = Random.nextFloat() * (2f * PI.toFloat()),
                hp = hp, maxHp = hp, size = size, type = m.ship,
                reload = 60f, canFlee = m.ship != "big", speed = spd,
                ai = "sail", aiTimer = 360f, huntTarget = true, targetId = m.targetId
            )
        )
    }

    fun huntTargetEnemy(): EnemyShip? {
        val m = getActiveMission() ?: return null
        if (m.kind != "caza" || m.sunk) return null
        return enemies.find { it.targetId == m.targetId }
    }

    private fun onShipSunk(e: EnemyShip) {
        val m = getActiveMission()
        if (m != null && m.kind == "caza" && e.targetId == m.targetId) {
            m.sunk = true
            val op = GameConstants.PORTS.find { it.name == m.originPort }
            destination = op?.let { Destination(it.x, it.y) }
            onShowMsg("⚔️ ¡Hundiste a \"${m.name}\"! Vuelve a ${m.originPort} para cobrar", Color(0xFF2ECC71))
        }
    }

    fun fire(offsetAngle: Float) {
        if ((gameState != GameState.BATTLE && !inOpenSeaFight()) || player.reloadTimer > 0 || resolving) return
        val a = player.angle + offsetAngle
        projectiles.add(
            Projectile(
                x = player.gX,
                y = player.gY,
                vx = sin(a) * 7f,
                vy = -cos(a) * 7f,
                life = 50,
                hostile = false
            )
        )
        player.reloadTimer = 60
        onSfx("cannon")
    }

    fun useRepairKit() {
        if (player.repairKits <= 0 || player.hp >= player.maxHp || repairKitCD > 0) return
        player.repairKits--
        repairKitCD = 900
        player.hp = min(player.maxHp, player.hp + 35f)
        onSfx("coin")
        onShowMsg("🧰 ¡Kit usado! +35 HP", Color(0xFF2ECC71))
        onSaveSilent()
    }

    private fun canDetectPlayer(e: EnemyShip): Boolean {
        val dToP = MathUtils.dist(e.x, e.y, player.gX, player.gY)
        if (dToP < 240f) return true
        if (dToP > 850f) return false
        val toP = atan2(player.gX - e.x, -(player.gY - e.y))
        val diff = MathUtils.normAngle(toP - e.angle)
        return abs(diff) <= PI.toFloat() / 3f
    }

    private fun pickShipAI(e: EnemyShip): String {
        val hpF = player.hp / player.maxHp
        val roll = Random.nextFloat()
        if (e.bounty) return "approach"
        if (e.type == "normal") {
            if (hpF <= 0.25f) return "approach"
            return if (roll < 0.75f) "flee" else "avoid"
        }
        if (e.type == "med") {
            if (hpF <= 0.5f) return "approach"
            return if (roll < 0.5f) "avoid" else "sail"
        }
        if (hpF <= 0.5f) return "approach"
        return if (roll < 0.25f) "approach" else "sail"
    }

    fun step() {
        if (paused) return
        if (gameState != GameState.MENU && gameState != GameState.LOADING && gameState != GameState.BATTLE && !ultratumba) {
            dayClock++
        }
        if (ultratumba && gameState != GameState.MENU && gameState != GameState.LOADING && gameState != GameState.BATTLE) {
            if (--ultratumbaTimer <= 0) {
                ultratumba = false
                dayClock = GameConstants.DAY_FRAMES + GameConstants.NIGHT_FRAMES - 600
                onShowMsg("🌅 La noche de ultratumba termina...", Color(0xFF2ECC71))
                onPlayDayNightMusic()
            }
        }
        gameTime += 0.05
        if (repairKitCD > 0) repairKitCD--

        updateProceduralSpawns()
        updateStorm()
        updateBounty()
        updateMissionDeadline()
        updateSeagulls()

        if (player.reloadTimer > 0) player.reloadTimer--

        if (gameState == GameState.ROAMING) {
            val n = isNight()
            if (n != wasNight) {
                wasNight = n
                onShowMsg(if (n) "🌙 CAE LA NOCHE" else "☀️ AMANECE", if (n) Color(0xFF9B9BFF) else Color(0xFFF1C40F))
                onPlayDayNightMusic()
                if (n && !ultratumba && Random.nextDouble() < GameConstants.ULTRATUMBA_P) {
                    ultratumba = true
                    ultratumbaTimer = GameConstants.ULTRATUMBA_FRAMES
                    onShowMsg("🌫️ ¡NOCHE DE ULTRATUMBA!", Color(0xFF2ECC71))
                    onSfx("ghost")
                }
                if (!n) {
                    val idx = enemies.indexOfFirst { it.type == "ghost" }
                    if (idx >= 0) {
                        enemies.removeAt(idx)
                        onShowMsg("👻 El Fantasma se desvanece con el amanecer", Color(0xFF2ECC71))
                        updateCombatMusic()
                    }
                }
            }
            if (player.isSailing && ++player.rumConsumptionTimer > 1800) {
                if (player.rum > 0) {
                    player.rum--
                    if (player.rum == 0) {
                        onShowMsg("🍾 ¡Te quedaste sin ron! Vas a medio gas", Color(0xFFE67E22))
                    }
                }
                player.rumConsumptionTimer = 0
            }
        }

        if (gameState == GameState.ROAMING || gameState == GameState.BATTLE) {
            var spd = player.maxSpeed() * max(0.4f, player.hp / player.maxHp)
            if (player.rum <= 0) spd *= 0.5f
            val pZone = if (gameState == GameState.ROAMING) getStormZone(player.gX, player.gY) else null
            if (pZone == "eye") {
                spd *= 0.55f
                if (player.speed > 0.1f) {
                    player.angle += (sin(gameTime * 1.1) * 0.017 + cos(gameTime * 0.43) * 0.011).toFloat()
                }
            } else if (pZone == "strong") {
                spd *= 0.75f
                val s = storm
                if (player.speed > 0.1f && s != null) {
                    player.angle += (sin(gameTime * 0.7) * 0.008 + (s.vx - s.vy) * 0.004).toFloat()
                }
            }
            if (player.isSailing && player.speed < spd) {
                player.speed += player.accel
            } else if (player.isSailing && player.speed > spd) {
                player.speed = max(spd, player.speed - 0.04f)
            } else if (!player.isSailing) {
                if (player.speed > 0f) player.speed = max(0f, player.speed - 0.05f)
                else if (player.speed < 0f) player.speed = min(0f, player.speed + 0.05f)
            }
            val turnRate = when (pZone) {
                "eye" -> 0.024f
                "strong" -> 0.029f
                else -> 0.035f
            }
            if (keyLeft) player.angle -= turnRate
            if (keyRight) player.angle += turnRate
            player.gX += sin(player.angle) * player.speed + player.bounceX
            player.gY -= cos(player.angle) * player.speed - player.bounceY
            if (player.bounceX != 0f || player.bounceY != 0f) {
                player.bounceX *= 0.82f
                player.bounceY *= 0.82f
                if (hypot(player.bounceX, player.bounceY) < 0.05f) {
                    player.bounceX = 0f
                    player.bounceY = 0f
                }
            }
            if (player.speed > 0.3f) {
                wakeParticles.add(
                    WakeParticle(
                        x = player.gX - sin(player.angle) * 30f,
                        y = player.gY + cos(player.angle) * 30f,
                        life = 1f,
                        size = Random.nextFloat() * 3f + 3f
                    )
                )
            }
        }

        wakeParticles.forEach { it.life -= 0.02f }
        wakeParticles.removeAll { it.life <= 0f }

        explosions.forEach {
            it.x += it.vx
            it.y += it.vy
            it.life -= 0.02f
        }
        explosions.removeAll { it.life <= 0f }

        sinkingEnemy?.let { s ->
            s.alpha = max(0f, s.alpha - 0.006f)
            s.scale = max(0.3f, s.scale - 0.004f)
            s.angle += 0.012f
        }

        for (i in roamingSinkingShips.indices.reversed()) {
            val s = roamingSinkingShips[i]
            s.alpha = max(0f, s.alpha - 0.006f)
            s.scale = max(0.3f, s.scale - 0.004f)
            s.angle += 0.012f
            if (s.alpha <= 0f) {
                if (s.becomesWreck) {
                    wrecks.add(Wreck(s.x, s.y, s.angle, state = "emerging", type = s.type, born = gameTime, alpha = 0f, scale = 0.3f))
                }
                roamingSinkingShips.removeAt(i)
            }
        }

        wrecks.forEach { w ->
            if (w.state == "emerging") {
                w.alpha = min(1f, w.alpha + 0.006f)
                w.scale = min(1f, w.scale + 0.004f)
                w.angle -= 0.012f
                if (w.alpha >= 1f && w.scale >= 1f) {
                    w.alpha = 1f
                    w.scale = 1f
                    w.state = "uninspected"
                    w.born = gameTime
                }
            } else if (w.state == "sinking") {
                w.alpha = max(0f, w.alpha - 0.006f)
                w.scale = max(0.3f, w.scale - 0.004f)
                w.angle += 0.012f
            }
        }
        wrecks.removeAll { it.state == "sinking" && it.alpha <= 0f }

        if (gameState == GameState.ROAMING) {
            stepRoaming()
        } else if (gameState == GameState.BATTLE && battleEnemy != null) {
            stepBattle()
        }

        stepProjectiles()

        if (gameState == GameState.ROAMING) {
            updateCombatMusic()
        }
    }

    private fun updateMissionDeadline() {
        val m = getActiveMission() ?: return
        val dl = m.deadline ?: return
        if ((m.kind == "cargamento" || m.kind == "botin") && gameState != GameState.MENU && gameState != GameState.LOADING && gameState != GameState.BATTLE) {
            val next = dl - 1
            m.deadline = next
            if (!m.warned1Day && next <= (GameConstants.DAY_FRAMES + GameConstants.NIGHT_FRAMES)) {
                m.warned1Day = true
                onShowMsg("⏳ ¡Te queda 1 día para entregar la mercancía o te cazarán!", Color(0xFFE67E22))
            }
            if (next <= 0) {
                val item = m.itemName.ifEmpty { "la mercancía" }
                setActiveMission(null)
                destination = null
                treasureSites.removeAll { it.missionLoot }
                onShowMsg("⚠️ ¡Pasaron 3 días sin entregar $item! Comienza la cacería.", Color(0xFFC0392B))
                startBounty()
            }
        }
        if (gameState == GameState.ROAMING && m.kind == "caza" && !m.sunk) {
            val t = huntTargetEnemy()
            if (t != null) {
                destination = Destination(t.x, t.y, hunt = true)
            } else {
                spawnHuntTarget(m)
            }
        }
    }

    private fun updateStorm() {
        if (gameState != GameState.ROAMING) return
        val s = storm
        if (s == null) {
            if (--stormTimer <= 0) {
                stormTimer = 9000 + Random.nextInt(6000)
                if (Random.nextDouble() < 0.5) {
                    val a = Random.nextFloat() * (2f * PI.toFloat())
                    val d = 5000f + Random.nextFloat() * 9000f
                    val angMove = a + PI.toFloat() + (Random.nextFloat() - 0.5f) * 0.9f
                    val spdMove = 0.7f + Random.nextFloat() * 0.5f
                    val created = StormState(
                        x = player.gX + cos(a) * d,
                        y = player.gY + sin(a) * d,
                        vx = cos(angMove) * spdMove,
                        vy = sin(angMove) * spdMove,
                        life = 4800 + Random.nextInt(3600)
                    )
                    created.zone = getStormZone(player.gX, player.gY)
                    storm = created
                    onShowMsg("⛈️ Empieza a llover... se forma una tormenta en el horizonte.", Color(0xFF95A5A6))
                }
            }
            return
        }
        s.x += s.vx
        s.y += s.vy
        s.life--
        val z = getStormZone(player.gX, player.gY)
        if (z != s.zone) {
            s.zone = z
            when (z) {
                "eye" -> onShowMsg("🌪️ ¡Entraste al ojo de la tormenta!", Color(0xFFC0392B))
                "strong" -> onShowMsg("⛈️ Entraste en la tormenta fuerte.", Color(0xFFE67E22))
                else -> onShowMsg("🌧️ Te alejaste de la tormenta fuerte; solo llueve.", Color(0xFF95A5A6))
            }
        }
        if (z == "eye") {
            player.gX += s.vx * 3.2f
            player.gY += s.vy * 3.2f
            if (++s.dmgT >= 90) {
                s.dmgT = 0
                player.hp = max(1f, player.hp - 2f)
                onVibrate(80)
                onShowMsg("⛈️ ¡El ojo de la tormenta golpea tu casco!", Color(0xFFE74C3C))
            }
        } else if (z == "strong") {
            player.gX += s.vx * 1.6f
            player.gY += s.vy * 1.6f
            if (++s.dmgT >= 240) {
                s.dmgT = 0
                player.hp = max(1f, player.hp - 1f)
                onShowMsg("⛈️ La tormenta daña levemente tu barco.", Color(0xFFE67E22))
            }
        } else {
            s.dmgT = 0
        }
        if (s.life <= 0) {
            storm = null
            onShowMsg("☀️ Dejó de llover, la tormenta se disipó.", Color(0xFF95A5A6))
        }
    }

    private fun updateBounty() {
        val b = bounty ?: return
        if (gameState != GameState.ROAMING) return
        b.timer--
        if (b.timer <= 0) {
            val hadHunter = enemies.any { it.bounty && it.type == "hunter" }
            enemies.removeAll { it.bounty }
            if (hadHunter) {
                hunterCD = GameConstants.COOLDOWN_MS
                updateCombatMusic()
            }
            bounty = null
            onShowMsg("🏴‍☠️ La cacería terminó, ya no te buscan.", Color(0xFF2ECC71))
        }
    }

    private fun updateSeagulls() {
        for (g in seagulls) {
            if (--g.timer <= 0f) {
                g.state = gullState(g)
                g.timer = gullTimer(g.state)
            }
            var speed = g.cruise
            when (g.state) {
                "wander" -> g.angle += (Random.nextFloat() - 0.5f) * 0.06f
                "flock" -> {
                    var vs = 0f
                    var vc = 0f
                    var cx = 0f
                    var cy = 0f
                    var n = 0
                    for (o in seagulls) {
                        if (o.state != "flock") continue
                        n++
                        cx += o.x; cy += o.y
                        vs += sin(o.angle); vc += -cos(o.angle)
                    }
                    if (n > 1) {
                        cx /= n; cy /= n
                        val want = if (MathUtils.dist(g.x, g.y, cx, cy) > 200f) {
                            atan2(cx - g.x, -(cy - g.y))
                        } else {
                            atan2(vs / n, -vc / n)
                        }
                        g.angle = MathUtils.turnToward(g.angle, want, 0.05f)
                    } else {
                        g.angle += (Random.nextFloat() - 0.5f) * 0.06f
                    }
                }
                "follow" -> {
                    val tx = player.gX + sin(g.offA) * g.offD
                    val ty = player.gY - cos(g.offA) * g.offD
                    g.angle = MathUtils.turnToward(g.angle, atan2(tx - g.x, -(ty - g.y)), 0.06f)
                    speed = if (MathUtils.dist(g.x, g.y, tx, ty) > 300f) 4.0f else min(3.2f, max(g.cruise + 0.4f, player.speed * 0.9f))
                }
                "circle" -> {
                    if (player.speed > 1.5f && gameState != GameState.PORT) {
                        g.state = "wander"
                        g.timer = gullTimer("wander")
                    } else {
                        val dx = g.x - player.gX
                        val dy = g.y - player.gY
                        val d = max(1f, hypot(dx, dy))
                        val ux = dx / d
                        val uy = dy / d
                        val tx = -uy * g.circDir
                        val ty = ux * g.circDir
                        val corr = 0.03f * (g.circR - d)
                        g.angle = MathUtils.turnToward(g.angle, atan2(tx + ux * corr, -(ty + uy * corr)), 0.08f)
                        speed = if (d > g.circR + 150f) 3.5f else g.cruise + 0.5f
                    }
                }
                "flee" -> {
                    g.angle = MathUtils.turnToward(g.angle, atan2(g.x - player.gX, -(g.y - player.gY)), 0.08f)
                    speed = 3.5f
                }
            }
            if (player.speed > 1.5f && MathUtils.dist(g.x, g.y, player.gX, player.gY) < 150f && g.state != "flee" && Random.nextFloat() < 0.05f) {
                g.state = "flee"
                g.timer = gullTimer("flee")
            }
            g.x += sin(g.angle) * speed
            g.y -= cos(g.angle) * speed
            if (MathUtils.dist(g.x, g.y, player.gX, player.gY) > 2600f) spawnGull(g)
        }
    }

    private fun updateProceduralSpawns() {
        if (gameState != GameState.ROAMING) return
        if (hunterCD > 0) hunterCD -= GameConstants.STEP_MS
        if (ghostCD > 0) ghostCD -= GameConstants.STEP_MS
        if (krakenCD > 0) krakenCD -= GameConstants.STEP_MS

        fun hasType(t: String) = enemies.any { it.type == t }
        fun ang() = Random.nextFloat() * (2f * PI.toFloat())
        val gold = player.gold

        trackCircles()

        if (!krakenActive && krakenCD <= 0 && !hasType("kraken")) {
            val overlap = when {
                ultratumba && storm != null -> "ultra"
                storm != null && isNight() -> "night"
                else -> null
            }
            if (overlap == null) {
                krakenOverlapRolled = false
            } else if (!krakenOverlapRolled) {
                krakenOverlapRolled = true
                if (Random.nextDouble() < (if (overlap == "ultra") 0.20 else 0.05)) {
                    summonKraken()
                }
            }
        }

        if (gold >= GameConstants.HUNTER_GOLD && hunterCD <= 0 && !hasType("hunter")) {
            val p = GameConstants.HUNTER_BASE_P + GameConstants.HUNTER_STEP_P * ((gold - GameConstants.HUNTER_GOLD) / 1000)
            if (Random.nextDouble() < p) {
                val a = ang()
                enemies.add(
                    EnemyShip(
                        x = player.gX + cos(a) * 2400f,
                        y = player.gY + sin(a) * 2400f,
                        angle = ang(), hp = 500f, maxHp = 500f, size = 25f,
                        type = "hunter", reload = 50f, canFlee = false, speed = 2.0f
                    )
                )
                onShowMsg("⚠️ ¡EL CAZADOR TE HA ENCONTRADO!", Color(0xFFC0392B))
                onPlayMusic("hunter")
                onSfx("cannon")
            }
        }

        if (isNight() && ghostCD <= 0 && !hasType("ghost") && Random.nextDouble() < GameConstants.GHOST_P * (if (ultratumba) GameConstants.GHOST_BOOST else 1.0)) {
            val a = ang()
            val gHp = if (ultratumba) 1150f else 1000f
            enemies.add(
                EnemyShip(
                    x = player.gX + cos(a) * 2200f,
                    y = player.gY + sin(a) * 2200f,
                    angle = ang(), hp = gHp, maxHp = gHp, size = 35f,
                    type = "ghost", reload = 60f, canFlee = false, noEscape = true,
                    speed = 2.2f, buffed = ultratumba
                )
            )
            onShowMsg(
                if (ultratumba) "👻 ¡EL FANTASMA DE ULTRATUMBA!" else "¡SENTIRÁS EL FRÍO!",
                Color(0xFF2ECC71)
            )
            onPlayMusic("ghost")
            onSfx("ghost")
        }

        if (enemies.size < 8) {
            val a = ang()
            val r = Random.nextFloat()
            val (type, size, hp, canFlee, spd) = when {
                r < 0.2f -> listOf("big", 30f, 150f, false, 1.0f)
                r < 0.5f -> listOf("med", 25f, 100f, true, 1.2f)
                else -> listOf("normal", 20f, 50f, true, 0.8f)
            }
            enemies.add(
                EnemyShip(
                    x = player.gX + cos(a) * 2400f,
                    y = player.gY + sin(a) * 2400f,
                    angle = ang(),
                    hp = hp as Float,
                    maxHp = hp,
                    size = size as Float,
                    type = type as String,
                    reload = 60f,
                    canFlee = canFlee as Boolean,
                    speed = spd as Float,
                    ai = "sail",
                    aiTimer = 200f + Random.nextFloat() * 300f,
                    wanderA = ang()
                )
            )
        }

        if (--skirmishCD <= 0) {
            skirmishCD = 12000 + Random.nextInt(12000)
            if (enemies.none { it.ai == "skirmish" }) {
                val fighters = enemies.filter { (it.type == "normal" || it.type == "med" || it.type == "big") && it.ai != "skirmish" && it.ai != "approach" && !it.huntTarget && !it.bounty }
                fun w(e: EnemyShip) = when (e.type) { "big" -> 180f; "med" -> 90f; else -> 0f }
                var best: Pair<EnemyShip, EnemyShip>? = null
                var bestD = 750f
                for (i in fighters.indices) {
                    for (j in i + 1 until fighters.size) {
                        val d = MathUtils.dist(fighters[i].x, fighters[i].y, fighters[j].x, fighters[j].y) - w(fighters[i]) - w(fighters[j])
                        if (d < bestD) {
                            bestD = d
                            best = fighters[i] to fighters[j]
                        }
                    }
                }
                best?.let { startSkirmish(it.first, it.second) }
            }
        }
        tryCloseSkirmish()

        if (rocks.size < 12) {
            val a = ang()
            rocks.add(Rock(player.gX + cos(a) * 2200f, player.gY + sin(a) * 2200f, 50f))
        }
        if (islands.size < 4) {
            val a = ang()
            islands.add(Island(player.gX + cos(a) * 3200f, player.gY + sin(a) * 3200f, 80f + Random.nextFloat() * 40f))
        }
        if (treasureSites.count { it.active && !it.missionLoot } < player.mapCount) {
            val a = ang()
            val d = 4000f + Random.nextFloat() * 3000f
            treasureSites.add(TreasureSite(player.gX + cos(a) * d, player.gY + sin(a) * d, active = true, radius = 100f))
        }

        val hunter = enemies.find { it.type == "hunter" }
        if (hunter != null && !hunter.bounty && MathUtils.dist(player.gX, player.gY, hunter.x, hunter.y) > GameConstants.RADAR_RANGE) {
            hunterCD = GameConstants.COOLDOWN_MS
            onShowMsg("El Cazador te perdió de vista", Color(0xFF3498DB))
            updateCombatMusic()
        }
        enemies.removeAll { e ->
            !(e.type == "ghost" || e.huntTarget || e.bounty || MathUtils.dist(player.gX, player.gY, e.x, e.y) < (if (e.type == "hunter") GameConstants.RADAR_RANGE else 5000f))
        }
        rocks.removeAll { MathUtils.dist(player.gX, player.gY, it.x, it.y) >= 4000f }
        islands.removeAll { MathUtils.dist(player.gX, player.gY, it.x, it.y) >= 7000f }

        if (wrecks.count { !it.rumor } < 3 && Random.nextDouble() < 0.001) {
            val anchors = islands.map { Triple(it.x, it.y, it.radius) } + treasureSites.map { Triple(it.x, it.y, it.radius) }
            if (anchors.isNotEmpty()) {
                val (ax, ay, ar) = anchors.random()
                val a = ang()
                wrecks.add(Wreck(ax + cos(a) * (ar + 40f), ay + sin(a) * (ar + 40f), ang(), "uninspected", born = gameTime))
            }
        }
        if (wrecks.count { !it.rumor } < 3 && rocks.isNotEmpty() && Random.nextDouble() < 0.0005) {
            val r = rocks.random()
            val a = ang()
            wrecks.add(Wreck(r.x + cos(a) * 100f, r.y + sin(a) * 100f, ang(), "uninspected", born = gameTime))
        }

        wrecks.forEach { w ->
            if (w.rumor) return@forEach
            if (w.state == "emerging" || w.state == "sinking") {
                w.born = gameTime
                return@forEach
            }
            if (gameTime - w.born > 120.0) {
                w.state = "sinking"
                if (MathUtils.dist(player.gX, player.gY, w.x, w.y) < 2000f) {
                    spawnExplosion(w.x, w.y, Color(0xFF5DADE2))
                    onSfx("sink")
                }
            }
        }
        wrecks.removeAll { w ->
            if (w.rumor) w.state == "sinking" && w.alpha <= 0f
            else if (w.state == "sinking") w.alpha <= 0f || MathUtils.dist(player.gX, player.gY, w.x, w.y) >= 7000f
            else MathUtils.dist(player.gX, player.gY, w.x, w.y) >= 7000f
        }
        treasureSites.removeAll { !it.active && MathUtils.dist(player.gX, player.gY, it.x, it.y) >= 7000f }
    }

    private fun startSkirmish(a: EnemyShip, b: EnemyShip) {
        a.ai = "skirmish"; a.foe = b; a.skDir = 1; a.reload = 90f + Random.nextFloat() * 60f; a.reloadP = 120f
        b.ai = "skirmish"; b.foe = a; b.skDir = -1; b.reload = 90f + Random.nextFloat() * 60f; b.reloadP = 120f
        if (MathUtils.dist(a.x, a.y, player.gX, player.gY) < 2000f) {
            onShowMsg("⚔️ ¡Batalla entre barcos a lo lejos!", Color(0xFFE67E22))
        }
    }

    private fun tryCloseSkirmish() {
        if (skirmishCD > 4000 || enemies.any { it.ai == "skirmish" }) return
        val fighters = enemies.filter { (it.type == "normal" || it.type == "med" || it.type == "big") && it.ai != "skirmish" && it.ai != "approach" && !it.huntTarget && !it.bounty }
        for (i in fighters.indices) {
            for (j in i + 1 until fighters.size) {
                if (MathUtils.dist(fighters[i].x, fighters[i].y, fighters[j].x, fighters[j].y) < 220f && Random.nextDouble() < 0.015) {
                    startSkirmish(fighters[i], fighters[j])
                    skirmishCD = 12000 + Random.nextInt(12000)
                    return
                }
            }
        }
    }

    private fun combatFireAtPlayer(e: EnemyShip) {
        if (e.ai != "approach" && !(e.ai == "skirmish" && e.threeWay)) return
        val dToP = MathUtils.dist(e.x, e.y, player.gX, player.gY)
        if (e.reload-- <= 0f && dToP < 400f) {
            val dx = player.gX - e.x
            val dy = player.gY - e.y
            val side = dx * cos(e.angle) + dy * sin(e.angle)
            val fwd = dx * sin(e.angle) - dy * cos(e.angle)
            var shot = false
            fun sh(off: Float, sp: Float) {
                val a = e.angle + off
                projectiles.add(Projectile(e.x, e.y, sin(a) * sp, -cos(a) * sp, 60, hostile = true, damage = 10f))
                shot = true
            }
            if (e.type == "big") {
                if (fwd > 50f) sh(0f, 7f) else if (fwd < -50f) sh(PI.toFloat(), 7f)
            }
            if (side > 50f) sh(1.57f, 6.5f) else if (side < -50f) sh(-1.57f, 6.5f)
            if (shot) {
                e.reload = 60f + Random.nextFloat() * 40f
                if (dToP < 1500f) onSfx("cannon")
            }
        }
    }

    private fun sinkShipRoaming(e: EnemyShip, byPlayer: Boolean) {
        spawnExplosion(e.x, e.y, Color(0xFFE74C3C))
        onSfx("sink")
        val becomesWreck = Random.nextDouble() < 0.5
        roamingSinkingShips.add(SinkingShip(e.x, e.y, e.angle, e.size, e.type, 1f, 1f, becomesWreck))
        onShipSunk(e)
        if (byPlayer) {
            val g = when (e.type) { "big" -> 150; "med" -> 100; else -> 50 }
            val rum = when (e.type) { "big" -> Random.nextInt(6) + 5; "med" -> Random.nextInt(5) + 1; else -> Random.nextInt(3) + 1 }
            player.gold += g
            player.rum += rum
            val mp = when (e.type) { "big" -> 0.1; "med" -> 0.05; else -> 0.01 }
            val extra = if (Random.nextDouble() < mp) { player.mapCount++; " ¡MAPA!" } else ""
            onShowMsg("💰 +$g ORO / +$rum RON$extra", Color(0xFFF1C40F))
        } else if (MathUtils.dist(e.x, e.y, player.gX, player.gY) < 2000f) {
            onShowMsg("💥 ¡Un barco se hundió en la batalla!", Color(0xFFE67E22))
        }
        enemies.remove(e)
        enemies.forEach { x ->
            if (x.ai == "skirmish" && x.foe === e) {
                x.foe = null
                if (!x.threeWay) x.ai = "sail"
            }
        }
    }

    private fun stepRoaming() {
        var inRange = false
        currentAction = null
        val stopped = isPlayerStopped()

        for (p in GameConstants.PORTS) {
            val d = MathUtils.dist(player.gX, player.gY, p.x, p.y)
            pushOut(p.x, p.y, p.radius + 10f, p.radius + 11f, -0.3f)
            if (d < p.radius + 40f && stopped) {
                currentAction = ContextAction("⚓ AMARRAR") { enterPort(p) }
                inRange = true
            }
        }
        for (t in treasureSites) {
            pushOut(t.x, t.y, t.radius - 20f, t.radius - 15f, -0.5f)
            if (t.active && MathUtils.dist(player.gX, player.gY, t.x, t.y) < t.radius + 30f && stopped) {
                currentAction = ContextAction("💎 EXCAVAR") { dig(t) }
                inRange = true
            }
        }
        for (w in wrecks) {
            if (w.state == "uninspected" && MathUtils.dist(player.gX, player.gY, w.x, w.y) < 150f && stopped) {
                currentAction = ContextAction("🔍 INSPECCIONAR") { inspectWreck(w) }
                inRange = true
            }
        }
        if (!inRange) currentAction = null

        islands.forEach { pushOut(it.x, it.y, it.radius - 20f, it.radius - 15f, -0.5f) }

        destination?.let { dest ->
            if (!dest.hunt && MathUtils.dist(player.gX, player.gY, dest.x, dest.y) < 260f) {
                destination = null
                onShowMsg("📍 ¡Destino alcanzado!", Color(0xFF2ECC71))
                onSfx("coin")
            }
        }
        rumorMark?.let { rm ->
            if (MathUtils.dist(rm.x, rm.y, player.gX, player.gY) < 300f && wrecks.none { it.state == "uninspected" && MathUtils.dist(player.gX, player.gY, it.x, it.y) < 500f }) {
                rumorMark = null
                onShowMsg("No hay nada aquí... el rumor era falso.", Color(0xFFE74C3C))
            }
        }

        for (r in rocks) {
            if (!pushOut(r.x, r.y, r.size - 15f, r.size, -0.8f)) continue
            player.hp -= 1f
            onVibrate(100)
            onSfx("bump")
            if (player.hp <= 0f && !resolving) {
                resolving = true
                gameState = GameState.SINKING
                onStateChanged(gameState)
                onShowMsg("¡NAUFRAGIO!", Color(0xFFC0392B))
                scheduleDelayedDefeat()
                return
            }
        }

        // Skirmish 3-way
        val sk = enemies.filter { it.ai == "skirmish" }
        if (sk.isNotEmpty()) {
            if (sk.none { it.threeWay } && sk.any { MathUtils.dist(it.x, it.y, player.gX, player.gY) < 250f } && enemies.count { it.ai == "approach" } < 2) {
                sk.forEach { it.threeWay = true; it.reloadP = 90f + Random.nextFloat() * 60f }
                enemies.forEach { x ->
                    if (x.ai == "approach") {
                        x.ai = if (x.type == "big") "sail" else "avoid"
                        x.aiTimer = 360f + Random.nextFloat() * 360f
                    }
                }
                onShowMsg("⚔️ ¡Te metiste en la batalla!", Color(0xFFE67E22))
                onSfx("cannon")
            }
            if (sk.none { it.threeWay && MathUtils.dist(it.x, it.y, player.gX, player.gY) < 800f }) {
                sk.forEach { it.threeWay = false }
            }
        }

        val listCopy = enemies.toList()
        for (e in listCopy) {
            if (e !in enemies) continue
            if (e.ramCD > 0) e.ramCD--
            val eZone = getStormZone(e.x, e.y)
            if (e.type == "hunter" || e.type == "ghost") {
                if (e.type == "ghost") e.speed = max(2.2f, player.maxSpeed() + 0.25f)
                val targetA = atan2(player.gX - e.x, -(player.gY - e.y))
                val diff = MathUtils.normAngle(targetA - e.angle)
                e.angle += diff * 0.05f
                if (eZone == "eye") e.angle += (sin(gameTime * 1.1 + e.size) * 0.015).toFloat()
                else if (eZone == "strong") e.angle += (sin(gameTime * 0.7 + e.size) * 0.008).toFloat()
                val sSpd = when (eZone) { "eye" -> e.speed * 0.55f; "strong" -> e.speed * 0.75f; else -> e.speed }
                val drift = when (eZone) { "eye" -> 2.4f; "strong" -> 1.2f; else -> 0f }
                val s = storm
                e.x += sin(e.angle) * sSpd + (if (drift > 0f && s != null) s.vx * drift else 0f)
                e.y += -cos(e.angle) * sSpd + (if (drift > 0f && s != null) s.vy * drift else 0f)
            } else {
                val dToP = MathUtils.dist(e.x, e.y, player.gX, player.gY)
                val seesPlayer = canDetectPlayer(e)
                if (e.ai != "skirmish" && e.ai != "approach") {
                    if (e.bounty) {
                        e.ai = "approach"
                    } else if (seesPlayer) {
                        if (!e.detectedPlayer || --e.aiTimer <= 0f) {
                            e.detectedPlayer = true
                            e.ai = pickShipAI(e)
                            e.chase = false
                            e.aiTimer = 420f + Random.nextFloat() * 300f
                            if (e.ai == "approach" && !canJoinFight(e)) {
                                e.ai = if (e.type == "big") "sail" else "avoid"
                            }
                        }
                    } else {
                        e.detectedPlayer = false
                        if (dToP > 900f && (e.ai == "avoid" || (e.ai == "flee" && e.fleeFrom == null))) {
                            e.ai = "sail"; e.chase = false
                        }
                    }
                }
                val hunterShip = enemies.find { it.type == "hunter" }
                if (e.type != "big" && hunterShip != null && e.ai != "skirmish" && MathUtils.dist(e.x, e.y, hunterShip.x, hunterShip.y) < 1500f) {
                    e.fleeFrom = hunterShip
                    e.chase = false
                    if (e.ai != "flee") {
                        e.ai = "flee"
                        e.aiTimer = 360f + Random.nextFloat() * 360f
                    }
                } else {
                    e.fleeFrom = null
                }

                if (e.ai == "approach" && !e.bounty && dToP > 900f) {
                    e.ai = "sail"; e.chase = false; e.detectedPlayer = false; e.aiTimer = 420f + Random.nextFloat() * 300f
                }
                if (e.chase && e.ai == "flee" && e.fleeFrom == null && dToP > 900f) {
                    e.chase = false; e.ai = "sail"; e.detectedPlayer = false; e.aiTimer = 420f + Random.nextFloat() * 300f
                }

                val toP = atan2(player.gX - e.x, -(player.gY - e.y))
                val awayP = toP + PI.toFloat()
                var spd = e.speed
                when (e.ai) {
                    "sail" -> {
                        if (Random.nextDouble() < 0.005) e.wanderA = Random.nextFloat() * (2f * PI.toFloat())
                        e.angle = MathUtils.turnToward(e.angle, e.wanderA, 0.02f)
                    }
                    "approach" -> {
                        var eSpd = e.speed * max(0.4f, e.hp / e.maxHp)
                        var targetAngle = toP
                        if (e.type == "normal") {
                            if (e.hp < e.maxHp * 0.45f && (player.hp / player.maxHp) > 0.25f) {
                                e.ai = "flee"; e.chase = true; targetAngle = awayP; eSpd *= 1.5f
                            } else {
                                if (--e.baiTimer <= 0f) {
                                    e.bai = if (e.bai == "flee") (if (dToP < 250f) "fight" else "flee") else (if (dToP > 350f) "flee" else "fight")
                                    e.baiTimer = 240f + Random.nextFloat() * 120f
                                }
                                if (e.bai == "flee") { targetAngle = awayP; eSpd *= 1.25f }
                                else targetAngle = toP + 1.2f + sin(gameTime * 0.3).toFloat() * 0.5f
                            }
                        } else if (e.type == "med") {
                            if (e.hp < e.maxHp * 0.3f) {
                                e.ai = "flee"; e.chase = true; targetAngle = awayP; eSpd *= 1.4f
                            } else if (dToP < 200f) {
                                targetAngle = toP + e.orbitDir * 1.55f
                            }
                        } else {
                            if (dToP < 140f) targetAngle = toP + e.orbitDir * 2.15f
                            else if (dToP < 280f) targetAngle = toP + e.orbitDir * 1.62f
                        }
                        e.angle = MathUtils.turnToward(e.angle, targetAngle, 0.05f)
                        spd = eSpd
                    }
                    "avoid" -> {
                        e.angle = MathUtils.turnToward(e.angle, awayP, 0.03f)
                        spd = e.speed * 1.2f
                    }
                    "flee" -> {
                        val fx = e.fleeFrom?.x ?: player.gX
                        val fy = e.fleeFrom?.y ?: player.gY
                        e.angle = MathUtils.turnToward(e.angle, atan2(e.x - fx, -(e.y - fy)) + sin(gameTime * 0.5).toFloat() * 0.4f, 0.05f)
                        spd = e.speed * 1.6f
                    }
                    "skirmish" -> {
                        val f = e.foe
                        val foeAlive = f != null && f in enemies && MathUtils.dist(e.x, e.y, f.x, f.y) <= 2500f
                        if (!foeAlive && !(e.threeWay && dToP < 900f)) {
                            e.ai = "sail"; e.foe = null; e.threeWay = false
                        } else if (foeAlive && f != null) {
                            val dx = e.x - f.x
                            val dy = e.y - f.y
                            val d = max(1f, hypot(dx, dy))
                            val prefD = if (e.type == "big") 360f else 300f
                            if (d > 450f) {
                                e.angle = MathUtils.turnToward(e.angle, atan2(f.x - e.x, -(f.y - e.y)), 0.08f)
                            } else {
                                val ux = dx / d; val uy = dy / d
                                val tx = -uy * e.skDir; val ty = ux * e.skDir
                                val corr = 0.025f * (prefD - d)
                                e.angle = MathUtils.turnToward(e.angle, atan2(tx + ux * corr, -(ty + uy * corr)), 0.06f)
                            }
                            if (e.reload-- <= 0f && d < 500f) {
                                val tFly = d / 7f
                                val px = f.x + sin(f.angle) * f.speed * tFly
                                val py = f.y - cos(f.angle) * f.speed * tFly
                                val a = atan2(px - e.x, -(py - e.y)) + (Random.nextFloat() - 0.5f) * 0.15f
                                projectiles.add(Projectile(e.x, e.y, sin(a) * 7f, -cos(a) * 7f, 80, hostile = false, npc = true, target = f, damage = 10f))
                                e.reload = 90f + Random.nextFloat() * 60f
                                if (dToP < 1500f) onSfx("cannon")
                            }
                        } else {
                            e.ai = "approach"; e.foe = null; e.threeWay = false
                        }
                    }
                }
                combatFireAtPlayer(e)
                val s = storm
                if (eZone == "eye" && s != null) {
                    spd *= 0.55f
                    e.angle += (sin(gameTime * 1.1 + e.size) * 0.015).toFloat()
                    e.x += s.vx * 2.4f; e.y += s.vy * 2.4f
                } else if (eZone == "strong" && s != null) {
                    spd *= 0.75f
                    e.angle += (sin(gameTime * 0.7 + e.size) * 0.008).toFloat()
                    e.x += s.vx * 1.2f; e.y += s.vy * 1.2f
                }
                e.x += sin(e.angle) * spd + e.bounceX
                e.y += -cos(e.angle) * spd + e.bounceY
                if (e.bounceX != 0f || e.bounceY != 0f) {
                    e.bounceX *= 0.82f; e.bounceY *= 0.82f
                    if (hypot(e.bounceX, e.bounceY) < 0.05f) { e.bounceX = 0f; e.bounceY = 0f }
                }
            }

            collideObstacles(e)
            val hitR = 32f + e.size
            val dCol = MathUtils.dist(e.x, e.y, player.gX, player.gY)
            if (gameState == GameState.ROAMING && dCol < hitR) {
                if (e.type == "hunter" || e.type == "ghost") {
                    startBattle(e)
                    return
                } else {
                    val a = if (dCol > 0.001f) atan2(e.y - player.gY, e.x - player.gX) else Random.nextFloat() * (2f * PI.toFloat())
                    val overlap = hitR - dCol + 12f
                    player.gX -= cos(a) * (overlap * 0.5f); player.gY -= sin(a) * (overlap * 0.5f)
                    e.x += cos(a) * (overlap * 0.5f); e.y += sin(a) * (overlap * 0.5f)
                    player.bounceX = -cos(a) * 3.8f; player.bounceY = -sin(a) * 3.8f
                    e.bounceX = cos(a) * 3.8f; e.bounceY = sin(a) * 3.8f
                    player.speed = -0.5f
                    e.angle += e.orbitDir * 0.35f
                    if (e.ramCD <= 0) {
                        e.ramCD = 35
                        onVibrate(100); onSfx("hit")
                        spawnExplosion((player.gX + e.x) * 0.5f, (player.gY + e.y) * 0.5f, Color(0xFFE67E22))
                        player.hp -= max(0, 10 - 2 * player.upgrades.resistance).toFloat()
                        e.hp -= (7 + if (MathUtils.playerBowHits(player, e.x, e.y)) 7 * player.upgrades.blades else 0).toFloat()
                        if (e.hp <= 0f) { sinkShipRoaming(e, true); return }
                        if (player.hp <= 0f && !resolving) {
                            resolving = true; gameState = GameState.SINKING
                            onStateChanged(gameState)
                            onShowMsg("¡HUNDIDO EN COMBATE!", Color(0xFFC0392B))
                            scheduleDelayedDefeat()
                            return
                        }
                    }
                    if (e.ai != "skirmish" && e.ai != "approach" && canJoinFight(e)) {
                        e.ai = "approach"; e.bai = "fight"; e.baiTimer = 240f; e.aiTimer = 360f + Random.nextFloat() * 360f; e.reload = 60f
                    }
                }
            }
        }

        for (i in enemies.indices) {
            for (j in i + 1 until enemies.size) {
                val a = enemies[i]
                val b = enemies[j]
                val d = MathUtils.dist(a.x, a.y, b.x, b.y)
                val minD = a.size + b.size + 10f
                if (d < minD) {
                    val angSep = if (d > 0.001f) atan2(b.y - a.y, b.x - a.x) else Random.nextFloat() * (2f * PI.toFloat())
                    val push = (minD - d) / 2f + 5f
                    val ux = cos(angSep); val uy = sin(angSep)
                    a.x -= ux * push; a.y -= uy * push
                    b.x += ux * push; b.y += uy * push
                    a.bounceX = -ux * 3.0f; a.bounceY = -uy * 3.0f
                    b.bounceX = ux * 3.0f; b.bounceY = uy * 3.0f
                    a.angle += 0.25f; b.angle -= 0.25f
                }
            }
        }
    }

    var onScheduleTimeout: (Long, () -> Unit) -> Unit = { _, _ -> }

    private fun scheduleDelayedDefeat() {
        onScheduleTimeout(2000L) { playerDefeat() }
    }

    fun startBattle(e: EnemyShip) {
        if (e.x.isNaN()) return
        resolving = false
        lastBattleType = e.type
        player.savedPosBattleX = player.gX
        player.savedPosBattleY = player.gY
        gameState = GameState.BATTLE
        player.gX = 100000f; player.gY = 100000f; player.angle = 0f; player.speed = 0.5f
        player.isSailing = false
        currentAction = null
        projectiles.clear()
        sinkingEnemy = null
        val be = e.copy(
            x = 100000f, y = 99600f, angle = PI.toFloat(), reload = 60f,
            bai = if (e.type == "normal") "flee" else "fight", baiTimer = 300f,
            orbitDir = if (Random.nextBoolean()) 1 else -1, bounceX = 0f, bounceY = 0f
        )
        battleEnemy = be
        enemies.clear()
        enemies.add(be)
        onStateChanged(gameState)
        onShowMsg("¡A LAS ARMAS!", Color(0xFFE74C3C))
        val track = when (e.type) {
            "med" -> "battleMed"
            "big" -> "battleBig"
            "hunter" -> "hunter"
            "ghost" -> "ghost"
            else -> "battleSmall"
        }
        onPlayMusic(track)
    }

    private fun stepBattle() {
        val b = battleEnemy ?: return
        val dToP = MathUtils.dist(player.gX, player.gY, b.x, b.y)
        if (b.type == "kraken") updateKraken(b, dToP)
        val krakenRegen = b.type == "kraken" && b.resurrect > 0
        if (krakenRegen) {
            b.bounceX = 0f; b.bounceY = 0f
            if (dToP < 58f) {
                val a = if (dToP > 0.001f) atan2(b.y - player.gY, b.x - player.gX) else 0f
                val overlap = 58f - dToP + 12f
                player.gX -= cos(a) * overlap; player.gY -= sin(a) * overlap
                player.bounceX = -cos(a) * 3.8f; player.bounceY = -sin(a) * 3.8f
                player.speed = -0.5f
            }
            return
        }

        if (dToP < 58f) {
            val ramBaseDmg = if (b.type == "kraken") (if (b.phase == 2) 15 else 12) else 10
            onVibrate(100); onSfx("hit")
            player.hp -= max(0, ramBaseDmg - 2 * player.upgrades.resistance).toFloat()
            b.hp -= (7 + if (MathUtils.playerBowHits(player, b.x, b.y)) 7 * player.upgrades.blades else 0).toFloat()
            val a = if (dToP > 0.001f) atan2(b.y - player.gY, b.x - player.gX) else 0f
            val overlap = 58f - dToP + 12f
            player.gX -= cos(a) * (overlap * 0.5f); player.gY -= sin(a) * (overlap * 0.5f)
            b.x += cos(a) * (overlap * 0.5f); b.y += sin(a) * (overlap * 0.5f)
            player.bounceX = -cos(a) * 3.8f; player.bounceY = -sin(a) * 3.8f
            b.bounceX = cos(a) * 3.8f; b.bounceY = sin(a) * 3.8f
            player.speed = -0.5f
            b.angle += b.orbitDir * 0.35f
            if (player.hp <= 0f) triggerSinking(false)
            else if (b.hp <= 0f) {
                if (b.type == "kraken") krakenCheckPhase(b) else triggerSinking(true)
            }
            if (resolving) return
        }

        if (b.noEscape) {
            if (dToP > 700f) {
                val a = atan2(b.y - player.gY, b.x - player.gX)
                b.x = player.gX + cos(a) * 450f
                b.y = player.gY + sin(a) * 450f
            }
        } else if (dToP > (if (b.type == "hunter") GameConstants.RADAR_RANGE else 900f)) {
            val enemyEscaped = (b.type == "normal" && b.hp < b.maxHp * 0.5f) || (b.type == "med" && b.hp < b.maxHp * 0.3f)
            endBattle(win = false, escaped = true, whoEscaped = if (enemyEscaped) "enemy" else "player")
            return
        }

        val eBase = when {
            b.type == "kraken" -> (player.maxSpeed() + 0.25f) * (if (b.phase == 1) 1.10f else 1.22f)
            b.noEscape -> max(b.speed, player.maxSpeed() + 0.25f)
            else -> b.speed
        }
        var eSpd = eBase * max(0.4f, b.hp / b.maxHp)
        val toP = atan2(-(player.gX - b.x), player.gY - b.y) + PI.toFloat()
        val awayP = toP - PI.toFloat()
        var targetAngle = toP
        when (b.type) {
            "normal" -> {
                if (--b.baiTimer <= 0f) {
                    b.bai = if (b.bai == "flee") (if (dToP < 250f) "fight" else "flee") else (if (dToP > 350f) "flee" else "fight")
                    b.baiTimer = 240f + Random.nextFloat() * 120f
                }
                if (b.bai == "flee") { targetAngle = awayP; eSpd *= 1.25f }
                else targetAngle = toP + 1.2f + sin(gameTime * 0.3).toFloat() * 0.5f
            }
            "med" -> {
                if (b.hp < b.maxHp * 0.3f) { targetAngle = awayP; eSpd *= 1.2f }
                else if (dToP < 200f) targetAngle = toP + b.orbitDir * 1.55f
            }
            "big" -> {
                if (dToP < 140f) targetAngle = toP + b.orbitDir * 2.15f
                else if (dToP < 280f) targetAngle = toP + b.orbitDir * 1.62f
            }
            else -> if (dToP < 150f) targetAngle = toP + 1.5f
        }
        val diff = MathUtils.normAngle(targetAngle - b.angle)
        b.angle += diff * 0.05f
        b.x += sin(b.angle) * eSpd + b.bounceX
        b.y -= cos(b.angle) * eSpd - b.bounceY
        if (b.bounceX != 0f || b.bounceY != 0f) {
            b.bounceX *= 0.82f; b.bounceY *= 0.82f
            if (hypot(b.bounceX, b.bounceY) < 0.05f) { b.bounceX = 0f; b.bounceY = 0f }
        }

        if (b.type != "kraken" && b.reload-- <= 0f && dToP < 400f) {
            val dx = player.gX - b.x
            val dy = player.gY - b.y
            val side = dx * cos(b.angle) + dy * sin(b.angle)
            val fwd = dx * sin(b.angle) - dy * cos(b.angle)
            var shot = false
            fun sh(off: Float, sp: Float) {
                val a = b.angle + off
                projectiles.add(Projectile(b.x, b.y, sin(a) * sp, -cos(a) * sp, 60, hostile = true, damage = if (b.buffed) 20f else 10f))
                shot = true
            }
            if (b.type == "big" || b.type == "hunter" || b.type == "ghost") {
                if (fwd > 50f) sh(0f, 7f) else if (fwd < -50f) sh(PI.toFloat(), 7f)
            }
            if (side > 50f) sh(1.57f, 6.5f) else if (side < -50f) sh(-1.57f, 6.5f)
            if (shot) {
                b.reload = 60f + Random.nextFloat() * 40f
                onSfx("cannon")
            }
        }
    }

    private fun stepProjectiles() {
        for (p in projectiles) {
            p.x += p.vx
            p.y += p.vy
            p.life--
            if (p.hostile && (gameState == GameState.BATTLE || gameState == GameState.ROAMING) && MathUtils.dist(p.x, p.y, player.gX, player.gY) < 18f) {
                player.hp -= max(1f, p.damage - player.upgrades.hull)
                p.life = 0
                spawnExplosion(p.x, p.y, Color(0xFF7F8C8D))
                onVibrate(200)
                onSfx("hit")
                if (player.hp <= 0f) {
                    if (gameState == GameState.BATTLE) triggerSinking(false)
                    else if (!resolving) {
                        resolving = true; gameState = GameState.SINKING
                        onStateChanged(gameState)
                        onShowMsg("¡HUNDIDO EN COMBATE!", Color(0xFFC0392B))
                        scheduleDelayedDefeat()
                    }
                }
            }
            val be = battleEnemy
            if (!p.hostile && !p.npc && be != null) {
                val hitR = if (be.type == "kraken") GameConstants.KRAKEN_HEAD_R else 25f
                if (MathUtils.dist(p.x, p.y, be.x, be.y) < hitR) {
                    if (be.type == "kraken" && be.resurrect > 0) {
                        p.life = 0
                    } else {
                        be.hp -= 10f + player.upgrades.cannons
                        p.life = 0
                        spawnExplosion(p.x, p.y, Color(0xFF7F8C8D))
                        onSfx("hit")
                        if (be.hp <= 0f) {
                            if (be.type == "kraken") krakenCheckPhase(be) else triggerSinking(true)
                        }
                    }
                }
            }
            if (!p.hostile && !p.npc && gameState == GameState.ROAMING) {
                for (e in enemies.toList()) {
                    if (e.type == "hunter" || e.type == "ghost" || MathUtils.dist(p.x, p.y, e.x, e.y) >= 25f) continue
                    e.hp -= 10f + player.upgrades.cannons
                    p.life = 0
                    spawnExplosion(p.x, p.y, Color(0xFF7F8C8D))
                    onSfx("hit")
                    if (e.ai != "skirmish" && e.ai != "approach" && canJoinFight(e)) {
                        e.ai = "approach"; e.bai = "fight"; e.baiTimer = 240f; e.aiTimer = 360f + Random.nextFloat() * 360f; e.reload = 60f
                    }
                    if (e.hp <= 0f) sinkShipRoaming(e, true)
                    break
                }
            }
            if (p.npc && p.target != null && gameState == GameState.ROAMING) {
                val t = p.target
                if (t !in enemies) {
                    p.life = 0
                } else if (MathUtils.dist(p.x, p.y, t.x, t.y) < 25f) {
                    t.hp -= 10f
                    p.life = 0
                    spawnExplosion(p.x, p.y, Color(0xFF7F8C8D))
                    onSfx("hit")
                    if (t.hp <= 0f) sinkShipRoaming(t, false)
                }
            }
        }
        projectiles.removeAll { it.life <= 0 }
    }

    fun triggerSinking(win: Boolean) {
        if (resolving) return
        resolving = true
        if (!win) {
            playerDefeat()
            return
        }
        gameState = GameState.SINKING
        onStateChanged(gameState)
        projectiles.clear()
        val be = battleEnemy ?: return
        sinkingEnemy = SinkingShip(be.x, be.y, be.angle, be.size, be.type, 1f, 1f)
        spawnExplosion(be.x, be.y, Color(0xFFE74C3C))
        onSfx("sink")
        var gold = 50
        var rum = 1
        var maps = 0
        var msg = "¡VICTORIA!"
        onShipSunk(be)
        when (be.type) {
            "ghost" -> {
                gold = 10000; rum = 100; maps = 3; msg = "¡FANTASMA HUNDIDO!"
                if (be.buffed) { gold *= 2; rum *= 2; maps *= 2; msg = "¡FANTASMA DE ULTRATUMBA HUNDIDO!" }
            }
            "kraken" -> {
                gold = 25000 + Random.nextInt(5000)
                rum = 50 + Random.nextInt(50)
                maps = 2
                msg = "🐙 ¡KRAKEN DERROTADO!"
                krakenWins++
                krakenEventActive = false
                if (krakenWins >= 2 && "abismo" !in player.ownedSkins) {
                    player.ownedSkins.add("abismo")
                    onShowMsg("🎨 ¡Nueva skin desbloqueada: Navío del Abismo!", Color(0xFF2C3E50))
                }
                if ("kraken" !in player.ownedSkins) {
                    player.ownedSkins.add("kraken")
                    onShowMsg("🎨 ¡Nueva skin desbloqueada: Azote del Kraken!", Color(0xFF8E44AD))
                }
            }
            "hunter" -> { gold = 2000; rum = Random.nextInt(11) + 10; maps = 1 }
            "big" -> { gold = 150; rum = Random.nextInt(6) + 5; if (Random.nextDouble() < 0.1) maps = 1 }
            "med" -> { gold = 100; rum = Random.nextInt(5) + 1; if (Random.nextDouble() < 0.05) maps = 1 }
            else -> { gold = 50; rum = Random.nextInt(3) + 1; if (Random.nextDouble() < 0.01) maps = 1 }
        }
        if (maps > 0) {
            player.mapCount += maps
            onShowMsg("¡MAPA ENCONTRADO!", Color(0xFF9B59B6))
        }
        battleEnemy = null
        enemies.clear()
        val fGold = gold; val fRum = rum; val fMaps = maps; val fMsg = msg
        onScheduleTimeout(3000L) {
            endBattle(win = true, escaped = false, whoEscaped = null, gold = fGold, rum = fRum, maps = fMaps, winMsg = fMsg)
        }
    }

    fun playerDefeat() {
        resolving = true
        val g = player.gold
        player.gold = g / 2
        lostGold = g - player.gold
        player.upgrades = PlayerUpgrades()
        player.repairKits = 0
        repairKitCD = 0
        player.hp = player.maxHp
        onSaveSilent()
        onSfx("sink")
        onVibrate(400)
        endBattle(win = false, escaped = false)
    }

    private fun endBattle(
        win: Boolean,
        escaped: Boolean,
        whoEscaped: String? = null,
        gold: Int = 0,
        rum: Int = 0,
        maps: Int = 0,
        winMsg: String = ""
    ) {
        gameState = GameState.RESULT
        onPlayMusic(null)
        if (lastBattleType == "ghost") ghostCD = GameConstants.COOLDOWN_MS
        if (lastBattleType == "hunter") hunterCD = GameConstants.COOLDOWN_MS
        if (lastBattleType == "kraken") {
            krakenCD = GameConstants.COOLDOWN_MS * 3
            krakenActive = false
            krakenGrabbed = false
            krakenEventActive = false
            currentAction = null
        }
        lastBattleType = null
        if (win && !escaped) {
            player.gold += gold
            player.rum += rum
        }
        onStateChanged(gameState)
        onBattleResult(BattleResultInfo(win, escaped, whoEscaped, gold, rum, maps, winMsg, lostGold))
    }

    fun continueFromBattleResult(winOrEscaped: Boolean) {
        if (winOrEscaped) {
            player.gX = player.savedPosBattleX
            player.gY = player.savedPosBattleY
        } else {
            player.gX = player.savedPosX
            player.gY = player.savedPosY
            player.speed = 0f
            player.isSailing = false
        }
        enemies.clear(); rocks.clear(); islands.clear(); projectiles.clear(); roamingSinkingShips.clear()
        sinkingEnemy = null; battleEnemy = null
        player.bounceX = 0f; player.bounceY = 0f
        resolving = false
        keyLeft = false; keyRight = false
        gameState = GameState.ROAMING
        onStateChanged(gameState)
        onPlayDayNightMusic()
    }

    // === KRAKEN ===
    fun krakenTentacleTip(b: EnemyShip, t: KrakenTentacle): Pair<Float, Float> {
        val bx = b.x; val by = b.y
        return when (t.state) {
            "idle" -> {
                val sway = sin(gameTime * 2 + t.a * 3).toFloat() * 20f
                (bx + cos(t.a) * (t.len * 0.6f) + sway) to (by + sin(t.a) * (t.len * 0.6f))
            }
            "telegraph" -> (bx + cos(t.a) * t.len) to (by + sin(t.a) * t.len - 30f)
            "slam", "retract" -> t.tx to t.ty
            else -> (bx + cos(t.a) * t.len) to (by + sin(t.a) * t.len)
        }
    }

    private fun trackCircles() {
        if (gameState != GameState.ROAMING) { circleInit = false; return }
        if (krakenActive || !krakenEventActive) return
        if (!circleInit) {
            circleInit = true; prevPAngle = player.angle
            circleStartX = player.gX; circleStartY = player.gY; circleTurn = 0f; return
        }
        if (player.speed < 0.5f) return
        val dA = MathUtils.normAngle(player.angle - prevPAngle)
        prevPAngle = player.angle
        if (MathUtils.dist(player.gX, player.gY, circleStartX, circleStartY) > 700f) {
            circleStartX = player.gX; circleStartY = player.gY; circleTurn = 0f; return
        }
        circleTurn += dA
        if (abs(circleTurn) >= PI.toFloat() * 2f * 3f) {
            circleTurn = 0f; circleInit = false
            summonKraken()
        }
    }

    private fun summonKraken() {
        if (krakenActive || gameState != GameState.ROAMING) return
        krakenActive = true
        resolving = false
        lastBattleType = "kraken"
        player.savedPosBattleX = player.gX; player.savedPosBattleY = player.gY
        gameState = GameState.BATTLE
        player.gX = 100000f; player.gY = 100000f; player.angle = 0f; player.speed = 0.5f
        player.isSailing = false; currentAction = null
        projectiles.clear(); sinkingEnemy = null
        val tentacles = MutableList(8) { i ->
            KrakenTentacle(a = i * PI.toFloat() / 4f, len = 130f + Random.nextFloat() * 60f, cool = 60f + Random.nextFloat() * 120f)
        }
        val k = EnemyShip(
            x = 100000f, y = 99600f, angle = PI.toFloat(),
            hp = GameConstants.KRAKEN_P1_HP, maxHp = GameConstants.KRAKEN_P1_HP,
            size = 60f, type = "kraken", reload = 9999f, noEscape = true, canFlee = false,
            speed = 0.28f, phase = 1, tentacles = tentacles
        )
        battleEnemy = k
        enemies.clear(); enemies.add(k)
        onStateChanged(gameState)
        onShowMsg("🐙 ¡EL KRAKEN HA DESPERTADO!", Color(0xFF8E44AD))
        onPlayMusic("kraken")
        onSfx("ghost")
    }

    private fun krakenCheckPhase(b: EnemyShip) {
        if (b.type != "kraken") { triggerSinking(true); return }
        if (b.phase == 1 && b.hp <= 0f) {
            b.hp = 1f; b.resurrect = 600; b.maxHp = GameConstants.KRAKEN_P2_HP
            onSfx("kraken")
            krakenGrabbed = false
            currentAction = null
            b.tentacles.forEach { it.state = "idle"; it.t = 0 }
            onShowMsg("🌊 El Kraken se hunde...", Color(0xFF2C3E50))
            return
        }
        if (b.phase == 2 && b.hp <= 0f) triggerSinking(true)
    }

    private fun updateKraken(b: EnemyShip, dToP: Float) {
        if (resolving) return
        if (b.resurrect > 0) {
            b.resurrect--
            b.hp = min(GameConstants.KRAKEN_P2_HP, b.hp + (GameConstants.KRAKEN_P2_HP - 1f) / 600f)
            if (b.resurrect == 0) {
                b.phase = 2; b.hp = GameConstants.KRAKEN_P2_HP; b.maxHp = GameConstants.KRAKEN_P2_HP; b.speed = 0.45f
                b.tentacles.forEach { it.state = "idle"; it.t = 0; it.cool = 30f }
                onShowMsg("🐙 ¡EL KRAKEN RESUCITA, MÁS FURIOSO!", Color(0xFF8E44AD))
                onSfx("ghost")
            }
            return
        }
        if (krakenGrabbed) {
            krakenGrabTimer--
            player.speed = 0f
            if (krakenGrabTimer <= 0) krakenGrabEnd(false)
            return
        }
        if (b.phase == 2) {
            val hp = b.hp
            val shouldGrab = when {
                b.grabStage == 0 && hp < 2700f -> true
                b.grabStage == 1 && hp < 1800f && hp >= 900f && Random.nextDouble() < 0.5 -> true
                b.grabStage == 2 && hp > 750f && Random.nextDouble() < 0.02 -> true
                else -> false
            }
            if (shouldGrab) {
                b.grabStage++
                krakenGrabbed = true
                krakenGrabNeed = max(6, 12 - player.upgrades.blades * 2)
                krakenGrabTaps = 0
                krakenGrabTimer = 240
                currentAction = ContextAction("💪 ¡FORCEJEAR! (0/$krakenGrabNeed)") { krakenGrabTap() }
                onShowMsg("🐙 ¡EL KRAKEN TE ATRAPÓ! ¡FORCEJEA!", Color(0xFF8E44AD))
                onSfx("hit")
                return
            }
        }
        val activeCount = if (b.phase == 1) 8 else max(1, ceil(b.hp / 375f).toInt())
        b.tentacles.forEachIndexed { i, t ->
            if (b.phase == 2 && i >= activeCount) { t.state = "idle"; t.t = 0; return@forEachIndexed }
            val isP2 = b.phase == 2
            val teleTime = if (isP2) 30 else 45
            val slamTime = 12
            val retractTime = 30
            t.cool--
            when (t.state) {
                "idle" -> if (t.cool <= 0f && dToP < 520f) {
                    t.tx = player.gX + (Random.nextFloat() * 80f - 40f)
                    t.ty = player.gY + (Random.nextFloat() * 80f - 40f)
                    t.state = "telegraph"; t.t = teleTime
                }
                "telegraph" -> if (--t.t <= 0) { t.state = "slam"; t.t = slamTime }
                "slam" -> {
                    if (t.t == slamTime) {
                        if (MathUtils.dist(player.gX, player.gY, t.tx, t.ty) < 45f) {
                            val dmg = if (isP2) GameConstants.KRAKEN_TENT_DMG2 else GameConstants.KRAKEN_TENT_DMG1
                            player.hp -= max(1f, dmg - player.upgrades.hull)
                            onVibrate(200); onSfx("hit"); spawnExplosion(t.tx, t.ty, Color(0xFF8E44AD))
                            if (player.hp <= 0f) triggerSinking(false)
                        } else {
                            spawnExplosion(t.tx, t.ty, Color(0xFF7F8C8D))
                        }
                    }
                    if (--t.t <= 0) { t.state = "retract"; t.t = retractTime }
                }
                "retract" -> if (--t.t <= 0) { t.state = "idle"; t.cool = (if (isP2) 40f else 80f) + Random.nextFloat() * 80f }
            }
            if (t.state == "telegraph" && player.upgrades.blades > 0 && player.speed > 0.2f) {
                val (tipX, tipY) = krakenTentacleTip(b, t)
                if (MathUtils.dist(player.gX, player.gY, tipX, tipY) < 40f && MathUtils.playerBowHits(player, tipX, tipY)) {
                    val dmg = GameConstants.KRAKEN_RAM_MIN + Random.nextInt(GameConstants.KRAKEN_RAM_MAX - GameConstants.KRAKEN_RAM_MIN)
                    b.hp -= dmg.toFloat()
                    spawnExplosion(tipX, tipY, Color(0xFFF1C40F)); onSfx("hit")
                    t.state = "retract"; t.t = 20
                    krakenCheckPhase(b)
                }
            }
        }
    }

    private fun krakenGrabTap() {
        if (!krakenGrabbed) return
        krakenGrabTaps++
        currentAction = ContextAction("💪 ¡FORCEJEAR! ($krakenGrabTaps/$krakenGrabNeed)") { krakenGrabTap() }
        if (krakenGrabTaps >= krakenGrabNeed) krakenGrabEnd(true)
    }

    private fun krakenGrabEnd(win: Boolean) {
        val b = battleEnemy
        krakenGrabbed = false
        currentAction = null
        if (b == null) return
        if (win) {
            b.hp = max(375f, ((b.hp - 1f) / 375f).toInt() * 375f)
            onShowMsg("💪 ¡Arrancaste el tentáculo!", Color(0xFF2ECC71))
            spawnExplosion(b.x, b.y, Color(0xFF2ECC71)); onSfx("hit")
            krakenCheckPhase(b)
        } else {
            val bite = max(1f, GameConstants.KRAKEN_GRAB_BITE - 5f * player.upgrades.hull)
            player.hp -= bite
            onVibrate(400); onSfx("hit")
            val a = atan2(player.gY - b.y, player.gX - b.x)
            player.gX += cos(a) * 120f; player.gY += sin(a) * 120f
            onShowMsg("🐙 ¡Mordida del Kraken! -${bite.roundToInt()} HP", Color(0xFFC0392B))
            if (player.hp <= 0f) triggerSinking(false)
        }
    }

    // === PORT, DIG, WRECK ===
    fun enterPort(port: PortDef) {
        if (!isPlayerStopped()) return
        currentPort = port
        gameState = GameState.PORT
        player.speed = 0f
        player.isSailing = false
        currentAction = null
        destination?.let {
            if (MathUtils.dist(port.x, port.y, it.x, it.y) < 400f) destination = null
        }
        var first = false
        if (port.name !in visitedPorts) {
            visitedPorts.add(port.name)
            player.gold += 100
            first = true
        }
        onStateChanged(gameState)
        onReturnToPort(port, first)
    }

    fun exitPort() {
        gameState = GameState.ROAMING
        onStateChanged(gameState)
    }

    fun dig(t: TreasureSite) {
        if (!t.active || !isPlayerStopped()) return
        if (t.missionLoot) {
            val m = getActiveMission()
            if (m != null && m.kind == "botin") {
                t.active = false
                t.missionLoot = false
                m.collected = true
                val p = GameConstants.PORTS.find { it.name == m.returnPort }
                if (p != null) destination = Destination(p.x, p.y)
                onShowMsg("💎 ¡Recogiste ${m.itemName}! Devuélvelo a ${m.returnPort}", Color(0xFFF1C40F))
                onSfx("coin")
                return
            }
            t.missionLoot = false
        }
        val g = Random.nextInt(4501) + 500
        player.gold += g
        player.rum += 20
        t.active = false
        player.mapCount = max(0, player.mapCount - 1)
        if (Random.nextDouble() < 0.1) {
            player.mapCount++
            onShowMsg("¡OTRO MAPA ENCONTRADO!", Color(0xFF9B59B6))
        }
        onShowMsg("+$g ORO / +20 RON", Color(0xFFF1C40F))
        onSfx("coin")
    }

    fun inspectWreck(w: Wreck) {
        if (w.state != "uninspected" || !isPlayerStopped()) return
        rumorMark?.let {
            if (MathUtils.dist(it.x, it.y, w.x, w.y) < 500f) rumorMark = null
        }
        val roll = Random.nextDouble()
        if (roll < 0.2) {
            val type = w.type ?: if (Random.nextDouble() < 0.6) "normal" else "med"
            val maxHp = when (type) { "big" -> 150f; "med" -> 100f; else -> 50f }
            val hp = max(1f, (maxHp * 0.5f).toInt().toFloat())
            val size = when (type) { "big" -> 30f; "med" -> 25f; else -> 20f }
            val spd = when (type) { "big" -> 1.0f; "med" -> 1.2f; else -> 0.8f }
            onShowMsg("¡ERA UNA TRAMPA! ¡Piratas emboscados!", Color(0xFFE74C3C))
            onSfx("cannon")
            startBattle(EnemyShip(w.x, w.y, 0f, hp, maxHp, size, type, 60f, canFlee = type != "big", speed = spd))
        } else if (roll < 0.6) {
            val g = Random.nextInt(401) + 100
            val rum = Random.nextInt(11) + 5
            player.gold += g; player.rum += rum
            if (Random.nextDouble() < 0.15) {
                player.mapCount++
                onShowMsg("¡MAPA ENCONTRADO!", Color(0xFF9B59B6))
            }
            if (player.repairKits < 3 && Random.nextDouble() < 0.15) {
                player.repairKits++
                onShowMsg("🧰 ¡KIT DE REPARACIÓN ENCONTRADO!", Color(0xFF2ECC71))
            }
            onShowMsg("+$g ORO / +$rum RON", Color(0xFFF1C40F))
            onSfx("coin")
        } else {
            onShowMsg("Solo madera podrida... no hay nada útil.", Color(0xFFBDC3C7))
        }
        spawnExplosion(w.x, w.y, Color(0xFF5DADE2))
        onSfx("sink")
        w.state = "sinking"; w.alpha = 1f; w.scale = 1f
    }

    fun grantFreeTavernRumor(): TavernRumorResult {
        val r = GameConstants.RUMORS.random()
        var marked = false
        if (r.loc != null && r.near != null) {
            val p = GameConstants.PORTS.find { it.name == r.near }
            if (p != null) {
                val a = Random.nextFloat() * (2f * PI.toFloat())
                val d = 1200f + Random.nextFloat() * 800f
                val x = p.x + cos(a) * d
                val y = p.y + sin(a) * d
                if (r.loc == "wreck") {
                    wrecks.add(Wreck(x, y, Random.nextFloat() * (2f * PI.toFloat()), "uninspected", rumor = true, born = gameTime))
                    rumorMark = RumorMark(x, y, fake = false)
                } else {
                    rumorMark = RumorMark(x, y, fake = true)
                }
                marked = true
            }
        }
        return TavernRumorResult(r.text, marked)
    }

    fun resetToMenu() {
        paused = false; resolving = false
        enemies.clear(); rocks.clear(); islands.clear(); projectiles.clear(); wakeParticles.clear(); explosions.clear(); roamingSinkingShips.clear()
        sinkingEnemy = null; battleEnemy = null; storm = null; bounty = null; ultratumba = false; ultratumbaTimer = 0
        player.speed = 0f; player.bounceX = 0f; player.bounceY = 0f; player.isSailing = false
        keyLeft = false; keyRight = false
        currentAction = null
        gameState = GameState.MENU
        onStateChanged(gameState)
    }
}
