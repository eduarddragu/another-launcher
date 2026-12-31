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

fun readToday(context: Context) =
  Today(
    due = read(context, REMINDERS_URI) { Due(int("id"), text("text").orEmpty(), long("at"), long("place_id")?.toInt(), text("place"), int("count")) },
    habits =
      read(context, HABITS_URI) {
        Habit(long("id")!!, text("name").orEmpty(), text("icon").orEmpty(), HabitState.entries.firstOrNull { it.name == text("state") } ?: HabitState.OFF, int("minutes"), int("study") == 1)
      },
  )

/** Null when the app isn't installed, is too old to share, or fails. */
private fun <T> read(context: Context, uri: Uri, row: Cursor.() -> T): List<T>? =
  runCatching { context.contentResolver.query(uri, null, null, null, null)?.use { generateSequence { if (it.moveToNext()) it.row() else null }.toList() } }
    .onFailure { Log.w("Siblings", "No answer from $uri", it) }
    .getOrNull()

private fun Cursor.text(column: String): String? = getString(getColumnIndexOrThrow(column))

private fun Cursor.int(column: String) = getInt(getColumnIndexOrThrow(column))

private fun Cursor.long(column: String): Long? = getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }
