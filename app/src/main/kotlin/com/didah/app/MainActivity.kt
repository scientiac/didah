package com.didah.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.didah.app.ui.DiDahViewModel
import com.didah.app.ui.theme.DiDahTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: DiDahViewModel = viewModel()
      val prefs by vm.prefs.collectAsStateWithLifecycle()
      DiDahTheme(dynamicColor = prefs.dynamicColor) {
        MainNavigation(viewModel = vm)
      }
    }
  }
}
