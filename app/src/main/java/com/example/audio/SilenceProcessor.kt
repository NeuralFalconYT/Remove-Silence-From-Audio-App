package com.example.audio

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class SilenceProcessor {

  companion object {
    private const val TAG = "SilenceProcessor"
  }

  data class ProcessedAudioData(
    val processedSamples: ShortArray,
    val pausesTrimmedCount: Int,
    val originalDurationMs: Long,
    val processedDurationMs: Long,
    val silenceRemovedMs: Long,
    val silenceRemovedPercentage: Float,
    val originalWaveform: List<Float>,
    val processedWaveform: List<Float>
  )

  suspend fun processSilence(
    pcm: AudioDecoder.DecodedPcm,
    config: ProcessingConfig,
    onProgress: (Float) -> Unit = {}
  ): ProcessedAudioData = withContext(Dispatchers.Default) {
    val samples = pcm.samples
    val sampleRate = pcm.sampleRate
    val channels = pcm.channelCount
    val totalSamples = samples.size

    if (totalSamples == 0) {
      return@withContext ProcessedAudioData(
        processedSamples = ShortArray(0),
        pausesTrimmedCount = 0,
        originalDurationMs = 0,
        processedDurationMs = 0,
        silenceRemovedMs = 0,
        silenceRemovedPercentage = 0f,
        originalWaveform = emptyList(),
        processedWaveform = emptyList()
      )
    }

    // Step 1: Generate original waveform visualization (100 points)
    val originalWaveform = generateWaveformPoints(samples, channels, 100)

    // Calculate linear amplitude threshold from dB
    // dB = 20 * log10(amplitude / 32768) => amplitude = 32768 * 10^(dB/20)
    val thresholdLinear = (32768.0 * Math.pow(10.0, config.silenceThresholdDb.toDouble() / 20.0)).toFloat()

    // Frame size: 10 ms
    val frameDurationSec = 0.010f
    val frameSamplesPerChannel = max(1, (sampleRate * frameDurationSec).roundToInt())
    val frameSize = frameSamplesPerChannel * channels
    val totalFrames = (totalSamples + frameSize - 1) / frameSize

    // Mark each frame as silent (true) or non-silent/voice (false)
    val isSilentFrame = BooleanArray(totalFrames)

    for (f in 0 until totalFrames) {
      val start = f * frameSize
      val end = min(start + frameSize, totalSamples)
      var sumSquares = 0.0
      var count = 0

      for (i in start until end) {
        val s = samples[i].toDouble()
        sumSquares += s * s
        count++
      }

      val rms = if (count > 0) sqrt(sumSquares / count).toFloat() else 0f
      isSilentFrame[f] = rms < thresholdLinear
    }

    // Determine segments of silence vs active
    val minSilenceToKeepSamplesPerChannel = (sampleRate * config.minSilenceToKeepSec).roundToInt()
    val minSilenceToKeepSamplesTotal = minSilenceToKeepSamplesPerChannel * channels

    // Micro crossfade size in samples (e.g., 3ms)
    val crossfadeSamplesPerChannel = (sampleRate * (config.crossfadeMs / 1000f)).roundToInt()
    val crossfadeSamplesTotal = crossfadeSamplesPerChannel * channels

    // Output builder
    val outputList = ArrayList<ShortArray>()
    var totalOutputSamplesCount = 0
    var pausesTrimmedCount = 0

    var frameIdx = 0
    while (frameIdx < totalFrames) {
      if (!isSilentFrame[frameIdx]) {
        // Active sound frame - add all contiguous active frames
        val startSample = frameIdx * frameSize
        while (frameIdx < totalFrames && !isSilentFrame[frameIdx]) {
          frameIdx++
        }
        val endSample = min(frameIdx * frameSize, totalSamples)
        val len = endSample - startSample
        val block = ShortArray(len)
        System.arraycopy(samples, startSample, block, 0, len)
        outputList.add(block)
        totalOutputSamplesCount += len
      } else {
        // Silent section - find how long this silence continues
        val silenceStartFrame = frameIdx
        while (frameIdx < totalFrames && isSilentFrame[frameIdx]) {
          frameIdx++
        }
        val silenceEndFrame = frameIdx
        val silenceDurationSec = (silenceEndFrame - silenceStartFrame) * frameDurationSec

        val silenceStartSample = silenceStartFrame * frameSize
        val silenceEndSample = min(silenceEndFrame * frameSize, totalSamples)
        val silenceTotalSamples = silenceEndSample - silenceStartSample

        if (silenceDurationSec <= config.minSilenceToKeepSec) {
          // Silence duration is already <= minimum silence to keep. Keep intact.
          val block = ShortArray(silenceTotalSamples)
          System.arraycopy(samples, silenceStartSample, block, 0, silenceTotalSamples)
          outputList.add(block)
          totalOutputSamplesCount += silenceTotalSamples
        } else {
          // Silence is longer than minSilenceToKeepSec: trim it down to minSilenceToKeepSec!
          pausesTrimmedCount++
          val keepCount = min(minSilenceToKeepSamplesTotal, silenceTotalSamples)
          if (keepCount > 0) {
            // Keep half at the beginning and half at the end of the pause for natural decay/attack
            val halfKeep = (keepCount / (2 * channels)) * channels
            val secondHalf = keepCount - halfKeep

            if (halfKeep > 0) {
              val block1 = ShortArray(halfKeep)
              System.arraycopy(samples, silenceStartSample, block1, 0, halfKeep)
              // Apply gentle fade out
              applyFade(block1, channels, isFadeIn = false)
              outputList.add(block1)
              totalOutputSamplesCount += halfKeep
            }

            if (secondHalf > 0) {
              val block2 = ShortArray(secondHalf)
              val start2 = silenceEndSample - secondHalf
              System.arraycopy(samples, start2, block2, 0, secondHalf)
              // Apply gentle fade in
              applyFade(block2, channels, isFadeIn = true)
              outputList.add(block2)
              totalOutputSamplesCount += secondHalf
            }
          }
        }
      }

      val prog = (frameIdx.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)
      onProgress(0.45f + prog * 0.45f) // 45% -> 90%
    }

    // Assemble final processed ShortArray
    val processedSamples = ShortArray(totalOutputSamplesCount)
    var destPos = 0
    for (block in outputList) {
      System.arraycopy(block, 0, processedSamples, destPos, block.size)
      destPos += block.size
    }

    // Calculate processed duration & stats
    val originalDurationMs = pcm.durationMs
    val processedDurationMs = if (sampleRate > 0 && channels > 0) {
      ((processedSamples.size.toLong() / channels) * 1000L) / sampleRate
    } else 0L

    val silenceRemovedMs = max(0L, originalDurationMs - processedDurationMs)
    val silenceRemovedPercentage = if (originalDurationMs > 0) {
      (silenceRemovedMs.toFloat() / originalDurationMs.toFloat()) * 100f
    } else 0f

    // Processed waveform points (100 points)
    val processedWaveform = generateWaveformPoints(processedSamples, channels, 100)

    onProgress(0.95f)

    Log.d(
      TAG,
      "Silence processing complete: Original=${originalDurationMs}ms -> Processed=${processedDurationMs}ms, " +
        "Saved=${silenceRemovedMs}ms (${silenceRemovedPercentage.roundToInt()}%), Pauses trimmed=$pausesTrimmedCount"
    )

    ProcessedAudioData(
      processedSamples = processedSamples,
      pausesTrimmedCount = pausesTrimmedCount,
      originalDurationMs = originalDurationMs,
      processedDurationMs = processedDurationMs,
      silenceRemovedMs = silenceRemovedMs,
      silenceRemovedPercentage = silenceRemovedPercentage,
      originalWaveform = originalWaveform,
      processedWaveform = processedWaveform
    )
  }

  private fun applyFade(samples: ShortArray, channels: Int, isFadeIn: Boolean) {
    val totalFrames = samples.size / channels
    if (totalFrames <= 1) return

    for (f in 0 until totalFrames) {
      val factor = if (isFadeIn) {
        f.toFloat() / totalFrames.toFloat()
      } else {
        (totalFrames - 1 - f).toFloat() / totalFrames.toFloat()
      }
      for (c in 0 until channels) {
        val idx = f * channels + c
        if (idx < samples.size) {
          samples[idx] = (samples[idx] * factor).toInt().toShort()
        }
      }
    }
  }

  private fun generateWaveformPoints(samples: ShortArray, channels: Int, targetPoints: Int): List<Float> {
    if (samples.isEmpty() || targetPoints <= 0) {
      return List(targetPoints) { 0.1f }
    }

    val totalFrames = samples.size / channels
    val points = FloatArray(targetPoints)
    val framesPerPoint = max(1, totalFrames / targetPoints)

    var maxOverallAmp = 1f
    for (p in 0 until targetPoints) {
      val startFrame = p * framesPerPoint
      val endFrame = min(startFrame + framesPerPoint, totalFrames)
      var maxPeak = 0f

      for (f in startFrame until endFrame) {
        for (c in 0 until channels) {
          val idx = f * channels + c
          if (idx < samples.size) {
            val amp = abs(samples[idx].toInt()).toFloat()
            if (amp > maxPeak) maxPeak = amp
          }
        }
      }
      points[p] = maxPeak
      if (maxPeak > maxOverallAmp) {
        maxOverallAmp = maxPeak
      }
    }

    // Normalize to [0.05 .. 1.0] for great visual appearance in UI
    return points.map { peak ->
      val norm = (peak / maxOverallAmp).coerceIn(0f, 1f)
      // Boost lower amplitudes slightly with a curve for visual readability
      (sqrt(norm) * 0.95f + 0.05f).coerceIn(0.05f, 1.0f)
    }
  }
}
