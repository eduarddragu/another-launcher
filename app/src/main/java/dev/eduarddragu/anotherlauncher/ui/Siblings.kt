package dev.eduarddragu.anotherlauncher.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.REMINDERS
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.Habit
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.Today
import dev.eduarddragu.anotherlauncher.domain.circles

/** A sibling's tile: its name on top, in colour, and what it has to say under it. */
@Composable
private fun Headed(name: String, tint: Color, modifier: Modifier = Modifier, about: String? = null, more: Int = 0, content: @Composable () -> Unit) {
  Column(modifier.padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
    Row {
      Label(name, color = tint)
      if (about != null) Label(" · $about", Modifier.weight(1f, fill = false))
      if (more > 0) Label(" +$more", color = tint)
    }
    Box(Modifier.weight(1f), Alignment.CenterStart) { content() }
  }
}

@Composable
private fun Line(title: String, lines: Int = 1, icon: @Composable () -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
    icon()
    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = lines, overflow = TextOverflow.Ellipsis)
  }
}

/** A sibling that only opens. */
@Composable
fun SiblingTile(model: LauncherModel, app: App, name: String, title: String, modifier: Modifier) =
  Tile({ model.open(app) }, modifier) { Headed(name, MaterialTheme.colorScheme.primary, Modifier.fillMaxSize()) { Line(title) { AppIcon(model, app, Modifier.size(32.dp)) } } }

/** The one thing to do next: a reminder that's due, then a habit still open, then nothing. In colour only while there is something. */
@Composable
fun NextTile(model: LauncherModel, today: Today, time: (Long) -> String, modifier: Modifier) {
  val colors = MaterialTheme.colorScheme
  val due = today.due?.firstOrNull()
  val habit = today.next
  if (due != null) {
    val one = due.count == 1
    Next(
      "Reminders", due.place ?: due.at?.let(time), if (one) due.text else "${due.count} things", if (due.place != null) R.drawable.ic_pin else R.drawable.ic_clock,
      colors.primary, colors.primaryContainer, if (one) "Done" else "Open", modifier, today.due.size - 1,
      onButton = { if (one) model.finishDue(due) else model.openDue(due) },
      onClick = { model.openDue(due) },
    )
  } else if (habit != null) {
    val title =
      when (habit.state) {
        HabitState.SESSION -> "In session"
        HabitState.TO_LOG -> "Ready to log"
        else -> "${habit.minutes} minutes"
      }
    val open = habit.state == HabitState.OPEN
    Next(
      "Habits", habit.name, title, habitIcon(habit.icon), colors.secondary, colors.secondaryContainer, if (open) "Start" else "Open", modifier,
      onButton = { if (open) model.startHabit(habit) else model.openHabits() },
      onClick = { if (open) model.openHabits(habit) else model.openHabits() },
    )
  } else {
    val app = model.app(REMINDERS)
    Next(
      if (app != null) "Reminders" else "Habits", null, if (today.allDone) "All done" else "Nothing due", R.drawable.ic_check, colors.onSurfaceVariant, colors.surfaceVariant, null, modifier,
      onClick = { if (app != null) model.open(app) else model.openHabits() },
    )
  }
}

@Composable
private fun Next(name: String, about: String?, title: String, @DrawableRes icon: Int, tint: Color, color: Color, button: String?, modifier: Modifier, more: Int = 0, onButton: () -> Unit = {}, onClick: () -> Unit) {
  Tile(onClick, modifier, color) {
    // The name keeps its colour when there's nothing to do: the tile around it is what goes quiet.
    Headed(name, if (button == null) MaterialTheme.colorScheme.primary else tint, Modifier.fillMaxSize(), about, more) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Line(title, lines = 2) { Icon(painterResource(icon), contentDescription = null, Modifier.size(32.dp), tint) } }
        if (button != null) Box(Modifier.clip(CircleShape).background(tint).clickable(role = Role.Button, onClick = onButton).heightIn(min = 48.dp).padding(horizontal = 20.dp), Alignment.Center) {
          Text(button, color = MaterialTheme.colorScheme.background, style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

/** Every habit as a circle, filled once it's done. */
@Composable
fun HabitsTile(model: LauncherModel, habits: List<Habit>, modifier: Modifier) {
  Tile({ model.openHabits() }, modifier) {
    Headed("Habits", MaterialTheme.colorScheme.secondary, Modifier.fillMaxSize()) {
      BoxWithConstraints(Modifier.fillMaxSize(), Alignment.CenterStart) {
        val gap = 8.dp
        val (columns, size) = circles(habits.size, maxWidth.value, maxHeight.value, gap.value, least = 32f, most = 44f)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
          habits.chunked(columns).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { HabitCircle(it, Modifier.size(size.dp)) { model.openHabits(it) } } } }
        }
      }
    }
  }
}

@Composable
private fun HabitCircle(habit: Habit, modifier: Modifier, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val done = habit.state == HabitState.DONE
  val state =
    when (habit.state) {
      HabitState.DONE -> "done"
      HabitState.OFF -> "day off"
      HabitState.SESSION -> "in session"
      HabitState.TO_LOG -> "ready to log"
      HabitState.OPEN -> "not done yet"
    }
  val edge = if (habit.state == HabitState.SESSION || habit.state == HabitState.TO_LOG) colors.secondary else colors.outline
  Box(
    modifier.alpha(if (habit.state == HabitState.OFF) 0.45f else 1f).clip(CircleShape).then(if (done) Modifier.background(colors.secondary) else Modifier.border(1.5.dp, edge, CircleShape))
      .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "${habit.name}, $state" },
    Alignment.Center,
  ) {
    Icon(painterResource(habitIcon(habit.icon)), contentDescription = null, Modifier.fillMaxSize(0.52f), if (done) colors.background else colors.onSurfaceVariant)
  }
}

/** The habit tracker's own icons, by the names it gives them (its HabitIcon). */
@DrawableRes
fun habitIcon(name: String): Int =
  when (name) {
    "BOOK" -> R.drawable.ic_habit_book
    "LOTUS" -> R.drawable.ic_habit_lotus
    "PEN" -> R.drawable.ic_habit_pen
    "DROP" -> R.drawable.ic_habit_drop
    "MOON" -> R.drawable.ic_habit_moon
    "DUMBBELL" -> R.drawable.ic_habit_dumbbell
    "BOOKMARK" -> R.drawable.ic_habit_bookmark
    "HOUSE" -> R.drawable.ic_habit_house
    else -> R.drawable.ic_habit_spark
  }
