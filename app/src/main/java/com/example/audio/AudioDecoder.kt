package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioDecoder(private val context: Context) {

  companion object {
    private const val TAG = "AudioDecoder"
    private const val TIMEOUT_US = 5000L
  }

  data class DecodedPcm(
    val samples: ShortArray,
    val sampleRate: Int,
    val channelCount: Int,
    val durationMs: Long
  )

  suspend fun decodeAudioToPcm(
    uri: Uri,
    onProgress: (Float) -> Unit = {}
  ): DecodedPcm = withContext(Dispatchers.IO) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null

    try {
      context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
        extractor.setDataSource(pfd.fileDescriptor)
      } ?: throw IllegalStateException("Could not open audio file URI")

      val trackIndex = selectAudioTrack(extractor)
      if (trackIndex < 0) {
        throw IllegalArgumentException("No audio track found in selected file")
      }

      extractor.selectTrack(trackIndex)
      val format = extractor.getTrackFormat(trackIndex)
      val mime = format.getString(MediaFormat.KEY_MIME)
        ?: throw IllegalArgumentException("Audio MIME type missing")

      val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
      } else 44100

      val channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
      } else 2

      val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
        format.getLong(MediaFormat.KEY_DURATION)
      } else 0L

      codec = MediaCodec.createDecoderByType(mime)
      codec.configure(format, null, null, 0)
      codec.start()

      val outputStream = ByteArrayOutputStream()
      val bufferInfo = MediaCodec.BufferInfo()
      var isInputEos = false
      var isOutputEos = false

      while (!isOutputEos) {
        if (!isInputEos) {
          val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
          if (inIndex >= 0) {
            val inputBuffer = codec.getInputBuffer(inIndex)
            if (inputBuffer != null) {
              val sampleSize = extractor.readSampleData(inputBuffer, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(
                  inIndex, 0, 0, 0L,
                  MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
                isInputEos = true
              } else {
                val sampleTime = extractor.sampleTime
                codec.queueInputBuffer(inIndex, 0, sampleSize, sampleTime, 0)
                extractor.advance()

                if (durationUs > 0) {
                  val prog = (sampleTime.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                  onProgress(prog * 0.45f) // Decoding is first 45% of total progress
                }
              }
            }
          }
        }

        val outIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
        if (outIndex >= 0) {
          val outputBuffer = codec.getOutputBuffer(outIndex)
          if (outputBuffer != null && bufferInfo.size > 0) {
            outputBuffer.position(bufferInfo.offset)
            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
            val chunk = ByteArray(bufferInfo.size)
            outputBuffer.get(chunk)
            outputStream.write(chunk)
          }
          codec.releaseOutputBuffer(outIndex, false)

          if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            isOutputEos = true
          }
        }
      }

      val pcmBytes = outputStream.toByteArray()
      val pcmShorts = ShortArray(pcmBytes.size / 2)
      ByteBuffer.wrap(pcmBytes)
        .order(ByteOrder.LITTLE_ENDIAN)
        .asShortBuffer()
        .get(pcmShorts)

      val totalSamplesPerChannel = if (channelCount > 0) pcmShorts.size / channelCount else pcmShorts.size
      val calculatedDurationMs = if (sampleRate > 0) {
        (totalSamplesPerChannel.toLong() * 1000L) / sampleRate
      } else (durationUs / 1000L)

      Log.d(TAG, "Successfully decoded ${pcmShorts.size} samples, sampleRate=$sampleRate, channels=$channelCount, duration=${calculatedDurationMs}ms")

      DecodedPcm(
        samples = pcmShorts,
        sampleRate = sampleRate,
        channelCount = channelCount,
        durationMs = calculatedDurationMs
      )
    } finally {
      try {
        codec?.stop()
        codec?.release()
      } catch (e: Exception) {
        Log.w(TAG, "Error releasing codec", e)
      }
      try {
        extractor.release()
      } catch (e: Exception) {
        Log.w(TAG, "Error releasing extractor", e)
      }
    }
  }

  private fun selectAudioTrack(extractor: MediaExtractor): Int {
    for (i in 0 until extractor.trackCount) {
      val format = extractor.getTrackFormat(i)
      val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
      if (mime.startsWith("audio/")) {
        return i
      }
    }
    return -1
  }
}
