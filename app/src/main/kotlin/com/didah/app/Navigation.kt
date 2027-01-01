package com.didah.app

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.didah.app.ui.DiDahViewModel
import com.didah.app.ui.screens.CopyScreen
import com.didah.app.ui.screens.KochScreen
import com.didah.app.ui.screens.PounderScreen
import com.didah.app.ui.screens.SoundboardScreen
import com.didah.app.ui.screens.TuneScreen

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainNavigation(viewModel: DiDahViewModel = viewModel()) {
  var currentTab by rememberSaveable { mutableStateOf(DiDahTab.KOCH) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      ShortNavigationBar {
        DiDahTab.entries.forEach { tab ->
          ShortNavigationBarItem(
            selected = currentTab == tab,
            onClick = { currentTab = tab },
            icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
            label = { Text(tab.label) },
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      Crossfade(
        targetState = currentTab,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "tabFade",
      ) { tab ->
        when (tab) {
          DiDahTab.KOCH -> KochScreen(viewModel)
          DiDahTab.COPY -> CopyScreen(viewModel)
          DiDahTab.SOUND -> SoundboardScreen(viewModel)
          DiDahTab.KEY -> PounderScreen(viewModel)
          DiDahTab.TUNE -> TuneScreen(viewModel)
        }
      }
    }
  }
}
