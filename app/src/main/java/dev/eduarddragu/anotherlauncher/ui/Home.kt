package dev.eduarddragu.anotherlauncher.ui

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.eduarddragu.anotherlauncher.data.Event
import dev.eduarddragu.anotherlauncher.data.HABITS
import dev.eduarddragu.anotherlauncher.data.LEDGER
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.REMINDERS
import dev.eduarddragu.anotherlauncher.data.Screen
import dev.eduarddragu.anotherlauncher.data.canReadCalendar
import dev.eduarddragu.anotherlauncher.data.nextAlarm
import dev.eduarddragu.anotherlauncher.data.nextEvents
import dev.eduarddragu.anotherlauncher.domain.cells
import dev.eduarddragu.anotherlauncher.domain.orbitDegrees
import dev.eduarddragu.anotherlauncher.domain.week
import dev.eduarddragu.anotherlauncher.theme.Planet
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val Gap = 10.dp

/** What the two top tiles show, read again every minute and whenever Home comes back. */
private data class Now(val time: LocalDateTime, val alarm: LocalDateTime? = null, val events: List<Event> = emptyList(), val calendar: Boolean = true)

private fun LocalDateTime.text(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

/** "Today · 14:00", "Tomorrow · 13:00", and otherwise the weekday. */
private fun LocalDateTime.day(now: LocalDateTime, clock: String): String {
  val day =
    when (toLocalDate()) {
      now.toLocalDate() -> "Today"
      now.toLocalDate().plusDays(1) -> "Tomorrow"
      else -> text("EEE")
    }
  return "$day · ${text(clock)}"
}

@Composable
fun Home(model: LauncherModel) {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  // The calendar permission dialog only pauses Home, so its answer asks for a new reading itself.
  var asked by remember { mutableIntStateOf(0) }
  val now by produceState(Now(LocalDateTime.now()), asked) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (true) {
        // The time first: the calendar can take a while, and coming back would show when you left.
        value = value.copy(time = LocalDateTime.now())
        model.refreshToday()
        value = withContext(Dispatchers.IO) { Now(LocalDateTime.now(), nextAlarm(context), nextEvents(context), canReadCalendar(context)) }
        delay(60_000 - System.currentTimeMillis() % 60_000)
      }
    }
  }
  val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }
  val clock = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
  val tiles = model.homeTiles()
  // Not listed yet: nothing, or the clock would fill the screen and then shrink.
  if (model.apps.isEmpty()) return

  Column(
    Modifier.fillMaxSize()
      .pointerInput(Unit) {
        var pulled = 0f
        // Decided when the finger lifts: a swipe from the bottom edge starts here too, then Android takes it away and
        // sends the home gesture instead, which would close the list just opened (MainActivity.onNewIntent).
        detectVerticalDragGestures(onDragStart = { pulled = 0f }, onDragEnd = { if (pulled < -48.dp.toPx()) model.screen = Screen.Apps }) { _, by -> pulled += by }
      }
      // Not the keyboard's: Home stays as it is behind a sheet.
      .systemBarsPadding()
      .displayCutoutPadding()
      .padding(horizontal = 20.dp)
      .padding(top = 16.dp),
    Arrangement.spacedBy(Gap),
  ) {
    TileRow(Modifier.weight(1.5f)) {
      ClockTile(now, clock, Modifier.weight(1f).fillMaxHeight()) { model.start(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
      DateTile(now, clock, Modifier.weight(1f).fillMaxHeight(), onAsk = { askCalendar.launch(Manifest.permission.READ_CALENDAR) }) {
        model.start(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(), System.currentTimeMillis())))
      }
    }
    val reminders = model.app(REMINDERS)
    val today = model.today
    val full = Modifier.weight(0.9f).fillMaxWidth()
    if (reminders != null) {
      when {
        today == null -> Unread(full)
        today.due != null -> RemindersTile(model, today.due, today.notes, { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()).day(now.time, clock) }, full)
        else -> SiblingTile(model, reminders, "Reminders", full)
      }
    }
    val habits = model.app(HABITS)
    val ledger = model.app(LEDGER)
    if (habits != null || ledger != null) {
      TileRow(Modifier.weight(1.2f)) {
        val wide = Modifier.weight(2f).fillMaxHeight()
        if (habits != null) {
          when {
            today == null -> Unread(wide)
            today.habits.isNullOrEmpty() -> SiblingTile(model, habits, "Habits", wide)
            else -> HabitsTile(model, today, today.habits, wide)
          }
        }
        if (ledger != null) LedgerTile({ model.open(ledger) }, Modifier.weight(1f).fillMaxHeight())
      }
    }
    if (tiles.isNotEmpty()) HomeTiles(model, tiles, Modifier.weight(tiles.map { it.item }.cells().last().row + 1f))
    Label(
      "Swipe up for everything else",
      Modifier.align(Alignment.CenterHorizontally).clickable(role = Role.Button) { model.screen = Screen.Apps }.heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 16.dp),
    )
  }
}

