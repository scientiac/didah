package com.didah.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.DiDahViewModel
import com.didah.app.ui.FeedbackKind

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun KochScreen(
  viewModel: DiDahViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.prefs.collectAsStateWithLifecycle()
  val state by viewModel.koch.collectAsStateWithLifecycle()
  val isToneActive by viewModel.isToneActive.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val haptic = LocalHapticFeedback.current

  DisposableEffect(Unit) {
    onDispose { viewModel.setSessionActive(false) }
  }

  val unlocked = viewModel.unlockedChars(prefs.kochLevel)
  val goalSeconds = prefs.goalMinutes * 60
  val dailyProgress = (prefs.todaySeconds.toFloat() / goalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
  val playScale by animateFloatAsState(
    targetValue = if (isToneActive) 1.08f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "playScale",
  )

  val feedbackContainer by animateColorAsState(
    targetValue = when (state.feedback) {
      FeedbackKind.HIT -> MaterialTheme.colorScheme.tertiaryContainer
      FeedbackKind.MISS -> MaterialTheme.colorScheme.errorContainer
      FeedbackKind.NONE -> MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "fbColor",
  )
  val feedbackContent by animateColorAsState(
    targetValue = when (state.feedback) {
      FeedbackKind.HIT -> MaterialTheme.colorScheme.onTertiaryContainer
      FeedbackKind.MISS -> MaterialTheme.colorScheme.onErrorContainer
      FeedbackKind.NONE -> MaterialTheme.colorScheme.onSurface
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "fbContent",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.height(10.dp))

    // Top status strip: Level | WPM | Daily Goal Ring
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = "${prefs.kochLevel} / ${MorseAlphabet.KOCH_SEQUENCE.size}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }

      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = "${prefs.charWpm} / ${prefs.spaceWpm} WPM",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }

      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
        CircularWavyProgressIndicator(
          progress = { dailyProgress },
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        val mins = prefs.todaySeconds / 60
        Text(
          text = "${mins}m",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    // Accuracy meter toward 90% Koch unlock
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${state.accuracyPct}%",
          style = MaterialTheme.typography.titleLarge,
          color = if (state.accuracy >= 0.9f && state.attempts >= 5) {
            MaterialTheme.colorScheme.tertiary
          } else {
            MaterialTheme.colorScheme.onSurface
          },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "${state.hits}/${state.attempts}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "90%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          if (state.attempts > 0) {
            Spacer(Modifier.width(4.dp))
            FilledTonalIconButton(
              onClick = { viewModel.resetKochRound() },
              modifier = Modifier.size(28.dp),
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reset",
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }
      Spacer(Modifier.height(6.dp))
      LinearWavyProgressIndicator(
        progress = { state.accuracy.coerceIn(0f, 1f) },
        modifier = Modifier
          .fillMaxWidth()
          .height(10.dp),
        color = if (state.canUnlockNext) {
          MaterialTheme.colorScheme.tertiary
        } else {
          MaterialTheme.colorScheme.primary
        },
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      )
    }

    Spacer(Modifier.height(12.dp))

    // Unlocked Koch strip
    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
      items(unlocked) { ch ->
        val isNewest = ch == unlocked.last()
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (isNewest) {
            MaterialTheme.colorScheme.secondaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainer
          },
          onClick = { viewModel.previewChar(ch) },
        ) {
          Text(
            text = ch.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (isNewest) {
              MaterialTheme.colorScheme.onSecondaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }

    // Flexible upper area holds the signal feedback stage cleanly above the thumb zone
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp),
        shape = RoundedCornerShape(36.dp),
        color = feedbackContainer,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          // Revealed char + pure · – glyph only (zero word descriptions)
          Column(
            modifier = Modifier
              .align(Alignment.CenterStart)
              .padding(start = 26.dp),
            verticalArrangement = Arrangement.Center,
          ) {
            val revealed = state.revealedChar
            if (revealed != null) {
              Text(
                text = revealed.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = feedbackContent,
              )
              if (prefs.showHints) {
                val code = MorseAlphabet.codeOf(revealed)
                Text(
                  text = MorseAlphabet.toVisual(code),
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 3.sp,
                  ),
                  color = feedbackContent.copy(alpha = 0.85f),
                )
              }
            } else if (state.prompt.isNotEmpty()) {
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state.prompt.indices.forEach { i ->
                  val done = i < state.typed.length
                  val active = i == state.activePromptIndex
                  Surface(
                    modifier = Modifier.size(if (active) 22.dp else 14.dp),
                    shape = CircleShape,
                    color = when {
                      done -> MaterialTheme.colorScheme.primary
                      active -> MaterialTheme.colorScheme.tertiary
                      else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    },
                  ) {}
                }
              }
            } else {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(44.dp),
              )
            }
          }

          // Expressive Play / Replay Button
          FilledTonalIconButton(
            onClick = {
              if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              viewModel.startOrReplayPrompt()
            },
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .padding(end = 22.dp)
              .size(96.dp)
              .scale(playScale),
            shape = if (isToneActive) RoundedCornerShape(28.dp) else CircleShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = if (isToneActive) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.primaryContainer
              },
              contentColor = if (isToneActive) {
                MaterialTheme.colorScheme.onPrimary
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            ),
          ) {
            Icon(
              imageVector = if (state.prompt.isEmpty() || !isPlaying) {
                if (state.prompt.isEmpty()) Icons.Rounded.PlayArrow else Icons.Rounded.Replay
              } else {
                Icons.Rounded.GraphicEq
              },
              contentDescription = "Play",
              modifier = Modifier.size(46.dp),
            )
          }
        }
      }
    }

    // Bottom-anchored Expressive Action & Answer Pad (easy one-handed thumb reach)
    if (state.canUnlockNext && prefs.kochLevel < MorseAlphabet.KOCH_SEQUENCE.size) {
      val nextChar = MorseAlphabet.KOCH_SEQUENCE[prefs.kochLevel]
      Button(
        onClick = {
          if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          viewModel.unlockNextLevel()
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp),
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.tertiary,
          contentColor = MaterialTheme.colorScheme.onTertiary,
        ),
      ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
          text = "+ $nextChar  ${MorseAlphabet.toVisual(MorseAlphabet.codeOf(nextChar))}",
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
        )
      }
      Spacer(Modifier.height(10.dp))
    }

    val columns = when {
      unlocked.size <= 4 -> 2
      unlocked.size <= 9 -> 3
      unlocked.size <= 20 -> 4
      else -> 5
    }
    val tileHeight = when {
      unlocked.size <= 2 -> 132.dp
      unlocked.size <= 4 -> 108.dp
      unlocked.size <= 9 -> 78.dp
      else -> 60.dp
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
    ) {
      items(unlocked, key = { it }) { ch ->
        val isNewest = ch == unlocked.last()
        ExpressiveKochKey(
          char = ch,
          isNewest = isNewest,
          showHint = prefs.showHints && unlocked.size <= 16,
          height = tileHeight,
          fontSize = if (unlocked.size <= 2) 48 else if (unlocked.size <= 4) 38 else if (unlocked.size <= 9) 28 else 22,
          onClick = {
            val hit = viewModel.submitAnswer(ch)
            if (prefs.hapticsEnabled && hit != null) {
              haptic.performHapticFeedback(
                if (hit) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
              )
            }
          },
          onLongClick = {
            if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.previewChar(ch)
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveKochKey(
  char: Char,
  isNewest: Boolean,
  showHint: Boolean,
  height: Dp,
  fontSize: Int,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.92f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "kochKeyScale",
  )
  val corner by animateDpAsState(
    targetValue = if (pressed) 48.dp else 26.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "kochKeyCorner",
  )
  val bg by animateColorAsState(
    targetValue = when {
      pressed -> MaterialTheme.colorScheme.primary
      isNewest -> MaterialTheme.colorScheme.secondaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "kochKeyBg",
  )
  val fg by animateColorAsState(
    targetValue = when {
      pressed -> MaterialTheme.colorScheme.onPrimary
      isNewest -> MaterialTheme.colorScheme.onSecondaryContainer
      else -> MaterialTheme.colorScheme.onSurface
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "kochKeyFg",
  )

  val shape = RoundedCornerShape(corner)
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .height(height)
      .scale(scale)
      .clip(shape)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
      ),
    shape = shape,
    color = bg,
    tonalElevation = if (isNewest && !pressed) 3.dp else 1.dp,
    shadowElevation = if (pressed) 0.dp else 3.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = char.toString(),
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        color = fg,
      )
      if (showHint) {
        Text(
          text = MorseAlphabet.toVisual(MorseAlphabet.codeOf(char)),
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
          ),
          color = fg.copy(alpha = 0.72f),
        )
      }
    }
  }
}
