package com.example.model

import androidx.compose.ui.graphics.Color

enum class GameState {
    MENU, LOADING, ROAMING, BATTLE, PORT, SINKING, MAP, DICE, CAPTAIN, RESULT
}

enum class MenuOverlay {
    NONE, SETTINGS, HOWTO, ABOUT
}

enum class PortSubScreen {
    MAIN, TAVERN, GAMES, MISSIONS, SHIPYARD, STYLES
}

data class UpgradeSpec(
    val key: String,
    val label: String,
    val icon: String,
    val max: Int,
    val cost: Int
)

data class PortDef(
    val name: String,
    val x: Float,
    val y: Float,
    val radius: Float,
    val type: String
)

data class ShipSkin(
    val id: String,
    val name: String,
    val rarity: String,
    val color: Color,
    val price: Int,
    val path: String,
    val spriteKey: String,
    val reqBigPort: Boolean = false,
    val reqNight: Boolean = false,
    val reqUltratumba: Boolean = false,
    val secret: Boolean = false
)

data class RumorDef(
    val text: String,
    val loc: String?,
    val near: String? = null,
    val kraken: Boolean = false
)

data class PlayerUpgrades(
    var sails: Int = 0,
    var hull: Int = 0,
    var cannons: Int = 0,
    var blades: Int = 0,
    var resistance: Int = 0,
    var frontCannon: Boolean = false,
    var rearCannon: Boolean = false
)

data class PlayerState(
    var gX: Float = 180f,
    var gY: Float = 0f,
    var angle: Float = (Math.PI / 2).toFloat(),
    var speed: Float = 0f,
    val baseMaxSpeed: Float = 1.9f,
    val accel: Float = 0.03f,
    var bounceX: Float = 0f,
    var bounceY: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var isSailing: Boolean = false,
    var savedPosX: Float = 180f,
    var savedPosY: Float = 0f,
    var savedPosBattleX: Float = 180f,
    var savedPosBattleY: Float = 0f,
    var gold: Int = 50,
    var rum: Int = 10,
    var reloadTimer: Int = 0,
    var mapCount: Int = 0,
    var rumConsumptionTimer: Int = 0,
    var spawnPort: String = "Desesperanza",
    var upgrades: PlayerUpgrades = PlayerUpgrades(),
    val ownedSkins: MutableList<String> = mutableListOf("original"),
    var equippedSkin: String = "original",
    var repairKits: Int = 0
) {
    fun maxSpeed(): Float = baseMaxSpeed + upgrades.sails * 0.4f
}

data class KrakenTentacle(
    val a: Float,
    val len: Float,
    var state: String = "idle", // idle, telegraph, slam, retract
    var t: Int = 0,
    var tx: Float = 0f,
    var ty: Float = 0f,
    var cool: Float = 60f
)

data class EnemyShip(
    var x: Float,
    var y: Float,
    var angle: Float,
    var hp: Float,
    var maxHp: Float,
    var size: Float,
    val type: String, // normal, med, big, hunter, ghost, kraken
    var reload: Float = 60f,
    var reloadP: Float = 120f,
    var canFlee: Boolean = true,
    var noEscape: Boolean = false,
    var speed: Float = 0.8f,
    var ai: String = "sail", // sail, approach, avoid, flee, skirmish
    var aiTimer: Float = 240f,
    var wanderA: Float = 0f,
    var orbitDir: Int = 1,
    var bai: String = "fight",
    var baiTimer: Float = 240f,
    var detectedPlayer: Boolean = false,
    var chase: Boolean = false,
    var fleeFrom: EnemyShip? = null,
    var foe: EnemyShip? = null,
    var threeWay: Boolean = false,
    var skDir: Int = 1,
    var bounceX: Float = 0f,
    var bounceY: Float = 0f,
    var ramCD: Int = 0,
    var buffed: Boolean = false,
    var bounty: Boolean = false,
    var huntTarget: Boolean = false,
    var targetId: Int = 0,
    // Kraken specific
    var phase: Int = 1,
    var tentacles: MutableList<KrakenTentacle> = mutableListOf(),
    var grabStage: Int = 0,
    var resurrect: Int = 0
)

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Int,
    val hostile: Boolean,
    val damage: Float = 10f,
    val npc: Boolean = false,
    val target: EnemyShip? = null
)

