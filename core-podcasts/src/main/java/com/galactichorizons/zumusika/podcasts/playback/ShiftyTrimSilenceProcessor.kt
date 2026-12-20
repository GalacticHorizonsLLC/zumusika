/*
 * Copyright Automattic / Pocket Casts (https://github.com/Automattic/pocket-casts-android)
 * Licensed under the Mozilla Public License Version 2.0 (MPL-2.0).
 * Adapted for Zunedroid (2026).
 */
package com.galactichorizons.zumusika.podcasts.playback

import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import java.nio.ByteBuffer
import kotlin.math.absoluteValue
import kotlin.math.min
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds

/**
 * Ported from Pocket Casts' ShiftyTrimSilenceProcessor.
 * Real-time PCM-16 silence-trimming Media3 AudioProcessor with dynamic mode switching.
 */
@OptIn(UnstableApi::class)
class ShiftyTrimSilenceProcessor(
    private var onSkippedListener: SkippedListener = SkippedListener {}
) : BaseAudioProcessor() {
    private var bytesPerFrame: Int = 0
    @Volatile var enabled: Boolean = false
    @Volatile var minimumSilenceDuration: Duration = 550.milliseconds
    @Volatile var paddingSilenceDuration: Duration = 140.milliseconds
    @Volatile var silenceThresholdLevel: Short = DEFAULT_SILENCE_THRESHOLD_LEVEL

    private var maybeSilenceBuffer = Util.EMPTY_BYTE_ARRAY
    private var maybeSilenceBufferSize = 0
    private var paddingBuffer = Util.EMPTY_BYTE_ARRAY
    private var paddingBufferSize = 0

    private var state = NoiseState.Noisy
    private var hasOutputNoise = false

    var skippedFrames = 0L
        private set

    fun setMode(mode: TrimSilenceMode) {
        if (mode == TrimSilenceMode.OFF) {
            enabled = false
        } else {
            minimumSilenceDuration = mode.minSilenceMs.milliseconds
            paddingSilenceDuration = mode.paddingMs.milliseconds
            silenceThresholdLevel = mode.threshold
            enabled = true
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return if (enabled) inputAudioFormat else AudioFormat.NOT_SET
    }

    @SuppressLint("MissingSuperCall")
    override fun isActive(): Boolean = enabled

    override fun queueInput(inputBuffer: ByteBuffer) {
        while (inputBuffer.hasRemaining() && !hasPendingOutput()) {
            when (state) {
                NoiseState.Noisy -> processNoisy(inputBuffer)
                NoiseState.MaybeSilent -> processMaybeSilent(inputBuffer)
                NoiseState.Silent -> processSilent(inputBuffer)
            }
        }
    }

    override fun onQueueEndOfStream() {
        if (maybeSilenceBufferSize > 0) {
            output(maybeSilenceBuffer, maybeSilenceBufferSize)
        }
        if (!hasOutputNoise && bytesPerFrame > 0) {
            skippedFrames += paddingBufferSize / bytesPerFrame
        }
        hasOutputNoise = false
        maybeSilenceBuffer = Util.EMPTY_BYTE_ARRAY
        maybeSilenceBufferSize = 0
        paddingBuffer = Util.EMPTY_BYTE_ARRAY
        paddingBufferSize = 0
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        super.onFlush(streamMetadata)
        if (enabled && inputAudioFormat.sampleRate > 0) {
            onSkippedListener.onSkippedFrames(skippedFrames.frameCountToDuration())
            bytesPerFrame = inputAudioFormat.bytesPerFrame.coerceAtLeast(1)
            val targetMaybeSize = (minimumSilenceDuration.toFrameCount() * bytesPerFrame).coerceAtLeast(bytesPerFrame)
            if (maybeSilenceBuffer.size != targetMaybeSize) {
                maybeSilenceBuffer = ByteArray(targetMaybeSize)
            }
            val targetPaddingSize = (paddingSilenceDuration.toFrameCount() * bytesPerFrame).coerceAtMost(targetMaybeSize / 2)
            paddingBufferSize = targetPaddingSize
            if (paddingBuffer.size != paddingBufferSize) {
                paddingBuffer = ByteArray(paddingBufferSize)
            }
        }
        state = NoiseState.Noisy
        skippedFrames = 0L
        maybeSilenceBufferSize = 0
        hasOutputNoise = false
    }

    override fun onReset() {
        hasOutputNoise = false
        maybeSilenceBuffer = Util.EMPTY_BYTE_ARRAY
        maybeSilenceBufferSize = 0
        paddingBuffer = Util.EMPTY_BYTE_ARRAY
        paddingBufferSize = 0
    }

    private fun processNoisy(inputBuffer: ByteBuffer) {
        val limit = inputBuffer.limit()
        inputBuffer.limit(min(limit, inputBuffer.position() + maybeSilenceBuffer.size))
        val noiseLimit = findNoiseLimit(inputBuffer)
        if (noiseLimit == inputBuffer.position()) {
            state = NoiseState.MaybeSilent
        } else {
            inputBuffer.limit(noiseLimit)
            output(inputBuffer)
        }
        inputBuffer.limit(limit)
    }

    private fun processMaybeSilent(inputBuffer: ByteBuffer) {
        val limit = inputBuffer.limit()
        val noisePosition = findNoisePosition(inputBuffer)
        val maybeSilenceInputSize = noisePosition - inputBuffer.position()
        val maybeSilenceBufferRemaining = maybeSilenceBuffer.size - maybeSilenceBufferSize
        if (noisePosition < limit && maybeSilenceInputSize < maybeSilenceBufferRemaining) {
            output(maybeSilenceBuffer, maybeSilenceBufferSize)
            maybeSilenceBufferSize = 0
            state = NoiseState.Noisy
        } else {
            val bytesToWrite = min(maybeSilenceInputSize, maybeSilenceBufferRemaining)
            inputBuffer.limit(inputBuffer.position() + bytesToWrite)
            inputBuffer[maybeSilenceBuffer, maybeSilenceBufferSize, bytesToWrite]
            maybeSilenceBufferSize += bytesToWrite
            if (maybeSilenceBufferSize == maybeSilenceBuffer.size) {
                if (hasOutputNoise) {
                    output(maybeSilenceBuffer, paddingBufferSize)
                    skippedFrames += (maybeSilenceBufferSize - paddingBufferSize * 2) / bytesPerFrame
                } else {
                    skippedFrames += (maybeSilenceBufferSize - paddingBufferSize) / bytesPerFrame
                }
                updatePaddingBuffer(inputBuffer, maybeSilenceBuffer, maybeSilenceBufferSize)
                maybeSilenceBufferSize = 0
                state = NoiseState.Silent
            }
            inputBuffer.limit(limit)
        }
    }

    private fun processSilent(inputBuffer: ByteBuffer) {
        val limit = inputBuffer.limit()
        val noisyPosition = findNoisePosition(inputBuffer)
        inputBuffer.limit(noisyPosition)
        skippedFrames += inputBuffer.remaining() / bytesPerFrame
        updatePaddingBuffer(inputBuffer, paddingBuffer, paddingBufferSize)
        if (noisyPosition < limit) {
            output(paddingBuffer, paddingBufferSize)
            state = NoiseState.Noisy
            inputBuffer.limit(limit)
        }
    }

    private fun output(data: ByteArray, size: Int) {
        replaceOutputBuffer(size).put(data, 0, size).flip()
        if (size > 0) hasOutputNoise = true
    }

    private fun output(data: ByteBuffer) {
        val size = data.remaining()
        replaceOutputBuffer(size).put(data).flip()
        if (size > 0) hasOutputNoise = true
    }

    private fun updatePaddingBuffer(input: ByteBuffer, buffer: ByteArray, size: Int) {
        if (paddingBufferSize <= 0) return
        val fromInputSize = min(input.remaining(), paddingBufferSize)
        val fromBufferSize = (paddingBufferSize - fromInputSize).coerceAtLeast(0).coerceAtMost(size)
        if (fromBufferSize > 0) {
            buffer.copyInto(
                destination = paddingBuffer,
                destinationOffset = 0,
                startIndex = size - fromBufferSize,
                endIndex = size
            )
        }
        input.position(input.limit() - fromInputSize)
        input.get(paddingBuffer, fromBufferSize, fromInputSize)
    }

    private fun Duration.toFrameCount(): Int =
        (inWholeMicroseconds * inputAudioFormat.sampleRate / C.MICROS_PER_SECOND).toInt()

    private fun Long.frameCountToDuration(): Duration =
        (this * C.MICROS_PER_SECOND / inputAudioFormat.sampleRate.coerceAtLeast(1)).microseconds

    private fun findNoisePosition(buffer: ByteBuffer): Int {
        for (i in buffer.position() until buffer.limit() step 2) {
            if (i + 1 < buffer.limit() && buffer.getShort(i).toInt().absoluteValue > silenceThresholdLevel) {
                return bytesPerFrame * (i / bytesPerFrame)
            }
        }
        return buffer.limit()
    }

    private fun findNoiseLimit(buffer: ByteBuffer): Int {
        for (i in (buffer.limit() - 2) downTo buffer.position() step 2) {
            if (buffer.getShort(i).toInt().absoluteValue > silenceThresholdLevel) {
                return min(buffer.limit(), bytesPerFrame * (i / bytesPerFrame) + bytesPerFrame)
            }
        }
        return buffer.position()
    }

    fun interface SkippedListener {
        fun onSkippedFrames(duration: Duration)
    }

    private enum class NoiseState {
        Noisy, MaybeSilent, Silent
    }

    companion object {
        const val DEFAULT_SILENCE_THRESHOLD_LEVEL: Short = 250
    }
}
