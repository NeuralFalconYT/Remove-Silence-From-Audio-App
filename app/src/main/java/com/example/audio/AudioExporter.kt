package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AudioExporter(private val context: Context) {

  companion object {
    private const val TAG = "AudioExporter"
  }

  suspend fun exportToDownloads(
    samples: ShortArray,
    sampleRate: Int,
    channelCount: Int,
    baseFileName: String,
    minSilenceKeptSec: Float
  ): Triple<File, Uri?, String> = withContext(Dispatchers.IO) {
    val cleanBaseName = baseFileName.substringBeforeLast(".")
      .replace("[^a-zA-Z0-9_-]".toRegex(), "_")
      .take(30)
      .ifEmpty { "audio" }

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val outputFileName = "${cleanBaseName}_trimmed_${(minSilenceKeptSec * 1000).toInt()}ms_$timestamp.wav"

    // 1. First write locally in app cache / files for immediate internal playback and backup
    val outputDir = File(context.filesDir, "processed_audio")
    if (!outputDir.exists()) outputDir.mkdirs()
    val localFile = File(outputDir, outputFileName)

    WavEncoder.encodeToWav(samples, sampleRate, channelCount, localFile)
    Log.d(TAG, "Local file written to: ${localFile.absolutePath} (size: ${localFile.length()} bytes)")

    // 2. Export into system Downloads folder
    var mediaStoreUri: Uri? = null
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val contentValues = ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, outputFileName)
          put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
          put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SilenceRemover")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        mediaStoreUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

        if (mediaStoreUri != null) {
          resolver.openOutputStream(mediaStoreUri)?.use { out ->
            FileInputStream(localFile).use { input ->
              input.copyTo(out)
            }
          }

          contentValues.clear()
          contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
          resolver.update(mediaStoreUri, contentValues, null, null)
          Log.d(TAG, "Successfully exported to MediaStore Downloads: $mediaStoreUri")
        }
      } else {
        // Fallback for pre-Q
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetFolder = File(publicDownloads, "SilenceRemover")
        if (!targetFolder.exists()) targetFolder.mkdirs()
        val destFile = File(targetFolder, outputFileName)
        FileInputStream(localFile).use { input ->
          FileOutputStream(destFile).use { out ->
            input.copyTo(out)
          }
        }
        mediaStoreUri = Uri.fromFile(destFile)
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed to write to public Downloads via MediaStore, falling back to local file", e)
    }

    Triple(localFile, mediaStoreUri, outputFileName)
  }

  fun shareAudioFile(file: File) {
    try {
      val authority = "${context.packageName}.fileprovider"
      val uri = FileProvider.getUriForFile(context, authority, file)

      val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/wav"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Trimmed Audio - ${file.name}")
        putExtra(Intent.EXTRA_TEXT, "Here is the audio with silence removed.")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }

      val chooser = Intent.createChooser(intent, "Share Trimmed Audio").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(chooser)
    } catch (e: Exception) {
      Log.e(TAG, "Error sharing audio file", e)
    }
  }

  suspend fun getSavedFiles(): List<SavedAudioFile> = withContext(Dispatchers.IO) {
    val dir = File(context.filesDir, "processed_audio")
    if (!dir.exists()) return@withContext emptyList()

    val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".wav") } ?: return@withContext emptyList()
    val authority = "${context.packageName}.fileprovider"

    files.sortedByDescending { it.lastModified() }.map { file ->
      val uri = try {
        FileProvider.getUriForFile(context, authority, file)
      } catch (e: Exception) {
        Uri.fromFile(file)
      }

      // Read duration from file size and sample rate if possible (standard 16bit stereo 44.1kHz estimate or header)
      val durationMs = parseWavDurationMs(file)

      SavedAudioFile(
        id = file.name,
        fileName = file.name,
        filePath = file.absolutePath,
        uri = uri,
        durationMs = durationMs,
        sizeBytes = file.length(),
        timestamp = file.lastModified(),
        minSilenceKeptSec = 0.02f
      )
    }
  }

  private fun parseWavDurationMs(file: File): Long {
    return try {
      FileInputStream(file).use { fis ->
        val header = ByteArray(44)
        val read = fis.read(header)
        if (read >= 44) {
          val channels = (header[22].toInt() and 0xFF) or ((header[23].toInt() and 0xFF) shl 8)
          val sampleRate = (header[24].toInt() and 0xFF) or
            ((header[25].toInt() and 0xFF) shl 8) or
            ((header[26].toInt() and 0xFF) shl 16) or
            ((header[27].toInt() and 0xFF) shl 24)
          val byteRate = (header[28].toInt() and 0xFF) or
            ((header[29].toInt() and 0xFF) shl 8) or
            ((header[30].toInt() and 0xFF) shl 16) or
            ((header[31].toInt() and 0xFF) shl 24)

          val dataSize = file.length() - 44
          if (byteRate > 0) {
            (dataSize * 1000L) / byteRate
          } else if (sampleRate > 0 && channels > 0) {
            (dataSize * 1000L) / (sampleRate * channels * 2)
          } else 0L
        } else 0L
      }
    } catch (e: Exception) {
      0L
    }
  }

  fun deleteSavedFile(filePath: String): Boolean {
    return try {
      val file = File(filePath)
      if (file.exists()) file.delete() else false
    } catch (e: Exception) {
      false
    }
  }
}