data class Island(val x: Float, val y: Float, val radius: Float)
data class Rock(val x: Float, val y: Float, val size: Float)

data class TreasureSite(
    val x: Float,
    val y: Float,
    var active: Boolean = true,
    val radius: Float = 100f,
    var missionLoot: Boolean = false
)

data class Wreck(
    val x: Float,
    val y: Float,
    var angle: Float,
    var state: String = "uninspected", // emerging, uninspected, sinking
    val type: String? = null,
    val rumor: Boolean = false,
    var born: Double = 0.0,
    var alpha: Float = 1f,
    var scale: Float = 1f
)

data class SinkingShip(
    val x: Float,
    val y: Float,
    var angle: Float,
    val size: Float,
    val type: String,
    var alpha: Float = 1f,
    var scale: Float = 1f,
    val becomesWreck: Boolean = false
)

data class Seagull(
    var x: Float = 0f,
    var y: Float = 0f,
    var angle: Float = 0f,
    var cruise: Float = 1.3f,
    var size: Float = 20f,
    var state: String = "wander",
    var timer: Float = 240f,
    var offA: Float = 0f,
    var offD: Float = 180f,
    var circR: Float = 200f,
    var circDir: Int = 1
)

data class WakeParticle(val x: Float, val y: Float, var life: Float, val size: Float)
data class ExplosionParticle(var x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float, var life: Float, val color: Color)
data class WaveDot(val x: Float, val y: Float, val offset: Float)

data class StormState(
    var x: Float,
    var y: Float,
    val eyeR: Float = 2500f,
    val strongR: Float = 11000f,
    val vx: Float,
    val vy: Float,
    var life: Int,
    var dmgT: Int = 0,
    var zone: String? = null
)

data class MissionLoot(val gold: Int, val rum: Int, val maps: Int)

data class Mission(
    val kind: String, // cargamento, caza, botin, pasajero
    var originPort: String,
    val dest: String = "",
    val returnPort: String = "",
    val dist: Int = 0,
    val itemName: String = "",
    val name: String = "",
    val ship: String = "med",
    val targetId: Int = 0,
    val reward: Int = 100,
    val stolenLoot: MissionLoot? = null,
    var collected: Boolean = false,
    var sunk: Boolean = false,
    var deadline: Int? = null,
    var warned1Day: Boolean = false,
    var siteX: Float? = null,
    var siteY: Float? = null
)

data class BountyState(var timer: Int, val kind: String) // hunter | big

data class RumorMark(val x: Float, val y: Float, val fake: Boolean)
data class Destination(val x: Float, val y: Float, val hunt: Boolean = false)

