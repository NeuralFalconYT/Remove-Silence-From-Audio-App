package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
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

data class PlaybackState(
  val tag: String = "",
  val isPlaying: Boolean = false,
  val currentPositionMs: Long = 0L,
  val totalDurationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f
)

class AudioPlayerController(
  private val context: Context,
  private val scope: CoroutineScope
) {
  companion object {
    private const val TAG = "AudioPlayerController"
  }

  private var mediaPlayer: MediaPlayer? = null
  private var progressJob: Job? = null

  private val _playbackState = MutableStateFlow(PlaybackState())
  val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

  fun playFile(file: File, tag: String) {
    playUri(Uri.fromFile(file), tag)
  }

  fun playUri(uri: Uri, tag: String) {
    stopPlayback()

    try {
      val player = MediaPlayer().apply {
        setDataSource(context, uri)
        prepare()
        setOnCompletionListener {
          _playbackState.value = _playbackState.value.copy(
            isPlaying = false,
            currentPositionMs = duration.toLong()
          )
          stopProgressTracker()
        }
        start()
      }

      mediaPlayer = player
      _playbackState.value = PlaybackState(
        tag = tag,
        isPlaying = true,
        currentPositionMs = 0L,
        totalDurationMs = player.duration.toLong(),
        playbackSpeed = 1.0f
      )

      startProgressTracker()
    } catch (e: Exception) {
      Log.e(TAG, "Error playing audio URI: $uri", e)
    }
  }

  fun togglePlayPause() {
    val player = mediaPlayer ?: return
    try {
      if (player.isPlaying) {
        player.pause()
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
        stopProgressTracker()
      } else {
        player.start()
        _playbackState.value = _playbackState.value.copy(isPlaying = true)
        startProgressTracker()
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error toggle play/pause", e)
    }
  }

  fun seekTo(positionMs: Long) {
    val player = mediaPlayer ?: return
    try {
      player.seekTo(positionMs.toInt())
      _playbackState.value = _playbackState.value.copy(currentPositionMs = positionMs)
    } catch (e: Exception) {
      Log.e(TAG, "Error seeking", e)
    }
  }

  fun setPlaybackSpeed(speed: Float) {
    val player = mediaPlayer ?: return
    try {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        player.playbackParams = player.playbackParams.setSpeed(speed)
        _playbackState.value = _playbackState.value.copy(playbackSpeed = speed)
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error setting speed", e)
    }
  }

  fun stopPlayback() {
    stopProgressTracker()
    try {
      mediaPlayer?.apply {
        if (isPlaying) stop()
        reset()
        release()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Error releasing player", e)
    }
    mediaPlayer = null
    _playbackState.value = PlaybackState()
  }

  private fun startProgressTracker() {
    stopProgressTracker()
    progressJob = scope.launch(Dispatchers.Main) {
      while (isActive && mediaPlayer?.isPlaying == true) {
        val pos = mediaPlayer?.currentPosition?.toLong() ?: 0L
        _playbackState.value = _playbackState.value.copy(currentPositionMs = pos)
        delay(60)
      }
    }
  }

  private fun stopProgressTracker() {
    progressJob?.cancel()
    progressJob = null
  }
}
