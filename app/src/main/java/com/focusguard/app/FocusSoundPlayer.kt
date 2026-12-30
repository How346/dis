package com.focusguard.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class SoundscapeMode(val label: String) {
    OFF("Silent"),
    BROWN("Brown Noise"),
    RAIN("Soft Rain"),
    ALPHA("Focus Drone")
}

class FocusSoundPlayer {

    @Volatile
    private var playing = false
    private var audioThread: Thread? = null
    private var currentMode: SoundscapeMode = SoundscapeMode.OFF

    fun start(mode: SoundscapeMode) {
        if (mode == SoundscapeMode.OFF) {
            stop()
            return
        }
        if (playing && currentMode == mode) return
        stop()

        currentMode = mode
        playing = true

        audioThread = Thread {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                playing = false
                return@Thread
            }

            val buffer = ShortArray(1024)
            var brownState = 0.0
            var rainLp = 0.0
            var phase1 = 0.0
            var phase2 = 0.0
            val rng = Random(System.currentTimeMillis())

            try {
                track.play()
                while (playing) {
                    when (mode) {
                        SoundscapeMode.BROWN -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble(-1.0, 1.0)
                                brownState = (brownState + 0.03 * white) / 1.03
                                val sample = (brownState * 3.8).coerceIn(-0.9, 0.9)
                                buffer[i] = (sample * 13000.0).toInt().toShort()
                            }
                        }
                        SoundscapeMode.RAIN -> {
                            for (i in buffer.indices) {
                                val white = rng.nextDouble(-1.0, 1.0)
                                rainLp = rainLp * 0.78 + white * 0.22
                                val drop = if (rng.nextInt(1400) == 0) rng.nextDouble(-0.45, 0.45) else 0.0
                                val sample = (rainLp * 0.85 + drop).coerceIn(-0.9, 0.9)
                                buffer[i] = (sample * 11000.0).toInt().toShort()
                            }
                        }
                        SoundscapeMode.ALPHA -> {
                            // Calming 144Hz + 152Hz warm ambient binaural-style hum
                            val inc1 = 2.0 * PI * 144.0 / sampleRate
                            val inc2 = 2.0 * PI * 152.0 / sampleRate
                            for (i in buffer.indices) {
                                val s = (sin(phase1) * 0.55 + sin(phase2) * 0.45) * 0.35
                                phase1 += inc1
                                phase2 += inc2
                                if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                                if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                                buffer[i] = (s * 14000.0).toInt().toShort()
                            }
                        }
                        SoundscapeMode.OFF -> break
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        playing = false
        currentMode = SoundscapeMode.OFF
        audioThread?.interrupt()
        audioThread = null
    }
}
