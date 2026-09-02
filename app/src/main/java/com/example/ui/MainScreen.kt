package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.AudioFileInfo
import com.example.audio.PlaybackState
import com.example.audio.ProcessingConfig
import com.example.audio.ProcessingResult
import com.example.audio.ProcessingState
import com.example.audio.SavedAudioFile
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.RecordAudioSheet
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val selectedAudio by viewModel.selectedAudio.collectAsState()
  val config by viewModel.config.collectAsState()
  val processingState by viewModel.processingState.collectAsState()
  val playbackState by viewModel.playbackState.collectAsState()
  val recordingState by viewModel.recordingState.collectAsState()
  val savedFiles by viewModel.savedFiles.collectAsState()

  var showRecordSheet by remember { mutableStateOf(false) }
  val recordSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  // File Picker for all audio formats (MP3, WAV, AAC, M4A, FLAC, OGG, Opus, AMR, 3GP, etc.)
  val audioPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri: Uri? ->
    uri?.let { viewModel.selectAudioUri(it) }
  }

  // Permission launcher for voice recording
  val recordPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { isGranted ->
    if (isGranted) {
      showRecordSheet = true
      viewModel.startRecording()
    }
  }

  Scaffold(
    topBar = {
      CenterAlignedTopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(36.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.ContentCut,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Silence Remover",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold
            )
          }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface
        ),
        actions = {
          if (savedFiles.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.padding(end = 12.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              ) {
                Icon(
                  Icons.Default.Download,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "${savedFiles.size} saved",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        }
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      item {
        Spacer(modifier = Modifier.height(8.dp))
        // File selection / Hero Card
        AudioSourceSelectorCard(
          selectedAudio = selectedAudio,
          onSelectFile = { audioPickerLauncher.launch("audio/*") },
          onLoadDemo = { viewModel.loadDemoSampleAudio() },
          onRecordMic = {
            if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
              ) == PackageManager.PERMISSION_GRANTED
            ) {
              showRecordSheet = true
              viewModel.startRecording()
            } else {
              recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          }
        )
      }

      // Selected Audio File Card (if available)
      if (selectedAudio != null) {
        item {
          Spacer(modifier = Modifier.height(16.dp))
          SelectedAudioDetailsCard(
            audioInfo = selectedAudio!!,
            playbackState = playbackState,
            onPlayOriginal = { viewModel.playOriginal() },
            onTogglePlayPause = { viewModel.audioPlayer.togglePlayPause() },
            onSeek = { frac ->
              val target = (frac * (selectedAudio?.durationMs ?: 0L)).toLong()
              viewModel.audioPlayer.seekTo(target)
            }
          )
        }

        // Precision Silence Trim Settings Card
        item {
          Spacer(modifier = Modifier.height(16.dp))
          SilenceSettingsCard(
            config = config,
            onMinSilenceChange = { viewModel.updateMinSilenceToKeep(it) },
            onThresholdChange = { viewModel.updateSilenceThreshold(it) }
          )
        }

        // Primary Action: Remove Silence Button & Processing Progress
        item {
          Spacer(modifier = Modifier.height(16.dp))
          ProcessActionButton(
            processingState = processingState,
            onProcess = { viewModel.processSilenceRemoval() }
          )
        }
      }

      // Result Section (when processed successfully)
      if (processingState is ProcessingState.Success) {
        val result = (processingState as ProcessingState.Success).result
        item {
          Spacer(modifier = Modifier.height(16.dp))
          ProcessingResultCard(
            result = result,
            playbackState = playbackState,
            onPlayProcessed = { viewModel.playProcessed() },
            onPlayOriginal = { viewModel.playOriginal() },
            onTogglePlayPause = { viewModel.audioPlayer.togglePlayPause() },
            onSeek = { frac ->
              val totalDur = if (playbackState.tag == "original") result.originalDurationMs else result.processedDurationMs
              viewModel.audioPlayer.seekTo((frac * totalDur).toLong())
            },
            onSetSpeed = { speed -> viewModel.audioPlayer.setPlaybackSpeed(speed) },
            onShare = { viewModel.shareCurrentProcessed() }
          )
        }
      }

      // Saved in Downloads Library Section
      if (savedFiles.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(24.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Saved in Downloads folder",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
              )
            }
            IconButton(
              onClick = { viewModel.loadSavedFiles() },
              modifier = Modifier.size(32.dp)
            ) {
              Icon(
                Icons.Default.Refresh,
                contentDescription = "Refresh",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }

        items(savedFiles, key = { it.id }) { savedFile ->
          SavedAudioFileItem(
            file = savedFile,
            isPlaying = playbackState.isPlaying && playbackState.tag == "saved_${savedFile.id}",
            playbackPositionMs = if (playbackState.tag == "saved_${savedFile.id}") playbackState.currentPositionMs else 0L,
            onPlay = {
              if (playbackState.tag == "saved_${savedFile.id}") {
                viewModel.audioPlayer.togglePlayPause()
              } else {
                viewModel.playSavedFile(savedFile)
              }
            },
            onShare = { viewModel.shareSavedFile(savedFile) },
            onDelete = { viewModel.deleteSavedFile(savedFile) }
          )
          Spacer(modifier = Modifier.height(8.dp))
        }
      }

      item {
        Spacer(modifier = Modifier.height(32.dp))
      }
    }
  }

  // Voice recording modal bottom sheet
  if (showRecordSheet) {
    RecordAudioSheet(
      recordingState = recordingState,
      sheetState = recordSheetState,
      onDismiss = { showRecordSheet = false },
      onStartRecord = { viewModel.startRecording() },
      onStopAndUse = {
        viewModel.finishRecording()
        showRecordSheet = false
      },
      onCancel = {
        viewModel.cancelRecording()
        showRecordSheet = false
      }
    )
  }
}

