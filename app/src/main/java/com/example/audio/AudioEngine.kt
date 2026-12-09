package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class AudioEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val trackPaths = mapOf(
        "ambient" to "audio/music/mar.mp3",
        "menu" to "audio/music/menu.mp3",
        "hunter" to "audio/music/perseguidor.mp3",
        "ghost" to "audio/music/fantasma.mp3",
        "battleBig" to "audio/music/batallagrande.mp3",
        "battleMed" to "audio/music/batallamedia.mp3",
        "battleSmall" to "audio/music/batallafacil.mp3",
        "dia" to "audio/music/dia.m4a",
        "noche" to "audio/music/noche.mp3",
        "quillaBaja" to "audio/music/quilla-baja.mp3",
        "kraken" to "audio/music/kraken.mp3"
    )

    private var ambientPlayer: MediaPlayer? = null
    private var musicPlayer: MediaPlayer? = null
    var currentMusicName: String? = null
        private set

    private var settings = AudioSettings()
    private var pausedByLifecycle = false

    private val soundPool: SoundPool
    private val sfxIds = mutableMapOf<String, Int>()

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()

        loadSfx("cannon", "audio/sounds/canon-disparo-8bit.mp3")
        loadSfx("hit", "audio/sounds/barco-impacto-8bit.mp3")
        loadSfx("ghost", "audio/sounds/barco-fantasma-8bit.mp3")
        loadSfx("kraken", "audio/sounds/kraken-rugido.mp3")
    }

    private fun loadSfx(name: String, assetPath: String) {
        try {
            context.assets.openFd(assetPath).use { afd ->
                sfxIds[name] = soundPool.load(afd, 1)
            }
        } catch (_: Exception) {
        }
    }

    fun applySettings(newSettings: AudioSettings) {
        settings = newSettings
        if (settings.ambient) startAmbient() else pauseAmbient()
        if (!settings.music) stopMusic()
    }

    fun startAmbient() {
        if (!settings.ambient || pausedByLifecycle) return
        if (ambientPlayer == null) {
            ambientPlayer = createLoopingPlayer(trackPaths["ambient"]!!, 0.55f)
        }
        ambientPlayer?.let {
            if (!it.isPlaying) {
                try { it.start() } catch (_: Exception) {}
            }
        }
    }

    fun pauseAmbient() {
        ambientPlayer?.let {
            try { if (it.isPlaying) it.pause() } catch (_: Exception) {}
        }
    }

    fun playMusic(name: String?) {
        if (name == null) {
            stopMusic()
            return
        }
        if (!settings.music) {
            currentMusicName = name
            return
        }
        if (currentMusicName == name && musicPlayer != null) {
            if (!pausedByLifecycle && musicPlayer?.isPlaying == false) {
                try { musicPlayer?.start() } catch (_: Exception) {}
            }
            return
        }
        stopMusic()
        currentMusicName = name
        val path = trackPaths[name] ?: return
        musicPlayer = createLoopingPlayer(path, 0.72f)
        if (!pausedByLifecycle) {
            try { musicPlayer?.start() } catch (_: Exception) {}
        }
    }

    fun stopMusic() {
        currentMusicName = null
        musicPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
                it.release()
            } catch (_: Exception) {}
        }
        musicPlayer = null
    }

    private fun createLoopingPlayer(assetPath: String, volume: Float): MediaPlayer? {
        return try {
            val mp = MediaPlayer()
            context.assets.openFd(assetPath).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = true
            mp.setVolume(volume, volume)
            mp.prepare()
            mp
        } catch (_: Exception) {
            null
        }
    }

    fun sfx(name: String) {
        if (!settings.sound) return
        val id = sfxIds[name]
        if (id != null && id != 0) {
            soundPool.play(id, 0.85f, 0.85f, 1, 0, 1f)
            return
        }
        when (name) {
            "bump" -> playSynthTone(90.0, 0.12, "triangle", 0.35f, 50.0)
            "coin" -> {
                playSynthTone(880.0, 0.09, "square", 0.14f, 880.0)
                scope.launch {
                    kotlinx.coroutines.delay(85)
                    playSynthTone(1320.0, 0.14, "square", 0.14f, 1320.0)
                }
            }
            "sink" -> playSynthSink()
        }
    }

    fun vibrate(ms: Long) {
        if (!settings.vibrate) return
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {}
    }

    private fun playSynthTone(
        startFreq: Double,
        durationSec: Double,
        wave: String,
        vol: Float,
        endFreq: Double
    ) {
        scope.launch {
            try {
                val sampleRate = 22050
                val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val samples = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / count
                    val f = startFreq * (endFreq / startFreq).pow(t)
                    phase += 2.0 * PI * f / sampleRate
                    val raw = when (wave) {
                        "square" -> if (sin(phase) >= 0) 1.0 else -1.0
                        "triangle" -> 2.0 * kotlin.math.abs(2.0 * (phase / (2.0 * PI) - kotlin.math.floor(phase / (2.0 * PI) + 0.5))) - 1.0
                        else -> sin(phase)
                    }
                    val env = exp(-t * 3.5)
                    samples[i] = (raw * env * vol * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                playPcm(samples, sampleRate)
            } catch (_: Exception) {}
        }
    }

    private fun playSynthSink() {
        scope.launch {
            try {
                val sampleRate = 22050
                val count = (sampleRate * 0.75).toInt()
                val samples = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / count
                    val f = 220.0 * (40.0 / 220.0).pow(t)
                    phase += 2.0 * PI * f / sampleRate
                    val saw = 2.0 * (phase / (2.0 * PI) - kotlin.math.floor(phase / (2.0 * PI) + 0.5))
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.45
                    val env = exp(-t * 2.8)
                    samples[i] = ((saw * 0.25 + noise * 0.2) * env * Short.MAX_VALUE)
                        .toInt().coerceIn(-32767, 32767).toShort()
                }
                playPcm(samples, sampleRate)
            } catch (_: Exception) {}
        }
    }

    private fun playPcm(samples: ShortArray, sampleRate: Int) {
        val bufBytes = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 40)
        track.stop()
        track.release()
    }

    fun onPause() {
        pausedByLifecycle = true
        pauseAmbient()
        musicPlayer?.let {
            try { if (it.isPlaying) it.pause() } catch (_: Exception) {}
        }
    }

    fun onResume() {
        pausedByLifecycle = false
        if (settings.ambient) startAmbient()
        if (settings.music && currentMusicName != null) {
            if (musicPlayer == null) {
                val n = currentMusicName
                currentMusicName = null
                playMusic(n)
            } else {
                try { musicPlayer?.start() } catch (_: Exception) {}
            }
        }
    }

    fun release() {
        stopMusic()
        ambientPlayer?.let {
            try { it.stop(); it.release() } catch (_: Exception) {}
        }
        ambientPlayer = null
        soundPool.release()
    }
}
