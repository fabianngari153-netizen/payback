package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Multi-layer procedural PCM sound engine with crisp arcade/cinematic FX
 * AND instant stopAll() lifecycle cancellation so zero audio ever leaks into background or menu!
 */
class AudioSynth {
    private val sampleRate = 22050
    private val executor: ExecutorService = Executors.newFixedThreadPool(3)
    private val cache = HashMap<AudioEvent, ShortArray>()
    private val activeTracks = CopyOnWriteArrayList<AudioTrack>()
    private val generation = AtomicInteger(0)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var mutedByLifecycle: Boolean = false

    @Volatile
    private var released = false

    private var lastImpactMs = 0L
    private var lastSirenMs = 0L
    private var lastRotorMs = 0L
    private var lastEngineMs = 0L
    private var lastScreechMs = 0L
    private var lastStepMs = 0L

    init {
        executor.execute {
            if (released) return@execute
            AudioEvent.entries.forEach { event ->
                cache[event] = synthesize(event)
            }
        }
    }

    /** Immediately stops all active AudioTracks and invalidates any queued playback tasks. */
    fun stopAll() {
        generation.incrementAndGet()
        for (track in activeTracks) {
            try {
                track.pause()
                track.flush()
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
        activeTracks.clear()
    }

    fun play(event: AudioEvent, volume: Float = 0.55f) {
        if (!enabled || mutedByLifecycle || released) return
        val now = System.currentTimeMillis()
        when (event) {
            AudioEvent.IMPACT_LIGHT, AudioEvent.IMPACT_HEAVY -> {
                if (now - lastImpactMs < 95L) return
                lastImpactMs = now
            }
            AudioEvent.SIREN_CHIRP -> {
                if (now - lastSirenMs < 1350L) return
                lastSirenMs = now
            }
            AudioEvent.HELI_ROTOR -> {
                if (now - lastRotorMs < 175L) return
                lastRotorMs = now
            }
            AudioEvent.ENGINE_REV -> {
                if (now - lastEngineMs < 240L) return
                lastEngineMs = now
            }
            AudioEvent.TIRE_SCREECH -> {
                if (now - lastScreechMs < 280L) return
                lastScreechMs = now
            }
            AudioEvent.FOOTSTEP -> {
                if (now - lastStepMs < 260L) return
                lastStepMs = now
            }
            else -> Unit
        }
        val playGen = generation.get()
        executor.execute {
            if (released || !enabled || mutedByLifecycle || playGen != generation.get()) return@execute
            val samples = cache[event] ?: return@execute
            playBuffer(samples, volume.coerceIn(0.05f, 1.0f), playGen)
        }
    }

    fun release() {
        released = true
        stopAll()
        executor.shutdownNow()
    }

    private fun playBuffer(samples: ShortArray, volume: Float, playGen: Int) {
        var track: AudioTrack? = null
        try {
            if (activeTracks.size >= 6) return // Prevent audio saturation
            val byteLen = samples.size * 2
            track = AudioTrack.Builder()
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
            if (released || mutedByLifecycle || playGen != generation.get()) {
                track.release()
                return
            }
            activeTracks.add(track)
            track.setVolume(volume)
            track.write(samples, 0, samples.size)
            track.play()
            val totalMs = (samples.size * 1000L / sampleRate) + 35L
            var waited = 0L
            while (waited < totalMs) {
                if (released || mutedByLifecycle || playGen != generation.get()) break
                Thread.sleep(25L)
                waited += 25L
            }
        } catch (_: Throwable) {
            // Safe fallback if audio device busy in headless emulator
        } finally {
            track?.let { t ->
                activeTracks.remove(t)
                try {
                    t.stop()
                    t.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun synthesize(event: AudioEvent): ShortArray {
        val rng = Random(event.ordinal * 91 + 7)
        var lp = 0f
        return when (event) {
            AudioEvent.COIN -> toneSequence(0.22f) { t ->
                val f = if (t < 0.08f) 988f else 1480f
                val body = sin(2f * PI.toFloat() * f * t) + 0.35f * sin(4f * PI.toFloat() * f * t)
                body * exp(-t * 10f) * 0.45f
            }
            AudioEvent.CRATE_SMASH -> toneSequence(0.26f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.68f + rawN * 0.32f
                val thump = sin(2f * PI.toFloat() * (145f * exp(-t * 12f) + 42f) * t)
                tanh((lp * 1.1f + thump * 0.85f) * exp(-t * 9.5f))
            }
            AudioEvent.IMPACT_LIGHT -> toneSequence(0.16f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.72f + rawN * 0.28f
                val thump = sin(2f * PI.toFloat() * (130f * exp(-t * 14f) + 45f) * t)
                tanh((lp * 0.8f + thump * 0.9f) * exp(-t * 16f))
            }
            AudioEvent.IMPACT_HEAVY -> toneSequence(0.32f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.78f + rawN * 0.22f
                val crunch = (rng.nextFloat() * 2f - 1f) * 0.45f * exp(-t * 18f)
                val sub = sin(2f * PI.toFloat() * (110f * exp(-t * 8f) + 34f) * t)
                tanh((lp * 1.0f + sub * 1.15f + crunch) * exp(-t * 7.5f))
            }
            AudioEvent.PULSE_ZAP -> toneSequence(0.24f) { t ->
                val f = 1040f * exp(-t * 8.5f) + 110f
                val wave = sin(2f * PI.toFloat() * f * t) + 0.4f * sin(2f * PI.toFloat() * f * 1.5f * t)
                tanh(wave * 0.95f) * exp(-t * 7f) * 0.7f
            }
            AudioEvent.ROCKET_BOOM -> toneSequence(0.62f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.86f + rawN * 0.14f
                val crackle = (if (rng.nextFloat() > 0.94f) 0.55f else 0f) * exp(-t * 4f)
                val sub = sin(2f * PI.toFloat() * (95f * exp(-t * 4.2f) + 26f) * t)
                tanh((lp * 1.65f + sub * 1.35f + crackle) * exp(-t * 3.5f))
            }
            AudioEvent.WEAPON_SWITCH -> toneSequence(0.11f) { t ->
                val f = if (t < 0.045f) 460f else 820f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 20f) * 0.5f
            }
            AudioEvent.HELI_ROTOR -> toneSequence(0.16f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.82f + rawN * 0.18f
                val thump = sin(2f * PI.toFloat() * (48f + 16f * sin(2f * PI.toFloat() * 6f * t)) * t)
                val env = sin((t / 0.16f) * PI.toFloat())
                tanh((lp * 0.75f + thump * 0.95f) * env * 0.85f)
            }
            AudioEvent.ENGINE_REV -> toneSequence(0.26f) { t ->
                val base = 68f + 22f * sin(2f * PI.toFloat() * 4f * t)
                val v8 = sin(2f * PI.toFloat() * base * t) * 0.6f +
                    sin(2f * PI.toFloat() * base * 2f * t) * 0.35f +
                    sin(2f * PI.toFloat() * base * 3f * t) * 0.18f
                val env = sin((t / 0.26f) * PI.toFloat())
                tanh(v8 * 1.15f) * env * 0.38f
            }
            AudioEvent.TIRE_SCREECH -> toneSequence(0.28f) { t ->
                val mod = 1480f + sin(2f * PI.toFloat() * 24f * t) * 140f
                val squeal = sin(2f * PI.toFloat() * mod * t) * 0.35f +
                    (rng.nextFloat() * 2f - 1f) * 0.18f
                val env = sin((t / 0.28f) * PI.toFloat())
                tanh(squeal) * env * 0.42f
            }
            AudioEvent.BUSTED_STING -> toneSequence(0.95f) { t ->
                val f = when {
                    t < 0.28f -> 220f
                    t < 0.56f -> 196f
                    else -> 130.8f
                }
                val brass = sin(2f * PI.toFloat() * f * t) * 0.55f +
                    sin(4f * PI.toFloat() * f * t) * 0.32f +
                    sin(6f * PI.toFloat() * f * t) * 0.16f
                val wail = sin(2f * PI.toFloat() * (640f + 180f * sin(2f * PI.toFloat() * 5f * t)) * t) * 0.16f
                tanh((brass + wail) * exp(-t * 1.4f)) * 0.85f
            }
            AudioEvent.FOOTSTEP -> toneSequence(0.08f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.72f + rawN * 0.28f
                val tap = sin(2f * PI.toFloat() * 98f * t) * 0.55f
                (lp * 0.65f + tap) * exp(-t * 32f) * 0.55f
            }
            AudioEvent.JUMP -> toneSequence(0.18f) { t ->
                val freq = 200f + t * 1450f
                sin(2f * PI.toFloat() * freq * t) * exp(-t * 9f) * 0.48f
            }
            AudioEvent.NITRO_START -> toneSequence(0.36f) { t ->
                val rawN = rng.nextFloat() * 2f - 1f
                lp = lp * 0.62f + rawN * 0.38f
                val rise = sin(2f * PI.toFloat() * (170f + t * 980f) * t) * 0.45f
                tanh((lp * 0.9f + rise) * exp(-t * 4.2f))
            }
            AudioEvent.CHECKPOINT -> toneSequence(0.36f) { t ->
                val f = when {
                    t < 0.11f -> 587f
                    t < 0.22f -> 784f
                    else -> 1175f
                }
                (sin(2f * PI.toFloat() * f * t) + 0.3f * sin(4f * PI.toFloat() * f * t)) * exp(-t * 4.2f) * 0.55f
            }
            AudioEvent.ENTER_VEHICLE -> toneSequence(0.24f) { t ->
                val f = 90f + t * 380f
                val thud = sin(2f * PI.toFloat() * 78f * t) * exp(-t * 20f)
                (thud * 0.65f + sin(2f * PI.toFloat() * f * t) * 0.48f) * exp(-t * 6.5f)
            }
            AudioEvent.EXIT_VEHICLE -> toneSequence(0.16f) { t ->
                val f = 380f - t * 1300f
                sin(2f * PI.toFloat() * f.coerceAtLeast(110f) * t) * exp(-t * 10f) * 0.5f
            }
            AudioEvent.HEAT_UP -> toneSequence(0.38f) { t ->
                val f = if ((t * 10f).toInt() % 2 == 0) 640f else 880f
                sin(2f * PI.toFloat() * f * t) * exp(-t * 3.2f) * 0.55f
            }
            AudioEvent.HEAT_CLEAR -> toneSequence(0.45f) { t ->
                val f = when {
                    t < 0.14f -> 523f
                    t < 0.28f -> 659f
                    else -> 784f
                }
                sin(2f * PI.toFloat() * f * t) * exp(-t * 2.8f) * 0.55f
            }
            AudioEvent.VICTORY -> toneSequence(0.62f) { t ->
                val f = when {
                    t < 0.12f -> 523f
                    t < 0.24f -> 659f
                    t < 0.36f -> 784f
                    else -> 1046f
                }
                (sin(2f * PI.toFloat() * f * t) + 0.35f * sin(4f * PI.toFloat() * f * t)) * exp(-t * 2.2f) * 0.58f
            }
            AudioEvent.SIREN_CHIRP -> toneSequence(0.65f) { t ->
                val f = 660f + sin(2f * PI.toFloat() * 1.9f * t) * 245f
                val sig = sin(2f * PI.toFloat() * f * t) * 0.72f + sin(4f * PI.toFloat() * f * t) * 0.22f
                tanh(sig) * sin((t / 0.65f) * PI.toFloat()) * 0.34f
            }
            AudioEvent.HORN -> toneSequence(0.24f) { t ->
                val dual = sin(2f * PI.toFloat() * 370f * t) * 0.45f + sin(2f * PI.toFloat() * 466f * t) * 0.45f
                tanh(dual * 1.15f) * (if (t < 0.19f) 0.85f else exp(-(t - 0.19f) * 35f))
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