@Composable
fun AudioSourceSelectorCard(
  selectedAudio: AudioFileInfo?,
  onSelectFile: () -> Unit,
  onLoadDemo: () -> Unit,
  onRecordMic: () -> Unit
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .testTag("audio_source_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(
              colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary
              )
            )
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Audiotrack,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(32.dp)
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = if (selectedAudio == null) "Select Any Audio File" else "Audio File Loaded",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
      )

      Text(
        text = "Supports MP3, WAV, AAC, M4A, FLAC, OGG, Opus & all formats",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
      )

      // Main Select Button
      Button(
        onClick = onSelectFile,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("select_audio_file_button")
      ) {
        Icon(Icons.Default.Folder, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (selectedAudio == null) "Choose Audio from Device" else "Change Audio File",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Secondary quick actions: Demo sample audio & Voice Recorder
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        FilledTonalButton(
          onClick = onLoadDemo,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .testTag("load_demo_audio_button")
        ) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Try Demo", style = MaterialTheme.typography.labelMedium)
        }

        OutlinedButton(
          onClick = onRecordMic,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .testTag("record_mic_button")
        ) {
          Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Record Mic", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
fun SelectedAudioDetailsCard(
  audioInfo: AudioFileInfo,
  playbackState: PlaybackState,
  onPlayOriginal: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeek: (Float) -> Unit
) {
  val isPlayingThis = playbackState.isPlaying && playbackState.tag == "original"
  val context = LocalContext.current

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .testTag("selected_audio_card"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
    border = CardDefaults.outlinedCardBorder()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(44.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.GraphicEq,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary
            )
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = audioInfo.fileName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${formatDuration(audioInfo.durationMs)} • ${if (audioInfo.sizeBytes > 0) Formatter.formatFileSize(context, audioInfo.sizeBytes) else "Ready"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        IconButton(
          onClick = {
            if (playbackState.tag == "original") onTogglePlayPause() else onPlayOriginal()
          },
          colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary
          ),
          modifier = Modifier.testTag("play_original_button")
        ) {
          Icon(
            imageVector = if (isPlayingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlayingThis) "Pause" else "Play",
            tint = MaterialTheme.colorScheme.onPrimary
          )
        }
      }

      // If original is playing or selected, show quick progress bar
      if (playbackState.tag == "original" && audioInfo.durationMs > 0) {
        Spacer(modifier = Modifier.height(10.dp))
        val currentProg = (playbackState.currentPositionMs.toFloat() / audioInfo.durationMs.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { currentProg },
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp)),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = formatDuration(playbackState.currentPositionMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = formatDuration(audioInfo.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@Composable
fun SilenceSettingsCard(
  config: ProcessingConfig,
  onMinSilenceChange: (Float) -> Unit,
  onThresholdChange: (Float) -> Unit
) {
  var showManualDialog by remember { mutableStateOf(false) }
  var isManualModeExpanded by remember { mutableStateOf(false) }
  var manualInputText by remember(config.minSilenceToKeepSec) {
    mutableStateOf(String.format(Locale.US, "%.3f", config.minSilenceToKeepSec).trimEnd('0').let {
      if (it.endsWith(".")) "${it}0" else it
    })
  }
  var manualInputError by remember { mutableStateOf<String?>(null) }
  val focusManager = LocalFocusManager.current

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .testTag("silence_settings_card"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Icon(
          imageVector = Icons.Default.Tune,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Silence Removal Settings",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 1. MINIMUM SILENCE TO KEEP (Requested explicitly: default 0.02s + manual input)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Minimum Silence to Keep",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Retained duration for pauses",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        // Clickable badge to trigger manual input dialog
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier
            .padding(start = 8.dp)
            .clickable { showManualDialog = true }
            .testTag("min_silence_badge_button")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit duration manually",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            val msVal = (config.minSilenceToKeepSec * 1000).roundToInt()
            Text(
              text = if (config.minSilenceToKeepSec >= 0.01f) {
                "${String.format(Locale.US, "%.3f", config.minSilenceToKeepSec).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }}s ($msVal ms)"
              } else {
                "${String.format(Locale.US, "%.3f", config.minSilenceToKeepSec)}s ($msVal ms)"
              },
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      val sliderValue = config.minSilenceToKeepSec.coerceIn(0.00f, 0.50f)
      Slider(
        value = sliderValue,
        onValueChange = { onMinSilenceChange(((it * 1000).roundToInt() / 1000f)) },
        valueRange = 0.00f..0.50f,
        steps = 49,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("min_silence_slider"),
        colors = SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary
        )
      )

      // Quick Chips for Minimum Silence Presets & Manual Custom Button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        val presets = listOf(
          0.00f to "0.00s",
          0.02f to "0.02s ★", // Default
          0.05f to "0.05s",
          0.10f to "0.10s",
          0.20f to "0.20s"
        )
        presets.forEach { (value, label) ->
          val isSelected = (config.minSilenceToKeepSec * 1000).roundToInt() == (value * 1000).roundToInt()
          FilterChip(
            selected = isSelected,
            onClick = {
              onMinSilenceChange(value)
              isManualModeExpanded = false
            },
            label = {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.height(32.dp)
          )
        }

        // Custom Manual Entry Chip
        FilterChip(
          selected = isManualModeExpanded,
          onClick = {
            isManualModeExpanded = !isManualModeExpanded
          },
          label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(12.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Custom",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isManualModeExpanded) FontWeight.Bold else FontWeight.Normal
              )
            }
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
          ),
          modifier = Modifier.height(32.dp).testTag("custom_duration_chip")
        )
      }

      // Inline Manual Duration Input Row (when expanded)
      AnimatedVisibility(visible = isManualModeExpanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(12.dp)
        ) {
          Text(
            text = "Enter Custom Minimum Silence Duration:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Spacer(modifier = Modifier.height(6.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = manualInputText,
              onValueChange = { input ->
                manualInputText = input
                val parsed = input.toFloatOrNull()
                manualInputError = if (parsed == null) {
                  "Enter a valid number"
                } else if (parsed < 0f) {
                  "Must be 0 or greater"
                } else if (parsed > 10f) {
                  "Max limit is 10.0 seconds"
                } else {
                  null
                }
              },
              label = { Text("Duration (seconds)") },
              placeholder = { Text("e.g. 0.02") },
              singleLine = true,
              isError = manualInputError != null,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
              ),
              keyboardActions = KeyboardActions(
                onDone = {
                  focusManager.clearFocus()
                  manualInputText.toFloatOrNull()?.let {
                    if (it in 0f..10f) onMinSilenceChange(it)
                  }
                }
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("manual_duration_input_field"),
              shape = RoundedCornerShape(10.dp)
            )

            Button(
              onClick = {
                focusManager.clearFocus()
                manualInputText.toFloatOrNull()?.let {
                  if (it in 0f..10f) onMinSilenceChange(it)
                }
              },
              enabled = manualInputError == null && manualInputText.isNotBlank(),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .height(54.dp)
                .testTag("apply_manual_duration_button")
            ) {
              Text("Set")
            }
          }

          if (manualInputError != null) {
            Text(
              text = manualInputError!!,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
          }
        }
      }

      // Explanation callout banner
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.Top
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
              .size(16.dp)
              .padding(top = 1.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Silences longer than ${String.format(Locale.US, "%.3f", config.minSilenceToKeepSec).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }}s will be shortened to exactly ${String.format(Locale.US, "%.3f", config.minSilenceToKeepSec).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }}s. Any pauses already below this are preserved intact.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 16.sp
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
      Spacer(modifier = Modifier.height(16.dp))

      // 2. SILENCE THRESHOLD (Sensitivity dB)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Silence Detection Threshold",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "Volume below which audio is silent",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.padding(start = 8.dp)
        ) {
          Text(
            text = "${config.silenceThresholdDb.roundToInt()} dB",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Slider(
        value = config.silenceThresholdDb,
        onValueChange = { onThresholdChange(it.roundToInt().toFloat()) },
        valueRange = -60f..-20f,
        steps = 39,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("silence_threshold_slider"),
        colors = SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.secondary,
          activeTrackColor = MaterialTheme.colorScheme.secondary
        )
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        val threshPresets = listOf(
          -50f to "-50 dB (Quiet)",
          -40f to "-40 dB (Normal)",
          -30f to "-30 dB (Noisy)"
        )
        threshPresets.forEach { (value, label) ->
          val isSelected = config.silenceThresholdDb.roundToInt() == value.roundToInt()
          FilterChip(
            selected = isSelected,
            onClick = { onThresholdChange(value) },
            label = {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
              )
            },
            modifier = Modifier.height(32.dp)
          )
        }
      }
    }
  }

  if (showManualDialog) {
    ManualDurationDialog(
      initialSeconds = config.minSilenceToKeepSec,
      onDismiss = { showManualDialog = false },
      onConfirm = { newSec ->
        onMinSilenceChange(newSec)
        showManualDialog = false
      }
    )
  }
}

