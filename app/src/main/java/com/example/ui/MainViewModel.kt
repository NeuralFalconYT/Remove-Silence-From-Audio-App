package com.example.ui

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioDecoder
import com.example.audio.AudioExporter
import com.example.audio.AudioFileInfo
import com.example.audio.AudioPlayerController
import com.example.audio.AudioRecorderManager
import com.example.audio.PlaybackState
import com.example.audio.ProcessingConfig
import com.example.audio.ProcessingResult
import com.example.audio.ProcessingState
import com.example.audio.RecordingState
import com.example.audio.SampleAudioGenerator
import com.example.audio.SavedAudioFile
import com.example.audio.SilenceProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {

  companion object {
    private const val TAG = "MainViewModel"
  }

  private val context = application.applicationContext
  private val audioDecoder = AudioDecoder(context)
  private val silenceProcessor = SilenceProcessor()
  private val audioExporter = AudioExporter(context)
  val audioPlayer = AudioPlayerController(context, viewModelScope)
  val audioRecorder = AudioRecorderManager(context, viewModelScope)

  private val _selectedAudio = MutableStateFlow<AudioFileInfo?>(null)
  val selectedAudio: StateFlow<AudioFileInfo?> = _selectedAudio.asStateFlow()

  private val _config = MutableStateFlow(
    ProcessingConfig(
      minSilenceToKeepSec = 0.02f, // 0.02 seconds default
      silenceThresholdDb = -40f,
      minSilenceDurationSec = 0.04f,
      crossfadeMs = 4
    )
  )
  val config: StateFlow<ProcessingConfig> = _config.asStateFlow()

  private val _processingState = MutableStateFlow<ProcessingState>(ProcessingState.Idle)
  val processingState: StateFlow<ProcessingState> = _processingState.asStateFlow()

  val playbackState: StateFlow<PlaybackState> = audioPlayer.playbackState
  val recordingState: StateFlow<RecordingState> = audioRecorder.state

  private val _savedFiles = MutableStateFlow<List<SavedAudioFile>>(emptyList())
  val savedFiles: StateFlow<List<SavedAudioFile>> = _savedFiles.asStateFlow()

  init {
    loadSavedFiles()
  }

  fun loadSavedFiles() {
    viewModelScope.launch {
      val files = audioExporter.getSavedFiles()
      _savedFiles.value = files
    }
  }

  fun selectAudioUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      try {
        audioPlayer.stopPlayback()
        var fileName = "audio_track"
        var sizeBytes = 0L
        var mimeType = "audio/*"

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: "audio_track"
            if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
          }
        }

        mimeType = context.contentResolver.getType(uri) ?: "audio/*"

        var durationMs = 0L
        var sampleRate = 44100
        var channels = 2

        try {
          val retriever = MediaMetadataRetriever()
          retriever.setDataSource(context, uri)
          val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          durationMs = durStr?.toLongOrNull() ?: 0L
          retriever.release()
        } catch (e: Exception) {
          Log.w(TAG, "Could not extract metadata via retriever", e)
        }

        _selectedAudio.value = AudioFileInfo(
          uri = uri,
          fileName = fileName,
          mimeType = mimeType,
          sizeBytes = sizeBytes,
          durationMs = durationMs,
          sampleRate = sampleRate,
          channelCount = channels
        )
        _processingState.value = ProcessingState.Idle
      } catch (e: Exception) {
        Log.e(TAG, "Error selecting audio file", e)
        _processingState.value = ProcessingState.Error("Failed to open audio file: ${e.localizedMessage}")
      }
    }
  }

  fun loadDemoSampleAudio() {
    viewModelScope.launch {
      try {
        _processingState.value = ProcessingState.Processing(0.1f, "Generating sample audio with speech pauses...")
        val uri = SampleAudioGenerator.generateDemoAudioFile(context)
        selectAudioUri(uri)
      } catch (e: Exception) {
        Log.e(TAG, "Error generating demo audio", e)
        _processingState.value = ProcessingState.Error("Failed to generate demo sample: ${e.localizedMessage}")
      }
    }
  }

  fun updateMinSilenceToKeep(valueSec: Float) {
    _config.value = _config.value.copy(minSilenceToKeepSec = valueSec)
  }

  fun updateSilenceThreshold(thresholdDb: Float) {
    _config.value = _config.value.copy(silenceThresholdDb = thresholdDb)
  }

  fun processSilenceRemoval() {
    val audioInfo = _selectedAudio.value ?: return

    viewModelScope.launch {
      try {
        audioPlayer.stopPlayback()
        _processingState.value = ProcessingState.Processing(0.05f, "Decoding audio stream...")

        val decoded = audioDecoder.decodeAudioToPcm(audioInfo.uri) { decProg ->
          _processingState.value = ProcessingState.Processing(decProg, "Decoding audio stream...")
        }

        _processingState.value = ProcessingState.Processing(0.50f, "Analyzing and removing silences...")

        val processed = silenceProcessor.processSilence(decoded, _config.value) { procProg ->
          _processingState.value = ProcessingState.Processing(procProg, "Trimming silences > ${_config.value.minSilenceToKeepSec}s...")
        }

        _processingState.value = ProcessingState.Processing(0.92f, "Saving processed audio to Downloads...")

        val (localFile, mediaStoreUri, fileName) = audioExporter.exportToDownloads(
          samples = processed.processedSamples,
          sampleRate = decoded.sampleRate,
          channelCount = decoded.channelCount,
          baseFileName = audioInfo.fileName,
          minSilenceKeptSec = _config.value.minSilenceToKeepSec
        )

        val result = ProcessingResult(
          originalDurationMs = processed.originalDurationMs,
          processedDurationMs = processed.processedDurationMs,
          silenceRemovedMs = processed.silenceRemovedMs,
          silenceRemovedPercentage = processed.silenceRemovedPercentage,
          pausesTrimmedCount = processed.pausesTrimmedCount,
          originalWaveform = processed.originalWaveform,
          processedWaveform = processed.processedWaveform,
          outputFilePath = localFile.absolutePath,
          outputFileName = fileName,
          outputUri = mediaStoreUri ?: Uri.fromFile(localFile),
          outputSizeBytes = localFile.length()
        )

        _processingState.value = ProcessingState.Success(result)
        loadSavedFiles()
      } catch (e: Exception) {
        Log.e(TAG, "Processing failed", e)
        _processingState.value = ProcessingState.Error("Error removing silence: ${e.localizedMessage ?: "Unknown error"}")
      }
    }
  }

  fun playOriginal() {
    val audioInfo = _selectedAudio.value ?: return
    audioPlayer.playUri(audioInfo.uri, "original")
  }

  fun playProcessed() {
    val state = _processingState.value
    if (state is ProcessingState.Success) {
      val file = File(state.result.outputFilePath)
      if (file.exists()) {
        audioPlayer.playFile(file, "processed")
      } else if (state.result.outputUri != null) {
        audioPlayer.playUri(state.result.outputUri, "processed")
      }
    }
  }

  fun playSavedFile(savedFile: SavedAudioFile) {
    audioPlayer.playUri(savedFile.uri, "saved_${savedFile.id}")
  }

  fun shareCurrentProcessed() {
    val state = _processingState.value
    if (state is ProcessingState.Success) {
      val file = File(state.result.outputFilePath)
      if (file.exists()) {
        audioExporter.shareAudioFile(file)
      }
    }
  }

  fun shareSavedFile(savedFile: SavedAudioFile) {
    val file = File(savedFile.filePath)
    if (file.exists()) {
      audioExporter.shareAudioFile(file)
    }
  }

  fun deleteSavedFile(savedFile: SavedAudioFile) {
    if (playbackState.value.tag == "saved_${savedFile.id}") {
      audioPlayer.stopPlayback()
    }
    audioExporter.deleteSavedFile(savedFile.filePath)
    loadSavedFiles()
  }

  fun startRecording() {
    audioPlayer.stopPlayback()
    audioRecorder.startRecording()
  }

  fun finishRecording() {
    val recordedUri = audioRecorder.stopRecording()
    if (recordedUri != null) {
      selectAudioUri(recordedUri)
    }
  }

  fun cancelRecording() {
    audioRecorder.cancelRecording()
  }

  override fun onCleared() {
    super.onCleared()
    audioPlayer.stopPlayback()
  }
}
