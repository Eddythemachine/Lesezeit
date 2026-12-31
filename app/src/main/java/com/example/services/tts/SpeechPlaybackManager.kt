package com.example.services.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build

/**
 * Low-latency PCM16 AudioTrack playback manager with hardware/OS PlaybackParams speed control
 * supporting 0.6x, 0.8x, 1.0x, 1.2x, 1.5x, and 2.0x playback speeds.
 */
class SpeechPlaybackManager {

    private var audioTrack: AudioTrack? = null
    private var currentSampleRate: Int = 24_000
    @Volatile
    private var currentSpeed: Float = 1.0f
    @Volatile
    private var isPaused: Boolean = false

    fun prepare(sampleRate: Int = 24_000) {
        if (audioTrack != null && currentSampleRate == sampleRate) {
            return
        }
        release()
        currentSampleRate = sampleRate
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        applySpeed(currentSpeed)
    }

    fun writePcmChunk(samples: ShortArray, sampleRate: Int): Boolean {
        if (audioTrack == null || currentSampleRate != sampleRate) {
            prepare(sampleRate)
        }
        val track = audioTrack ?: return false
        if (track.playState != AudioTrack.PLAYSTATE_PLAYING && !isPaused) {
            track.play()
        }
        while (isPaused) {
            try {
                Thread.sleep(25)
            } catch (_: InterruptedException) {
                return false
            }
        }
        var offset = 0
        while (offset < samples.size) {
            val written = track.write(samples, offset, samples.size - offset)
            if (written < 0) return false
            offset += written
        }
        return true
    }

    fun setSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.6f, 2.0f)
        applySpeed(currentSpeed)
    }

    private fun applySpeed(speed: Float) {
        val track = audioTrack ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val params = PlaybackParams().setSpeed(speed).setPitch(1.0f)
                track.playbackParams = params
            } catch (_: Exception) {
                // Device AudioTrack may not support live pitch-preserving speed adjustment while stopped
            }
        }
    }

    fun pause() {
        isPaused = true
        try {
            audioTrack?.pause()
        } catch (_: IllegalStateException) {
        }
    }

    fun resume() {
        isPaused = false
        try {
            audioTrack?.play()
        } catch (_: IllegalStateException) {
        }
    }

    fun stop() {
        isPaused = false
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
        } catch (_: IllegalStateException) {
        }
    }

    fun release() {
        isPaused = false
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }
}
