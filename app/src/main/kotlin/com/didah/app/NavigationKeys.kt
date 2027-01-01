package com.didah.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector

enum class DiDahTab(val label: String, val icon: ImageVector) {
  KOCH("Koch", Icons.Rounded.GraphicEq),
  COPY("Copy", Icons.Rounded.Draw),
  SOUND("Sound", Icons.Rounded.Hearing),
  KEY("Key", Icons.Rounded.TouchApp),
  TUNE("Tune", Icons.Rounded.Tune),
}