@Composable
fun ManualDurationDialog(
  initialSeconds: Float,
  onDismiss: () -> Unit,
  onConfirm: (Float) -> Unit
) {
  var unitMode by remember { mutableStateOf("seconds") } // "seconds" or "ms"
  var textValue by remember {
    mutableStateOf(
      if (initialSeconds >= 0.01f) {
        String.format(Locale.US, "%.3f", initialSeconds).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }
      } else {
        String.format(Locale.US, "%.3f", initialSeconds)
      }
    )
  }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val parsedSeconds: Float? = if (unitMode == "seconds") {
    textValue.toFloatOrNull()
  } else {
    textValue.toFloatOrNull()?.let { it / 1000f }
  }

  val isValid = parsedSeconds != null && parsedSeconds >= 0f && parsedSeconds <= 10f

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Edit,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Custom Silence Duration", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Specify the exact duration of silence to preserve when pauses are trimmed.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Unit Switcher (Seconds vs Milliseconds)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
          horizontalArrangement = Arrangement.SpaceEvenly
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .background(if (unitMode == "seconds") MaterialTheme.colorScheme.primary else Color.Transparent)
              .clickable {
                if (unitMode != "seconds") {
                  unitMode = "seconds"
                  val currentSec = (textValue.toFloatOrNull() ?: 20f) / 1000f
                  textValue = String.format(Locale.US, "%.3f", currentSec).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }
                }
              }
              .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Seconds (s)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (unitMode == "seconds") FontWeight.Bold else FontWeight.Normal,
              color = if (unitMode == "seconds") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .background(if (unitMode == "ms") MaterialTheme.colorScheme.primary else Color.Transparent)
              .clickable {
                if (unitMode != "ms") {
                  unitMode = "ms"
                  val currentMs = ((textValue.toFloatOrNull() ?: 0.02f) * 1000).roundToInt()
                  textValue = currentMs.toString()
                }
              }
              .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Milliseconds (ms)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (unitMode == "ms") FontWeight.Bold else FontWeight.Normal,
              color = if (unitMode == "ms") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
          value = textValue,
          onValueChange = { input ->
            textValue = input
            val parsed = if (unitMode == "seconds") input.toFloatOrNull() else input.toFloatOrNull()?.let { it / 1000f }
            errorMessage = if (parsed == null) {
              "Please enter a valid number"
            } else if (parsed < 0f) {
              "Duration cannot be negative"
            } else if (parsed > 10f) {
              "Maximum limit is 10.0 seconds"
            } else {
              null
            }
          },
          label = { Text(if (unitMode == "seconds") "Seconds (e.g. 0.02)" else "Milliseconds (e.g. 20)") },
          singleLine = true,
          isError = errorMessage != null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_duration_input_field"),
          shape = RoundedCornerShape(12.dp)
        )

        if (errorMessage != null) {
          Text(
            text = errorMessage!!,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 4.dp, start = 4.dp)
          )
        }

        if (isValid && parsedSeconds != null) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Effective: ${String.format(Locale.US, "%.3f", parsedSeconds).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }} seconds (${(parsedSeconds * 1000).roundToInt()} ms)",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(8.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
          text = "Quick Presets:",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf(
            0.00f to "0.00s",
            0.02f to "0.02s (Def)",
            0.05f to "0.05s",
            0.10f to "0.10s",
            0.50f to "0.50s"
          ).forEach { (v, lbl) ->
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .clickable {
                  if (unitMode == "seconds") {
                    textValue = String.format(Locale.US, "%.3f", v).trimEnd('0').let { if (it.endsWith(".")) "${it}0" else it }
                  } else {
                    textValue = (v * 1000).roundToInt().toString()
                  }
                  errorMessage = null
                }
            ) {
              Text(
                text = lbl,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          parsedSeconds?.let { onConfirm(it) }
        },
        enabled = isValid,
        modifier = Modifier.testTag("confirm_manual_duration_button")
      ) {
        Text("Apply")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    }
  )
}

