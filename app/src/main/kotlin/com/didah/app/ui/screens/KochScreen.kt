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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.DiDahViewModel
import com.didah.app.ui.FeedbackKind
import com.didah.app.ui.Haptics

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
  val context = LocalContext.current
  val density = LocalDensity.current

  DisposableEffect(Unit) {
    onDispose { viewModel.setSessionActive(false) }
  }

  val unlocked = viewModel.unlockedChars(prefs.kochLevel)
  val goalSeconds = prefs.goalMinutes * 60
  val dailyProgress = (prefs.todaySeconds.toFloat() / goalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
  val mins = prefs.todaySeconds / 60
  val secs = prefs.todaySeconds % 60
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

  val ringStroke = remember(density) {
    Stroke(width = with(density) { 5.5.dp.toPx() }, cap = StrokeCap.Round)
  }
  val barStroke = remember(density) {
    Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.height(10.dp))

    // 1. VERY TOP — Expressive Accuracy / Progress Tracker Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(26.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.Bottom) {
            Text(
              text = "${state.accuracyPct}%",
              style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
              ),
              color = if (state.accuracy >= 0.9f && state.attempts >= 5) {
                MaterialTheme.colorScheme.tertiary
              } else {
                MaterialTheme.colorScheme.onSurface
              },
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "/ 90%",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
              ),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(bottom = 3.dp),
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
              Text(
                text = "${state.hits} / ${state.attempts}",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
              )
            }
            if (state.attempts > 0) {
              FilledTonalIconButton(
                onClick = {
                  if (prefs.hapticsEnabled) Haptics.click(context)
                  viewModel.resetKochRound()
                },
                modifier = Modifier.size(32.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Reset",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        LinearWavyProgressIndicator(
          progress = { state.accuracy.coerceIn(0f, 1f) },
          modifier = Modifier
            .fillMaxWidth()
            .height(12.dp),
          color = if (state.canUnlockNext) {
            MaterialTheme.colorScheme.tertiary
          } else {
            MaterialTheme.colorScheme.primary
          },
          trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
          stroke = barStroke,
          trackStroke = barStroke,
        )
      }
    }

    // 2. MIDDLE SPACE — Bento dashboard for daily time, streak, Koch level, WPM, tone, & unlocked chips
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Left hero tile: Daily Time Ring + Goal + Streak
          Surface(
            modifier = Modifier
              .weight(0.95f)
              .fillMaxHeight(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp)) {
                CircularWavyProgressIndicator(
                  progress = { dailyProgress },
                  modifier = Modifier.fillMaxSize(),
                  color = MaterialTheme.colorScheme.primary,
                  trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                  stroke = ringStroke,
                  trackStroke = ringStroke,
                )
                Text(
                  text = "%d:%02d".format(mins, secs),
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              Spacer(Modifier.height(10.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "/ ${prefs.goalMinutes}m",
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LocalFireDepartment,
                      contentDescription = "Streak",
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = "${prefs.streakDays}",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              }
            }
          }

          // Right stacked metric tiles: Koch Level & Speed / Tone / Group
          Column(
            modifier = Modifier
              .weight(1.05f)
              .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Koch Level tile
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
              shape = RoundedCornerShape(24.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(verticalArrangement = Arrangement.Center) {
                  Text(
                    text = "LEVEL",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 1.sp,
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                  )
                  Spacer(Modifier.height(2.dp))
                  Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                      text = "${prefs.kochLevel}",
                      style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                      text = " / ${MorseAlphabet.KOCH_SEQUENCE.size}",
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                      modifier = Modifier.padding(bottom = 3.dp),
                    )
                  }
                }

                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.tertiaryContainer,
                  modifier = Modifier.size(38.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = unlocked.last().toString(),
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                      ),
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                  }
                }
              }
            }

            // Speed / Tone / Group tile
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
              shape = RoundedCornerShape(24.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "WPM",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 1.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(Modifier.height(1.dp))
                Text(
                  text = "${prefs.charWpm} / ${prefs.spaceWpm}",
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(11.dp),
                      )
                      Text(
                        text = "${prefs.toneHz} Hz",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.SemiBold,
                          fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                  ) {
                    Text(
                      text = "×${prefs.groupSize}",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Unlocked Koch quick-hear chip strip
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
          items(unlocked, key = { it }) { ch ->
            val isNewest = ch == unlocked.last()
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (isNewest) {
                MaterialTheme.colorScheme.tertiaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
              },
              onClick = {
                if (prefs.hapticsEnabled) Haptics.click(context)
                viewModel.previewChar(ch)
              },
              modifier = Modifier.height(38.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 13.dp),
              ) {
                Text(
                  text = ch.toString(),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (isNewest) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
                )
              }
            }
          }
        }
      }
    }

    // 3. BOTTOM (ABOVE SELECTIONS) — Signal Feedback & Play/Replay Block
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .height(132.dp),
      shape = RoundedCornerShape(34.dp),
      color = feedbackContainer,
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // Revealed char + pure · – glyph only
        Column(
          modifier = Modifier
            .align(Alignment.CenterStart)
            .padding(start = 24.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          val revealed = state.revealedChar
          if (revealed != null) {
            Text(
              text = revealed.toString(),
              style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Black),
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
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              state.prompt.indices.forEach { i ->
                val done = i < state.typed.length
                val active = i == state.activePromptIndex
                val dotSize by animateDpAsState(
                  targetValue = if (active) 24.dp else 14.dp,
                  animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                  label = "dotSize",
                )
                Surface(
                  modifier = Modifier.size(dotSize),
                  shape = CircleShape,
                  color = when {
                    done -> MaterialTheme.colorScheme.primary
                    active -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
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
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.startOrReplayPrompt()
          },
          modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 20.dp)
            .size(86.dp)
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
            modifier = Modifier.size(42.dp),
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    // Bottom-anchored Expressive Unlock CTA
    if (state.canUnlockNext && prefs.kochLevel < MorseAlphabet.KOCH_SEQUENCE.size) {
      val nextChar = MorseAlphabet.KOCH_SEQUENCE[prefs.kochLevel]
      Button(
        onClick = {
          if (prefs.hapticsEnabled) Haptics.heavy(context)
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
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
      Spacer(Modifier.height(10.dp))
    }

    // 4. SELECTIONS — Bottom Expressive Answer Grid
    val columns = when {
      unlocked.size <= 4 -> 2
      unlocked.size <= 9 -> 3
      unlocked.size <= 20 -> 4
      else -> 5
    }
    val tileHeight = when {
      unlocked.size <= 2 -> 132.dp
      unlocked.size <= 4 -> 104.dp
      unlocked.size <= 9 -> 78.dp
      else -> 60.dp
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 286.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
    ) {
      items(unlocked, key = { it }) { ch ->
        val isNewest = ch == unlocked.last()
        ExpressiveKochKey(
          char = ch,
          isNewest = isNewest,
          showHint = prefs.showHints && unlocked.size <= 16,
          height = tileHeight,
          fontSize = if (unlocked.size <= 2) 48 else if (unlocked.size <= 4) 36 else if (unlocked.size <= 9) 28 else 22,
          onClick = {
            val hit = viewModel.submitAnswer(ch)
            if (prefs.hapticsEnabled && hit != null) {
              if (hit) Haptics.click(context) else Haptics.heavy(context)
            }
          },
          onLongClick = {
            if (prefs.hapticsEnabled) Haptics.heavy(context)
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
    targetValue = if (pressed) 48.dp else 28.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "kochKeyCorner",
  )
  val bg by animateColorAsState(
    targetValue = when {
      pressed -> MaterialTheme.colorScheme.primary
      isNewest -> MaterialTheme.colorScheme.tertiaryContainer
      else -> MaterialTheme.colorScheme.primaryContainer
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "kochKeyBg",
  )
  val fg by animateColorAsState(
    targetValue = when {
      pressed -> MaterialTheme.colorScheme.onPrimary
      isNewest -> MaterialTheme.colorScheme.onTertiaryContainer
      else -> MaterialTheme.colorScheme.onPrimaryContainer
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
    tonalElevation = if (pressed) 0.dp else 2.dp,
    shadowElevation = if (pressed) 0.dp else 4.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = char.toString(),
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Black,
        color = fg,
      )
      if (showHint) {
        Text(
          text = MorseAlphabet.toVisual(MorseAlphabet.codeOf(char)),
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
          ),
          color = fg.copy(alpha = 0.78f),
        )
      }
    }
  }
}
