package com.regainclone.focus.data.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.regainclone.focus.domain.model.AmbientSound
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Android 17 (API 37) compliant ambient audio engine backed by MediaPlayer.
 * Designed to be started, adjusted, and released strictly within FocusTimerService.
 */
class AmbientAudioEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile private var currentSound: AmbientSound = AmbientSound.NONE
    @Volatile private var userVolume: Float = 0.55f
    @Volatile private var focusMultiplier: Float = 1.0f
    @Volatile private var mediaPlayer: MediaPlayer? = null
    @Volatile private var startThread: Thread? = null

    private var audioFocusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> runCatching {
                mediaPlayer?.takeIf { it.isPlaying }?.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusMultiplier = 0.25f
                applyEffectiveVolume()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusMultiplier = 1.0f
                applyEffectiveVolume()
                runCatching {
                    mediaPlayer?.takeIf { !it.isPlaying && currentSound != AmbientSound.NONE }?.start()
                }
            }
        }
    }

    @Synchronized
    fun start(sound: AmbientSound, volume: Float) {
        userVolume = volume.coerceIn(0f, 1f)
        if (sound == AmbientSound.NONE) {
            stop()
            return
        }
        if (currentSound == sound && mediaPlayer != null) {
            applyEffectiveVolume()
            return
        }
        stop()

        currentSound = sound
        if (!requestFocus()) return

        focusMultiplier = 1.0f
        startThread = thread(start = true, isDaemon = true, name = "AmbientMediaPrep") {
            runCatching {
                val wavFile = ensureWavLoopFile(sound)
                if (Thread.currentThread().isInterrupted || currentSound != sound) return@runCatching

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                val player = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(wavFile.absolutePath)
                    isLooping = true
                    prepare()
                    val vol = (userVolume * focusMultiplier).coerceIn(0f, 1f)
                    setVolume(vol, vol)
                }

                synchronized(this) {
                    if (currentSound == sound) {
                        mediaPlayer = player
                        player.start()
                    } else {
                        player.release()
                    }
                }
            }
        }
    }

    @Synchronized
    fun updateVolume(volume: Float) {
        userVolume = volume.coerceIn(0f, 1f)
        applyEffectiveVolume()
    }

    @Synchronized
    fun stop() {
        currentSound = AmbientSound.NONE
        startThread?.interrupt()
        startThread = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
        abandonFocus()
    }

    private fun applyEffectiveVolume() {
        val vol = (userVolume * focusMultiplier).coerceIn(0f, 1f)
        runCatching { mediaPlayer?.setVolume(vol, vol) }
    }

    private fun requestFocus(): Boolean {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(true)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        audioFocusRequest = request
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        audioFocusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        audioFocusRequest = null
    }

    private fun ensureWavLoopFile(sound: AmbientSound): File {
        val dir = File(context.cacheDir, "ambient_loops").apply { mkdirs() }
        val file = File(dir, "loop_${sound.name.lowercase()}.wav")
        if (file.exists() && file.length() > 1024L) return file

        val sampleRate = 22050
        val seconds = 8
        val totalSamples = sampleRate * seconds
        val pcm = ShortArray(totalSamples)
        val rng = Random(42_000L + sound.ordinal)

        var brownState = 0.0
        var lpState = 0.0
        var rainEnvelope = 0.5
        var p1 = 0.0
        var p2 = 0.0
        var p3 = 0.0

        val chordFreqs = arrayOf(
            doubleArrayOf(220.0, 261.63, 329.63),
            doubleArrayOf(174.61, 220.0, 261.63),
            doubleArrayOf(196.0, 246.94, 293.66),
            doubleArrayOf(164.81, 196.0, 246.94)
        )

        for (i in 0 until totalSamples) {
            val sample = when (sound) {
                AmbientSound.BROWN_NOISE -> {
                    val white = rng.nextDouble(-1.0, 1.0)
                    brownState = (brownState + 0.025 * white) / 1.025
                    (brownState * 3.1).coerceIn(-0.92, 0.92)
                }
                AmbientSound.RAIN -> {
                    val white = rng.nextDouble(-1.0, 1.0)
                    lpState += 0.14 * (white - lpState)
                    if (i % 64 == 0) {
                        rainEnvelope = rainEnvelope * 0.96 + rng.nextDouble(0.3, 0.85) * 0.04
                    }
                    val droplet = if (rng.nextInt(900) == 0) rng.nextDouble(-0.35, 0.35) else 0.0
                    ((lpState * rainEnvelope * 1.4) + droplet * 0.35).coerceIn(-0.92, 0.92)
                }
                AmbientSound.SOFT_LOFI -> {
                    val chordIdx = ((i / (sampleRate * 2)) % chordFreqs.size)
                    val freqs = chordFreqs[chordIdx]
                    p1 += 2.0 * PI * freqs[0] / sampleRate
                    p2 += 2.0 * PI * freqs[1] / sampleRate
                    p3 += 2.0 * PI * freqs[2] / sampleRate
                    val pos = (i % (sampleRate * 2)).toDouble() / (sampleRate * 2.0)
                    val env = sin(PI * pos).coerceIn(0.14, 1.0)
                    val pad = (sin(p1) * 0.42 + sin(p2) * 0.32 + sin(p3) * 0.26) * env * 0.45
                    val vinyl = if (rng.nextInt(500) == 0) rng.nextDouble(-0.06, 0.06) else rng.nextDouble(-0.008, 0.008)
                    (pad + vinyl).coerceIn(-0.92, 0.92)
                }
                AmbientSound.NONE -> 0.0
            }
            pcm[i] = (sample * Short.MAX_VALUE * 0.65).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        // Crossfade 500ms tail into head for seamless click-free MediaPlayer looping
        val fadeSamples = (sampleRate * 0.5).toInt().coerceAtMost(totalSamples / 4)
        for (i in 0 until fadeSamples) {
            val w = i.toDouble() / fadeSamples.toDouble()
            val tailIdx = totalSamples - fadeSamples + i
            val blended = (pcm[i] * w + pcm[tailIdx] * (1.0 - w)).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            pcm[i] = blended
        }

        writePcmWav(file, sampleRate, pcm)
        return file
    }

    private fun writePcmWav(file: File, sampleRate: Int, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataBytes)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray())
            putInt(dataBytes)
        }
        val body = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { body.putShort(it) }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(body.array())
        }
    }
}
