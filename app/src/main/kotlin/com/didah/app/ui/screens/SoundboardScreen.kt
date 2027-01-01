package com.didah.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.DiDahViewModel

private enum class SoundFilter(val label: String) {
  KOCH("Koch"),
  AZ("A–Z"),
  NUM("0–9"),
  SYM("· –"),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SoundboardScreen(
  viewModel: DiDahViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.prefs.collectAsStateWithLifecycle()
  val activeChar by viewModel.activeSoundboardChar.collectAsStateWithLifecycle()
  val haptic = LocalHapticFeedback.current
  var filter by remember { mutableStateOf(SoundFilter.KOCH) }

  val unlocked = remember(prefs.kochLevel) { viewModel.unlockedChars(prefs.kochLevel).toSet() }
  val chars = remember(filter) {
    when (filter) {
      SoundFilter.KOCH -> MorseAlphabet.KOCH_SEQUENCE
      SoundFilter.AZ -> MorseAlphabet.LETTERS
      SoundFilter.NUM -> MorseAlphabet.DIGITS
      SoundFilter.SYM -> MorseAlphabet.PUNCTUATION
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(10.dp))

    // Filter chips
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SoundFilter.entries.forEach { entry ->
        FilterChip(
          selected = filter == entry,
          onClick = { filter = entry },
          label = { Text(entry.label) },
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    LazyVerticalGrid(
      columns = GridCells.Fixed(3),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(bottom = 12.dp),
    ) {
      items(chars, key = { it }) { ch ->
        val isActive = activeChar == ch
        val isUnlocked = ch in unlocked
        val code = MorseAlphabet.codeOf(ch)
        val scale by animateFloatAsState(
          targetValue = if (isActive) 0.94f else 1f,
          animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
          label = "tileScale",
        )
        val container by animateColorAsState(
          targetValue = when {
            isActive -> MaterialTheme.colorScheme.primary
            isUnlocked -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
          },
          animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
          label = "tileBg",
        )
        val content by animateColorAsState(
          targetValue = when {
            isActive -> MaterialTheme.colorScheme.onPrimary
            isUnlocked -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
          },
          animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
          label = "tileFg",
        )

        Surface(
          onClick = {
            if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.previewChar(ch)
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .scale(scale),
          shape = if (isActive) RoundedCornerShape(30.dp) else RoundedCornerShape(22.dp),
          color = container,
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = ch.toString(),
              fontSize = 32.sp,
              fontWeight = FontWeight.Bold,
              color = content,
            )
            Text(
              text = MorseAlphabet.toVisual(code),
              style = MaterialTheme.typography.titleMedium.copy(
                letterSpacing = 2.sp,
              ),
              color = content.copy(alpha = 0.85f),
            )
          }
        }
      }
    }
  }
}
