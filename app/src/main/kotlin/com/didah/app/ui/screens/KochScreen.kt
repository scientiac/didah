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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
  val count = unlocked.size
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
    Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
  }
  val slimRingStroke = remember(density) {
    Stroke(width = with(density) { 3.5.dp.toPx() }, cap = StrokeCap.Round)
  }
  val barStroke = remember(density) {
    Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round)
  }

  // Dynamic column/row layout so ALL unlocked chars (2..40) fit cleanly on screen
  val columns = when {
    count <= 4 -> 2
    count <= 9 -> 3
    count <= 16 -> 4
    else -> 5
  }
  val rows = (count + columns - 1) / columns
  val showUnlockCta = state.canUnlockNext && prefs.kochLevel < MorseAlphabet.KOCH_SEQUENCE.size

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    val maxH = maxHeight
    val maxTileHeight = when {
      rows == 1 -> 132.dp
      rows == 2 -> 104.dp
      rows == 3 -> 78.dp
      rows == 4 -> 62.dp
      rows == 5 -> 54.dp
      rows == 6 -> 48.dp
      rows == 7 -> 45.dp
      else -> 42.dp
    }
    val preferredGridGap = when {
      rows <= 3 -> 10.dp
      rows <= 5 -> 8.dp
      else -> 6.dp
    }
    val preferredGridH = maxTileHeight * rows + preferredGridGap * (rows - 1)
    val unlockReserve = if (showUnlockCta) 58.dp else 0.dp

    // Only shrink upper graphs & stats when they genuinely no longer fit above the grid!
    val fullTopNeeded = 10.dp + 96.dp + 10.dp + 158.dp + 10.dp + 124.dp + 10.dp + unlockReserve + 12.dp
    val compactTopNeeded = 8.dp + 76.dp + 8.dp + 54.dp + 8.dp + 90.dp + 8.dp + unlockReserve + 10.dp

    val spaceLeftForTop = maxH - preferredGridH
    val ultraCompact = spaceLeftForTop < compactTopNeeded
    val compact = !ultraCompact && spaceLeftForTop < fullTopNeeded

    val topGap = if (ultraCompact) 6.dp else if (compact) 8.dp else 10.dp
    val sectionGap = if (ultraCompact) 6.dp else if (compact) 8.dp else 10.dp
    val gridGap = if (ultraCompact) 6.dp else preferredGridGap
    val bottomPad = if (ultraCompact) 8.dp else if (compact) 10.dp else 12.dp

    val accCardEst = if (ultraCompact) 62.dp else if (compact) 76.dp else 94.dp
    val statsEst = if (ultraCompact) 36.dp else if (compact) 54.dp else 156.dp
    val signalHeight = if (ultraCompact) 74.dp else if (compact) 90.dp else 124.dp
    val playSize = if (ultraCompact) 54.dp else if (compact) 66.dp else 82.dp
    val unlockHeight = if (showUnlockCta) (if (ultraCompact) 44.dp else 52.dp) + sectionGap else 0.dp

    val reservedForTop = topGap + accCardEst + sectionGap + statsEst + sectionGap + signalHeight + sectionGap + unlockHeight + bottomPad
    val availableForGrid = (maxH - reservedForTop).coerceAtLeast(32.dp * rows)
    val rawTileH = (availableForGrid - gridGap * (rows - 1)) / rows
    val tileHeight by animateDpAsState(
      targetValue = rawTileH.coerceIn(32.dp, maxTileHeight),
      animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
      label = "kochTileH",
    )

    val fontSize = when {
      count <= 2 -> 48
      count <= 4 -> 36
      count <= 9 -> 28
      count <= 16 -> 23
      count <= 25 -> 20
      else -> 18
    }
    val showKeyHint = prefs.showHints && count <= 20 && tileHeight >= 52.dp

    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(topGap))

      // 1. VERY TOP — Accuracy / Progress Tracker Card (scales tighter as keys grow)
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (ultraCompact) 20.dp else 26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              horizontal = if (ultraCompact) 14.dp else 18.dp,
              vertical = if (ultraCompact) 8.dp else if (compact) 11.dp else 14.dp,
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.Bottom) {
              Text(
                text = "${state.accuracyPct}%",
                style = (if (ultraCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge).copy(
                  fontWeight = FontWeight.Black,
                  fontFeatureSettings = "tnum",
                ),
                color = if (state.accuracy >= 0.9f && state.attempts >= 5) {
                  MaterialTheme.colorScheme.tertiary
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "/ 90%",
                style = (if (ultraCompact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium).copy(
                  fontWeight = FontWeight.SemiBold,
                  fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = if (ultraCompact) 1.dp else 3.dp),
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
                  modifier = Modifier.padding(
                    horizontal = if (ultraCompact) 9.dp else 11.dp,
                    vertical = if (ultraCompact) 4.dp else 6.dp,
                  ),
                )
              }
              if (state.attempts > 0) {
                FilledTonalIconButton(
                  onClick = {
                    if (prefs.hapticsEnabled) Haptics.click(context)
                    viewModel.resetKochRound()
                  },
                  modifier = Modifier.size(if (ultraCompact) 28.dp else 32.dp),
                  colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                  ),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset",
                    modifier = Modifier.size(if (ultraCompact) 16.dp else 18.dp),
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(if (ultraCompact) 6.dp else 10.dp))

          LinearWavyProgressIndicator(
            progress = { state.accuracy.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(if (ultraCompact) 8.dp else 12.dp),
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

      // 2. MIDDLE SPACE — pushes up & condenses automatically as Koch unlocks up to 40 chars
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        when {
          ultraCompact -> {
            // Ultra-slim pill bar keeping all stats visible with 26–40 keys on screen
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Box(modifier = Modifier.size(16.dp)) {
                    CircularWavyProgressIndicator(
                      progress = { dailyProgress },
                      modifier = Modifier.fillMaxSize(),
                      color = MaterialTheme.colorScheme.primary,
                      trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                      stroke = slimRingStroke,
                      trackStroke = slimRingStroke,
                    )
                  }
                  Text(
                    text = "%d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Streak",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp),
                  )
                  Text(
                    text = "${prefs.streakDays}",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = "Lv ${prefs.kochLevel}/${MorseAlphabet.KOCH_SEQUENCE.size}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }

              Spacer(Modifier.weight(1f))

              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Text(
                  text = "${prefs.charWpm}/${prefs.spaceWpm} WPM",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                  ),
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }
          }

          compact -> {
            // Compact single-row stats bar for mid Koch levels (10–25 chars)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                modifier = Modifier.weight(1.1f),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp)) {
                    CircularWavyProgressIndicator(
                      progress = { dailyProgress },
                      modifier = Modifier.fillMaxSize(),
                      color = MaterialTheme.colorScheme.primary,
                      trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                      stroke = slimRingStroke,
                      trackStroke = slimRingStroke,
                    )
                    Text(
                      text = "${mins}m",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 9.sp,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Column {
                    Text(
                      text = "%d:%02d".format(mins, secs),
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "${prefs.goalMinutes}m goal · ${prefs.streakDays}d",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              Surface(
                modifier = Modifier.weight(0.9f),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column {
                    Text(
                      text = "LEVEL",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                      color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    )
                    Text(
                      text = "${prefs.kochLevel}/${MorseAlphabet.KOCH_SEQUENCE.size}",
                      style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = "tnum",
                      ),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(26.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = unlocked.last().toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                      )
                    }
                  }
                }
              }

              Surface(
                modifier = Modifier.weight(0.95f),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  horizontalAlignment = Alignment.Start,
                ) {
                  Text(
                    text = "${prefs.charWpm}/${prefs.spaceWpm}",
                    style = MaterialTheme.typography.titleSmall.copy(
                      fontWeight = FontWeight.Black,
                      fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "WPM · ${prefs.toneHz}Hz",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          else -> {
            // Full lush bento dashboard when unlocked set is compact (2–9 chars)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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
                      text = "${prefs.goalMinutes}m goal",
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

              Column(
                modifier = Modifier
                  .weight(1.05f)
                  .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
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
          }
        }
      }

      // 3. Signal Feedback & Play/Replay Block (right above selections)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .height(signalHeight),
        shape = RoundedCornerShape(if (ultraCompact) 24.dp else 34.dp),
        color = feedbackContainer,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          Column(
            modifier = Modifier
              .align(Alignment.CenterStart)
              .padding(start = if (ultraCompact) 18.dp else 24.dp),
            verticalArrangement = Arrangement.Center,
          ) {
            val revealed = state.revealedChar
            if (revealed != null) {
              if (ultraCompact) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text = revealed.toString(),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                    color = feedbackContent,
                  )
                  if (prefs.showHints) {
                    Text(
                      text = MorseAlphabet.toVisual(MorseAlphabet.codeOf(revealed)),
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp,
                      ),
                      color = feedbackContent.copy(alpha = 0.85f),
                    )
                  }
                }
              } else {
                Text(
                  text = revealed.toString(),
                  style = (if (compact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium).copy(
                    fontWeight = FontWeight.Black,
                  ),
                  color = feedbackContent,
                )
                if (prefs.showHints) {
                  Text(
                    text = MorseAlphabet.toVisual(MorseAlphabet.codeOf(revealed)),
                    style = MaterialTheme.typography.titleMedium.copy(
                      fontFamily = FontFamily.Monospace,
                      letterSpacing = 3.sp,
                    ),
                    color = feedbackContent.copy(alpha = 0.85f),
                  )
                }
              }
            } else if (state.prompt.isNotEmpty()) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(if (ultraCompact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                state.prompt.indices.forEach { i ->
                  val done = i < state.typed.length
                  val active = i == state.activePromptIndex
                  val dotSize by animateDpAsState(
                    targetValue = if (active) (if (ultraCompact) 18.dp else 24.dp) else (if (ultraCompact) 10.dp else 14.dp),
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
                modifier = Modifier.size(if (ultraCompact) 32.dp else 44.dp),
              )
            }
          }

          FilledTonalIconButton(
            onClick = {
              if (prefs.hapticsEnabled) Haptics.click(context)
              viewModel.startOrReplayPrompt()
            },
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .padding(end = if (ultraCompact) 14.dp else 20.dp)
              .size(playSize)
              .scale(playScale),
            shape = if (isToneActive) RoundedCornerShape(if (ultraCompact) 18.dp else 28.dp) else CircleShape,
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
              modifier = Modifier.size(if (ultraCompact) 28.dp else if (compact) 34.dp else 42.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(sectionGap))

      // Optional Expressive Unlock CTA
      if (showUnlockCta) {
        val nextChar = MorseAlphabet.KOCH_SEQUENCE[prefs.kochLevel]
        Button(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.heavy(context)
            viewModel.unlockNextLevel()
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(if (ultraCompact) 44.dp else 52.dp),
          shapes = ButtonDefaults.shapes(),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
          ),
        ) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = "+ $nextChar  ${MorseAlphabet.toVisual(MorseAlphabet.codeOf(nextChar))}",
            style = MaterialTheme.typography.titleMedium.copy(
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
        Spacer(Modifier.height(sectionGap))
      }

      // 4. ALL UNLOCKED SELECTIONS — Explicit non-scrolling rows fitting up to all 40 chars!
      val chunked = remember(unlocked, columns) { unlocked.chunked(columns) }
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(gridGap),
      ) {
        chunked.forEach { rowChars ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gridGap),
          ) {
            rowChars.forEach { ch ->
              val isNewest = ch == unlocked.last()
              ExpressiveKochKey(
                char = ch,
                isNewest = isNewest,
                showHint = showKeyHint,
                height = tileHeight,
                fontSize = fontSize,
                modifier = Modifier.weight(1f),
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
            repeat(columns - rowChars.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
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
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  val baseCorner = (height * 0.34f).coerceIn(13.dp, 28.dp)
  val pressedCorner = (height * 0.50f).coerceIn(18.dp, 48.dp)

  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.91f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "kochKeyScale",
  )
  val corner by animateDpAsState(
    targetValue = if (pressed) pressedCorner else baseCorner,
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
    modifier = modifier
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
        fontWeight = FontWeight.Black,
        color = fg,
      )
      if (showHint) {
        Text(
          text = MorseAlphabet.toVisual(MorseAlphabet.codeOf(char)),
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp,
          ),
          color = fg.copy(alpha = 0.78f),
          maxLines = 1,
        )
      }
    }
  }
}
