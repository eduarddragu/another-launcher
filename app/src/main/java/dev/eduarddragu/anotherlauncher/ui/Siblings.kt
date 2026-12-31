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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.Due
import dev.eduarddragu.anotherlauncher.domain.Habit
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.Today
import dev.eduarddragu.anotherlauncher.domain.circles

/** A sibling's tile: its name on top, in colour, and what it has to say under it. */
@Composable
private fun Headed(name: String, tint: Color, modifier: Modifier = Modifier, about: String? = null, more: Int = 0, aboutTint: Color = MaterialTheme.colorScheme.onSurfaceVariant, content: @Composable () -> Unit) {
  Column(modifier.padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
    Row {
      Label(name, color = tint)
      if (about != null) Label(" · $about", Modifier.weight(1f, fill = false), aboutTint)
      if (more > 0) Label(" +$more", color = tint)
    }
    Box(Modifier.weight(1f), Alignment.CenterStart) { content() }
  }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier, lines: Int = 1) = Text(text, modifier, style = MaterialTheme.typography.titleLarge, maxLines = lines, overflow = TextOverflow.Ellipsis)

/** A button that says what it does. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.background, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
  Row(
    modifier.clip(CircleShape).background(color).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(start = if (icon == null) 20.dp else 12.dp, end = if (icon == null) 20.dp else 16.dp),
    Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    Alignment.CenterVertically,
  ) {
    if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), ink)
    Text(text, color = ink, style = MaterialTheme.typography.labelLarge, maxLines = 1)
  }
}

/** Only a way in, never a figure: anyone can glance at a home screen. The book bleeds off the corner, faint, so the tile isn't a small icon in a big box. */
@Composable
fun LedgerTile(onClick: () -> Unit, modifier: Modifier) =
  Tile(onClick, modifier) {
    Icon(
      painterResource(R.drawable.ic_ledger),
      contentDescription = null,
      Modifier.align(Alignment.BottomStart).offset(20.dp, 34.dp).wrapContentSize(Alignment.BottomStart, unbounded = true),
      MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    )
    Label("Ledger", Modifier.padding(start = 20.dp, top = 16.dp), MaterialTheme.colorScheme.primary)
  }

/** A sibling that has nothing to say and only opens: its name on the line of the others', and its icon under it. */
@Composable
fun SiblingTile(model: LauncherModel, app: App, name: String, modifier: Modifier) =
  Tile({ model.open(app) }, modifier) {
    Label(name, Modifier.align(Alignment.TopCenter).padding(top = 16.dp), MaterialTheme.colorScheme.primary)
    AppIcon(model, app, Modifier.align(Alignment.Center).padding(top = 24.dp).size(40.dp))
  }

/** What fits of the quick reminders still to sort. More than that is a number. */
private const val MOST_NOTES = 2

/** The reminder that's due, in colour only while there is one, or those still to sort, and always a way to write down the next. */
@Composable
fun RemindersTile(model: LauncherModel, due: List<Due>, notes: List<String>, time: (Long) -> String, modifier: Modifier) {
  val colors = MaterialTheme.colorScheme
  val next = due.firstOrNull()
  val toSort = if (next == null && notes.size <= MOST_NOTES) notes else emptyList()
  var writing by remember(model.homePressed) { mutableStateOf(false) }
  Tile({ model.openDue(next) }, modifier, if (next != null) colors.primaryContainer else colors.surfaceVariant) {
    Headed("Reminders", colors.primary, Modifier.fillMaxSize(), if (toSort.isNotEmpty()) "To sort" else next?.let { it.place ?: it.at?.let(time) }, due.size - 1, if (toSort.isNotEmpty()) colors.primary else colors.onSurfaceVariant) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          if (toSort.size > 1) toSort.forEach { Title(it) }
          else Title(
            when {
              next == null -> toSort.firstOrNull() ?: if (notes.isNotEmpty()) "${notes.size} to sort" else "Nothing due"
              next.count > 1 -> "${next.count} things"
              else -> next.text
            },
            lines = 2,
          )
        }
        if (next != null) Pill(if (next.count > 1) "Open" else "Done", colors.primary) { if (next.count > 1) model.openDue(next) else model.finishDue(next) }
        Pill("Add", colors.background, Modifier.semantics { contentDescription = "Add a quick reminder" }, colors.primary, R.drawable.ic_plus) { writing = true }
      }
    }
  }
  if (writing) QuickReminder(model) { writing = false }
}

/** The habit to do next, with Start, and all of them as circles, filled once they're done. */
@Composable
fun HabitsTile(model: LauncherModel, today: Today, habits: List<Habit>, modifier: Modifier) {
  val next = today.next
  val open = next?.state == HabitState.OPEN
  Tile({ model.openHabits() }, modifier) {
    Headed("Habits", MaterialTheme.colorScheme.secondary, Modifier.fillMaxSize(), next?.name) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
          Title(
            when (next?.state) {
              HabitState.OPEN -> "${next.minutes} minutes"
              HabitState.SESSION -> "In session"
              HabitState.TO_LOG -> "Ready to log"
              else -> if (today.allDone) "All done" else "Day off"
            },
            Modifier.weight(1f),
          )
          if (next != null) Pill(if (open) "Start" else "Open", MaterialTheme.colorScheme.secondary) { model.goOn(next) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), Alignment.BottomStart) {
          val gap = 8.dp
          val (columns, size) = circles(habits.size, maxWidth.value, maxHeight.value, gap.value, least = 28f, most = 40f)
          // From edge to edge, and a last row that's shorter keeps to the columns above it.
          val between = if (columns > 1) (maxWidth - size.dp * columns) / (columns - 1) else gap
          Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            habits.chunked(columns).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(between)) { row.forEach { HabitCircle(it, it == next, Modifier.size(size.dp)) { model.openHabits(it) } } } }
          }
        }
      }
    }
  }
}

@Composable
private fun HabitCircle(habit: Habit, next: Boolean, modifier: Modifier, onClick: () -> Unit) {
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
  Box(
    modifier.alpha(if (habit.state == HabitState.OFF) 0.7f else 1f).clip(CircleShape).then(if (done) Modifier.background(colors.secondary) else Modifier.border(1.5.dp, if (next) colors.secondary else colors.outline, CircleShape))
      .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "${habit.name}, $state" },
    Alignment.Center,
  ) {
    Icon(painterResource(habitIcon(habit.icon)), contentDescription = null, Modifier.fillMaxSize(0.52f), if (done) colors.background else if (next) colors.secondary else colors.onSurfaceVariant)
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
