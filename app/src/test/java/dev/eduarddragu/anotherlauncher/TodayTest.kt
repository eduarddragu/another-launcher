package dev.eduarddragu.anotherlauncher

import dev.eduarddragu.anotherlauncher.domain.Habit
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.Today
import dev.eduarddragu.anotherlauncher.domain.circles
import dev.eduarddragu.anotherlauncher.domain.week
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayTest {
  private fun habit(name: String, state: HabitState, study: Boolean = false) = Habit(name.hashCode().toLong(), name, "BOOK", state, 30, study)

  private fun next(vararg habits: Habit) = Today(null, habits.toList()).next?.name

  @Test
  fun `study comes first, then the order, but a session already going wins`() {
    val reading = habit("Reading", HabitState.OPEN)
    val chores = habit("Chores", HabitState.OPEN)
    val study = habit("Study", HabitState.OPEN, study = true)
    assertEquals("Study", next(reading, study))
    assertEquals("Reading", next(reading, chores, study.copy(state = HabitState.DONE)))
    assertEquals("Reading", next(study, reading.copy(state = HabitState.SESSION)))
    assertEquals("Chores", next(study, chores.copy(state = HabitState.TO_LOG)))
  }

  @Test
  fun `all done needs something done, a day off alone isn't`() {
    val off = habit("Reading", HabitState.OFF)
    assertNull(next(off))
    assertFalse(Today(null, listOf(off)).allDone)
    assertTrue(Today(null, listOf(off, habit("Study", HabitState.DONE))).allDone)
    assertFalse(Today(null, listOf(habit("Study", HabitState.DONE), habit("Chores", HabitState.OPEN))).allDone)
    assertFalse(Today(emptyList(), null).allDone)
  }

  @Test
  fun `the week starts today and counts each day, into the next month too`() {
    val today = LocalDate.of(2026, 12, 31)
    assertEquals(listOf(2, 1, 0, 0, 0, 0, 1), week(today, listOf(today, today, today.plusDays(1), today.plusDays(6), today.plusDays(7))))
  }

  @Test
  fun `circles stay on one row until they get too small`() {
    fun of(count: Int) = circles(count, 160f, 70f, gap = 8f, least = 32f, most = 44f)
    assertEquals(1 to 44f, of(1))
    assertEquals(4 to 34f, of(4))
    assertEquals(3 to 31f, of(6))
    assertEquals(1, of(0).first)
  }
}
