package com.example.audio

import android.net.Uri

data class AudioFileInfo(
  val uri: Uri,
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val durationMs: Long,
  val sampleRate: Int = 44100,
  val channelCount: Int = 2
)

data class ProcessingConfig(
  val minSilenceToKeepSec: Float = 0.02f, // Default requested: 0.02s
  val silenceThresholdDb: Float = -40f,  // -60dB to -20dB
  val minSilenceDurationSec: Float = 0.05f, // Minimum silence duration required to trigger trimming
  val crossfadeMs: Int = 4               // Micro cross-fade to prevent audio click/pop
)

data class ProcessingResult(
  val originalDurationMs: Long,
  val processedDurationMs: Long,
  val silenceRemovedMs: Long,
  val silenceRemovedPercentage: Float,
  val pausesTrimmedCount: Int,
  val originalWaveform: List<Float>,
  val processedWaveform: List<Float>,
  val outputFilePath: String,
  val outputFileName: String,
  val outputUri: Uri?,
  val outputSizeBytes: Long
)

data class SavedAudioFile(
  val id: String,
  val fileName: String,
  val filePath: String,
  val uri: Uri,
  val durationMs: Long,
  val sizeBytes: Long,
  val timestamp: Long,
  val minSilenceKeptSec: Float
)

sealed class ProcessingState {
  object Idle : ProcessingState()
  data class Processing(val progress: Float, val stageMessage: String) : ProcessingState()
  data class Success(val result: ProcessingResult) : ProcessingState()
  data class Error(val message: String) : ProcessingState()
}
