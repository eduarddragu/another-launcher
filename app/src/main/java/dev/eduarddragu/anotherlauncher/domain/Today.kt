package dev.eduarddragu.anotherlauncher.domain

import java.time.LocalDate
import kotlin.math.ceil

/** TO_LOG: a session that's over and waits to be logged. OFF: a day off, or frozen. */
enum class HabitState { OPEN, SESSION, TO_LOG, DONE, OFF }

/** One of the habit tracker's habits. [minutes] is its usual session. */
data class Habit(val id: Long, val name: String, val icon: String, val state: HabitState, val minutes: Int, val study: Boolean)

/** A reminder that wants attention now: [count] things at a [place], [text] being the first, or one with a time ([at]). */
data class Due(val id: Int, val text: String, val at: Long?, val placeId: Int?, val place: String?, val count: Int)

/** What the sibling apps say about today. A list is null when its app isn't there or doesn't share it. [notes]: quick reminders still without a time or a place. */
data class Today(val due: List<Due>?, val habits: List<Habit>?, val notes: List<String> = emptyList()) {
  /** The habit to do next: a session already going, then study, then the habit tracker's order. */
  val next: Habit?
    get() = habits.orEmpty().filter { it.state <= HabitState.TO_LOG }.minWithOrNull(compareBy({ it.state == HabitState.OPEN }, { !it.study }))

  val allDone: Boolean
    get() = next == null && habits.orEmpty().any { it.state == HabitState.DONE }
}

/** How many of [days] fall on [today] and on each of the six days after. */
fun week(today: LocalDate, days: List<LocalDate>): List<Int> = (0L..6L).map { ahead -> days.count { it == today.plusDays(ahead) } }

/** The columns, and the size, for [count] circles in a box: the fewest rows that keep them at least [least] wide, or else as many as make them largest. */
fun circles(count: Int, width: Float, height: Float, gap: Float, least: Float, most: Float): Pair<Int, Float> {
  val ways = (1..maxOf(count, 1)).map { rows ->
    val columns = ceil(count / rows.toFloat()).toInt().coerceAtLeast(1)
    columns to minOf((width - gap * (columns - 1)) / columns, (height - gap * (rows - 1)) / rows, most)
  }
  return ways.firstOrNull { it.second >= least } ?: ways.maxBy { it.second }
}
