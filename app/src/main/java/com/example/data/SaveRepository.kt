package com.example.data

import android.content.Context
import com.example.model.AudioSettings
import com.example.model.BountyState
import com.example.model.GameConstants
import com.example.model.PlayerState
import com.example.model.RumorMark
import com.example.model.TreasureSite
import com.example.model.Wreck
import org.json.JSONArray
import org.json.JSONObject

class SaveRepository(context: Context) {
    private val prefs = context.getSharedPreferences("dreadwater_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val SAVE_KEY = "dx_dreadwater_v12_checkpoint_save"
        private const val HINT_KEY = "dx_dreadwater_hints"
        private const val SETTINGS_KEY = "dx_dreadwater_settings"
    }

    fun loadSettings(): AudioSettings {
        val raw = prefs.getString(SETTINGS_KEY, null) ?: return AudioSettings()
        return try {
            val o = JSONObject(raw)
            AudioSettings(
                music = o.optBoolean("music", true),
                ambient = o.optBoolean("ambient", true),
                sound = o.optBoolean("sound", true),
                vibrate = o.optBoolean("vibrate", true)
            )
        } catch (_: Exception) {
            AudioSettings()
        }
    }

    fun saveSettings(s: AudioSettings) {
        val o = JSONObject().apply {
            put("music", s.music)
            put("ambient", s.ambient)
            put("sound", s.sound)
            put("vibrate", s.vibrate)
        }
        prefs.edit().putString(SETTINGS_KEY, o.toString()).apply()
    }

    fun hasSeenHints(): Boolean = prefs.getBoolean(HINT_KEY, false)

    fun markHintsSeen() {
        prefs.edit().putBoolean(HINT_KEY, true).apply()
    }

    fun clearAllSaves() {
        prefs.edit().remove(SAVE_KEY).remove(HINT_KEY).apply()
    }

    fun saveCheckpoint(
        player: PlayerState,
        developerMode: Boolean,
        developerBaseGold: Int?,
        treasureSites: List<TreasureSite>,
        wrecks: List<Wreck>,
        rumorMark: RumorMark?,
        visitedPorts: List<String>,
        bounty: BountyState?,
        krakenEventActive: Boolean,
        krakenWins: Int
    ) {
        val root = JSONObject()
        val goldToSave = if (developerMode && developerBaseGold != null) developerBaseGold else player.gold
        root.put("gold", goldToSave)
        root.put("rum", player.rum)
        root.put("spawnX", player.savedPosX.toDouble())
        root.put("spawnY", player.savedPosY.toDouble())
        root.put("port", player.spawnPort)
        root.put("maps", player.mapCount)
        root.put("equippedSkin", player.equippedSkin)
        root.put("krakenEvent", krakenEventActive)
        root.put("krakenWins", krakenWins)
        root.put("repairKits", player.repairKits)

        val upg = JSONObject().apply {
            put("sails", player.upgrades.sails)
            put("hull", player.upgrades.hull)
            put("cannons", player.upgrades.cannons)
            put("blades", player.upgrades.blades)
            put("resistance", player.upgrades.resistance)
            put("frontCannon", player.upgrades.frontCannon)
            put("rearCannon", player.upgrades.rearCannon)
        }
        root.put("upgrades", upg)

        val treasuresArr = JSONArray()
        treasureSites.filter { it.active && !it.missionLoot }.forEach { t ->
            treasuresArr.put(JSONObject().apply {
                put("x", t.x.toDouble())
                put("y", t.y.toDouble())
                put("active", t.active)
                put("radius", t.radius.toDouble())
            })
        }
        root.put("treasures", treasuresArr)

        val wrecksArr = JSONArray()
        wrecks.forEach { w ->
            wrecksArr.put(JSONObject().apply {
                put("x", w.x.toDouble())
                put("y", w.y.toDouble())
                put("angle", w.angle.toDouble())
                put("state", w.state)
                if (w.type != null) put("type", w.type)
                put("rumor", w.rumor)
                put("born", w.born)
                put("alpha", w.alpha.toDouble())
                put("scale", w.scale.toDouble())
            })
        }
        root.put("wrecks", wrecksArr)

        if (rumorMark != null) {
            root.put("rumor", JSONObject().apply {
                put("x", rumorMark.x.toDouble())
                put("y", rumorMark.y.toDouble())
                put("fake", rumorMark.fake)
            })
        }

        val visitedArr = JSONArray()
        visitedPorts.forEach { visitedArr.put(it) }
        root.put("visited", visitedArr)

        val skinsArr = JSONArray()
        player.ownedSkins.forEach { skinsArr.put(it) }
        root.put("ownedSkins", skinsArr)

        if (bounty != null && bounty.timer > 0) {
            root.put("bounty", JSONObject().apply {
                put("timer", bounty.timer)
                put("kind", bounty.kind)
            })
        }

        prefs.edit().putString(SAVE_KEY, root.toString()).apply()
    }

    data class LoadedCheckpoint(
        val rumorMark: RumorMark?,
        val bounty: BountyState?,
        val krakenEventActive: Boolean,
        val krakenWins: Int
    )

