package com.hotspot.gamebooster

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class BypassSoundPlayer {

    private var activeTrack: AudioTrack? = null
    private var inactiveTrack: AudioTrack? = null

    fun playTransition(newState: BypassProbe.BypassState) {
        try {
            val track = when (newState) {
                BypassProbe.BypassState.ACTIVE ->
                    activeTrack ?: createChimeTrack(START_HZ_ACTIVE, END_HZ_ACTIVE).also {
                        activeTrack = it
                    }

                BypassProbe.BypassState.INACTIVE ->
                    inactiveTrack ?: createChimeTrack(START_HZ_INACTIVE, END_HZ_INACTIVE).also {
                        inactiveTrack = it
                    }
            } ?: return

            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        } catch (_: RuntimeException) {
            // Audio HAL unavailable or restricted; ignore safely.
        }
    }

    fun release() {
        releaseTrack(activeTrack)
        activeTrack = null
        releaseTrack(inactiveTrack)
        inactiveTrack = null
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.release()
        } catch (_: RuntimeException) {
            // Ignore teardown errors.
        }
    }

    private fun createChimeTrack(firstHz: Double, secondHz: Double): AudioTrack? {
        val pcm = buildTwoNotePcm(firstHz, secondHz)
        val byteCount = pcm.size * 2

        // Use USAGE_MEDIA so bypass chimes remain audible during Silent/Vibrate/DND hotspot sessions.
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(byteCount)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }

        if (track.write(pcm, 0, pcm.size) <= 0) {
            track.release()
            return null
        }
        return track
    }

    private fun buildTwoNotePcm(firstHz: Double, secondHz: Double): ShortArray {
        val noteSamples = (SAMPLE_RATE_HZ * NOTE_DURATION_MS) / 1000
        val gapSamples = (SAMPLE_RATE_HZ * GAP_DURATION_MS) / 1000
        val samples = ShortArray(noteSamples * 2 + gapSamples)

        writeNote(samples, offset = 0, length = noteSamples, freqHz = firstHz)
        writeNote(samples, offset = noteSamples + gapSamples, length = noteSamples, freqHz = secondHz)
        return samples
    }

    private fun writeNote(buffer: ShortArray, offset: Int, length: Int, freqHz: Double) {
        val twoPiFOverSr = (2.0 * PI * freqHz) / SAMPLE_RATE_HZ
        val maxAmp = Short.MAX_VALUE * AMPLITUDE
        val fadeSamples = (length / 5).coerceAtLeast(1)

        for (i in 0 until length) {
            val env = when {
                i < fadeSamples -> 0.5 * (1.0 - cos(PI * i / fadeSamples))
                i >= length - fadeSamples -> 0.5 * (1.0 - cos(PI * (length - 1 - i) / fadeSamples))
                else -> 1.0
            }
            val phase = twoPiFOverSr * i
            val wave = (sin(phase) + 0.18 * sin(2.0 * phase)) / 1.18
            val sample = wave * maxAmp * env
            buffer[offset + i] = sample.roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 44_100
        private const val NOTE_DURATION_MS = 90
        private const val GAP_DURATION_MS = 25
        private const val AMPLITUDE = 0.32

        private const val START_HZ_ACTIVE = 523.25   // C5
        private const val END_HZ_ACTIVE = 783.99     // G5
        private const val START_HZ_INACTIVE = 659.25 // E5
        private const val END_HZ_INACTIVE = 440.00   // A4
    }
}
