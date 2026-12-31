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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.data.Event
import dev.eduarddragu.anotherlauncher.data.HABITS
import dev.eduarddragu.anotherlauncher.data.HomeTile
import dev.eduarddragu.anotherlauncher.data.LEDGER
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.REMINDERS
import dev.eduarddragu.anotherlauncher.data.Screen
import dev.eduarddragu.anotherlauncher.data.canReadCalendar
import dev.eduarddragu.anotherlauncher.data.nextAlarm
import dev.eduarddragu.anotherlauncher.data.nextEvent
import dev.eduarddragu.anotherlauncher.domain.orbitDegrees
import dev.eduarddragu.anotherlauncher.theme.Planet
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Gap = 10.dp

/** What the two top tiles show, read again every minute and whenever Home comes back. */
private data class Now(val time: LocalDateTime, val alarm: LocalDateTime? = null, val event: Event? = null, val calendar: Boolean = true)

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
        model.refreshToday()
        value = withContext(Dispatchers.IO) { Now(LocalDateTime.now(), nextAlarm(context), nextEvent(context), canReadCalendar(context)) }
        delay(60_000 - System.currentTimeMillis() % 60_000)
      }
    }
  }
  val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }
  val clock = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
  val tiles = model.homeTiles()

  Column(
    Modifier.fillMaxSize()
      .pointerInput(Unit) {
        var pulled = 0f
        detectVerticalDragGestures(onDragStart = { pulled = 0f }) { _, by ->
          pulled += by
          if (pulled < -48.dp.toPx()) model.screen = Screen.Apps
        }
      }
      .safeDrawingPadding()
      .padding(horizontal = 20.dp)
      .padding(top = 16.dp),
    Arrangement.spacedBy(Gap),
  ) {
    TileRow(Modifier.weight(2f)) {
      ClockTile(now, clock, Modifier.weight(1f).fillMaxHeight()) { model.start(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
      DateTile(now, clock, Modifier.weight(1f).fillMaxHeight(), onAsk = { askCalendar.launch(Manifest.permission.READ_CALENDAR) }) {
        model.start(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build(), System.currentTimeMillis())))
      }
    }
    val reminders = model.app(REMINDERS)
    val today = model.today
    val full = Modifier.weight(1f).fillMaxWidth()
    when {
      // Not read yet: an empty tile, so nothing jumps when the answer comes.
      today == null -> if (reminders != null) Box(full.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant))
      today.due != null || today.habits != null -> NextTile(model, today, { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()).day(now.time, clock) }, full)
      reminders != null -> SiblingTile(model, reminders, "Reminders", "Don't forget", full)
    }
    val habits = model.app(HABITS)
    val ledger = model.app(LEDGER)
    if (habits != null || ledger != null) {
      TileRow(Modifier.weight(1f)) {
        val half = Modifier.weight(1f).fillMaxHeight()
        if (habits != null) today?.habits?.takeIf { it.isNotEmpty() }?.let { HabitsTile(model, it, half) } ?: SiblingTile(model, habits, "Habits", "Today", half)
        if (ledger != null) SiblingTile(model, ledger, "Ledger", "Money", half)
      }
    }
    tiles.chunked(4).forEach { row -> TileRow(Modifier.weight(1f)) { row.forEach { HomeTileView(model, it, tiles) } } }
    Label(
      "Swipe up for everything else",
      Modifier.align(Alignment.CenterHorizontally).clickable(role = Role.Button) { model.screen = Screen.Apps }.heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 16.dp),
    )
  }
}

@Composable
private fun TileRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Gap), content = content)

@Composable
private fun RowScope.HomeTileView(model: LauncherModel, tile: HomeTile, tiles: List<HomeTile>) {
  val place = tiles.indexOf(tile)
  val group = tile.item.name
  var choosing by remember { mutableStateOf(false) }
  var editing by remember { mutableStateOf(false) }
  val menu = buildList<Action> {
    if (place > 0) add("Move back" to { model.move(tile, -1) })
    if (place < tiles.lastIndex) add("Move forward" to { model.move(tile, 1) })
    add((if (group == null) "Make a group" else "Edit group") to { editing = true })
    if (group != null) {
      add("Ungroup" to { model.ungroup(tile) })
    } else {
      add("Remove from Home" to { model.toggleHome(tile.apps.first()) })
      add("App info" to { model.showInfo(tile.apps.first()) })
    }
  }
  Tile({ if (tile.apps.size > 1) choosing = true else model.open(tile.apps.first()) }, Modifier.weight(1f).fillMaxHeight(), alignment = Alignment.Center, menu = menu) {
    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
      when {
        group == null -> AppIcon(model, tile.apps.first(), Modifier.size(36.dp))
        "mail" in group.lowercase() -> Icon(painterResource(R.drawable.ic_mail), contentDescription = null, Modifier.size(36.dp).padding(1.dp))
        else -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { tile.apps.take(2).forEach { AppIcon(model, it, Modifier.size(28.dp)) } }
      }
      Text(group ?: tile.apps.first().label, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
  if (choosing) GroupSheet(model, tile) { choosing = false }
  if (editing) GroupEditor(model, tile) { editing = false }
}

/** The time, inside a twelve-hour orbit with the habit tracker's planet as its hand. */
@Composable
private fun ClockTile(now: Now, clock: String, modifier: Modifier, onClick: () -> Unit) {
  val line = MaterialTheme.colorScheme.outline
  val dots = MaterialTheme.colorScheme.onSurfaceVariant
  val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
  Tile(onClick, modifier, alignment = Alignment.Center) {
    Canvas(Modifier.matchParentSize()) {
      val radius = min(size.width, size.height) / 2 - 22.dp.toPx()
      fun at(degrees: Float): Offset {
        val angle = degrees * PI.toFloat() / 180
        return center + Offset(sin(angle) * radius, -cos(angle) * radius)
      }
      drawCircle(line, radius, style = Stroke(1.3.dp.toPx()))
      repeat(12) { drawCircle(dots, (if (it % 3 == 0) 2.6.dp else 1.5.dp).toPx(), at(it * 30f)) }
      val planet = at(orbitDegrees(now.time.toLocalTime()))
      drawCircle(Planet, 11.dp.toPx(), planet)
      val rings = Size(34.dp.toPx(), 10.dp.toPx())
      rotate(-24f, planet) { drawOval(ring, planet - Offset(rings.width / 2, rings.height / 2), rings, style = Stroke(1.5.dp.toPx())) }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(now.time.text(clock), style = MaterialTheme.typography.displaySmall, maxLines = 1)
      Label(
        now.alarm?.let { "Alarm " + it.text(if (it < now.time.plusDays(1)) clock else "EEE $clock") } ?: "No alarm",
        color = if (now.alarm != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** The day, and the next event under it. */
@Composable
private fun DateTile(now: Now, clock: String, modifier: Modifier, onAsk: () -> Unit, onClick: () -> Unit) {
  Tile(onClick, modifier) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp), Arrangement.SpaceBetween) {
      Row {
        Label(now.time.text("EEE"), color = MaterialTheme.colorScheme.primary)
        Label(now.time.text(" · MMMM"))
      }
      Text(now.time.dayOfMonth.toString(), style = MaterialTheme.typography.displayLarge)
      if (now.calendar) {
        Column {
          Label(now.event?.start?.day(now.time, clock) ?: "This week", color = if (now.event != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
          Text(now.event?.title ?: "Nothing planned", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
