package com.didah.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.CopyMode
import com.didah.app.ui.CopyStroke
import com.didah.app.ui.DiDahViewModel
import com.didah.app.ui.Haptics
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CopyScreen(
  viewModel: DiDahViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.prefs.collectAsStateWithLifecycle()
  val state by viewModel.copy.collectAsStateWithLifecycle()
  val isToneActive by viewModel.isToneActive.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val keyboard = LocalSoftwareKeyboardController.current

  DisposableEffect(Unit) {
    onDispose { viewModel.setCopySessionActive(false) }
  }

  val playScale by animateFloatAsState(
    targetValue = if (isToneActive) 1.08f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "copyPlayScale",
  )

  val cardBg by animateColorAsState(
    targetValue = when {
      state.checked && state.lastCorrect -> MaterialTheme.colorScheme.tertiaryContainer
      state.checked && !state.lastCorrect -> MaterialTheme.colorScheme.errorContainer
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "copyCardBg",
  )
  val cardFg by animateColorAsState(
    targetValue = when {
      state.checked && state.lastCorrect -> MaterialTheme.colorScheme.onTertiaryContainer
      state.checked && !state.lastCorrect -> MaterialTheme.colorScheme.onErrorContainer
      else -> MaterialTheme.colorScheme.onSurface
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "copyCardFg",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Spacer(Modifier.height(2.dp))

    // Top row: Mode selector + Copy score pill
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
        CopyMode.entries.forEachIndexed { idx, mode ->
          SegmentedButton(
            selected = state.mode == mode,
            onClick = {
              if (prefs.hapticsEnabled) Haptics.click(context)
              viewModel.copySetMode(mode)
            },
            shape = SegmentedButtonDefaults.itemShape(idx, CopyMode.entries.size),
            label = { Text(mode.label, maxLines = 1) },
          )
        }
      }

      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = "${state.correctCount}/${state.checkedCount}",
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Black,
            fontFeatureSettings = "tnum",
          ),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
      }
    }

    // Audio / Prompt / Result Card
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 104.dp),
      shape = RoundedCornerShape(30.dp),
      color = cardBg,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(end = 12.dp),
          verticalArrangement = Arrangement.Center,
        ) {
          when {
            state.checked -> {
              Text(
                text = if (state.lastCorrect) "EXACT MATCH" else "TARGET",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp,
                ),
                color = cardFg.copy(alpha = 0.75f),
              )
              Spacer(Modifier.height(4.dp))
              // Color-coded per-character comparison
              Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                state.prompt.forEachIndexed { idx, expected ->
                  val got = state.userAnswer.getOrNull(idx)
                  val match = got?.uppercaseChar() == expected.uppercaseChar()
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (match) {
                      MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                    } else {
                      MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                    },
                  ) {
                    Text(
                      text = expected.toString(),
                      style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                      ),
                      color = cardFg,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              if (!state.lastCorrect && state.prompt.length <= 6) {
                Spacer(Modifier.height(4.dp))
                Text(
                  text = state.prompt.joinToVisual(),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                  ),
                  color = cardFg.copy(alpha = 0.8f),
                )
              }
            }

            state.prompt.isNotEmpty() -> {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                state.prompt.indices.forEach { i ->
                  val active = i == state.activePromptIndex
                  val dotSize by animateDpAsState(
                    targetValue = if (active) 20.dp else 11.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "copyDot",
                  )
                  Surface(
                    modifier = Modifier.size(dotSize),
                    shape = CircleShape,
                    color = if (active) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                  ) {}
                }
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = "${prefs.charWpm} / ${prefs.spaceWpm} WPM",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            else -> {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(38.dp),
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "Tap play to listen",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        FilledTonalIconButton(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.copyStartOrReplay()
          },
          modifier = Modifier
            .size(72.dp)
            .scale(playScale),
          shape = if (isToneActive) RoundedCornerShape(24.dp) else CircleShape,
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
            imageVector = when {
              state.prompt.isEmpty() -> Icons.Rounded.PlayArrow
              isPlaying -> Icons.Rounded.GraphicEq
              else -> Icons.Rounded.Replay
            },
            contentDescription = "Play",
            modifier = Modifier.size(34.dp),
          )
        }
      }
    }

    // Editable Typed Answer Field + Auto-translate toggle on the right
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = state.userAnswer,
        onValueChange = { viewModel.copySetAnswer(it) },
        readOnly = state.checked,
        singleLine = true,
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(22.dp),
        placeholder = {
          Text(
            text = if (state.autoTranslate) "AUTO TRANSLATE" else "TYPE OR DRAW",
            style = MaterialTheme.typography.bodyLarge.copy(
              fontFamily = FontFamily.Monospace,
              letterSpacing = 1.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            maxLines = 1,
          )
        },
        textStyle = MaterialTheme.typography.headlineSmall.copy(
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          letterSpacing = 4.sp,
        ),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        keyboardOptions = KeyboardOptions(
          capitalization = KeyboardCapitalization.Characters,
          autoCorrectEnabled = false,
          imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
          onDone = {
            keyboard?.hide()
            if (!state.checked) viewModel.copyCheck()
          },
        ),
        trailingIcon = {
          if (!state.checked && state.userAnswer.isNotEmpty()) {
            IconButton(onClick = { viewModel.copyClearAnswer() }) {
              Icon(Icons.Rounded.Clear, contentDescription = "Clear answer")
            }
          }
        },
      )

      val autoBg by animateColorAsState(
        targetValue = if (state.autoTranslate) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "autoBg",
      )
      val autoFg by animateColorAsState(
        targetValue = if (state.autoTranslate) {
          MaterialTheme.colorScheme.onPrimary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "autoFg",
      )

      Surface(
        onClick = {
          if (prefs.hapticsEnabled) Haptics.click(context)
          viewModel.copyToggleAutoTranslate()
        },
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(20.dp),
        color = autoBg,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "Auto translate",
            tint = autoFg,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }

    // Raw Visual Drawn Morse Strip (expands freely as needed, shrinking the gesture pad below)
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .animateContentSize(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      val showClear = !state.checked && state.drawnMorse.isNotEmpty()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.Center)
            .padding(
              start = 14.dp,
              end = if (showClear) 44.dp else 14.dp,
              top = 8.dp,
              bottom = 8.dp,
            ),
          contentAlignment = if (state.drawnMorse.isEmpty()) Alignment.Center else Alignment.CenterStart,
        ) {
          if (state.drawnMorse.isNotEmpty()) {
            Text(
              text = formatRawMorseTape(state.drawnMorse),
              style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                lineHeight = 28.sp,
              ),
              color = MaterialTheme.colorScheme.primary,
            )
          } else {
            Text(
              text = "Tap ·   Swipe –   ↓ gap   ↑ undo",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        if (showClear) {
          FilledTonalIconButton(
            onClick = {
              if (prefs.hapticsEnabled) Haptics.click(context)
              viewModel.copyClearDrawn()
            },
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
              .size(32.dp),
          ) {
            Icon(Icons.Rounded.Clear, contentDescription = "Clear drawn Morse", modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    // Hand-Drawn Gesture Copy Pad
    GestureCopyPad(
      strokes = state.strokes,
      enabled = !state.checked,
      hapticsEnabled = prefs.hapticsEnabled,
      onDot = { stroke -> viewModel.copyAddGestureSymbol('.', stroke) },
      onDash = { stroke -> viewModel.copyAddGestureSymbol('-', stroke) },
      onSwipeDown = { viewModel.copyInsertGap() },
      onSwipeUp = { viewModel.copyBackspaceDrawn() },
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .heightIn(min = 148.dp),
    )

    // Bottom Actions: Check (or Replay + Next after checking)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (!state.checked) {
        FilledTonalIconButton(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.copyInsertGap()
          },
          enabled = state.drawnMorse.isNotEmpty() && !state.drawnMorse.endsWith(' '),
          modifier = Modifier.size(54.dp),
        ) {
          Icon(Icons.Rounded.SpaceBar, contentDescription = "Space")
        }
        FilledTonalIconButton(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.copyBackspaceDrawn()
          },
          enabled = state.drawnMorse.isNotEmpty(),
          modifier = Modifier.size(54.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete symbol", modifier = Modifier.size(20.dp))
        }
        Button(
          onClick = {
            keyboard?.hide()
            val correct = viewModel.copyCheck()
            if (prefs.hapticsEnabled && correct != null) {
              if (correct) Haptics.click(context) else Haptics.heavy(context)
            }
          },
          enabled = state.prompt.isNotEmpty() && (state.userAnswer.isNotBlank() || (state.autoTranslate && state.autoPendingCode.isNotEmpty())),
          modifier = Modifier
            .weight(1f)
            .height(54.dp),
          shapes = ButtonDefaults.shapes(),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Check",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }
        FilledTonalIconButton(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.copyNextPrompt(autoPlay = true)
          },
          modifier = Modifier.size(54.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
        }
      } else {
        FilledTonalButton(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.playCopyPrompt()
          },
          modifier = Modifier.height(54.dp),
          shapes = ButtonDefaults.shapes(),
        ) {
          Icon(Icons.Rounded.Replay, contentDescription = "Replay")
          Spacer(Modifier.width(6.dp))
          Text("Replay")
        }
        Button(
          onClick = {
            if (prefs.hapticsEnabled) Haptics.click(context)
            viewModel.copyNextPrompt(autoPlay = true)
          },
          modifier = Modifier
            .weight(1f)
            .height(54.dp),
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(
            text = "Next",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Spacer(Modifier.width(6.dp))
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
      }
    }
  }
}

private fun String.joinToVisual(): String =
  map { ch ->
    val code = MorseAlphabet.codeOf(ch)
    if (code.isNotEmpty()) MorseAlphabet.toVisual(code) else " "
  }.joinToString("   ")

private fun formatRawMorseTape(raw: String): String =
  buildString {
    raw.forEach { ch ->
      when (ch) {
        '.' -> append('·')
        '-' -> append('–')
        ' ' -> append(' ')
      }
    }
  }

@Composable
private fun GestureCopyPad(
  strokes: List<CopyStroke>,
  enabled: Boolean,
  hapticsEnabled: Boolean,
  onDot: (CopyStroke) -> Unit,
  onDash: (CopyStroke) -> Unit,
  onSwipeDown: () -> Unit,
  onSwipeUp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val dashMinPx = remember(density) { with(density) { 24.dp.toPx() } }
  val vertMinPx = remember(density) { with(density) { 48.dp.toPx() } }
  val dotRadiusPx = remember(density) { with(density) { 9.5.dp.toPx() } }
  val dashWidthPx = remember(density) { with(density) { 8.dp.toPx() } }

  val livePoints = remember { mutableStateListOf<Offset>() }
  var padWidth by remember { mutableStateOf(1f) }
  var padHeight by remember { mutableStateOf(1f) }

  // Smoothly fade out drawn gesture strokes after a short delay (~2.4s)
  val strokeHoldMs = 1_800L
  val strokeFadeMs = 600L
  val strokeLifetimeMs = strokeHoldMs + strokeFadeMs
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(strokes) {
    if (strokes.isEmpty()) return@LaunchedEffect
    while (true) {
      val t = System.currentTimeMillis()
      nowMs = t
      val hasVisible = strokes.any { t - it.createdAtMs < strokeLifetimeMs }
      if (!hasVisible) break
      delay(32L)
    }
  }
  val hasVisibleStrokes = strokes.any { nowMs - it.createdAtMs < strokeLifetimeMs }

  val inkColor = MaterialTheme.colorScheme.primary
  val liveInkColor = MaterialTheme.colorScheme.tertiary
  val guideColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
  val bgColor = if (enabled) {
    MaterialTheme.colorScheme.surfaceContainerHigh
  } else {
    MaterialTheme.colorScheme.surfaceContainer
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(30.dp),
    color = bgColor,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              padWidth = size.width.coerceAtLeast(1).toFloat()
              padHeight = size.height.coerceAtLeast(1).toFloat()
              livePoints.clear()
              livePoints.add(down.position)
              var lastPos = down.position
              val startPos = down.position

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                lastPos = change.position
                if (change.pressed) {
                  val prev = livePoints.lastOrNull()
                  if (prev == null || hypot(lastPos.x - prev.x, lastPos.y - prev.y) > 4f) {
                    livePoints.add(lastPos)
                  }
                  change.consume()
                } else {
                  change.consume()
                  break
                }
              }

              val dx = lastPos.x - startPos.x
              val dy = lastPos.y - startPos.y
              val dist = hypot(dx, dy)
              val normalized = livePoints.map { pt ->
                (pt.x / padWidth).coerceIn(0f, 1f) to (pt.y / padHeight).coerceIn(0f, 1f)
              }
              livePoints.clear()

              when {
                dist < dashMinPx -> {
                  if (hapticsEnabled) Haptics.click(context)
                  val cx = (startPos.x / padWidth).coerceIn(0f, 1f)
                  val cy = (startPos.y / padHeight).coerceIn(0f, 1f)
                  onDot(CopyStroke(isDot = true, points = listOf(cx to cy)))
                }
                abs(dy) > abs(dx) * 1.35f && abs(dy) > vertMinPx -> {
                  if (hapticsEnabled) Haptics.heavy(context)
                  if (dy > 0f) onSwipeDown() else onSwipeUp()
                }
                else -> {
                  if (hapticsEnabled) Haptics.click(context)
                  onDash(CopyStroke(isDot = false, points = normalized))
                }
              }
            }
          },
      ) {
        val w = size.width
        val h = size.height

        // Subtle tactile notepad guidelines
        drawLine(
          color = guideColor,
          start = Offset(24f, h * 0.5f),
          end = Offset(w - 24f, h * 0.5f),
          strokeWidth = 2f,
        )
        drawLine(
          color = guideColor.copy(alpha = 0.2f),
          start = Offset(24f, h * 0.25f),
          end = Offset(w - 24f, h * 0.25f),
          strokeWidth = 1.5f,
        )
        drawLine(
          color = guideColor.copy(alpha = 0.2f),
          start = Offset(24f, h * 0.75f),
          end = Offset(w - 24f, h * 0.75f),
          strokeWidth = 1.5f,
        )

        // Render recorded hand-drawn dots & swipes, fading each stroke away after ~2.4s
        val total = strokes.size
        strokes.forEachIndexed { idx, stroke ->
          val age = nowMs - stroke.createdAtMs
          if (age >= strokeLifetimeMs) return@forEachIndexed
          val timeFade = if (age <= strokeHoldMs) {
            1f
          } else {
            (1f - (age - strokeHoldMs).toFloat() / strokeFadeMs).coerceIn(0f, 1f)
          }
          val orderFactor = if (total <= 1) 1f else 0.55f + 0.45f * ((idx + 1).toFloat() / total)
          val color = inkColor.copy(alpha = orderFactor * timeFade)
          if (stroke.isDot) {
            val (nx, ny) = stroke.points.firstOrNull() ?: return@forEachIndexed
            drawCircle(
              color = color,
              radius = dotRadiusPx,
              center = Offset(nx * w, ny * h),
            )
          } else if (stroke.points.size >= 2) {
            val path = Path().apply {
              val first = stroke.points.first()
              moveTo(first.first * w, first.second * h)
              stroke.points.drop(1).forEach { (nx, ny) ->
                lineTo(nx * w, ny * h)
              }
            }
            drawPath(
              path = path,
              color = color,
              style = Stroke(
                width = dashWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
              ),
            )
          }
        }

        // Render active live finger gesture trail
        if (livePoints.size == 1) {
          drawCircle(
            color = liveInkColor,
            radius = dotRadiusPx * 1.15f,
            center = livePoints.first(),
          )
        } else if (livePoints.size >= 2) {
          val livePath = Path().apply {
            moveTo(livePoints.first().x, livePoints.first().y)
            livePoints.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
          }
          drawPath(
            path = livePath,
            color = liveInkColor,
            style = Stroke(
              width = dashWidthPx * 1.1f,
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
            ),
          )
        }
      }

      if (!hasVisibleStrokes && livePoints.isEmpty()) {
        Column(
          modifier = Modifier.align(Alignment.Center),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = "·   –",
            style = MaterialTheme.typography.displaySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              letterSpacing = 8.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
          )
        }
      }
    }
  }
}