data class PopMessage(
    val id: Long,
    val text: String,
    val color: Color,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class AudioSettings(
    val music: Boolean = true,
    val ambient: Boolean = true,
    val sound: Boolean = true,
    val vibrate: Boolean = true
)

data class BattleResultInfo(
    val win: Boolean,
    val escaped: Boolean,
    val whoEscaped: String?,
    val gold: Int,
    val rum: Int,
    val maps: Int,
    val winMsg: String,
    val lostGold: Int
)

data class ContextAction(
    val label: String,
    val onInvoke: () -> Unit
)

data class DialogModalState(
    val visible: Boolean = false,
    val text: String = "",
    val pendingRumor: RumorDef? = null
)

// === DADO MENTIROSO ===
data class TavernBet(val type: String, val amount: Int, val label: String)
data class DiceBid(val qty: Int, val face: Int, val by: String)
data class DiceRevealInfo(
    val challenger: String,
    val bid: DiceBid,
    val total: Int,
    val bidWasTrue: Boolean,
    val loser: String
)
data class TavernRumorResult(val text: String, val marked: Boolean)
data class DiceWinSummary(
    val won: Boolean,
    val prize: Int = 0,
    val lost: Int = 0,
    val type: String = "gold",
    val rumor: TavernRumorResult? = null
)
data class DiceGameState(
    val phase: String = "bet", // bet, playerTurn, pirateTurn, reveal, gameover
    val bet: TavernBet? = null,
    val playerDice: List<Int> = emptyList(),
    val pirateDice: List<Int> = emptyList(),
    val currentBid: DiceBid? = null,
    val selQty: Int = 1,
    val selFace: Int = 2,
    val pirateMsg: String = "",
    val revealInfo: DiceRevealInfo? = null,
    val winSummary: DiceWinSummary? = null,
    val rolling: Boolean = false
)

// === LA QUILLA BAJA ===
data class CaptainColorDef(
    val id: String,
    val name: String,
    val suit: String,
    val color: Color,
    val textColor: Color,
    val valColor: Color
)
data class CaptainTokenDef(val id: String, val label: String, val icon: String)
data class CaptainCard(
    val kind: String, // num | special
    val colorId: String = "",
    val value: Int = 0,
    val special: String = "", // mystery | skull | compass
    val icon: String = "",
    val title: String = "",
    val desc: String = ""
)
data class CaptainPlayerState(
    val name: String,
    val token: CaptainTokenDef,
    val bets: Map<String, Int> = emptyMap(),
    val hand: List<CaptainCard> = emptyList()
)
data class CaptainSlotState(
    val def: CaptainColorDef,
    val value: Int? = null,
    val alive: Boolean = true,
    val bets: Int = 0
)
data class CaptainWinSummary(
    val humanWon: Boolean,
    val soloWin: Boolean,
    val prize: Int,
    val lost: Int,
    val type: String,
    val scores: List<Int>,
    val deckEmpty: Boolean,
    val rumor: TavernRumorResult?
)
data class CaptainGameState(
    val active: Boolean = false,
    val phase: String = "betSelect", // betSelect, initBet, turn, roundEnd, over
    val turnStep: String = "bet",    // bet, play
    val bet: TavernBet? = null,
    val round: Int = 1,
    val turn: Int = 0,
    val initBetsDone: Int = 0,
    val deckSize: Int = 0,
    val players: List<CaptainPlayerState> = emptyList(),
    val slots: List<CaptainSlotState> = emptyList(),
    val selectedSpecialIdx: Int? = null,
    val elimCandidateId: String? = null,
    val message: String = "",
    val winners: List<String> = emptyList(),
    val winSummary: CaptainWinSummary? = null,
    val busy: Boolean = false
)

data class HudSnapshot(
    val state: GameState = GameState.MENU,
    val menuOverlay: MenuOverlay = MenuOverlay.NONE,
    val portSubScreen: PortSubScreen = PortSubScreen.MAIN,
    val currentPort: PortDef? = null,
    val portMsg: String? = null,
    val portMsgColor: Color = Color(0xFFF39C12),
    val offeredMissions: List<Mission> = emptyList(),
    val activeMission: Mission? = null,
    val showStealCargo: Boolean = false,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val gold: Int = 50,
    val rum: Int = 10,
    val mapCount: Int = 0,
    val repairKits: Int = 0,
    val repairKitCdSec: Int = 0,
    val isSailing: Boolean = false,
    val showFireControls: Boolean = false,
    val hasFrontCannon: Boolean = false,
    val hasRearCannon: Boolean = false,
    val isReloading: Boolean = false,
    val actionLabel: String? = null,
    val hasDestination: Boolean = false,
    val popMessages: List<PopMessage> = emptyList(),
    val loadingProgress: Float = 0f,
    val loadingTip: String = "",
    val settings: AudioSettings = AudioSettings(),
    val developerMode: Boolean = false,
    val devStatus: String = "",
    val devStatusOk: Boolean = true,
    val dialog: DialogModalState = DialogModalState(),
    val battleResult: BattleResultInfo? = null,
    val upgrades: PlayerUpgrades = PlayerUpgrades(),
    val ownedSkins: List<String> = listOf("original"),
    val equippedSkin: String = "original",
    val portSkinStock: List<String> = emptyList(),
    val isNight: Boolean = false,
    val isUltratumba: Boolean = false,
    val visitedPortsCount: Int = 0,
    val diceGame: DiceGameState = DiceGameState(),
    val captainGame: CaptainGameState = CaptainGameState(),
    val renderTick: Long = 0L
)
