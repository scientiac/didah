package com.didah.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val BrassDarkScheme = darkColorScheme(
  primary = BrassPrimaryDark,
  onPrimary = OnBrassPrimaryDark,
  primaryContainer = BrassContainerDark,
  onPrimaryContainer = OnBrassContainerDark,
  secondary = BrassSecondaryDark,
  secondaryContainer = BrassSecondaryContainerDark,
  onSecondaryContainer = OnBrassSecondaryContainerDark,
  tertiary = BrassTertiaryDark,
  tertiaryContainer = BrassTertiaryContainerDark,
  onTertiaryContainer = OnBrassTertiaryContainerDark,
  background = SurfaceDark,
  surface = SurfaceDark,
  surfaceContainer = SurfaceContainerDark,
  surfaceContainerHigh = SurfaceContainerHighDark,
)

private val BrassLightScheme = lightColorScheme(
  primary = BrassPrimaryLight,
  onPrimary = OnBrassPrimaryLight,
  primaryContainer = BrassContainerLight,
  onPrimaryContainer = OnBrassContainerLight,
  secondary = BrassSecondaryLight,
  secondaryContainer = BrassSecondaryContainerLight,
  onSecondaryContainer = OnBrassSecondaryContainerLight,
  tertiary = BrassTertiaryLight,
  tertiaryContainer = BrassTertiaryContainerLight,
  onTertiaryContainer = OnBrassTertiaryContainerLight,
  background = SurfaceLight,
  surface = SurfaceLight,
  surfaceContainer = SurfaceContainerLight,
  surfaceContainerHigh = SurfaceContainerHighLight,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiDahTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> BrassDarkScheme
    else -> BrassLightScheme
  }

  MaterialExpressiveTheme(
    colorScheme = colorScheme,
    motionScheme = MotionScheme.expressive(),
    typography = Typography,
    content = content,
  )
}
