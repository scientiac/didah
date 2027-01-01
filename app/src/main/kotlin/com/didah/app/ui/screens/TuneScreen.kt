package com.didah.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.DiDahViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TuneScreen(
  viewModel: DiDahViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.prefs.collectAsStateWithLifecycle()
  var showResetDialog by remember { mutableStateOf(false) }

  val goalSec = prefs.goalMinutes * 60
  val progress = (prefs.todaySeconds.toFloat() / goalSec.coerceAtLeast(1)).coerceIn(0f, 1f)
  val mins = prefs.todaySeconds / 60
  val secs = prefs.todaySeconds % 60

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Daily Practice Card (high-contrast neutral surface + expressive accent bar)
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Column(modifier = Modifier.padding(20.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.Bottom) {
            Text(
              text = "%d:%02d".format(mins, secs),
              style = MaterialTheme.typography.displayMedium.copy(
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
              ),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = " / %d:00".format(prefs.goalMinutes),
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
              ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(bottom = 5.dp),
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocalFireDepartment,
                  contentDescription = "Streak",
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "${prefs.streakDays}",
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { showResetDialog = true }) {
              Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset")
            }
          }
        }
        Spacer(Modifier.height(14.dp))
        LinearWavyProgressIndicator(
          progress = { progress },
          modifier = Modifier
            .fillMaxWidth()
            .height(10.dp),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )
      }
    }

    // Timing Card (Farnsworth & Speed)
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SliderRow(
          label = "CHAR",
          valueText = "${prefs.charWpm} WPM",
          value = prefs.charWpm.toFloat(),
          range = 15f..35f,
          onValueChange = { viewModel.setCharWpm(it.roundToInt()) },
        )
        SliderRow(
          label = "SPACE",
          valueText = "${prefs.spaceWpm} WPM",
          value = prefs.spaceWpm.toFloat().coerceAtMost(prefs.charWpm.toFloat()),
          range = 5f..prefs.charWpm.toFloat().coerceAtLeast(6f),
          onValueChange = { viewModel.setSpaceWpm(it.roundToInt()) },
        )
        SliderRow(
          label = "TONE",
          valueText = "${prefs.toneHz} Hz",
          value = prefs.toneHz.toFloat(),
          range = 400f..1000f,
          onValueChange = { viewModel.setToneHz((it / 10f).roundToInt() * 10) },
          onValueChangeFinished = { viewModel.previewTone(prefs.toneHz) },
        )
        SliderRow(
          label = "KOCH",
          valueText = "${prefs.kochLevel} / ${MorseAlphabet.KOCH_SEQUENCE.size}",
          value = prefs.kochLevel.toFloat(),
          range = 2f..MorseAlphabet.KOCH_SEQUENCE.size.toFloat(),
          onValueChange = { viewModel.setKochLevel(it.roundToInt()) },
        )
        SliderRow(
          label = "GOAL",
          valueText = "${prefs.goalMinutes} min",
          value = prefs.goalMinutes.toFloat(),
          range = 5f..30f,
          onValueChange = { viewModel.setGoalMinutes(it.roundToInt()) },
        )
      }
    }

    // Group Size Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("GROUP", style = MaterialTheme.typography.titleMedium)
          Text(
            "Chars per prompt",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val options = listOf(1, 3, 5)
        SingleChoiceSegmentedButtonRow {
          options.forEachIndexed { idx, count ->
            SegmentedButton(
              selected = prefs.groupSize == count,
              onClick = { viewModel.setGroupSize(count) },
              shape = SegmentedButtonDefaults.itemShape(idx, options.size),
              label = { Text("$count") },
            )
          }
        }
      }
    }

    // Toggles Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        ToggleRow("HAPTICS", prefs.hapticsEnabled) { viewModel.setHaptics(it) }
        ToggleRow("HINTS  · –", prefs.showHints) { viewModel.setShowHints(it) }
        ToggleRow("DYNAMIC COLOR", prefs.dynamicColor) { viewModel.setDynamicColor(it) }
      }
    }
    Spacer(Modifier.height(8.dp))
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      title = { Text("Reset?") },
      confirmButton = {
        TextButton(onClick = {
          viewModel.resetAllProgress()
          showResetDialog = false
        }) { Text("Reset") }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: (() -> Unit)? = null,
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(valueText, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      onValueChangeFinished = onValueChangeFinished,
      valueRange = range,
    )
  }
}

@Composable
private fun ToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.titleMedium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
