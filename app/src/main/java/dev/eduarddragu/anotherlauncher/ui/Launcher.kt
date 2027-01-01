package dev.eduarddragu.anotherlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.Screen

/** The siblings' screen motion: a strong ease-out, over a short distance. */
val EaseScreen = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun Launcher(model: LauncherModel) {
  // On Home, back does nothing: there is nowhere further back than the home screen.
  BackHandler { model.screen = Screen.Home }
  AnimatedContent(
    model.screen,
    transitionSpec = {
      if (!model.onTop) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
      val enter = fadeIn(tween(200, delayMillis = 60)) + slideInVertically(tween(320, easing = EaseScreen)) { if (targetState == Screen.Home) -it / 24 else it / 12 }
      enter togetherWith fadeOut(tween(90))
    },
    label = "screen",
  ) { screen ->
    when (screen) {
      Screen.Home -> Home(model)
      Screen.Apps -> AppList(model)
      is Screen.Ask -> Ask(model, screen.app)
    }
  }
}
