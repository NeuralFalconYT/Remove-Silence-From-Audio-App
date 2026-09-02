package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class RecordingState(
  val isRecording: Boolean = false,
  val durationMs: Long = 0L,
  val amplitudeLevel: Float = 0f,
  val recordedFileUri: Uri? = null
)

class AudioRecorderManager(
  private val context: Context,
  private val scope: CoroutineScope
) {
  companion object {
    private const val TAG = "AudioRecorderManager"
  }

  private var mediaRecorder: MediaRecorder? = null
  private var currentOutputFile: File? = null
  private var recordTimerJob: Job? = null
  private var startTimeMs: Long = 0L

  private val _state = MutableStateFlow(RecordingState())
  val state: StateFlow<RecordingState> = _state.asStateFlow()

  fun startRecording(): Boolean {
    try {
      val recordDir = File(context.cacheDir, "recordings")
      if (!recordDir.exists()) recordDir.mkdirs()
      val outputFile = File(recordDir, "recording_${System.currentTimeMillis()}.m4a")
      currentOutputFile = outputFile

      val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }

      recorder.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioSamplingRate(44100)
        setAudioEncodingBitRate(128000)
        setOutputFile(outputFile.absolutePath)
        prepare()
        start()
      }

      mediaRecorder = recorder
      startTimeMs = System.currentTimeMillis()
      _state.value = RecordingState(isRecording = true)

      startTracking()
      return true
    } catch (e: Exception) {
      Log.e(TAG, "Error starting voice recording", e)
      _state.value = RecordingState(isRecording = false)
      return false
    }
  }

  fun stopRecording(): Uri? {
    stopTracking()
    try {
      mediaRecorder?.apply {
        stop()
        release()
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error stopping recorder", e)
    }
    mediaRecorder = null

    val file = currentOutputFile
    val uri = if (file != null && file.exists() && file.length() > 0) {
      Uri.fromFile(file)
    } else null

    _state.value = RecordingState(
      isRecording = false,
      durationMs = 0L,
      amplitudeLevel = 0f,
      recordedFileUri = uri
    )
    return uri
  }

  fun cancelRecording() {
    stopTracking()
    try {
      mediaRecorder?.apply {
        stop()
        release()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Error canceling recorder", e)
    }
    mediaRecorder = null
    currentOutputFile?.delete()
    currentOutputFile = null
    _state.value = RecordingState(isRecording = false)
  }

  private fun startTracking() {
    stopTracking()
    recordTimerJob = scope.launch(Dispatchers.Main) {
      while (isActive && mediaRecorder != null) {
        val elapsed = System.currentTimeMillis() - startTimeMs
        val maxAmp = try {
          mediaRecorder?.maxAmplitude ?: 0
        } catch (e: Exception) {
          0
        }
        val normalizedAmp = (maxAmp / 32767f).coerceIn(0f, 1f)
        _state.value = _state.value.copy(
          durationMs = elapsed,
          amplitudeLevel = normalizedAmp
        )
        delay(100)
      }
    }
  }

  private fun stopTracking() {
    recordTimerJob?.cancel()
    recordTimerJob = null
  }
}
