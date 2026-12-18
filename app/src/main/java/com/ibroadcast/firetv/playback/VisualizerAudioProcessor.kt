package com.ibroadcast.firetv.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import nl.neerdael.projectm.core.ProjectMJNI
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

object VisualizerAudioBridge {
    val isActive = AtomicBoolean(false)
    val isInitialized = AtomicBoolean(false)
}

/**
 * Pass-through ExoPlayer AudioProcessor that taps decoded PCM samples directly for
 * projectM / MilkDrop rendering without requiring Android's RECORD_AUDIO permission.
 *
 * When [VisualizerAudioBridge.isActive] is false, this does a straight zero-overhead
 * buffer copy and sends nothing to native code.
 */
@UnstableApi
class VisualizerAudioProcessor : BaseAudioProcessor() {

    private val waveChunk = ByteArray(1024)
    private var wavePos = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        // Tap PCM samples before advancing inputBuffer position
        if (VisualizerAudioBridge.isActive.get() && VisualizerAudioBridge.isInitialized.get()) {
            val view = inputBuffer.duplicate().order(inputBuffer.order())
            val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
            when (inputAudioFormat.encoding) {
                C.ENCODING_PCM_16BIT -> feedPcm16(view, channels)
                C.ENCODING_PCM_FLOAT -> feedPcmFloat(view, channels)
            }
        }

        // Pass audio through untouched to ExoPlayer's output sink
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    private fun feedPcm16(buf: ByteBuffer, channels: Int) {
        val bytesPerFrame = channels * 2
        while (buf.remaining() >= bytesPerFrame) {
            var sum = 0
            for (ch in 0 until channels) {
                sum += buf.short.toInt()
            }
            val mono = sum / channels
            // Convert signed 16-bit [-32768..32767] -> unsigned 8-bit [0..255]
            waveChunk[wavePos++] = ((mono shr 8) + 128).coerceIn(0, 255).toByte()
            if (wavePos >= waveChunk.size) {
                runCatching { ProjectMJNI.addWaveform(waveChunk, wavePos) }
                wavePos = 0
            }
        }
    }

    private fun feedPcmFloat(buf: ByteBuffer, channels: Int) {
        val bytesPerFrame = channels * 4
        while (buf.remaining() >= bytesPerFrame) {
            var sum = 0f
            for (ch in 0 until channels) {
                sum += buf.float
            }
            val mono = (sum / channels).coerceIn(-1f, 1f)
            waveChunk[wavePos++] = ((mono * 127f) + 128f).toInt().coerceIn(0, 255).toByte()
            if (wavePos >= waveChunk.size) {
                runCatching { ProjectMJNI.addWaveform(waveChunk, wavePos) }
                wavePos = 0
            }
        }
    }

    override fun onFlush() {
        wavePos = 0
    }

    override fun onReset() {
        wavePos = 0
    }
}
