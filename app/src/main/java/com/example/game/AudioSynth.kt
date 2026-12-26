package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset procedural PCM sound synthesizer for crisp arcade feedback.
 * All audio synthesis runs on a dedicated single background executor so gameplay never stutters.
 */
class AudioSynth {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    private val cache = HashMap<AudioEvent, ShortArray>()

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var released = false

    private var lastImpactTimeMs = 0L
    private var lastSirenTimeMs = 0L
    private var lastRotorTimeMs = 0L

    init {
        executor.execute {
            if (released) return@execute
            AudioEvent.entries.forEach { event ->
                cache[event] = synthesize(event)
            }
        }
    }

    fun play(event: AudioEvent, volume: Float = 0.55f) {
        if (!enabled || released) return
        val now = System.currentTimeMillis()
        if (event == AudioEvent.IMPACT_LIGHT || event == AudioEvent.IMPACT_HEAVY) {
            if (now - lastImpactTimeMs < 95L) return
            lastImpactTimeMs = now
        }
        if (event == AudioEvent.SIREN_CHIRP) {
            if (now - lastSirenTimeMs < 1100L) return
            lastSirenTimeMs = now
        }
        if (event == AudioEvent.HELI_ROTOR) {
            if (now - lastRotorTimeMs < 190L) return
            lastRotorTimeMs = now
        }
        executor.execute {
            if (released) return@execute
            val samples = cache[event] ?: return@execute
            playBuffer(samples, volume.coerceIn(0.05f, 1.0f))
        }
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }

    private fun playBuffer(samples: ShortArray, volume: Float) {
        try {
            val byteLen = samples.size * 2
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
                .setBufferSizeInBytes(byteLen.coerceAtLeast(1024))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.setVolume(volume)
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Safe fallback if audio device busy in headless emulator
        }
    }

    private fun synthesize(event: AudioEvent): ShortArray {
        val rng = Random(event.ordinal * 91 + 7)
        return when (event) {
            AudioEvent.COIN -> toneSequence(0.18f) { t ->
                val f = if (t < 0.08f) 880f else 1320f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 10f) * 0.65f
            }
            AudioEvent.CRATE_SMASH -> toneSequence(0.22f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.7f
                val thump = sin(2f * PI.toFloat() * (140f - t * 380f).coerceAtLeast(45f) * t)
                (noise * 0.55f + thump * 0.6f) * exp(-t * 11f)
            }
            AudioEvent.IMPACT_LIGHT -> toneSequence(0.12f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.45f
                val thump = sin(2f * PI.toFloat() * 110f * t)
                (noise + thump * 0.7f) * exp(-t * 18f)
            }
            AudioEvent.IMPACT_HEAVY -> toneSequence(0.24f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.6f
                val thump = sin(2f * PI.toFloat() * (95f - t * 180f).coerceAtLeast(38f) * t)
                (noise * 0.5f + thump * 0.8f) * exp(-t * 9f)
            }
            AudioEvent.PULSE_ZAP -> toneSequence(0.24f) { t ->
                val freq = 920f * exp(-t * 7f) + 95f
                sin(2f * PI.toFloat() * freq * t) * exp(-t * 6.5f) * 0.72f
            }
            AudioEvent.ROCKET_BOOM -> toneSequence(0.46f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.85f
                val sub = sin(2f * PI.toFloat() * (85f * exp(-t * 4f) + 28f) * t)
                (noise * 0.62f + sub * 0.85f) * exp(-t * 4.4f)
            }
            AudioEvent.WEAPON_SWITCH -> toneSequence(0.11f) { t ->
                val f = if (t < 0.05f) 520f else 840f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 18f) * 0.45f
            }
            AudioEvent.HELI_ROTOR -> toneSequence(0.14f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.25f
                val blade = sin(2f * PI.toFloat() * 44f * t) * 0.55f
                (noise + blade) * sin((t / 0.14f) * PI.toFloat())
            }
            AudioEvent.JUMP -> toneSequence(0.18f) { t ->
                val freq = 220f + t * 1400f
                sin(2f * PI.toFloat() * freq * t) * exp(-t * 9f) * 0.5f
            }
            AudioEvent.NITRO_START -> toneSequence(0.32f) { t ->
                val noise = (rng.nextFloat() * 2f - 1f) * 0.55f
                val rise = sin(2f * PI.toFloat() * (180f + t * 900f) * t) * 0.45f
                (noise + rise) * exp(-t * 4.5f)
            }
            AudioEvent.CHECKPOINT -> toneSequence(0.34f) { t ->
                val f = when {
                    t < 0.1f -> 587f
                    t < 0.2f -> 784f
                    else -> 1175f
                }
                sin(2f * PI.toFloat() * f * t) * exp(-t * 4.2f) * 0.65f
            }
            AudioEvent.ENTER_VEHICLE -> toneSequence(0.20f) { t ->
                val f = 140f + t * 620f
                (sin(2f * PI.toFloat() * f * t) * 0.65f + (rng.nextFloat() * 2f - 1f) * 0.15f) * exp(-t * 7f)
            }
            AudioEvent.EXIT_VEHICLE -> toneSequence(0.14f) { t ->
                val f = 420f - t * 1500f
                sin(2f * PI.toFloat() * f.coerceAtLeast(110f) * t) * exp(-t * 10f) * 0.5f
            }
            AudioEvent.HEAT_UP -> toneSequence(0.36f) { t ->
                val f = if ((t * 10f).toInt() % 2 == 0) 640f else 880f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 3.5f) * 0.55f
            }
            AudioEvent.HEAT_CLEAR -> toneSequence(0.42f) { t ->
                val f = when {
                    t < 0.14f -> 523f
                    t < 0.28f -> 659f
                    else -> 784f
                }
                sin(2f * PI.toFloat() * f * t) * exp(-t * 3.0f) * 0.55f
            }
            AudioEvent.VICTORY -> toneSequence(0.58f) { t ->
                val f = when {
                    t < 0.12f -> 523f
                    t < 0.24f -> 659f
                    t < 0.36f -> 784f
                    else -> 1046f
                }
                sin(2f * PI.toFloat() * f * t) * exp(-t * 2.2f) * 0.7f
            }
            AudioEvent.SIREN_CHIRP -> toneSequence(0.48f) { t ->
                val f = 680f + sin(2f * PI.toFloat() * 2.2f * t) * 230f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 1.4f) * 0.30f
            }
            AudioEvent.HORN -> toneSequence(0.22f) { t ->
                (sin(2f * PI.toFloat() * 370f * t) * 0.45f + sin(2f * PI.toFloat() * 466f * t) * 0.45f) *
                    (if (t < 0.18f) 0.9f else exp(-(t - 0.18f) * 35f))
            }
        }
    }

    private inline fun toneSequence(durationSec: Float, gen: (Float) -> Float): ShortArray {
        val count = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val sample = gen(t).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
