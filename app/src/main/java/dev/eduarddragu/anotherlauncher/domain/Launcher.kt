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

/** A tile on Home: one app, or several under one [name] ("Email"). Saved as a line, tabs between the parts. */
data class Item(val ids: List<String>, val name: String? = null) {
  fun line() = (listOfNotNull(name) + ids).joinToString("\t")

  companion object {
    fun parse(line: String): Item = line.split('\t').let { if (it.size == 1) Item(it) else Item(it.drop(1), it.first()) }

    /** A group's name on one line: a tab or a line break would split it when it's read back. */
    fun group(name: String, ids: List<String>) = Item(ids, name.replace(Regex("\\s+"), " ").trim().ifEmpty { "Group" })
  }
}

/** Home without some apps. A group that loses all of its own goes too. */
fun List<Item>.without(gone: (String) -> Boolean): List<Item> = mapNotNull { item -> item.copy(ids = item.ids.filterNot(gone)).takeIf { it.ids.isNotEmpty() } }

/** Puts [group] where [old] was. Its apps leave the other tiles, so none is on Home twice. */
fun List<Item>.regrouped(old: Item, group: Item): List<Item> =
  flatMap { item -> if (item == old) listOf(group).filter { it.ids.isNotEmpty() } else listOf(item).without { it in group.ids } }

/** Where the planet is on its twelve-hour orbit, clockwise from the top. */
fun orbitDegrees(time: LocalTime): Float = (time.hour % 12 * 60 + time.minute) / 720f * 360f

/** How often an app was opened on a day, stored as "2026-12-31|3". Another day's count, or a broken one, is zero. */
fun opensOn(day: LocalDate, stored: String?): Int = stored?.split('|')?.takeIf { it.size == 2 && it[0] == day.toString() }?.get(1)?.toIntOrNull() ?: 0

fun opened(day: LocalDate, stored: String?): String = "$day|${opensOn(day, stored) + 1}"
