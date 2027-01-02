package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.data.HABITS
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.Screen
import dev.eduarddragu.anotherlauncher.data.timeToday
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val REASONS = listOf("Reply to someone", "Look something up", "Post something")

/** Stands between a tap and an app kept out of sight. The way out is the brightest button, and the closest to the thumb. */
@Composable
fun Ask(model: LauncherModel, app: App) {
  val opens = remember(app) { model.opensToday(app) }
  val context = LocalContext.current
  val time by produceState<String?>(null, app) { value = withContext(Dispatchers.IO) { minutes(timeToday(context, app.pkg)) } }
  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
    // The question scrolls if large text needs the room; the buttons always stay in reach.
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 32.dp), Arrangement.spacedBy(16.dp, Alignment.Bottom)) {
      // Only what went through here: a notification opens the app without asking.
      val count = when (opens) {
        0 -> "not opened from here today"
        1 -> "opened from here once today"
        else -> "opened from here $opens times today"
      }
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
          Label(app.label, color = MaterialTheme.colorScheme.primary)
          Label(if (time == null) " · $count" else " · $time today", Modifier.weight(1f, fill = false), if (time == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        }
        if (time != null) Label(count)
      }
      Text(
        buildAnnotatedString {
          append("What are you\n")
          withStyle(SpanStyle(MaterialTheme.colorScheme.primary)) { append("opening it for?") }
        },
        style = MaterialTheme.typography.displaySmall,
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      val today = model.today
      val next = today?.next
      // Nothing to offer once every habit is done.
      model.app(HABITS)?.takeIf { next != null || today?.habits == null }?.let { habits ->
        // The habit's page and not its timer: first there's a notebook to fetch. Start is one tap away there.
        Tile({ if (next == null) model.open(habits) else model.openHabits(next.takeIf { it.state == HabitState.OPEN }) }, Modifier.fillMaxWidth()) {
          Row(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
              Label(if (next == null) "Or, five minutes of" else if (next.state == HabitState.OPEN) "Or, ${next.minutes} minutes of" else "Or go back to")
              Text(next?.name ?: "One of your habits", style = MaterialTheme.typography.titleLarge)
            }
            if (next == null) AppIcon(model, habits, Modifier.size(32.dp), MaterialTheme.colorScheme.secondary)
            else Icon(painterResource(habitIcon(next.icon)), contentDescription = null, Modifier.size(32.dp), MaterialTheme.colorScheme.secondary)
          }
        }
        Spacer(Modifier.size(14.dp))
      }
      REASONS.forEach { reason -> Choice(reason) { model.openAnyway(app) } }
      val colors = MaterialTheme.colorScheme
      Tile({ model.screen = Screen.Home }, Modifier.fillMaxWidth().heightIn(min = 68.dp), colors.primary, Alignment.CenterStart) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
          Text("No reason, really", color = colors.onPrimary, style = MaterialTheme.typography.titleMedium)
          Label("Back home", color = colors.onPrimary)
        }
      }
    }
  }
}

@Composable
private fun Choice(text: String, onClick: () -> Unit) =
  Tile(onClick, Modifier.fillMaxWidth().heightIn(min = 68.dp), alignment = Alignment.CenterStart) { Text(text, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium) }
