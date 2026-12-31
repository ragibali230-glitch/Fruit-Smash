package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural synthesizer (Web Audio API equivalent on Android) using PCM AudioTrack.
 */
class SoundManager {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun playTap() {
        if (!enabled) return
        playBuffer {
            tone(durationSec = 0.055f, startFreq = 520f, endFreq = 760f, gain = 0.25f)
        }
    }

    fun playFruitPop(combo: Int = 0) {
        if (!enabled) return
        val boost = (combo.coerceAtMost(8)) * 45f
        playBuffer {
            val pop = tone(0.11f, 520f + boost, 980f + boost, 0.36f)
            val sparkle = tone(0.08f, 1040f + boost, 1520f + boost, 0.16f)
            mix(pop, sparkle, offsetSamples = (sampleRate * 0.025f).toInt())
        }
    }

    fun playWrongBuzzer() {
        if (!enabled) return
        playBuffer {
            sawTone(durationSec = 0.22f, startFreq = 190f, endFreq = 125f, gain = 0.28f)
        }
    }

    fun playSlingStretch() {
        if (!enabled) return
        playBuffer {
            tone(durationSec = 0.06f, startFreq = 180f, endFreq = 260f, gain = 0.15f)
        }
    }

    fun playLaunchWhoosh() {
        if (!enabled) return
        playBuffer {
            val noise = filteredNoise(0.18f, decay = 9f, gain = 0.28f, smoothing = 0.18f)
            val sweep = tone(0.14f, 440f, 160f, 0.18f)
            mix(noise, sweep, offsetSamples = 0)
        }
    }

    fun playBottleClink() {
        if (!enabled) return
        playBuffer {
            val a = tone(0.09f, 1480f, 1380f, 0.22f)
            val b = tone(0.07f, 2240f, 2120f, 0.14f)
            mix(a, b, offsetSamples = 0)
        }
    }

    fun playGlassShatter() {
        if (!enabled) return
        playBuffer {
            val len = (sampleRate * 0.38f).toInt()
            val out = FloatArray(len)
            val burst = filteredNoise(0.26f, decay = 11f, gain = 0.38f, smoothing = 0.65f)
            for (i in burst.indices) out[i] += burst[i]
            val freqs = floatArrayOf(2150f, 2870f, 3420f, 4120f, 2590f, 3780f)
            freqs.forEachIndexed { idx, f ->
                val start = (sampleRate * (idx * 0.022f)).toInt()
                val dur = 0.09f + Random.nextFloat() * 0.08f
                val shard = tone(dur, f, f * (0.94f + Random.nextFloat() * 0.08f), 0.14f)
                for (j in shard.indices) {
                    val pos = start + j
                    if (pos < out.size) out[pos] += shard[j]
                }
            }
            out
        }
    }

    fun playExplosion() {
        if (!enabled) return
        playBuffer {
            val boom = tone(0.45f, 135f, 34f, 0.50f)
            val rumble = filteredNoise(0.48f, decay = 5.5f, gain = 0.42f, smoothing = 0.08f)
            mix(boom, rumble, offsetSamples = 0)
        }
    }

    fun playWinFanfare() {
        if (!enabled) return
        playBuffer {
            val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
            val total = (sampleRate * 0.72f).toInt()
            val out = FloatArray(total)
            notes.forEachIndexed { idx, freq ->
                val start = (sampleRate * idx * 0.105f).toInt()
                val dur = if (idx == notes.lastIndex) 0.36f else 0.18f
                val n = tone(dur, freq, freq * 1.01f, 0.28f)
                for (j in n.indices) {
                    val p = start + j
                    if (p < out.size) out[p] += n[j]
                }
            }
            out
        }
    }

    fun playLoseTone() {
        if (!enabled) return
        playBuffer {
            val notes = floatArrayOf(392f, 349.23f, 293.66f)
            val total = (sampleRate * 0.56f).toInt()
            val out = FloatArray(total)
            notes.forEachIndexed { idx, freq ->
                val start = (sampleRate * idx * 0.15f).toInt()
                val n = sawTone(0.20f, freq, freq * 0.94f, 0.18f)
                for (j in n.indices) {
                    val p = start + j
                    if (p < out.size) out[p] += n[j]
                }
            }
            out
        }
    }

    private fun tone(durationSec: Float, startFreq: Float, endFreq: Float, gain: Float): FloatArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = FloatArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.5f) * (1f - exp(-t * 65f))
            out[i] = (sin(phase) * env * gain).toFloat()
        }
        return out
    }

    private fun sawTone(durationSec: Float, startFreq: Float, endFreq: Float, gain: Float): FloatArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = FloatArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += freq / sampleRate
            val saw = ((phase - phase.toInt()) * 2.0 - 1.0)
            val env = (1f - t) * (1f - exp(-t * 40f))
            out[i] = (saw * env * gain).toFloat()
        }
        return out
    }

    private fun filteredNoise(
        durationSec: Float,
        decay: Float,
        gain: Float,
        smoothing: Float,
    ): FloatArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = FloatArray(count)
        var prev = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val white = Random.nextFloat() * 2f - 1f
            prev += smoothing * (white - prev)
            val sample = if (smoothing > 0.4f) white - prev * 0.4f else prev
            out[i] = sample * exp(-t * decay) * gain
        }
        return out
    }

    private fun mix(a: FloatArray, b: FloatArray, offsetSamples: Int): FloatArray {
        val total = maxOf(a.size, b.size + offsetSamples)
        val out = FloatArray(total)
        for (i in a.indices) out[i] += a[i]
        for (i in b.indices) {
            val p = i + offsetSamples
            if (p in out.indices) out[p] += b[i]
        }
        return out
    }

    private fun playBuffer(generator: () -> FloatArray) {
        scope.launch {
            runCatching {
                val samples = generator()
                val pcm = ShortArray(samples.size) { i ->
                    (samples[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(maxOf(pcm.size * 2, AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (samples.size * 1000L / sampleRate) + 80L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }
}