    fun loadCheckpoint(
        player: PlayerState,
        treasureSites: MutableList<TreasureSite>,
        wrecks: MutableList<Wreck>,
        visitedPorts: MutableList<String>
    ): LoadedCheckpoint? {
        val raw = prefs.getString(SAVE_KEY, null) ?: return null
        return try {
            val d = JSONObject(raw)
            player.gold = d.optInt("gold", 50)
            player.rum = d.optInt("rum", 10)
            player.savedPosX = d.optDouble("spawnX", 180.0).toFloat()
            player.savedPosY = d.optDouble("spawnY", 0.0).toFloat()
            player.gX = player.savedPosX
            player.gY = player.savedPosY
            player.spawnPort = d.optString("port", "Desesperanza")

            val u = d.optJSONObject("upgrades") ?: JSONObject()
            player.upgrades.sails = u.optInt("sails", 0).coerceIn(0, GameConstants.UPGRADE_CONFIGS["sails"]!!.max)
            player.upgrades.hull = u.optInt("hull", 0).coerceIn(0, GameConstants.UPGRADE_CONFIGS["hull"]!!.max)
            player.upgrades.cannons = u.optInt("cannons", 0).coerceIn(0, GameConstants.UPGRADE_CONFIGS["cannons"]!!.max)
            player.upgrades.blades = u.optInt("blades", 0).coerceIn(0, GameConstants.UPGRADE_CONFIGS["blades"]!!.max)
            player.upgrades.resistance = u.optInt("resistance", 0).coerceIn(0, GameConstants.UPGRADE_CONFIGS["resistance"]!!.max)
            player.upgrades.frontCannon = u.optBoolean("frontCannon", false)
            player.upgrades.rearCannon = u.optBoolean("rearCannon", false)

            player.mapCount = d.optInt("maps", 0).coerceAtLeast(0)
            player.repairKits = d.optInt("repairKits", 0).coerceIn(0, 3)

            treasureSites.clear()
            val tArr = d.optJSONArray("treasures")
            if (tArr != null) {
                for (i in 0 until tArr.length()) {
                    val to = tArr.optJSONObject(i) ?: continue
                    if (to.optBoolean("active", false)) {
                        treasureSites.add(
                            TreasureSite(
                                x = to.optDouble("x", 0.0).toFloat(),
                                y = to.optDouble("y", 0.0).toFloat(),
                                active = true,
                                radius = to.optDouble("radius", 100.0).toFloat(),
                                missionLoot = false
                            )
                        )
                    }
                }
            }

            wrecks.clear()
            val wArr = d.optJSONArray("wrecks")
            if (wArr != null) {
                for (i in 0 until wArr.length()) {
                    val wo = wArr.optJSONObject(i) ?: continue
                    wrecks.add(
                        Wreck(
                            x = wo.optDouble("x", 0.0).toFloat(),
                            y = wo.optDouble("y", 0.0).toFloat(),
                            angle = wo.optDouble("angle", 0.0).toFloat(),
                            state = wo.optString("state", "uninspected"),
                            type = if (wo.has("type")) wo.optString("type") else null,
                            rumor = wo.optBoolean("rumor", false),
                            born = wo.optDouble("born", 0.0),
                            alpha = wo.optDouble("alpha", 1.0).toFloat(),
                            scale = wo.optDouble("scale", 1.0).toFloat()
                        )
                    )
                }
            }

            visitedPorts.clear()
            val vArr = d.optJSONArray("visited")
            if (vArr != null) {
                for (i in 0 until vArr.length()) {
                    visitedPorts.add(vArr.optString(i))
                }
            }

            val validSkinIds = GameConstants.SHIP_SKINS.map { it.id }.toSet()
            player.ownedSkins.clear()
            val sArr = d.optJSONArray("ownedSkins")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val id = sArr.optString(i)
                    if (id in validSkinIds && id !in player.ownedSkins) {
                        player.ownedSkins.add(id)
                    }
                }
            }
            if ("original" !in player.ownedSkins) player.ownedSkins.add(0, "original")
            val eq = d.optString("equippedSkin", "original")
            player.equippedSkin = if (eq in player.ownedSkins) eq else "original"

            val rObj = d.optJSONObject("rumor")
            val rumor = if (rObj != null && rObj.has("x") && rObj.has("y")) {
                RumorMark(
                    x = rObj.optDouble("x").toFloat(),
                    y = rObj.optDouble("y").toFloat(),
                    fake = rObj.optBoolean("fake", false)
                )
            } else null

            val bObj = d.optJSONObject("bounty")
            val bounty = if (bObj != null && bObj.optInt("timer", 0) > 0) {
                BountyState(bObj.optInt("timer"), bObj.optString("kind", "big"))
            } else null

            LoadedCheckpoint(
                rumorMark = rumor,
                bounty = bounty,
                krakenEventActive = d.optBoolean("krakenEvent", false),
                krakenWins = d.optInt("krakenWins", 0)
            )
        } catch (_: Exception) {
            null
        }
    }
}