@Composable
fun ProcessActionButton(
  processingState: ProcessingState,
  onProcess: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    val isProcessing = processingState is ProcessingState.Processing

    Button(
      onClick = onProcess,
      enabled = !isProcessing,
      shape = RoundedCornerShape(16.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(56.dp)
        .testTag("remove_silence_action_button")
    ) {
      if (isProcessing) {
        CircularProgressIndicator(
          color = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(24.dp),
          strokeWidth = 2.5.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
          text = (processingState as ProcessingState.Processing).stageMessage,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      } else {
        Icon(Icons.Default.ContentCut, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = "Remove Silence & Export to Downloads",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
      }
    }

    if (processingState is ProcessingState.Processing) {
      val state = processingState
      Spacer(modifier = Modifier.height(10.dp))
      LinearProgressIndicator(
        progress = { state.progress },
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp)),
        color = MaterialTheme.colorScheme.secondary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant
      )
      Text(
        text = "${(state.progress * 100).roundToInt()}% completed",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
      )
    }

    if (processingState is ProcessingState.Error) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = processingState.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(12.dp)
        )
      }
    }
  }
}

@Composable
fun ProcessingResultCard(
  result: ProcessingResult,
  playbackState: PlaybackState,
  onPlayProcessed: () -> Unit,
  onPlayOriginal: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeek: (Float) -> Unit,
  onSetSpeed: (Float) -> Unit,
  onShare: () -> Unit
) {
  val context = LocalContext.current
  var activeSource by remember { mutableStateOf("processed") } // "processed" or "original"
  val isPlaying = playbackState.isPlaying && playbackState.tag == activeSource

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .testTag("processing_result_card"),
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = CardDefaults.outlinedCardBorder(),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp)
    ) {
      // Success Header & Downloads notification
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = null,
          tint = Color(0xFF10B981), // Emerald green
          modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Silence Removed Successfully!",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFECFDF5),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Download,
            contentDescription = null,
            tint = Color(0xFF047857),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Saved in Downloads/SilenceRemover: ${result.outputFileName}",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF047857),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Stats Comparison Grid
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        StatBox(
          label = "Original",
          value = formatDuration(result.originalDurationMs),
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
        StatBox(
          label = "Trimmed",
          value = formatDuration(result.processedDurationMs),
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          valueColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
        StatBox(
          label = "Saved",
          value = "-${formatDuration(result.silenceRemovedMs)}",
          subValue = "${result.silenceRemovedPercentage.roundToInt()}% less",
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          valueColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
        StatBox(
          label = "Pauses Cut",
          value = "${result.pausesTrimmedCount}",
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          valueColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      // Audio Player: A/B Switch (Trimmed vs Original)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        val tabColorTrimmed by animateColorAsState(
          if (activeSource == "processed") MaterialTheme.colorScheme.primary else Color.Transparent,
          label = "tabTrimmed"
        )
        val tabColorOrig by animateColorAsState(
          if (activeSource == "original") MaterialTheme.colorScheme.primary else Color.Transparent,
          label = "tabOrig"
        )

        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(tabColorTrimmed)
            .clickable {
              activeSource = "processed"
              onPlayProcessed()
            }
            .padding(vertical = 8.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Trimmed Audio (${formatDuration(result.processedDurationMs)})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (activeSource == "processed") FontWeight.Bold else FontWeight.Normal,
            color = if (activeSource == "processed") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(tabColorOrig)
            .clickable {
              activeSource = "original"
              onPlayOriginal()
            }
            .padding(vertical = 8.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Original Audio (${formatDuration(result.originalDurationMs)})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (activeSource == "original") FontWeight.Bold else FontWeight.Normal,
            color = if (activeSource == "original") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Waveform Display with interactive scrub/seek
      val totalDur = if (activeSource == "original") result.originalDurationMs else result.processedDurationMs
      val activeWaveform = if (activeSource == "original") result.originalWaveform else result.processedWaveform
      val currentPos = if (playbackState.tag == activeSource) playbackState.currentPositionMs else 0L
      val progressFrac = if (totalDur > 0) (currentPos.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f) else 0f

      AudioWaveformVisualizer(
        waveformData = activeWaveform,
        currentPositionFraction = progressFrac,
        activeColor = if (activeSource == "processed") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        onSeek = onSeek,
        height = 64.dp
      )

      // Time indicators
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = formatDuration(currentPos),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
          text = formatDuration(totalDur),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Playback Controls Row: Play/Pause, Speed Selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Speed selectors
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
            val isCurrentSpeed = playbackState.playbackSpeed == spd
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (isCurrentSpeed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .clickable { onSetSpeed(spd) }
            ) {
              Text(
                text = "${spd}x",
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrentSpeed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (isCurrentSpeed) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
              )
            }
          }
        }

        // Central Play/Pause Button
        IconButton(
          onClick = {
            if (playbackState.tag == activeSource) {
              onTogglePlayPause()
            } else {
              if (activeSource == "processed") onPlayProcessed() else onPlayOriginal()
            }
          },
          colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
          modifier = Modifier
            .size(52.dp)
            .testTag("result_play_pause_button")
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(28.dp)
          )
        }

        // Share Button
        FilledTonalButton(
          onClick = onShare,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("share_result_button")
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
fun StatBox(
  label: String,
  value: String,
  subValue: String? = null,
  modifier: Modifier = Modifier,
  containerColor: Color,
  valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = valueColor.copy(alpha = 0.75f),
        maxLines = 1
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = valueColor,
        maxLines = 1
      )
      if (subValue != null) {
        Text(
          text = subValue,
          style = MaterialTheme.typography.labelSmall,
          color = valueColor.copy(alpha = 0.9f),
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold
        )
      }
    }
  }
}

@Composable
fun SavedAudioFileItem(
  file: SavedAudioFile,
  isPlaying: Boolean,
  playbackPositionMs: Long,
  onPlay: () -> Unit,
  onShare: () -> Unit,
  onDelete: () -> Unit
) {
  val context = LocalContext.current

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .testTag("saved_audio_item_${file.id}"),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        IconButton(
          onClick = onPlay,
          colors = IconButtonDefaults.filledTonalIconButtonColors(),
          modifier = Modifier.size(40.dp)
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = MaterialTheme.colorScheme.primary
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = file.fileName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${formatDuration(file.durationMs)} • ${Formatter.formatFileSize(context, file.sizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        IconButton(
          onClick = onShare,
          modifier = Modifier.size(36.dp)
        ) {
          Icon(
            Icons.Default.Share,
            contentDescription = "Share",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(36.dp)
        ) {
          Icon(
            Icons.Default.Delete,
            contentDescription = "Delete",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      if (isPlaying && file.durationMs > 0) {
        Spacer(modifier = Modifier.height(8.dp))
        val prog = (playbackPositionMs.toFloat() / file.durationMs.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { prog },
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(1.5.dp)),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
      }
    }
  }
}

fun formatDuration(durationMs: Long): String {
  val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
  val minutes = totalSeconds / 60
  val seconds = totalSeconds % 60
  return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
