package com.example.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

object SampleAudioGenerator {

  suspend fun generateDemoAudioFile(context: Context): Uri = withContext(Dispatchers.IO) {
    val sampleRate = 44100
    val channels = 1

    // Generate ~10 seconds of simulated voice phrase bursts separated by distinct silences:
    // Pattern:
    // Burst 1 (1.2s tone cluster) -> Silence 1 (1.5s pause) ->
    // Burst 2 (0.9s tone cluster) -> Silence 2 (2.0s pause) ->
    // Burst 3 (1.4s tone cluster) -> Silence 3 (0.01s tiny pause) -> Burst 4 (1.0s) -> Silence 4 (1.8s pause)
    val segments = listOf(
      Segment(durationSec = 1.2f, isSilence = false, baseFreq = 220f),
      Segment(durationSec = 1.5f, isSilence = true, baseFreq = 0f),
      Segment(durationSec = 1.0f, isSilence = false, baseFreq = 280f),
      Segment(durationSec = 2.2f, isSilence = true, baseFreq = 0f),
      Segment(durationSec = 1.4f, isSilence = false, baseFreq = 240f),
      Segment(durationSec = 0.015f, isSilence = true, baseFreq = 0f), // below 0.02s
      Segment(durationSec = 1.1f, isSilence = false, baseFreq = 300f),
      Segment(durationSec = 1.8f, isSilence = true, baseFreq = 0f)
    )

    val totalDurationSec = segments.sumOf { it.durationSec.toDouble() }.toFloat()
    val totalSamples = (sampleRate * totalDurationSec).toInt()
    val pcmSamples = ShortArray(totalSamples)

    var currentSampleIdx = 0
    for (seg in segments) {
      val segSamples = (sampleRate * seg.durationSec).toInt()
      if (seg.isSilence) {
        // Ambient noise floor (low amplitude < -50dB)
        for (i in 0 until segSamples) {
          if (currentSampleIdx < totalSamples) {
            val noise = ((Math.random() - 0.5) * 60).toInt().toShort() // Very faint background room noise
            pcmSamples[currentSampleIdx++] = noise
          }
        }
      } else {
        // Speech-like tone formant synthesis with envelope
        for (i in 0 until segSamples) {
          if (currentSampleIdx < totalSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = when {
              i < sampleRate * 0.05 -> i.toDouble() / (sampleRate * 0.05)
              i > segSamples - sampleRate * 0.05 -> (segSamples - i).toDouble() / (sampleRate * 0.05)
              else -> 1.0
            }

            // Fundamental + 2nd harmonic + 3rd harmonic
            val s1 = sin(2.0 * PI * seg.baseFreq * t) * 0.6
            val s2 = sin(2.0 * PI * (seg.baseFreq * 2.0) * t) * 0.3
            val s3 = sin(2.0 * PI * (seg.baseFreq * 3.0) * t) * 0.15
            val composite = (s1 + s2 + s3) * envelope * 20000.0

            pcmSamples[currentSampleIdx++] = composite.toInt().coerceIn(-32767, 32767).toShort()
          }
        }
      }
    }

    val demoDir = File(context.cacheDir, "demo_audio")
    if (!demoDir.exists()) demoDir.mkdirs()
    val demoFile = File(demoDir, "speech_sample_with_silences.wav")

    WavEncoder.encodeToWav(pcmSamples, sampleRate, channels, demoFile)
    Uri.fromFile(demoFile)
  }

  private data class Segment(
    val durationSec: Float,
    val isSilence: Boolean,
    val baseFreq: Float
  )
}
