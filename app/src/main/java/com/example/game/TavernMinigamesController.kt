package com.example.game

import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class TavernMinigamesController(
    private val scope: CoroutineScope,
    private val getPlayer: () -> PlayerState,
    private val getCurrentPort: () -> PortDef?,
    private val onGrantRumor: () -> TavernRumorResult,
    private val onSaveSilent: () -> Unit,
    private val onSfx: (String) -> Unit,
    private val onPlayMusic: (String) -> Unit,
    private val onPlayDayNightMusic: () -> Unit,
    private val onShowMsg: (String, androidx.compose.ui.graphics.Color) -> Unit,
    private val onEmit: () -> Unit,
    private val onReturnToPort: (String?, androidx.compose.ui.graphics.Color?) -> Unit
) {
    var diceState: DiceGameState = DiceGameState()
        private set

    var captainState: CaptainGameState = CaptainGameState()
        private set

    private var diceAiJob: Job? = null
    private var diceRollJob: Job? = null
    private val captainJobs = mutableListOf<Job>()
    private var captainDeck = mutableListOf<CaptainCard>()

    fun getPortBets(): List<TavernBet> {
        val port = getCurrentPort()
        return if (port != null && port.name == "Desesperanza") {
            listOf(
                TavernBet("gold", 1, "1 Oro"),
                TavernBet("gold", 5, "5 Oro"),
                TavernBet("gold", 10, "10 Oro"),
                TavernBet("rum", 10, "10 Ron")
            )
        } else {
            listOf(
                TavernBet("gold", 100, "100 Oro"),
                TavernBet("gold", 200, "200 Oro"),
                TavernBet("gold", 500, "500 Oro"),
                TavernBet("gold", 1000, "1.000 Oro"),
                TavernBet("gold", 5000, "5.000 Oro"),
                TavernBet("gold", 10000, "10.000 Oro")
            )
        }
    }

    fun canAffordBet(b: TavernBet): Boolean {
        val p = getPlayer()
        return if (b.type == "rum") p.rum >= b.amount else p.gold >= b.amount
    }

    // =====================================================================
    // DADO MENTIROSO
    // =====================================================================
    fun openDiceGame() {
        clearDiceTimers()
        diceState = DiceGameState(phase = "bet")
        onEmit()
    }

    fun closeDiceOverlay() {
        clearDiceTimers()
    }

    private fun clearDiceTimers() {
        diceAiJob?.cancel()
        diceAiJob = null
        diceRollJob?.cancel()
        diceRollJob = null
    }

    fun startDiceMatch(idx: Int) {
        val bets = getPortBets()
        val b = bets.getOrNull(idx) ?: return
        if (!canAffordBet(b)) {
            onShowMsg(
                if (b.type == "rum") "No tienes suficiente ron" else "No tienes suficiente oro",
                androidx.compose.ui.graphics.Color(0xFFE74C3C)
            )
            return
        }
        val p = getPlayer()
        if (b.type == "rum") p.rum -= b.amount else p.gold -= b.amount
        onSaveSilent()
        onSfx("coin")
        diceState = diceState.copy(
            bet = b,
            playerDice = List(5) { 1 },
            pirateDice = List(5) { 1 }
        )
        startDiceRound("player")
    }

    private fun rollArray(n: Int): List<Int> = List(n) { Random.nextInt(1, 7) }

    private fun startDiceRound(starter: String) {
        clearDiceTimers()
        val pDice = rollArray(diceState.playerDice.size)
        val eDice = rollArray(diceState.pirateDice.size)
        onSfx("bump")
        diceState = diceState.copy(
            playerDice = pDice,
            pirateDice = eDice,
            currentBid = null,
            revealInfo = null,
            rolling = true,
            phase = if (starter == "player") "playerTurn" else "pirateTurn",
            selQty = 1,
            selFace = 2,
            pirateMsg = if (starter == "player") {
                "\"Empiezas tú, marinero. Haz tu apuesta.\""
            } else {
                "\"Me toca abrir la ronda... veamos qué sale.\""
            }
        )
        onEmit()
        diceRollJob = scope.launch {
            delay(460)
            diceState = diceState.copy(rolling = false)
            onEmit()
        }
        if (starter != "player") {
            diceAiJob = scope.launch {
                delay(1100)
                pirateTurn()
            }
        }
    }

    fun isValidDiceBid(qty: Int, face: Int, prev: DiceBid?): Boolean {
        val totalDice = diceState.playerDice.size + diceState.pirateDice.size
        if (qty < 1 || qty > totalDice || face < 1 || face > 6) return false
        if (prev == null) return true
        if (prev.face != 1 && face == 1) {
            return qty >= ceil(prev.qty / 2.0).toInt()
        }
        if (prev.face == 1 && face != 1) {
            return qty >= prev.qty * 2 + 1
        }
        return qty > prev.qty || (qty == prev.qty && face > prev.face)
    }

    private fun defaultNextBid(prev: DiceBid?): Pair<Int, Int> {
        val totalDice = diceState.playerDice.size + diceState.pirateDice.size
        if (prev == null) return 1 to 2
        for (q in 1..totalDice) {
            for (f in 2..6) {
                if (isValidDiceBid(q, f, prev)) return q to f
            }
            if (isValidDiceBid(q, 1, prev)) return q to 1
        }
        return prev.qty to prev.face
    }

    fun adjustDiceQty(delta: Int) {
        if (diceState.phase != "playerTurn") return
        val totalDice = diceState.playerDice.size + diceState.pirateDice.size
        val next = (diceState.selQty + delta).coerceIn(1, max(1, totalDice))
        diceState = diceState.copy(selQty = next)
        onEmit()
    }

    fun selectDiceFace(face: Int) {
        if (diceState.phase != "playerTurn") return
        diceState = diceState.copy(selFace = face)
        onEmit()
    }

    fun playerRaiseBid() {
        if (diceState.phase != "playerTurn") return
        if (!isValidDiceBid(diceState.selQty, diceState.selFace, diceState.currentBid)) return
        val bid = DiceBid(diceState.selQty, diceState.selFace, "player")
        onSfx("bump")
        diceState = diceState.copy(
            currentBid = bid,
            phase = "pirateTurn",
            pirateMsg = "\"Hmm... déjame pensar...\""
        )
        onEmit()
        diceAiJob = scope.launch {
            delay(1050)
            pirateTurn()
        }
    }

    private fun countMatchingDice(arr: List<Int>, face: Int): Int {
        return arr.count { v -> if (face == 1) v == 1 else (v == face || v == 1) }
    }

    private fun pirateTurn() {
        if (diceState.phase != "pirateTurn") return
        val totalDice = diceState.playerDice.size + diceState.pirateDice.size
        val prev = diceState.currentBid

        val legal = mutableListOf<Pair<Int, Int>>()
        for (q in 1..totalDice) {
            for (f in 1..6) {
                if (isValidDiceBid(q, f, prev)) legal.add(q to f)
            }
        }

        if (prev != null) {
            val own = countMatchingDice(diceState.pirateDice, prev.face)
            val unknown = diceState.playerDice.size
            val expected = own + unknown * (if (prev.face == 1) 1.0 / 6.0 else 2.0 / 6.0)
            val diff = prev.qty - expected
            val challengeProb = when {
                legal.isEmpty() || prev.qty > totalDice -> 1.0
                diff > 1.3 -> 0.88
                diff > 0.6 -> 0.58
                diff > 0.1 -> 0.28
                else -> 0.08
            }
            if (Random.nextDouble() < challengeProb) {
                challengeDiceBid("pirate")
                return
            }
        }

        val bluff = Random.nextDouble() < 0.24
        var best = legal.firstOrNull() ?: (1 to 2)
        var bestScore = -999.0
        for (cand in legal) {
            val own = countMatchingDice(diceState.pirateDice, cand.second)
            val unknown = diceState.playerDice.size
            val exp = own + unknown * (if (cand.second == 1) 1.0 / 6.0 else 2.0 / 6.0)
            var score = (exp - cand.first) * 3.0 - cand.first * 0.4
            if (bluff && own == 0) score += 2.2
            score += (Random.nextDouble() - 0.5) * 1.4
            if (score > bestScore) {
                bestScore = score
                best = cand
            }
        }

        val newBid = DiceBid(best.first, best.second, "pirate")
        val next = defaultNextBid(newBid)
        val taunt = GameConstants.PIRATE_TAUNTS.random()
        val faceName = GameConstants.FACE_NAMES[best.second] ?: ""
        onSfx("bump")
        diceState = diceState.copy(
            currentBid = newBid,
            phase = "playerTurn",
            selQty = next.first,
            selFace = next.second,
            pirateMsg = "\"Apuesto ${best.first} de $faceName. $taunt\""
        )
        onEmit()
    }

    fun challengeDiceBid(challenger: String) {
        val bid = diceState.currentBid ?: return
        clearDiceTimers()
        val pCount = countMatchingDice(diceState.playerDice, bid.face)
        val eCount = countMatchingDice(diceState.pirateDice, bid.face)
        val total = pCount + eCount
        val bidWasTrue = total >= bid.qty
        val loser = if (bidWasTrue) challenger else bid.by
        onSfx("hit")
        diceState = diceState.copy(
            phase = "reveal",
            revealInfo = DiceRevealInfo(challenger, bid, total, bidWasTrue, loser)
        )
        onEmit()
    }

    fun continueAfterReveal() {
        val rev = diceState.revealInfo ?: return
        if (diceState.phase != "reveal") return
        val pDice = diceState.playerDice.toMutableList()
        val eDice = diceState.pirateDice.toMutableList()
        if (rev.loser == "player") {
            if (pDice.isNotEmpty()) pDice.removeAt(pDice.lastIndex)
        } else {
            if (eDice.isNotEmpty()) eDice.removeAt(eDice.lastIndex)
        }
        diceState = diceState.copy(playerDice = pDice, pirateDice = eDice)
        if (pDice.isEmpty() || eDice.isEmpty()) {
            finishDiceMatch(eDice.isEmpty())
            return
        }
        startDiceRound(rev.loser)
    }

    private fun finishDiceMatch(playerWon: Boolean) {
        val b = diceState.bet ?: return
        val p = getPlayer()
        val summary = if (playerWon) {
            val prize = b.amount * 2
            if (b.type == "rum") p.rum += prize else p.gold += prize
            onSfx("coin")
            val rumor = if (Random.nextDouble() < 0.45) onGrantRumor() else null
            DiceWinSummary(won = true, prize = prize, type = b.type, rumor = rumor)
        } else {
            onSfx("sink")
            DiceWinSummary(won = false, lost = b.amount, type = b.type)
        }
        onSaveSilent()
        diceState = diceState.copy(phase = "gameover", winSummary = summary)
        onEmit()
    }

    fun surrenderDiceConfirmed() {
        clearDiceTimers()
        onReturnToPort("🏳️ Te rendiste y perdiste la apuesta.", androidx.compose.ui.graphics.Color(0xFFE74C3C))
    }

    fun exitDiceToTavern() {
        clearDiceTimers()
        onReturnToPort(null, null)
    }

    // =====================================================================
    // LA QUILLA BAJA (3 JUGADORES)
    // =====================================================================
    private fun clearCaptainTimers() {
        captainJobs.forEach { it.cancel() }
        captainJobs.clear()
    }

    private fun scheduleCaptain(ms: Long, block: () -> Unit) {
        val job = scope.launch {
            delay(ms)
            if (captainState.active) block()
        }
        captainJobs.add(job)
    }

    private fun buildCaptainDeck(): MutableList<CaptainCard> {
        val deck = mutableListOf<CaptainCard>()
        for (c in GameConstants.CAPTAIN_COLORS) {
            for (v in 1..7) {
                deck.add(CaptainCard(kind = "num", colorId = c.id, value = v))
            }
        }
        repeat(3) {
            deck.add(CaptainCard(kind = "special", special = "mystery", icon = "❓", title = "MISTERIO", desc = "Azar 1-7"))
            deck.add(CaptainCard(kind = "special", special = "skull", icon = "💀", title = "CALAVERA", desc = "Valor 0"))
        }
        repeat(2) {
            deck.add(CaptainCard(kind = "special", special = "compass", icon = "🧭", title = "BRÚJULA", desc = "Mezcla valores"))
        }
        deck.shuffle()
        return deck
    }

    fun openCaptainGame() {
        clearCaptainTimers()
        onPlayMusic("quillaBaja")
        captainState = CaptainGameState(active = true, phase = "betSelect")
        onEmit()
    }

    fun closeCaptainOverlay(keepMusic: Boolean = false) {
        val wasActive = captainState.active
        clearCaptainTimers()
        captainState = CaptainGameState(active = false)
        if (wasActive && !keepMusic) {
            onPlayDayNightMusic()
        }
    }

    fun surrenderCaptainConfirmed() {
        closeCaptainOverlay()
        onReturnToPort("🏳️ Abandonaste la mesa y perdiste la apuesta.", androidx.compose.ui.graphics.Color(0xFFE74C3C))
    }

    fun exitCaptainToTavern() {
        closeCaptainOverlay()
        onReturnToPort(null, null)
    }

    fun startCaptainMatch(idx: Int) {
        val bets = getPortBets()
        val b = bets.getOrNull(idx) ?: return
        if (!canAffordBet(b)) {
            onShowMsg(
                if (b.type == "rum") "No tienes suficiente ron" else "No tienes suficiente oro",
                androidx.compose.ui.graphics.Color(0xFFE74C3C)
            )
            return
        }
        val p = getPlayer()
        if (b.type == "rum") p.rum -= b.amount else p.gold -= b.amount
        onSaveSilent()
        onSfx("coin")

        captainDeck = buildCaptainDeck()
        val players = GameConstants.CAPTAIN_NAMES.mapIndexed { i, name ->
            CaptainPlayerState(name = name, token = GameConstants.CAPTAIN_TOKENS[i])
        }
        val slots = GameConstants.CAPTAIN_COLORS.map { CaptainSlotState(def = it) }

        captainState = CaptainGameState(
            active = true,
            phase = "initBet",
            turnStep = "bet",
            bet = b,
            round = 1,
            turn = 0,
            initBetsDone = 0,
            deckSize = captainDeck.size,
            players = players,
            slots = slots,
            message = "Apuesta inicial (antes de repartir): coloca 1 moneda de Oro en el naipe de tu elección.",
            busy = false
        )
        onEmit()
    }

    private fun aliveSlots() = captainState.slots.filter { it.alive }
    private fun availableBetSlots() = aliveSlots().filter { it.bets < 4 }

    private fun placeToken(playerIdx: Int, colorId: String): Boolean {
        val slots = captainState.slots.toMutableList()
        val sIdx = slots.indexOfFirst { it.def.id == colorId && it.alive && it.bets < 4 }
        if (sIdx < 0) return false
        slots[sIdx] = slots[sIdx].copy(bets = slots[sIdx].bets + 1)

        val players = captainState.players.toMutableList()
        val pl = players[playerIdx]
        val newBets = pl.bets.toMutableMap()
        newBets[colorId] = (newBets[colorId] ?: 0) + 1
        players[playerIdx] = pl.copy(bets = newBets)

        captainState = captainState.copy(slots = slots, players = players)
        onSfx("coin")
        return true
    }

    fun captainTurnBetHuman(colorId: String) {
        if (!captainState.active || captainState.busy) return
        if (captainState.phase == "initBet" && captainState.turn == 0) {
            if (!placeToken(0, colorId)) return
            val cName = captainState.slots.first { it.def.id == colorId }.def.name
            captainState = captainState.copy(
                initBetsDone = captainState.initBetsDone + 1,
                message = "Apuesta inicial: pusiste 1 moneda de Oro en $cName.",
                busy = true,
                turn = 1
            )
            onEmit()
            scheduleCaptain(620) {
                captainState = captainState.copy(busy = false)
                stepInitialBotBet()
            }
            return
        }
        if (captainState.phase == "turn" && captainState.turn == 0 && captainState.turnStep == "bet") {
            if (!placeToken(0, colorId)) return
            val cName = captainState.slots.first { it.def.id == colorId }.def.name
            captainState = captainState.copy(
                turnStep = "play",
                message = "Apostaste 1 Oro en $cName. Paso 2/2: Juega 1 carta de tu mano."
            )
            onEmit()
        }
    }

    private fun stepInitialBotBet() {
        if (!captainState.active || captainState.phase != "initBet") return
        if (captainState.initBetsDone >= 3) {
            dealInitialHands()
            return
        }
        val idx = captainState.turn
        val options = availableBetSlots()
        val chosen = options.randomOrNull()
        var msg = captainState.message
        var done = captainState.initBetsDone
        if (chosen != null && placeToken(idx, chosen.def.id)) {
            done++
            val p = captainState.players[idx]
            msg = "Apuesta inicial: ${p.name} (${p.token.label}) apostó en ${chosen.def.name}."
        }
        captainState = captainState.copy(initBetsDone = done, message = msg)
        onEmit()
        if (done >= 3) {
            scheduleCaptain(720) { dealInitialHands() }
        } else {
            captainState = captainState.copy(turn = (idx + 1) % 3)
            scheduleCaptain(620) { stepInitialBotBet() }
        }
    }

    private fun dealInitialHands() {
        if (!captainState.active) return
        val hands = List(3) { mutableListOf<CaptainCard>() }
        repeat(5) {
            for (i in 0..2) {
                if (captainDeck.isNotEmpty()) {
                    hands[i].add(captainDeck.removeAt(captainDeck.lastIndex))
                }
            }
        }
        val updatedPlayers = captainState.players.mapIndexed { i, pl -> pl.copy(hand = hands[i]) }
        onSfx("bump")
        captainState = captainState.copy(
            phase = "turn",
            round = 1,
            turn = 0,
            busy = false,
            deckSize = captainDeck.size,
            players = updatedPlayers,
            message = "Cartas repartidas (5 por jugador). ¡Comienza la Ronda 1!"
        )
        onEmit()
        scheduleCaptain(650) { startCaptainTurn() }
    }

    fun captainHasUsableCard(p: CaptainPlayerState): Boolean {
        val aliveIds = aliveSlots().map { it.def.id }.toSet()
        return p.hand.any { it.kind == "special" || it.colorId in aliveIds }
    }

    private fun startCaptainTurn() {
        if (!captainState.active || captainState.phase != "turn") return
        val deckEmpty = captainDeck.isEmpty()
        val allHandsEmpty = captainState.players.all { it.hand.isEmpty() }
        val anyUsable = captainState.players.any { captainHasUsableCard(it) }
        if (allHandsEmpty || (deckEmpty && !anyUsable)) {
            finishCaptainByDeckEmpty()
            return
        }

        val canBet = availableBetSlots().isNotEmpty()
        captainState = captainState.copy(selectedSpecialIdx = null)
        if (captainState.turn == 0) {
            captainState = captainState.copy(
                busy = false,
                turnStep = if (canBet) "bet" else "play",
                message = if (canBet) {
                    "Ronda ${captainState.round} · Paso 1/2: Apuesta 1 moneda de Oro en cualquier naipe activo."
                } else {
                    "Todos los naipes están llenos (4/4). Paso 2/2: Juega 1 carta de tu mano."
                }
            )
            onEmit()
        } else {
            captainState = captainState.copy(
                busy = true,
                turnStep = if (canBet) "bet" else "play"
            )
            onEmit()
            val botIdx = captainState.turn
            scheduleCaptain(560) { botExecuteTurn(botIdx) }
        }
    }

    fun captainSelectHumanCard(index: Int) {
        if (!captainState.active || captainState.phase != "turn" || captainState.turn != 0 || captainState.busy) return
        if (captainState.turnStep != "play") {
            captainState = captainState.copy(message = "⚠️ Primero cumple el Paso 1: apuesta 1 moneda de Oro en un naipe activo.")
            onEmit()
            return
        }
        val p = captainState.players[0]
        val card = p.hand.getOrNull(index) ?: return

        if (!captainHasUsableCard(p)) {
            val deadColor = GameConstants.CAPTAIN_COLORS.find { it.id == card.colorId }
            val newHand = p.hand.toMutableList().apply { removeAt(index) }
            val players = captainState.players.toMutableList().apply { set(0, p.copy(hand = newHand)) }
            onSfx("bump")
            captainState = captainState.copy(
                players = players,
                message = "Descartaste ${deadColor?.name ?: "una carta muerta"} por no tener jugadas válidas."
            )
            completeTurnAfterCard(0, isCompass = false)
            return
        }

        if (card.kind == "special") {
            if (card.special == "compass") {
                captainState = captainState.copy(selectedSpecialIdx = null)
                if (applyCardToTable(0, index, null)) {
                    completeTurnAfterCard(0, isCompass = true)
                }
                return
            }
            val newSel = if (captainState.selectedSpecialIdx == index) null else index
            captainState = captainState.copy(
                selectedSpecialIdx = newSel,
                message = if (newSel != null) "${card.icon} Toca un naipe activo de la mesa para aplicar ${card.title}." else "Paso 2/2: Elige una carta de tu mano."
            )
            onEmit()
            return
        }

        captainState = captainState.copy(selectedSpecialIdx = null)
        if (applyCardToTable(0, index, card.colorId)) {
            completeTurnAfterCard(0, isCompass = false)
        }
    }

    fun captainTargetSlot(colorId: String) {
        if (!captainState.active || captainState.phase != "turn" || captainState.turn != 0 || captainState.busy) return
        val idx = captainState.selectedSpecialIdx ?: return
        if (captainState.turnStep != "play") return
        captainState = captainState.copy(selectedSpecialIdx = null)
        if (applyCardToTable(0, idx, colorId)) {
            completeTurnAfterCard(0, isCompass = false)
        }
    }

    private fun applyCardToTable(playerIdx: Int, cardIndex: Int, targetColorId: String?): Boolean {
        val players = captainState.players.toMutableList()
        val p = players[playerIdx]
        val card = p.hand.getOrNull(cardIndex) ?: return false
        val slots = captainState.slots.toMutableList()

        if (card.kind == "num") {
            val sIdx = slots.indexOfFirst { it.def.id == card.colorId && it.alive }
            if (sIdx < 0) return false
            val slot = slots[sIdx]
            val prev = slot.value
            slots[sIdx] = slot.copy(value = card.value)
            val newHand = p.hand.toMutableList().apply { removeAt(cardIndex) }
            players[playerIdx] = p.copy(hand = newHand)
            onSfx("bump")
            val msg = if (prev != null) {
                "${p.name} sustituyó ${slot.def.name} ($prev → ${card.value})."
            } else {
                "${p.name} colocó ${slot.def.name} · ${card.value}."
            }
            captainState = captainState.copy(players = players, slots = slots, message = msg)
            return true
        }

        if (card.special == "mystery") {
            val sIdx = slots.indexOfFirst { it.def.id == targetColorId && it.alive }
            if (sIdx < 0) return false
            val slot = slots[sIdx]
            val prev = slot.value
            val rolled = Random.nextInt(1, 8)
            slots[sIdx] = slot.copy(value = rolled)
            val newHand = p.hand.toMutableList().apply { removeAt(cardIndex) }
            players[playerIdx] = p.copy(hand = newHand)
            onSfx("coin")
            val suffix = if (prev != null) " ($prev → $rolled)" else " y reveló $rolled"
            captainState = captainState.copy(
                players = players,
                slots = slots,
                message = "❓ ${p.name} jugó Carta Misteriosa en ${slot.def.name}$suffix!"
            )
            return true
        }

        if (card.special == "skull") {
            val sIdx = slots.indexOfFirst { it.def.id == targetColorId && it.alive }
            if (sIdx < 0) return false
            val slot = slots[sIdx]
            val prev = slot.value
            slots[sIdx] = slot.copy(value = 0)
            val newHand = p.hand.toMutableList().apply { removeAt(cardIndex) }
            players[playerIdx] = p.copy(hand = newHand)
            onSfx("hit")
            val suffix = if (prev != null) " ($prev → 0)" else " (valor 0)"
            captainState = captainState.copy(
                players = players,
                slots = slots,
                message = "💀 ${p.name} usó Calavera Maldita en ${slot.def.name}$suffix."
            )
            return true
        }

        if (card.special == "compass") {
            val valuedIndices = slots.indices.filter { slots[it].alive && slots[it].value != null }
            if (valuedIndices.size >= 2) {
                val vals = valuedIndices.map { slots[it].value!! }.shuffled()
                valuedIndices.forEachIndexed { i, slotIndex ->
                    slots[slotIndex] = slots[slotIndex].copy(value = vals[i])
                }
            }
            val newHand = p.hand.toMutableList().apply { removeAt(cardIndex) }
            players[playerIdx] = p.copy(hand = newHand)
            onSfx("bump")
            captainState = captainState.copy(
                players = players,
                slots = slots,
                message = "🧭 ${p.name} usó Brújula del Caos y mezcló los valores en mesa."
            )
            return true
        }

        return false
    }

    private fun botChooseBet(botIdx: Int): String? {
        val options = availableBetSlots()
        if (options.isEmpty()) return null
        val p = captainState.players[botIdx]
        val handStrength = mutableMapOf<String, Double>()
        for (card in p.hand) {
            if (card.kind == "num") {
                handStrength[card.colorId] = (handStrength[card.colorId] ?: 0.0) + (card.value - 3.6)
            }
        }
        var best = options[0]
        var bestScore = Double.NEGATIVE_INFINITY
        for (c in options) {
            val own = p.bets[c.def.id] ?: 0
            val rivals = c.bets - own
            val str = handStrength[c.def.id] ?: 0.0
            val tableFactor = when (c.value) {
                null -> 0.35
                0 -> -3.5
                else -> (c.value - 3.5) * 0.85
            }
            val spreadFactor = if (own >= 2) -(own - 1) * 1.9 else if (own == 1) -0.3 else 0.45
            val mixedBonus = if (rivals >= 1 && c.bets <= 3) 0.7 else 0.0
            val score = str * 0.6 + tableFactor + spreadFactor + mixedBonus + Random.nextDouble() * 1.4
            if (score > bestScore) {
                bestScore = score
                best = c
            }
        }
        return best.def.id
    }

    private fun botChooseMove(botIdx: Int): Pair<Int, String?>? {
        val p = captainState.players[botIdx]
        val alive = aliveSlots()
        val emptyCount = alive.count { it.value == null }
        var bestMove: Pair<Int, String?>? = null
        var bestScore = Double.NEGATIVE_INFINITY

        p.hand.forEachIndexed { index, card ->
            if (card.kind == "num") {
                val c = alive.find { it.def.id == card.colorId } ?: return@forEachIndexed
                val own = p.bets[c.def.id] ?: 0
                val rivals = c.bets - own
                val triggerBonus = if (emptyCount == 1 && c.value == null && card.value <= 3 && rivals > own) 2.5 else 0.0
                val prevBonus = if (c.value != null) {
                    if (own > rivals && card.value > c.value) 1.4 else if (rivals > own && card.value < c.value) 1.4 else -0.4
                } else 0.4
                val score = (own - rivals * 0.85) * (card.value - 3.8) + card.value * 0.4 + prevBonus + triggerBonus + Random.nextDouble() * 1.1
                if (score > bestScore) {
                    bestScore = score
                    bestMove = index to c.def.id
                }
            } else if (card.special == "skull") {
                for (c in alive) {
                    val own = p.bets[c.def.id] ?: 0
                    val rivals = c.bets - own
                    val triggerBonus = if (emptyCount == 1 && c.value == null && rivals > own) 3.2 else 0.0
                    val score = (rivals - own * 1.7) * 2.3 + (c.value?.times(0.45) ?: 0.6) + triggerBonus + Random.nextDouble()
                    if (score > bestScore) {
                        bestScore = score
                        bestMove = index to c.def.id
                    }
                }
            } else if (card.special == "mystery") {
                for (c in alive) {
                    val own = p.bets[c.def.id] ?: 0
                    val rivals = c.bets - own
                    val rescueBonus = if (own > 0 && c.value != null && c.value <= 2) (3 - c.value) * 2.1 else 0.0
                    val score = (own - rivals * 0.7) * 0.9 + rescueBonus + (if (c.value == null) 0.5 else 0.0) + Random.nextDouble()
                    if (score > bestScore) {
                        bestScore = score
                        bestMove = index to c.def.id
                    }
                }
            } else if (card.special == "compass") {
                val valued = alive.filter { it.value != null }
                var dangerOwn = 0
                if (valued.size >= 2) {
                    val minV = valued.minOf { it.value!! }
                    valued.forEach { if (it.value == minV) dangerOwn += (p.bets[it.def.id] ?: 0) }
                }
                val score = dangerOwn * 2.4 + 0.6 + Random.nextDouble() * 1.2
                if (score > bestScore) {
                    bestScore = score
                    bestMove = index to null
                }
            }
        }
        return bestMove
    }

    private fun botExecuteTurn(botIdx: Int) {
        if (!captainState.active || captainState.phase != "turn" || captainState.turn != botIdx) return
        val p = captainState.players[botIdx]
        val betColorId = botChooseBet(botIdx)
        val msg = if (betColorId != null && placeToken(botIdx, betColorId)) {
            val cName = captainState.slots.first { it.def.id == betColorId }.def.name
            "${p.name} (${p.token.label}) apostó 1 moneda en $cName."
        } else {
            "${p.name} omite apuesta (naipes llenos) y prepara su carta..."
        }
        captainState = captainState.copy(turnStep = "play", message = msg)
        onEmit()

        scheduleCaptain(640) {
            if (!captainState.active || captainState.phase != "turn") return@scheduleCaptain
            val move = botChooseMove(botIdx)
            var isCompass = false
            if (move != null) {
                val card = captainState.players[botIdx].hand.getOrNull(move.first)
                isCompass = card?.special == "compass"
                applyCardToTable(botIdx, move.first, move.second)
            } else {
                val players = captainState.players.toMutableList()
                val pl = players[botIdx]
                if (pl.hand.isNotEmpty()) {
                    val newHand = pl.hand.toMutableList().apply { removeAt(0) }
                    players[botIdx] = pl.copy(hand = newHand)
                    captainState = captainState.copy(
                        players = players,
                        message = "${pl.name} descartó una carta sin color activo."
                    )
                }
            }
            completeTurnAfterCard(botIdx, isCompass)
        }
    }

    private fun completeTurnAfterCard(playerIdx: Int, isCompass: Boolean) {
        captainState = captainState.copy(busy = true)
        val players = captainState.players.toMutableList()
        val p = players[playerIdx]
        var msg = captainState.message
        if (captainDeck.isNotEmpty() && p.hand.size < 5) {
            val drawn = captainDeck.removeAt(captainDeck.lastIndex)
            players[playerIdx] = p.copy(hand = p.hand + drawn)
            if (playerIdx == 0) {
                msg += " (Robaste 1 carta · Mazo: ${captainDeck.size})"
            }
        }
        captainState = captainState.copy(players = players, deckSize = captainDeck.size, message = msg)
        onEmit()

        val waitMs = if (isCompass) 980L else 840L
        scheduleCaptain(waitMs) {
            if (!captainState.active) return@scheduleCaptain
            val alive = aliveSlots()
            if (alive.all { it.value != null }) {
                val minVal = alive.minOf { it.value!! }
                val lowestTies = alive.filter { it.value == minVal }
                if (lowestTies.size > 1) {
                    val tiedNames = lowestTies.joinToString(" y ") { it.def.name }
                    captainState = captainState.copy(
                        turn = (playerIdx + 1) % 3,
                        message = "⚖️ ¡Empate en $minVal ($tiedNames)! Nadie cae; sigue la ronda para romper el empate."
                    )
                    startCaptainTurn()
                    return@scheduleCaptain
                }

                val loser = lowestTies[0]
                captainState = captainState.copy(
                    phase = "roundEnd",
                    elimCandidateId = loser.def.id,
                    turn = (playerIdx + 1) % 3,
                    message = "⚠️ ¡Todos tienen carta! ${loser.def.name} (${loser.value}) es el más bajo y queda eliminado..."
                )
                onEmit()
                scheduleCaptain(1700) { resolveCaptainElimination() }
                return@scheduleCaptain
            }

            captainState = captainState.copy(turn = (playerIdx + 1) % 3)
            startCaptainTurn()
        }
    }

    private fun resolveCaptainElimination() {
        if (!captainState.active || captainState.phase != "roundEnd") return
        val candId = captainState.elimCandidateId
        val slots = captainState.slots.toMutableList()
        val idx = slots.indexOfFirst { it.def.id == candId }
        var msg = captainState.message
        if (idx >= 0) {
            slots[idx] = slots[idx].copy(alive = false)
            onSfx("hit")
            msg = "💥 ${slots[idx].def.name} quedó eliminado junto con sus monedas."
        }
        captainState = captainState.copy(slots = slots, elimCandidateId = null, message = msg)
        onEmit()

        scheduleCaptain(640) {
            if (!captainState.active) return@scheduleCaptain
            if (aliveSlots().size <= 3) {
                concludeCaptainMatch(deckEmpty = false)
                return@scheduleCaptain
            }
            val cleanedSlots = captainState.slots.map { if (it.alive) it.copy(value = null) else it }
            captainState = captainState.copy(
                round = captainState.round + 1,
                slots = cleanedSlots,
                phase = "turn",
                message = "🔄 Ronda ${captainState.round + 1}: cartas limpiadas, monedas supervivientes intactas."
            )
            onEmit()
            scheduleCaptain(680) { startCaptainTurn() }
        }
    }

    private fun finishCaptainByDeckEmpty() = concludeCaptainMatch(deckEmpty = true)

    private fun concludeCaptainMatch(deckEmpty: Boolean) {
        val survivorIds = aliveSlots().map { it.def.id }
        val scores = captainState.players.map { pl ->
            survivorIds.sumOf { id -> pl.bets[id] ?: 0 }
        }
        val best = scores.maxOrNull() ?: 0
        val winners = captainState.players.filterIndexed { i, _ -> scores[i] == best }.map { it.name }
        val b = captainState.bet
        val humanWon = "TÚ" in winners
        val soloWin = humanWon && winners.size == 1
        var prize = 0
        var rumorGot: TavernRumorResult? = null
        val p = getPlayer()

        if (humanWon && b != null) {
            prize = if (soloWin) b.amount * 3 else max(b.amount, (b.amount * 3) / winners.size)
            if (b.type == "rum") p.rum += prize else p.gold += prize
            onSfx("coin")
            if (soloWin && Random.nextDouble() < 0.45) {
                rumorGot = onGrantRumor()
            }
        } else {
            onSfx("sink")
        }
        onSaveSilent()

        captainState = captainState.copy(
            phase = "over",
            busy = false,
            winners = winners,
            winSummary = CaptainWinSummary(
                humanWon = humanWon,
                soloWin = soloWin,
                prize = prize,
                lost = b?.amount ?: 0,
                type = b?.type ?: "gold",
                scores = scores,
                deckEmpty = deckEmpty,
                rumor = rumorGot
            )
        )
        onEmit()
    }
}
