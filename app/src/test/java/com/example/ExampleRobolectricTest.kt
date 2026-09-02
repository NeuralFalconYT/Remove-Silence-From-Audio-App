package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioDecoder
import com.example.audio.ProcessingConfig
import com.example.audio.SilenceProcessor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Silence Remover", appName)
  }

  @Test
  fun `verify silence processing trims pauses longer than minSilenceToKeep`() = runBlocking {
    val processor = SilenceProcessor()
    val sampleRate = 44100
    val channels = 1

    // 1 second of sound, then 1 second of silence, then 1 second of sound
    val soundSamples = ShortArray(sampleRate) { 15000 }
    val silenceSamples = ShortArray(sampleRate) { 0 }

    val totalSamples = ShortArray(sampleRate * 3)
    System.arraycopy(soundSamples, 0, totalSamples, 0, sampleRate)
    System.arraycopy(silenceSamples, 0, totalSamples, sampleRate, sampleRate)
    System.arraycopy(soundSamples, 0, totalSamples, sampleRate * 2, sampleRate)

    val pcm = AudioDecoder.DecodedPcm(
      samples = totalSamples,
      sampleRate = sampleRate,
      channelCount = channels,
      durationMs = 3000L
    )

    // Set min silence to keep to 0.02s
    val config = ProcessingConfig(
      minSilenceToKeepSec = 0.02f,
      silenceThresholdDb = -40f
    )

    val result = processor.processSilence(pcm, config)

    // The output should have stripped most of the 1s silence, keeping ~0.02s
    assertTrue(result.pausesTrimmedCount == 1)
    assertTrue(result.silenceRemovedMs > 800L)
    assertTrue(result.processedDurationMs < 2100L)
  }

  @Test
  fun `verify custom manual silence duration is respected`() = runBlocking {
    val processor = SilenceProcessor()
    val sampleRate = 44100
    val channels = 1

    // 1s sound, 1s silence, 1s sound
    val soundSamples = ShortArray(sampleRate) { 12000 }
    val silenceSamples = ShortArray(sampleRate) { 0 }

    val totalSamples = ShortArray(sampleRate * 3)
    System.arraycopy(soundSamples, 0, totalSamples, 0, sampleRate)
    System.arraycopy(silenceSamples, 0, totalSamples, sampleRate, sampleRate)
    System.arraycopy(soundSamples, 0, totalSamples, sampleRate * 2, sampleRate)

    val pcm = AudioDecoder.DecodedPcm(
      samples = totalSamples,
      sampleRate = sampleRate,
      channelCount = channels,
      durationMs = 3000L
    )

    // Custom manual duration: 0.15s (150ms)
    val config = ProcessingConfig(
      minSilenceToKeepSec = 0.15f,
      silenceThresholdDb = -40f
    )

    val result = processor.processSilence(pcm, config)
    assertTrue(result.pausesTrimmedCount == 1)
    // ~850ms removed, ~2150ms kept
    assertTrue(result.silenceRemovedMs in 750L..950L)
  }
}

