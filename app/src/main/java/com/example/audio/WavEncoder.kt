package com.example.audio

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavEncoder {

  fun encodeToWav(
    samples: ShortArray,
    sampleRate: Int,
    channelCount: Int,
    outputFile: File
  ) {
    FileOutputStream(outputFile).use { fos ->
      writeWav(samples, sampleRate, channelCount, fos)
    }
  }

  fun writeWav(
    samples: ShortArray,
    sampleRate: Int,
    channelCount: Int,
    outputStream: OutputStream
  ) {
    val byteData = ByteArray(samples.size * 2)
    ByteBuffer.wrap(byteData)
      .order(ByteOrder.LITTLE_ENDIAN)
      .asShortBuffer()
      .put(samples)

    val totalDataLen = byteData.size
    val totalAudioLen = totalDataLen + 36
    val byteRate = sampleRate * channelCount * 2
    val blockAlign = (channelCount * 2).toShort()

    val header = ByteArray(44)
    val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)

    // RIFF chunk descriptor
    buffer.put('R'.code.toByte())
    buffer.put('I'.code.toByte())
    buffer.put('F'.code.toByte())
    buffer.put('F'.code.toByte())
    buffer.putInt(totalAudioLen)
    buffer.put('W'.code.toByte())
    buffer.put('A'.code.toByte())
    buffer.put('V'.code.toByte())
    buffer.put('E'.code.toByte())

    // "fmt " sub-chunk
    buffer.put('f'.code.toByte())
    buffer.put('m'.code.toByte())
    buffer.put('t'.code.toByte())
    buffer.put(' '.code.toByte())
    buffer.putInt(16) // Subchunk1Size for PCM
    buffer.putShort(1.toShort()) // AudioFormat 1 = PCM
    buffer.putShort(channelCount.toShort())
    buffer.putInt(sampleRate)
    buffer.putInt(byteRate)
    buffer.putShort(blockAlign)
    buffer.putShort(16.toShort()) // BitsPerSample = 16

    // "data" sub-chunk
    buffer.put('d'.code.toByte())
    buffer.put('a'.code.toByte())
    buffer.put('t'.code.toByte())
    buffer.put('a'.code.toByte())
    buffer.putInt(totalDataLen)

    outputStream.write(header)
    outputStream.write(byteData)
    outputStream.flush()
  }
}
