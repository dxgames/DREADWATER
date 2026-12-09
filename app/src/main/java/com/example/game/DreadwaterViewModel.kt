package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.assets.AssetSpriteManager
import com.example.audio.AudioEngine
import com.example.data.SaveRepository
import com.example.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class DreadwaterViewModel(application: Application) : AndroidViewModel(application) {
    val sprites = AssetSpriteManager(application)
    val audio = AudioEngine(application)
    private val saveRepo = SaveRepository(application)

    private var menuOverlay: MenuOverlay = MenuOverlay.NONE
    private var settings: AudioSettings = saveRepo.loadSettings()
    private var developerMode = false
    private var developerBaseGold: Int? = null
    private var devStatus = ""
    private var devStatusOk = true

    private var firstLoad = true
    private var loadingActive = false
    private var loadingProgress = 0f
    private var loadingTip = GameConstants.LOAD_TIPS.first()
    private var battleResult: BattleResultInfo? = null

    private val popMessages = mutableListOf<PopMessage>()
    private var popSeq = 0L

    private var loopJob: Job? = null
    private var renderTick = 0L

    val world: WorldSimulation = WorldSimulation(
        onShowMsg = { txt, col -> showMsg(txt, col) },
        onSfx = { audio.sfx(it) },
        onVibrate = { audio.vibrate(it) },
        onPlayMusic = { audio.playMusic(it) },
        onPlayDayNightMusic = { playDayNightMusic() },
        onSaveSilent = { saveGame(silent = true) },
        onStateChanged = { s ->
            if (s != GameState.MENU && s != GameState.LOADING) {
                audio.startAmbient()
            }
            emitHud()
        },
        onBattleResult = { res ->
            battleResult = res
            emitHud()
        }
    )

    val portCtrl: PortMissionController = PortMissionController(
        getPlayer = { world.player },
        getCurrentPort = { world.currentPort },
        isNightNow = { world.isNight() },
        isUltratumbaNow = { world.ultratumba },
        onSfx = { audio.sfx(it) },
        onShowMsg = { txt, col -> showMsg(txt, col) },
        onSaveSilent = { saveGame(silent = true) },
        onSpawnHuntTarget = { m -> world.spawnHuntTarget(m) },
        onAddMissionTreasureSite = { sx, sy ->
            world.treasureSites.add(TreasureSite(sx, sy, active = true, radius = 100f, missionLoot = true))
        },
        onClearMissionTreasureSites = {
            world.treasureSites.removeAll { it.missionLoot }
        },
        onRemoveHuntEnemy = { tid ->
            world.enemies.removeAll { it.targetId == tid }
        },
        onSetDestination = { d -> world.destination = d; emitHud() },
        onStartBounty = { world.startBounty() },
        onExitPort = { exitPort() },
        onSetKrakenEvent = { world.krakenEventActive = true },
        onAddRumorWreck = { x, y ->
            world.wrecks.add(Wreck(x, y, Random.nextFloat() * (2f * PI.toFloat()), "uninspected", rumor = true, born = world.gameTime))
        },
        onSetRumorMark = { rm -> world.rumorMark = rm },
        onEmit = { emitHud() }
    )

    val tavernCtrl: TavernMinigamesController = TavernMinigamesController(
        scope = viewModelScope,
        getPlayer = { world.player },
        getCurrentPort = { world.currentPort },
        onGrantRumor = { world.grantFreeTavernRumor() },
        onSaveSilent = { saveGame(silent = true) },
        onSfx = { audio.sfx(it) },
        onPlayMusic = { audio.playMusic(it) },
        onPlayDayNightMusic = { playDayNightMusic() },
        onShowMsg = { txt, col -> showMsg(txt, col) },
        onEmit = { emitHud() },
        onReturnToPort = { msg, col ->
            world.gameState = GameState.PORT
            portCtrl.renderPortMenu(PortSubScreen.TAVERN, msg, col ?: Color(0xFFF39C12))
            emitHud()
        }
    )

    private val _hud = MutableStateFlow(HudSnapshot(settings = settings))
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    init {
        world.getActiveMission = { portCtrl.activeMission }
        world.setActiveMission = { m -> portCtrl.activeMission = m }
        world.onReturnToPort = { port, first ->
            portCtrl.offeredMissions.clear()
            portCtrl.renderPortMenu(
                PortSubScreen.MAIN,
                if (first) "🎉 ¡Descubriste ${port.name}! +100 ORO" else null,
                Color(0xFFF1C40F)
            )
            emitHud()
        }
        world.onScheduleTimeout = { ms, block ->
            viewModelScope.launch {
                delay(ms)
                block()
            }
        }

        audio.applySettings(settings)
        audio.playMusic("menu")
        startMainLoop()
    }

    private fun startMainLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            var accMs = 0.0
            while (true) {
                val nowNs = System.nanoTime()
                val deltaMs = min(100.0, (nowNs - lastNs) / 1_000_000.0)
                lastNs = nowNs
                if (!world.paused) {
                    accMs += deltaMs
                    while (accMs >= GameConstants.STEP_MS) {
                        world.step()
                        accMs -= GameConstants.STEP_MS
                    }
                } else {
                    accMs = 0.0
                }

                // Prune expired pop messages (> 4.5s)
                val nowMs = System.currentTimeMillis()
                popMessages.removeAll { nowMs - it.createdAtMs > 4500L }

                renderTick++
                if (world.gameState == GameState.ROAMING || world.gameState == GameState.BATTLE || world.gameState == GameState.SINKING) {
                    emitHud()
                }
                delay(16L)
            }
        }
    }

    fun playDayNightMusic() {
        val name = if (world.isNight()) "noche" else "dia"
        if (audio.currentMusicName != name) {
            audio.playMusic(name)
        }
    }

    fun showMsg(text: String, color: Color = Color.White) {
        popMessages.add(PopMessage(++popSeq, text, color))
        if (popMessages.size > 5) popMessages.removeAt(0)
        emitHud()
    }

    fun saveGame(silent: Boolean) {
        saveRepo.saveCheckpoint(
            player = world.player,
            developerMode = developerMode,
            developerBaseGold = developerBaseGold,
            treasureSites = world.treasureSites,
            wrecks = world.wrecks,
            rumorMark = world.rumorMark,
            visitedPorts = world.visitedPorts,
            bounty = world.bounty,
            krakenEventActive = world.krakenEventActive,
            krakenWins = world.krakenWins
        )
        if (!silent) showMsg("¡CHECKPOINT GUARDADO!", Color(0xFF2ECC71))
    }

    private fun loadGame() {
        portCtrl.activeMission = null
        world.destination = null
        world.treasureSites.removeAll { it.missionLoot }
        val loaded = saveRepo.loadCheckpoint(world.player, world.treasureSites, world.wrecks, world.visitedPorts)
        if (loaded != null) {
            world.rumorMark = loaded.rumorMark
            world.krakenEventActive = loaded.krakenEventActive
            world.krakenWins = loaded.krakenWins
            val b = loaded.bounty
            world.bounty = b
            if (b != null && b.timer > 0) {
                val a = Random.nextFloat() * (2f * PI.toFloat())
                if (b.kind == "hunter") {
                    world.enemies.add(
                        EnemyShip(
                            x = world.player.gX + cos(a) * 2400f,
                            y = world.player.gY + sin(a) * 2400f,
                            angle = Random.nextFloat() * (2f * PI.toFloat()),
                            hp = 500f, maxHp = 500f, size = 25f, type = "hunter",
                            reload = 50f, canFlee = false, speed = 2.0f, bounty = true
                        )
                    )
                } else {
                    val dShip = 1500f + Random.nextFloat() * 500f
                    world.enemies.add(
                        EnemyShip(
                            x = world.player.gX + cos(a) * dShip,
                            y = world.player.gY + sin(a) * dShip,
                            angle = Random.nextFloat() * (2f * PI.toFloat()),
                            hp = 150f, maxHp = 150f, size = 30f, type = "big",
                            reload = 60f, canFlee = false, speed = 1.0f,
                            ai = "approach", aiTimer = 3600f, bounty = true
                        )
                    )
                }
            }
        }
    }

    // === MENUS ===
    fun startGame() {
        if (loadingActive) return
        loadingActive = true
        menuOverlay = MenuOverlay.NONE
        loadingProgress = 0f
        loadingTip = GameConstants.LOAD_TIPS.random()
        world.gameState = GameState.LOADING
        audio.startAmbient()
        emitHud()

        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val minMs = if (firstLoad) 1400L else 600L
            firstLoad = false

            var assetProgress = sprites.progress()
            val loaderJob = launch {
                sprites.preloadAll { p -> assetProgress = p }
            }

            var shown = 0f
            while (true) {
                val el = System.currentTimeMillis() - t0
                val ready = if (loaderJob.isCompleted) 1f else assetProgress
                val target = min(ready, el.toFloat() / minMs.toFloat())
                shown = min(target, shown + max(0.006f, (target - shown) * 0.3f))
                loadingProgress = shown.coerceIn(0f, 1f)
                emitHud()
                if (shown >= 0.995f || el >= 12_000L) {
                    loadingProgress = 1f
                    emitHud()
                    delay(350)
                    loadingActive = false
                    beginGame()
                    break
                }
                delay(50)
            }
        }
    }

    private fun beginGame() {
        loadGame()
        if (developerMode) {
            developerBaseGold = world.player.gold
            world.player.gold = 999_999
            world.player.ownedSkins.clear()
            world.player.ownedSkins.addAll(GameConstants.SHIP_SKINS.map { it.id })
        }
        world.gameState = GameState.ROAMING
        if (settings.music) playDayNightMusic()
        showMsg("¡DREADWATER TE ESPERA!", Color(0xFFF1C40F))
        showHints()
        emitHud()
    }

    private fun showHints() {
        if (saveRepo.hasSeenHints()) return
        saveRepo.markHintsSeen()
        val hints = listOf(
            "⚓ Toca el ancla para zarpar",
            "🛌 Descansa en un puerto para guardar",
            "⏸️ Toca el minimapa para pausar y ver el mapa"
        )
        hints.forEachIndexed { i, t ->
            viewModelScope.launch {
                delay(3400L * (i + 1))
                showMsg(t, Color(0xFFECF0F1))
            }
        }
    }

    fun openMenuOverlay(overlay: MenuOverlay) {
        menuOverlay = overlay
        emitHud()
    }

    fun showMainMenu() {
        menuOverlay = MenuOverlay.NONE
        world.gameState = GameState.MENU
        audio.playMusic("menu")
        emitHud()
    }

    fun toggleSetting(k: String) {
        settings = when (k) {
            "music" -> settings.copy(music = !settings.music)
            "ambient" -> settings.copy(ambient = !settings.ambient)
            "sound" -> settings.copy(sound = !settings.sound)
            "vibrate" -> settings.copy(vibrate = !settings.vibrate)
            else -> settings
        }
        saveRepo.saveSettings(settings)
        audio.applySettings(settings)
        if (k == "music" && settings.music) {
            when {
                world.gameState == GameState.MENU -> audio.playMusic("menu")
                tavernCtrl.captainState.active -> audio.playMusic("quillaBaja")
                world.gameState == GameState.BATTLE -> {
                    val t = when (world.battleEnemy?.type) {
                        "kraken" -> "kraken"
                        "ghost" -> "ghost"
                        "hunter" -> "hunter"
                        "big" -> "battleBig"
                        "med" -> "battleMed"
                        else -> "battleSmall"
                    }
                    audio.playMusic(t)
                }
                world.gameState == GameState.ROAMING || world.gameState == GameState.PORT || world.gameState == GameState.DICE -> playDayNightMusic()
            }
        }
        if (k == "sound" && settings.sound) audio.sfx("coin")
        emitHud()
    }

    fun activateDeveloperMode(code: String) {
        if (code.trim().uppercase() != "CHILITO") {
            devStatus = "CÓDIGO INCORRECTO"
            devStatusOk = false
        } else {
            developerMode = true
            world.player.ownedSkins.clear()
            world.player.ownedSkins.addAll(GameConstants.SHIP_SKINS.map { it.id })
            devStatus = "MODO DESARROLLADOR ACTIVADO"
            devStatusOk = true
        }
        emitHud()
    }

    fun resetSaveConfirmed() {
        saveRepo.clearAllSaves()
        developerMode = false
        developerBaseGold = null
        devStatus = ""
        val fresh = PlayerState()
        world.player.apply {
            gX = fresh.gX; gY = fresh.gY; angle = fresh.angle; speed = 0f
            hp = fresh.hp; maxHp = fresh.maxHp; isSailing = false
            savedPosX = fresh.savedPosX; savedPosY = fresh.savedPosY
            gold = fresh.gold; rum = fresh.rum; mapCount = 0
            spawnPort = fresh.spawnPort; upgrades = PlayerUpgrades()
            ownedSkins.clear(); ownedSkins.add("original")
            equippedSkin = "original"; repairKits = 0
        }
        world.treasureSites.clear()
        world.wrecks.clear()
        world.visitedPorts.clear()
        world.rumorMark = null
        world.bounty = null
        world.krakenEventActive = false
        world.krakenWins = 0
        showMsg("PARTIDA BORRADA", Color(0xFFE74C3C))
        emitHud()
    }

    // === CONTROLS & MAP ===
    fun setTurnLeft(held: Boolean) { world.keyLeft = held }
    fun setTurnRight(held: Boolean) { world.keyRight = held }

    fun toggleAnchor() {
        world.player.isSailing = !world.player.isSailing
        showMsg(if (world.player.isSailing) "¡LEVAR ANCLAS!" else "¡LANZAR EL ANCLA!")
        emitHud()
    }

    fun fire(off: Float) {
        world.fire(off)
        emitHud()
    }

    fun useRepairKit() {
        world.useRepairKit()
        emitHud()
    }

    fun triggerContextAction() {
        world.currentAction?.onInvoke?.invoke()
        emitHud()
    }

    fun openMap() {
        world.paused = true
        audio.onPause()
        world.gameState = GameState.MAP
        emitHud()
    }

    fun closeMap() {
        world.paused = false
        world.gameState = GameState.ROAMING
        audio.onResume()
        emitHud()
    }

    fun setDestination(wx: Float, wy: Float, label: String?) {
        world.destination = Destination(wx, wy)
        val prefix = if (label != null) "📍 $label: " else "📍 Destino: "
        showMsg(prefix + MathUtils.fmtDist(MathUtils.dist(world.player.gX, world.player.gY, wx, wy)), Color(0xFFF1C40F))
        emitHud()
    }

    fun clearDestination() {
        world.destination = null
        emitHud()
    }

    fun goToMainMenuFromMap() {
        tavernCtrl.closeDiceOverlay()
        tavernCtrl.closeCaptainOverlay(keepMusic = true)
        world.resetToMenu()
        menuOverlay = MenuOverlay.NONE
        audio.onResume()
        audio.playMusic("menu")
        emitHud()
    }

    // === PORT & MINIGAME TRANSITIONS ===
    fun exitPort() {
        world.exitPort()
        emitHud()
    }

    fun openDiceGame() {
        world.gameState = GameState.DICE
        tavernCtrl.openDiceGame()
        emitHud()
    }

    fun openCaptainGame() {
        world.gameState = GameState.CAPTAIN
        tavernCtrl.openCaptainGame()
        emitHud()
    }

    fun continueAfterBattleResult() {
        val res = battleResult
        battleResult = null
        val winOrEscaped = res != null && (res.win || res.escaped)
        world.continueFromBattleResult(winOrEscaped)
        emitHud()
    }

    fun onAppPause() {
        world.keyLeft = false
        world.keyRight = false
        audio.onPause()
    }

    fun onAppResume() {
        audio.onResume()
    }

    override fun onCleared() {
        loopJob?.cancel()
        audio.release()
        super.onCleared()
    }

    fun emitHud() {
        val p = world.player
        val st = world.gameState
        val m = portCtrl.activeMission
        val canSteal = st == GameState.ROAMING && m != null && (m.kind == "cargamento" || (m.kind == "botin" && m.collected))
        val inBattleOrSeaFight = st == GameState.BATTLE || world.inOpenSeaFight()
        _hud.value = HudSnapshot(
            state = st,
            menuOverlay = menuOverlay,
            portSubScreen = portCtrl.portSubScreen,
            currentPort = world.currentPort,
            portMsg = portCtrl.portMsg,
            portMsgColor = portCtrl.portMsgColor,
            offeredMissions = portCtrl.offeredMissions.toList(),
            activeMission = m,
            showStealCargo = canSteal,
            hp = p.hp,
            maxHp = p.maxHp,
            gold = p.gold,
            rum = p.rum,
            mapCount = p.mapCount,
            repairKits = p.repairKits,
            repairKitCdSec = ceil(world.repairKitCD / 60.0).toInt(),
            isSailing = p.isSailing,
            showFireControls = inBattleOrSeaFight,
            hasFrontCannon = p.upgrades.frontCannon,
            hasRearCannon = p.upgrades.rearCannon,
            isReloading = p.reloadTimer > 0 && inBattleOrSeaFight,
            actionLabel = if (st == GameState.ROAMING || st == GameState.BATTLE) world.currentAction?.label else null,
            hasDestination = world.destination != null,
            popMessages = popMessages.toList(),
            loadingProgress = loadingProgress,
            loadingTip = loadingTip,
            settings = settings,
            developerMode = developerMode,
            devStatus = devStatus,
            devStatusOk = devStatusOk,
            dialog = portCtrl.dialogState,
            battleResult = battleResult,
            upgrades = p.upgrades.copy(),
            ownedSkins = p.ownedSkins.toList(),
            equippedSkin = p.equippedSkin,
            portSkinStock = portCtrl.getPortSkinStock(world.currentPort),
            isNight = world.isNight(),
            isUltratumba = world.ultratumba,
            visitedPortsCount = world.visitedPorts.size,
            diceGame = tavernCtrl.diceState,
            captainGame = tavernCtrl.captainState,
            renderTick = renderTick
        )
    }
}
