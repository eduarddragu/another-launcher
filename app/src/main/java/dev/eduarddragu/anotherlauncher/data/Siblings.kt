package dev.eduarddragu.anotherlauncher.data

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import dev.eduarddragu.anotherlauncher.domain.Due
import dev.eduarddragu.anotherlauncher.domain.Habit
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.Today

// Columns, methods and extras are named in the siblings' GlanceProvider and MainActivity.

val HABITS_URI = "content://$HABITS.glance".toUri()
val REMINDERS_URI = "content://$REMINDERS.glance".toUri()

fun readToday(context: Context): Today {
  var notes = emptyList<String>()
  val due = read(context, REMINDERS_URI, { notes = extras.getStringArrayList("notes").orEmpty() }) { Due(int("id"), text("text").orEmpty(), long("at"), long("place_id")?.toInt(), text("place"), int("count")) }
  val habits =
    read(context, HABITS_URI) {
      Habit(long("id")!!, text("name").orEmpty(), text("icon").orEmpty(), HabitState.entries.firstOrNull { it.name == text("state") } ?: HabitState.OFF, int("minutes"), int("study") == 1)
    }
  return Today(due, habits, notes)
}

/** Null when the app isn't installed, is too old to share, or fails. */
private fun <T> read(context: Context, uri: Uri, about: Cursor.() -> Unit = {}, row: Cursor.() -> T): List<T>? =
  runCatching { context.contentResolver.query(uri, null, null, null, null)?.use { it.about(); generateSequence { if (it.moveToNext()) it.row() else null }.toList() } }
    .onFailure { Log.w("Siblings", "No answer from $uri", it) }
    .getOrNull()

private fun Cursor.text(column: String): String? = getString(getColumnIndexOrThrow(column))

private fun Cursor.int(column: String) = getInt(getColumnIndexOrThrow(column))

private fun Cursor.long(column: String): Long? = getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }
