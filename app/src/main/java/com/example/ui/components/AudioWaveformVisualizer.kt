package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AudioWaveformVisualizer(
  waveformData: List<Float>,
  currentPositionFraction: Float,
  modifier: Modifier = Modifier,
  height: Dp = 56.dp,
  activeColor: Color = MaterialTheme.colorScheme.primary,
  inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
  onSeek: ((Float) -> Unit)? = null
) {
  val animatedProgress by animateFloatAsState(
    targetValue = currentPositionFraction.coerceIn(0f, 1f),
    label = "waveformProgress"
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .clip(RoundedCornerShape(8.dp))
      .testTag("audio_waveform_visualizer")
      .then(
        if (onSeek != null) {
          Modifier.pointerInput(waveformData) {
            detectTapGestures { offset ->
              val fraction = (offset.x / size.width).coerceIn(0f, 1f)
              onSeek(fraction)
            }
          }
        } else Modifier
      )
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val data = if (waveformData.isEmpty()) {
        List(60) { 0.15f }
      } else waveformData

      val barCount = data.size
      val totalWidth = size.width
      val totalHeight = size.height
      val barSpacing = 2.dp.toPx()
      val totalSpacing = (barCount - 1) * barSpacing
      val barWidth = ((totalWidth - totalSpacing) / barCount).coerceAtLeast(1.5f)

      for (i in 0 until barCount) {
        val amp = data[i].coerceIn(0.08f, 1.0f)
        val barHeight = (amp * (totalHeight - 8.dp.toPx())).coerceAtLeast(4.dp.toPx())
        val x = i * (barWidth + barSpacing)
        val y = (totalHeight - barHeight) / 2f

        val barProgressFraction = (i.toFloat() / barCount.toFloat())
        val isPlayed = barProgressFraction <= animatedProgress

        drawRoundRect(
          color = if (isPlayed) activeColor else inactiveColor,
          topLeft = Offset(x, y),
          size = Size(barWidth, barHeight),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
      }

      // Draw active playback needle / cursor
      if (animatedProgress in 0.01f..0.99f) {
        val needleX = animatedProgress * totalWidth
        drawLine(
          color = activeColor,
          start = Offset(needleX, 0f),
          end = Offset(needleX, totalHeight),
          strokeWidth = 2.dp.toPx()
        )
      }
    }
  }
}