/** A sibling that hasn't answered yet: an empty tile, so nothing jumps when it does. */
@Composable
private fun Unread(modifier: Modifier) = Box(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant))

@Composable
private fun TileRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Gap), content = content)

/** The time, inside a twelve-hour orbit with the habit tracker's planet as its hand. */
@Composable
private fun ClockTile(now: Now, clock: String, modifier: Modifier, onClick: () -> Unit) {
  val line = MaterialTheme.colorScheme.outline
  val dots = MaterialTheme.colorScheme.onSurfaceVariant
  val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
  Tile(onClick, modifier, alignment = Alignment.Center) {
    Canvas(Modifier.matchParentSize()) {
      val radius = min(size.width, size.height) / 2 - 20.dp.toPx()
      fun at(degrees: Float): Offset {
        val angle = degrees * PI.toFloat() / 180
        return center + Offset(sin(angle) * radius, -cos(angle) * radius)
      }
      drawCircle(line, radius, style = Stroke(1.3.dp.toPx()))
      repeat(12) { drawCircle(dots, (if (it % 3 == 0) 2.6.dp else 1.5.dp).toPx(), at(it * 30f)) }
      val planet = at(orbitDegrees(now.time.toLocalTime()))
      drawCircle(Planet, 9.dp.toPx(), planet)
      val rings = Size(28.dp.toPx(), 8.dp.toPx())
      rotate(-24f, planet) { drawOval(ring, planet - Offset(rings.width / 2, rings.height / 2), rings, style = Stroke(1.5.dp.toPx())) }
    }
    // Up a little: capitals this small under the time leave it looking low in the ring.
    Column(Modifier.offset(y = (-4).dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(now.time.text(clock), style = MaterialTheme.typography.displaySmall, maxLines = 1)
      Label(
        now.alarm?.let { "Alarm " + it.text(if (it < now.time.plusDays(1)) clock else "EEE $clock") } ?: "No alarm",
        color = if (now.alarm != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private const val MOST_DOTS = 3

/** The days ahead, today first: a dot lit for each event, up to three. */
@Composable
private fun WeekDots(today: LocalDate, events: List<Event>) {
  val colors = MaterialTheme.colorScheme
  val days = week(today, events.map { it.start.toLocalDate() }).mapIndexed { ahead, count -> today.plusDays(ahead.toLong()) to count }
  val said = days.filter { it.second > 0 }.joinToString { (day, count) -> "${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $count" }
  // Sized in dp, letters too: it's a drawing next to the number, and the event under it is there to be read.
  val letter = MaterialTheme.typography.labelMedium.copy(fontSize = with(LocalDensity.current) { 9.dp.toSp() }, lineHeight = with(LocalDensity.current) { 12.dp.toSp() }, letterSpacing = 0.sp)
  Row(Modifier.clearAndSetSemantics { if (said.isNotEmpty()) contentDescription = "Events: $said" }) {
    days.forEach { (day, count) ->
      val ink = if (day == today) colors.primary else colors.onSurface
      Column(Modifier.width(11.dp), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
        for (dot in MOST_DOTS downTo 1) Box(Modifier.size(6.dp).background(if (count >= dot) ink else colors.outline.copy(alpha = 0.55f), CircleShape))
        Text(day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), color = if (day == today) colors.primary else colors.onSurfaceVariant, style = letter, maxLines = 1)
      }
    }
  }
}

/** The day, the days ahead next to it, and the next event under them. */
@Composable
private fun DateTile(now: Now, clock: String, modifier: Modifier, onAsk: () -> Unit, onClick: () -> Unit) {
  Tile(onClick, modifier) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.SpaceBetween) {
      Row {
        Label(now.time.text("EEE"), color = MaterialTheme.colorScheme.primary)
        Label(now.time.text(" · MMMM"))
      }
      Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(now.time.dayOfMonth.toString(), style = MaterialTheme.typography.displayLarge)
        if (now.calendar) WeekDots(now.time.toLocalDate(), now.events)
      }
      if (now.calendar) {
        val next = now.events.firstOrNull()
        Column {
          Label(next?.start?.day(now.time, clock) ?: "This week", color = if (next != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
          Text(next?.title ?: "Nothing planned", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      } else {
        Text(
          "Show next event",
          Modifier.clickable(role = Role.Button, onClick = onAsk).heightIn(min = 48.dp).wrapContentHeight(),
          MaterialTheme.colorScheme.primary,
          style = MaterialTheme.typography.labelLarge,
          textAlign = TextAlign.Start,
        )
      }
    }
  }
}
