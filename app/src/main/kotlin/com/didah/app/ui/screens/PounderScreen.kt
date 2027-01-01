package com.didah.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.didah.app.data.KeyerMode
import com.didah.app.data.MorseAlphabet
import com.didah.app.ui.DiDahViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PounderScreen(
  viewModel: DiDahViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.prefs.collectAsStateWithLifecycle()
  val state by viewModel.pounder.collectAsStateWithLifecycle()
  val isToneActive by viewModel.isToneActive.collectAsStateWithLifecycle()
  val haptic = LocalHapticFeedback.current

  DisposableEffect(Unit) {
    viewModel.onPounderEnter()
    onDispose { viewModel.onPounderExit() }
  }

  val lampColor by animateColorAsState(
    targetValue = if (isToneActive) {
      Color(0xFFF7BD48) // Warm glowing brass signal lamp
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "lampColor",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.height(10.dp))

    // Top row: Straight / Paddle segmented toggle + speed pill
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
        KeyerMode.entries.forEachIndexed { idx, mode ->
          SegmentedButton(
            selected = prefs.keyerMode == mode,
            onClick = { viewModel.setKeyerMode(mode) },
            shape = SegmentedButtonDefaults.itemShape(idx, KeyerMode.entries.size),
            label = { Text(if (mode == KeyerMode.STRAIGHT) "Straight" else "Paddle") },
          )
        }
      }
      Spacer(Modifier.width(10.dp))
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = "${prefs.toneHz} Hz",
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    // Decoded Tape Display
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .height(144.dp),
      shape = RoundedCornerShape(30.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Signal Lamp
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              modifier = Modifier.size(16.dp),
              shape = CircleShape,
              color = lampColor,
              shadowElevation = if (isToneActive) 6.dp else 0.dp,
            ) {}
            Spacer(Modifier.width(10.dp))
            Text(
              text = MorseAlphabet.toVisual(state.currentCode),
              style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp,
              ),
              color = MaterialTheme.colorScheme.primary,
              maxLines = 1,
              overflow = TextOverflow.StartEllipsis,
              modifier = Modifier.weight(1f),
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalIconButton(
              onClick = { viewModel.pounderPlayBack() },
              enabled = state.decodedText.isNotBlank(),
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", modifier = Modifier.size(20.dp))
            }
            FilledTonalIconButton(
              onClick = { viewModel.pounderBackspace() },
              enabled = state.currentCode.isNotEmpty() || state.decodedText.isNotEmpty(),
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", modifier = Modifier.size(18.dp))
            }
            FilledTonalIconButton(
              onClick = { viewModel.pounderClear() },
              enabled = state.currentCode.isNotEmpty() || state.decodedText.isNotEmpty(),
              modifier = Modifier.size(36.dp),
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear", modifier = Modifier.size(18.dp))
            }
          }
        }

        // Decoded Text Output
        Text(
          text = state.decodedText.ifEmpty { "· –" },
          style = MaterialTheme.typography.displayMedium.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
          ),
          color = if (state.decodedText.isEmpty()) {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
          } else {
            MaterialTheme.colorScheme.onSurface
          },
          maxLines = 1,
          overflow = TextOverflow.StartEllipsis,
        )
      }
    }

    Spacer(Modifier.height(16.dp))

    // Expressive Brass Key Area
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(bottom = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (prefs.keyerMode == KeyerMode.STRAIGHT) {
        StraightBrassKey(
          isPressed = state.isKeyDown,
          onDown = {
            if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            viewModel.onStraightKeyDown()
          },
          onUp = { viewModel.onStraightKeyUp() },
        )
      } else {
        PaddleBrassKeys(
          hapticsEnabled = prefs.hapticsEnabled,
          onPress = { sym -> viewModel.onPaddlePress(sym) },
          onRelease = { viewModel.onPaddleRelease() },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StraightBrassKey(
  isPressed: Boolean,
  onDown: () -> Unit,
  onUp: () -> Unit,
) {
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.93f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "keyScale",
  )
  val corner by animateDpAsState(
    targetValue = if (isPressed) 44.dp else 130.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "keyCorner",
  )
  val bgColor by animateColorAsState(
    targetValue = if (isPressed) {
      Color(0xFFF7BD48) // Engaged polished brass
    } else {
      MaterialTheme.colorScheme.primaryContainer
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "keyBg",
  )
  val fgColor by animateColorAsState(
    targetValue = if (isPressed) {
      Color(0xFF2B1C00)
    } else {
      MaterialTheme.colorScheme.onPrimaryContainer
    },
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "keyFg",
  )

  Surface(
    modifier = Modifier
      .size(256.dp)
      .scale(scale)
      .pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          onDown()
          waitForUpOrCancellation()
          onUp()
        }
      },
    shape = RoundedCornerShape(corner),
    color = bgColor,
    tonalElevation = if (isPressed) 0.dp else 6.dp,
    shadowElevation = if (isPressed) 2.dp else 12.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = Icons.Rounded.RadioButtonChecked,
        contentDescription = "Key",
        tint = fgColor,
        modifier = Modifier.size(64.dp),
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = "KEY",
        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 6.sp),
        color = fgColor,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaddleBrassKeys(
  hapticsEnabled: Boolean,
  onPress: (Char) -> Unit,
  onRelease: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxSize(),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    PaddleButton(
      symbol = '.',
      glyph = "·",
      label = "DI",
      hapticsEnabled = hapticsEnabled,
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      pressedColor = Color(0xFFF7BD48),
      onPress = onPress,
      onRelease = onRelease,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight(),
    )
    PaddleButton(
      symbol = '-',
      glyph = "–",
      label = "DAH",
      hapticsEnabled = hapticsEnabled,
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      pressedColor = Color(0xFFF7BD48),
      onPress = onPress,
      onRelease = onRelease,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight(),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PaddleButton(
  symbol: Char,
  glyph: String,
  label: String,
  hapticsEnabled: Boolean,
  containerColor: Color,
  pressedColor: Color,
  onPress: (Char) -> Unit,
  onRelease: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pressed by remember { mutableStateOf(false) }
  val haptic = LocalHapticFeedback.current
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.95f else 1f,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "paddleScale",
  )
  val corner by animateDpAsState(
    targetValue = if (pressed) 56.dp else 32.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "paddleCorner",
  )
  val bg by animateColorAsState(
    targetValue = if (pressed) pressedColor else containerColor,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "paddleBg",
  )
  val fg by animateColorAsState(
    targetValue = if (pressed) Color(0xFF2B1C00) else MaterialTheme.colorScheme.onPrimaryContainer,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "paddleFg",
  )

  Surface(
    modifier = modifier
      .scale(scale)
      .pointerInput(symbol) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          pressed = true
          if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPress(symbol)
          waitForUpOrCancellation()
          pressed = false
          onRelease()
        }
      },
    shape = RoundedCornerShape(corner),
    color = bg,
    shadowElevation = if (pressed) 2.dp else 8.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = glyph,
        fontSize = 84.sp,
        fontWeight = FontWeight.Black,
        color = fg,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp),
        color = fg,
      )
    }
  }
}
