package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.RecordingState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordAudioSheet(
  recordingState: RecordingState,
  sheetState: SheetState,
  onDismiss: () -> Unit,
  onStartRecord: () -> Unit,
  onStopAndUse: () -> Unit,
  onCancel: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = {
      if (recordingState.isRecording) {
        onCancel()
      }
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.testTag("record_audio_sheet")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = if (recordingState.isRecording) "Recording Audio..." else "Voice Recorder",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
      )

      Text(
        text = "Speak with normal pauses to test silence removal",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
      )

      // Recording Pulse & Waveform Visualizer
      val infiniteTransition = rememberInfiniteTransition(label = "pulse")
      val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (recordingState.isRecording) 1.25f else 1f,
        animationSpec = infiniteRepeatable(
          animation = tween(800),
          repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
      )

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(140.dp)
          .padding(12.dp)
      ) {
        if (recordingState.isRecording) {
          Box(
            modifier = Modifier
              .size(120.dp)
              .scale(pulseScale)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f))
          )
        }

        Surface(
          shape = CircleShape,
          color = if (recordingState.isRecording) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(80.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Mic,
              contentDescription = "Microphone",
              tint = if (recordingState.isRecording) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp)
            )
          }
        }
      }

      // Elapsed Timer
      val seconds = (recordingState.durationMs / 1000) % 60
      val minutes = (recordingState.durationMs / 60000)
      val millis = (recordingState.durationMs % 1000) / 100
      val timeString = String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, millis)

      Text(
        text = timeString,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(vertical = 12.dp)
      )

      // Amplitude level bar
      if (recordingState.isRecording) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .padding(horizontal = 32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(recordingState.amplitudeLevel.coerceIn(0.05f, 1f))
              .height(12.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.secondary)
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      // Control Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (!recordingState.isRecording) {
          Button(
            onClick = onStartRecord,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
              .fillMaxWidth(0.7f)
              .height(52.dp)
              .testTag("start_recording_button")
          ) {
            Icon(Icons.Default.Mic, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Start Recording", style = MaterialTheme.typography.titleSmall)
          }
        } else {
          OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.testTag("cancel_recording_button")
          ) {
            Icon(Icons.Default.Close, contentDescription = "Cancel")
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cancel")
          }

          Button(
            onClick = onStopAndUse,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            modifier = Modifier.testTag("stop_and_trim_button")
          ) {
            Icon(Icons.Default.Check, contentDescription = "Done")
            Spacer(modifier = Modifier.width(6.dp))
            Text("Done & Trim")
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}
