package dev.eduarddragu.anotherlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.Screen
import dev.eduarddragu.anotherlauncher.theme.LauncherTheme
import dev.eduarddragu.anotherlauncher.ui.Launcher

class MainActivity : ComponentActivity() {
  private val model by viewModels<LauncherModel>()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      LauncherTheme {
        // The Surface sets the content color: without it, text with no color of its own is black even at night.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Launcher(model) }
      }
    }
  }

  /** The home button, pressed while already here. */
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    model.screen = Screen.Home
  }

  /** Coming back always starts from Home, not from the list or a question already answered. */
  override fun onStop() {
    super.onStop()
    model.screen = Screen.Home
  }
}
