package dev.eduarddragu.anotherlauncher

import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.Frame
import dev.eduarddragu.anotherlauncher.domain.Item
import dev.eduarddragu.anotherlauncher.domain.frame
import dev.eduarddragu.anotherlauncher.domain.glyph
import dev.eduarddragu.anotherlauncher.domain.opened
import dev.eduarddragu.anotherlauncher.domain.opensOn
import dev.eduarddragu.anotherlauncher.domain.orbitDegrees
import dev.eduarddragu.anotherlauncher.domain.regrouped
import dev.eduarddragu.anotherlauncher.domain.search
import dev.eduarddragu.anotherlauncher.domain.section
import dev.eduarddragu.anotherlauncher.domain.without
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherTest {
  private fun app(label: String) = App(label, label, label)

  private fun found(query: String, vararg labels: String) = search(labels.map(::app), query).map { it.label }

  @Test
  fun `search ranks starts, then words, then anything inside`() {
    assertEquals(listOf("Maps", "Google Maps", "Bitmaps"), found("map", "Bitmaps", "Google Maps", "Maps", "Clock"))
  }

  @Test
  fun `search ignores case, accents and spaces around`() {
    assertEquals(listOf("Caffè"), found(" CAFFE ", "Caffè", "Clock"))
    assertEquals(emptyList<String>(), found("  ", "Clock"))
  }

  @Test
  fun `apps are listed under a plain letter`() {
    assertEquals(listOf("E", "C", "#", "A"), listOf("Évasion", "clock", "2048", "(Another) Launcher").map { section(app(it)) })
  }

  @Test
  fun `tiles survive being saved, whatever a group is called`() {
    val tiles = listOf(Item(listOf("a/b")), Item.group(" My\tmail\n", listOf("a/b", "c/d")), Item.group("", listOf("e/f")))
    assertEquals(listOf(null, "My mail", "Group"), tiles.map { it.name })
    assertEquals(tiles, tiles.map { Item.parse(it.line()) })
  }

  @Test
  fun `a group takes its place and its apps leave the other tiles`() {
    val (a, b, c) = listOf("a", "b", "c").map { Item(listOf(it)) }
    val mail = Item.group("Mail", listOf("b", "a"))
    assertEquals(listOf(mail, c), listOf(a, b, c).regrouped(b, mail))
    assertEquals(listOf(c), listOf(mail, c).regrouped(mail, Item.group("Mail", emptyList())))
    assertEquals(listOf(Item.group("Mail", listOf("a")), c), listOf(mail, c).without { it == "b" })
    assertEquals(emptyList<Item>(), listOf(b).without { it == "b" })
  }

  /** Six by six, an ARGB colour for each character. */
  private fun picture(vararg rows: String) = rows.joinToString("").map { mapOf('.' to 0, 'g' to 0xFF20B040.toInt(), 'w' to 0xFFFFFFFF.toInt()).getValue(it) }.toIntArray()

  @Test
  fun `an icon is drawn from what stands out of its background`() {
    val drawing = glyph(picture("gggggg", "gwgggg", "gwwggg", "gggggg", "gggggg", "gggggg"), 6)!!
    assertEquals(listOf(7, 13, 14), drawing.indices.filter { drawing[it] ushr 24 == 255 })
    assertEquals(3, drawing.count { it != 0 })
    assertNull(glyph(picture("gggggg", "gggggg", "gggggg", "gggggg", "gggggg", "gggggg"), 6))
    assertNull(glyph(picture("......", "......", "......", "......", "......", "......"), 6))
    val word = glyph(picture("gggggg", "gggggg", "gwwwwg", "gggggg", "gggggg", "gggggg"), 6)!!
    assertEquals(listOf(13, 14, 15, 16), word.indices.filter { word[it] == 0 })
  }

  @Test
  fun `every icon is framed in the middle of its drawing`() {
    assertEquals(Frame(2, 2, 4), frame(picture("......", "......", "......", "..wwww", "..wwww", "......"), 6))
    assertNull(frame(IntArray(36), 6))
  }

  @Test
  fun `the planet goes round twice a day`() {
    assertEquals(0f, orbitDegrees(LocalTime.MIDNIGHT), 0f)
    assertEquals(90f, orbitDegrees(LocalTime.of(15, 0)), 0f)
    assertEquals(351f, orbitDegrees(LocalTime.of(11, 42)), 0.01f)
  }

  @Test
  fun `opens count per day and start over the next`() {
    val day = LocalDate.of(2026, 12, 31)
    val twice = opened(day, opened(day, null))
    assertEquals(2, opensOn(day, twice))
    assertEquals(0, opensOn(day.plusDays(1), twice))
    assertEquals(0, opensOn(day, "broken"))
  }
}
