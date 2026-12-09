package com.example.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.GameConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OpaqueBBox(val x: Int, val y: Int, val w: Int, val h: Int)

data class SpriteEntry(
    val bitmap: ImageBitmap,
    val width: Int,
    val height: Int,
    val isSkin: Boolean,
    val bbox: OpaqueBBox?
)

class AssetSpriteManager(private val context: Context) {
    private val sprites = mutableMapOf<String, SpriteEntry>()

    @Volatile
    var totalCount: Int = 1
        private set

    @Volatile
    var loadedCount: Int = 0
        private set

    val animFrames = mapOf(
        "portHome" to 8,
        "portSmall" to 8,
        "portMed" to 8,
        "portBig" to 8,
        "gull" to 8,
        "skin_kraken_sheet" to 14
    )

    val animSteps = mapOf(
        "portHome" to 0.36,
        "portSmall" to 0.36,
        "portMed" to 0.36,
        "portBig" to 0.36,
        "gull" to 0.3,
        "skin_kraken_sheet" to 0.25
    )

    fun get(key: String): SpriteEntry? = sprites[key]

    fun progress(): Float = (loadedCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f)

    suspend fun preloadAll(onProgress: (Float) -> Unit = {}) = withContext(Dispatchers.IO) {
        if (sprites.isNotEmpty()) {
            onProgress(1f)
            return@withContext
        }
        val manifest = linkedMapOf(
            "title" to "images/UI/Titulo.png",
            "player" to "images/sprites/barco-jugador.png",
            "shipDamaged" to "images/skins/barco-danado.png",
            "shipSmall" to "images/sprites/barco-chico.png",
            "shipMed" to "images/sprites/barco-mediano.png",
            "shipBig" to "images/sprites/barco-grande.png",
            "hunter" to "images/sprites/perseguidor.png",
            "ghost" to "images/sprites/barco-fantasma.png",
            "rock" to "images/sprites/isla-de-rocas.png",
            "island" to "images/sprites/isla.png",
            "portHome" to "images/sprites/puerto-desesperanza-sheet.png",
            "portSmall" to "images/sprites/puerto-pequeno-sheet.png",
            "portMed" to "images/sprites/puerto-mediano-sheet.png",
            "portBig" to "images/sprites/puerto-grande-sheet.png",
            "minimap" to "images/UI/Minimapa.png",
            "uiDay" to "images/UI/dia.png",
            "uiNight" to "images/UI/noche.png",
            "uiUltratumba" to "images/UI/noche-de-ultratumba.png",
            "uiMap" to "images/UI/mapa-del-tesoro.png",
            "uiGold" to "images/UI/oro.png",
            "uiRum" to "images/UI/ron.png",
            "uiArrow" to "images/UI/flecha.png",
            "uiRepairKit" to "images/UI/kit-de-reparacion.png",
            "uiFirstMate" to "images/UI/primer-oficial.png",
            "uiCannonball" to "images/UI/bala-de-canon.png",
            "uiCannon" to "images/UI/canon.png",
            "uiBtnDir" to "images/UI/boton-direccional.png",
            "uiBtnFire" to "images/UI/disparar.png",
            "uiBtnFireBow" to "images/UI/disparar-proa.png",
            "gull" to "images/sprites/gaviota-volando-sheet.png",
            "wreck" to "images/sprites/barco-naufragio.png",
            "krakenHead" to "images/sprites/kraken-cabeza.png",
            "krakenHeadRoar" to "images/sprites/kraken-cabeza-rugido.png",
            "krakenHeadDead" to "images/sprites/kraken-cabeza-derrotado.png",
            "krakenTentacle" to "images/sprites/kraken-tentaculo.png",
            "krakenTentacleRed" to "images/sprites/kraken-tentaculo-rojo.png",
            "skin_kraken_sheet" to "images/skins/barco-azote-kraken-sheet.png"
        )
        GameConstants.SHIP_SKINS.forEach { s ->
            manifest[s.spriteKey] = s.path
        }
        for (i in 0 until 8) {
            manifest["skin_abismo_f$i"] = "images/skins/barco-navio-abismo-$i.png"
        }

        totalCount = manifest.size
        loadedCount = 0

        for ((key, path) in manifest) {
            try {
                context.assets.open(path).use { stream ->
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    val bmp = BitmapFactory.decodeStream(stream, null, opts)
                    if (bmp != null) {
                        val isSkin = path.startsWith("images/skins/")
                        val bbox = if (key == "player" || isSkin) computeOpaqueBBox(bmp) else null
                        sprites[key] = SpriteEntry(
                            bitmap = bmp.asImageBitmap(),
                            width = bmp.width,
                            height = bmp.height,
                            isSkin = isSkin,
                            bbox = bbox
                        )
                    }
                }
            } catch (_: Exception) {
                // Fallback rendering handles any missing bitmap gracefully
            }
            loadedCount++
            onProgress(progress())
        }
    }

    fun loadSingleSync(path: String): ImageBitmap? {
        sprites.values.firstOrNull { false }
        return try {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeOpaqueBBox(bmp: Bitmap): OpaqueBBox? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val alpha = (pixels[row + x] ushr 24) and 0xFF
                if (alpha > 15) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX >= minX && maxY >= minY) {
            OpaqueBBox(minX, minY, maxX - minX + 1, maxY - minY + 1)
        } else null
    }
}
