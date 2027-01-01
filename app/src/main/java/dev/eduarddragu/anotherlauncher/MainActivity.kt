package dev.eduarddragu.anotherlauncher

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.Screen
import dev.eduarddragu.anotherlauncher.theme.LauncherTheme
import dev.eduarddragu.anotherlauncher.ui.Launcher

class MainActivity : ComponentActivity() {
  private val model by viewModels<LauncherModel>()

  /** Behind another app or a dark screen: the home gesture then only comes back here. */
  private var away = false

  /** Whether the last swipe or app to take over found a plain Home, with nothing open. Null while nothing has. */
  private var leftFromHome: Boolean? = null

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

  /** The theme changes without a new activity, and the status bar's icons would keep the colour of the old one. */
  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    enableEdgeToEdge()
  }

  /**
   * The home gesture. A swipe up from the very bottom of the screen is Android's, never ours, and right there Home says
   * "Swipe up": made on Home, with nothing open over it (each sheet or menu is a window), it opens the list.
   */
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    if (!away && (leftFromHome ?: onHome()) && intent.hasCategory(Intent.CATEGORY_HOME)) model.screen = Screen.Apps else model.goHome()
  }

  private fun onHome() = model.screen == Screen.Home && WindowInspector.getGlobalWindowViews().size == 1

  /**
   * The home gesture starts here, well before [onNewIntent]: Android hides this window, then fades it back in as it was.
   * It goes home right away, or the list would show again for a moment.
   */
  override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
    super.onTopResumedActivityChanged(isTopResumedActivity)
    model.onTop = isTopResumedActivity
    leftFromHome = if (isTopResumedActivity) null else onHome()
    if (isTopResumedActivity) model.opening = false
    else if (leftFromHome == false && !model.opening) {
      WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
      model.goHome()
    }
  }

  override fun onResume() {
    super.onResume()
    away = false
  }

  /** Coming back always starts from Home, not from the list or a question already answered. */
  override fun onStop() {
    super.onStop()
    away = true
    model.screen = Screen.Home
  }
}
