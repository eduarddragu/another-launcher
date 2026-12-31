package dev.eduarddragu.anotherlauncher.domain

import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime

/** An app with an icon. [id] is its flattened component name: some packages have more than one. */
data class App(val id: String, val pkg: String, val label: String)

private val MARKS = Regex("\\p{Mn}+")

/** Lower case and without accents, so "perche" finds "Perché". */
private fun fold(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

/** Names that start with the query, then names with a word that does, then any that contain it. */
fun search(apps: List<App>, query: String): List<App> {
  val wanted = fold(query.trim())
  if (wanted.isEmpty()) return emptyList()
  return apps
    .mapNotNull { app ->
      val name = fold(app.label)
      when {
        name.startsWith(wanted) -> 0
        name.split(' ').any { it.startsWith(wanted) } -> 1
        wanted in name -> 2
        else -> null
      }?.let { it to app }
    }
    .sortedBy { it.first }
    .map { it.second }
}

/** What an app is sorted by: "(Another) Launcher" belongs with the A's. */
fun sortName(app: App): String = app.label.trimStart { !it.isLetterOrDigit() }

/** The letter an app is listed under. */
fun section(app: App): String = fold(sortName(app)).firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#"

/** A tile on Home, [span] columns wide: one app, or several under one [name] ("Email"). Saved as a line, tabs between the parts, the width last unless it's one. */
data class Item(val ids: List<String>, val name: String? = null, val span: Int = 1) {
  fun line() = (listOfNotNull(name) + ids + listOfNotNull(span.takeIf { it > 1 }?.toString())).joinToString("\t")

  companion object {
    fun parse(line: String): Item {
      val parts = line.split('\t')
      // An id has a slash in it, so a number at the end can only be the width.
      val span = parts.last().toIntOrNull()?.takeIf { parts.size > 1 }
      val rest = if (span == null) parts else parts.dropLast(1)
      return (if (rest.size == 1) Item(rest) else Item(rest.drop(1), rest.first())).copy(span = span?.coerceIn(1, COLUMNS) ?: 1)
    }

    /** A group's name on one line: a tab or a line break would split it when it's read back. */
    fun group(name: String, ids: List<String>) = Item(ids, name.replace(Regex("\\s+"), " ").trim().ifEmpty { "Group" })
  }
}

/** Home without some apps. A group that loses all of its own goes too. */
fun List<Item>.without(gone: (String) -> Boolean): List<Item> = mapNotNull { item -> item.copy(ids = item.ids.filterNot(gone)).takeIf { it.ids.isNotEmpty() } }

/** The same tile twice, whatever the widths, stays once. */
private fun List<Item>.once() = distinctBy { it.copy(span = 1) }

/** Puts [group] where [old] was, as wide. Its apps leave the other tiles, so none is on Home twice. */
fun List<Item>.regrouped(old: Item, group: Item): List<Item> =
  flatMap { item -> if (item == old) listOf(group.copy(span = old.span)).filter { it.ids.isNotEmpty() } else listOf(item).without { it in group.ids } }

/** Every app of [group] in a tile of its own, in its place. One that already had a tile isn't there twice. */
fun List<Item>.ungrouped(group: Item): List<Item> = flatMap { item -> if (item == group) item.ids.map { Item(listOf(it)) } else listOf(item) }.once()

/** The tiles in sight in a new [order], or as wide as they are there. One that isn't, because its app is gone for now, keeps its place. */
fun List<Item>.arranged(order: List<Item>): List<Item> {
  val next = order.iterator()
  val shown = order.map { it.copy(span = 1) }.toSet()
  return map { if (it.copy(span = 1) in shown) next.next() else it }
}

/** Home by the ids apps have now: some change icon (for a streak, or a colour you pick), and their id with it. One that's gone keeps its place. */
fun List<Item>.renewed(apps: List<App>): List<Item> {
  val ids = apps.map { it.id }.toSet()
  fun now(id: String) = if (id in ids) id else apps.singleOrNull { it.pkg == id.substringBefore('/') }?.id ?: id
  return map { item -> item.copy(ids = item.ids.map(::now).distinct()) }.once()
}

/** Home's grid. A fourth row would leave the habits' circles too small to tap. */
const val COLUMNS = 4
const val MAX_ROWS = 3

/** Where a tile starts, in columns. */
data class Cell(val row: Int, val column: Int)

/** Where these tiles go, one after the other. One too wide for what's left of its row starts the next. */
fun List<Item>.cells(): List<Cell> {
  var row = 0
  var column = 0
  return map { item ->
    if (column + item.span > COLUMNS) {
      row++
      column = 0
    }
    Cell(row, column).also { column += item.span }
  }
}

fun List<Item>.fits() = cells().all { it.row < MAX_ROWS }

fun List<Item>.moved(item: Item, to: Int): List<Item> = (this - item).toMutableList().apply { add(to, item) }

/** With [item] this wide. It stays on its row: with no room left on its right, the tiles before it make some. */
fun List<Item>.resized(item: Item, span: Int): List<Item> {
  val place = indexOf(item)
  val row = cells()[place].row
  val wide = map { if (it == item) item.copy(span = span) else it }
  return (place downTo 0).map { wide.moved(wide[place], it) }.first { it.cells()[it.indexOf(wide[place])].row <= row }
}

/** Where the planet is on its twelve-hour orbit, clockwise from the top. */
fun orbitDegrees(time: LocalTime): Float = (time.hour % 12 * 60 + time.minute) / 720f * 360f

/** How often an app was opened on a day, stored as "2026-12-31|3". Another day's count, or a broken one, is zero. */
fun opensOn(day: LocalDate, stored: String?): Int = stored?.split('|')?.takeIf { it.size == 2 && it[0] == day.toString() }?.get(1)?.toIntOrNull() ?: 0

fun opened(day: LocalDate, stored: String?): String = "$day|${opensOn(day, stored) + 1}"

/** One of an app's screens coming to the front ([on]) or leaving it. No [screen]: all of them left, the phone turned off. */
data class Shown(val at: Long, val screen: String?, val on: Boolean)

/** How long an app was in front between [from] and [to]. One that leaves before it ever came was already there at the start. */
fun timeInFront(events: List<Shown>, from: Long, to: Long): Long {
  val front = mutableSetOf<String>()
  var since = from
  var total = 0L
  events.forEachIndexed { i, event ->
    if (front.isNotEmpty() || (i == 0 && !event.on && event.screen != null)) total += event.at - since
    since = event.at
    if (event.screen == null) front.clear() else if (event.on) front += event.screen else front -= event.screen
  }
  return if (front.isEmpty()) total else total + to - since
}

/** "25 min", "1 h 5 min". Null under a minute. */
fun minutes(millis: Long): String? {
  val minutes = millis / 60_000
  return if (minutes < 1) null else listOfNotNull("${minutes / 60} h".takeIf { minutes >= 60 }, "${minutes % 60} min".takeIf { minutes % 60 > 0 }).joinToString(" ")
}
