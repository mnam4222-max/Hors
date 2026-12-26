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
 * Lightweight procedural SFX synthesizer for instant, zero-asset arcade audio feedback.
 */
class SoundManager {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile var enabled: Boolean = true

    private val coinPcm = synthesizeTone(durationSec = 0.14f) { t ->
        val freq = if (t < 0.06f) 880f else 1318f
        sin(2.0 * PI * freq * t).toFloat() * exp(-t * 14f) * 0.35f
    }

    private val powerupPcm = synthesizeTone(durationSec = 0.28f) { t ->
        val freq = 440f + t * 1400f
        sin(2.0 * PI * freq * t).toFloat() * exp(-t * 6f) * 0.35f
    }

    private val nearMissPcm = synthesizeTone(durationSec = 0.18f) { t ->
        val freq = 587f + t * 900f
        val env = sin(PI * (t / 0.18f)).toFloat()
        sin(2.0 * PI * freq * t).toFloat() * env * 0.28f
    }

    private val nitroPcm = synthesizeTone(durationSec = 0.42f) { t ->
        val freq = 140f + t * 620f
        val noise = (Random.nextFloat() * 2f - 1f) * 0.25f
        val env = exp(-t * 3.5f)
        (sin(2.0 * PI * freq * t).toFloat() * 0.45f + noise) * env * 0.42f
    }

    private val shieldBreakPcm = synthesizeTone(durationSec = 0.32f) { t ->
        val freq = 920f - t * 1600f
        val noise = (Random.nextFloat() * 2f - 1f) * 0.3f
        (sin(2.0 * PI * freq.coerceAtLeast(180f) * t).toFloat() * 0.5f + noise) * exp(-t * 8f) * 0.42f
    }

    private val crashPcm = synthesizeTone(durationSec = 0.48f) { t ->
        val boom = sin(2.0 * PI * (110f - t * 120f).coerceAtLeast(38f) * t).toFloat()
        val noise = (Random.nextFloat() * 2f - 1f)
        (boom * 0.55f + noise * 0.45f) * exp(-t * 5.2f) * 0.55f
    }

    private val clickPcm = synthesizeTone(durationSec = 0.055f) { t ->
        sin(2.0 * PI * 640.0 * t).toFloat() * exp(-t * 48f) * 0.24f
    }

    fun playCoin() = play(coinPcm)
    fun playPowerup() = play(powerupPcm)
    fun playNearMiss() = play(nearMissPcm)
    fun playNitro() = play(nitroPcm)
    fun playShieldBreak() = play(shieldBreakPcm)
    fun playCrash() = play(crashPcm)
    fun playClick() = play(clickPcm)

    private fun play(pcm: ShortArray) {
        if (!enabled) return
        executor.execute {
            runCatching {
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (pcm.size * 1000L / sampleRate) + 40L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizeTone(durationSec: Float, generator: (Float) -> Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val sample = generator(t).coerceIn(-1f, 1f)
            buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return buffer
    }

    fun release() {
        executor.shutdownNow()
    }
}
