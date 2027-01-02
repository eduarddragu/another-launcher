package dev.eduarddragu.anotherlauncher

import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.Cell
import dev.eduarddragu.anotherlauncher.domain.Frame
import dev.eduarddragu.anotherlauncher.domain.Item
import dev.eduarddragu.anotherlauncher.domain.Shown
import dev.eduarddragu.anotherlauncher.domain.arranged
import dev.eduarddragu.anotherlauncher.domain.cells
import dev.eduarddragu.anotherlauncher.domain.fits
import dev.eduarddragu.anotherlauncher.domain.frame
import dev.eduarddragu.anotherlauncher.domain.glyph
import dev.eduarddragu.anotherlauncher.domain.leavesEdge
import dev.eduarddragu.anotherlauncher.domain.minutes
import dev.eduarddragu.anotherlauncher.domain.opened
import dev.eduarddragu.anotherlauncher.domain.opensOn
import dev.eduarddragu.anotherlauncher.domain.orbitDegrees
import dev.eduarddragu.anotherlauncher.domain.regrouped
import dev.eduarddragu.anotherlauncher.domain.renewed
import dev.eduarddragu.anotherlauncher.domain.resized
import dev.eduarddragu.anotherlauncher.domain.search
import dev.eduarddragu.anotherlauncher.domain.section
import dev.eduarddragu.anotherlauncher.domain.shrink
import dev.eduarddragu.anotherlauncher.domain.timeInFront
import dev.eduarddragu.anotherlauncher.domain.ungrouped
import dev.eduarddragu.anotherlauncher.domain.without
import dev.eduarddragu.anotherlauncher.domain.withoutShadow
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

  @Test
  fun `apps leave a group without being on Home twice`() {
    val (a, b, c) = listOf("a", "b", "c").map { Item(listOf(it)) }
    val mail = Item.group("Mail", listOf("b", "a"))
    assertEquals(listOf(c, b, a), listOf(c, mail).ungrouped(mail))
    assertEquals(listOf(a, b, c), listOf(a, mail, c).ungrouped(mail))
  }

  @Test
  fun `tiles take the order they were dragged into, around one that isn't showing`() {
    val (a, b, c, gone) = listOf("a", "b", "c", "gone").map { Item(listOf(it)) }
    assertEquals(listOf(c, gone, a, b), listOf(a, gone, b, c).arranged(listOf(c, a, b)))
  }

  @Test
  fun `an app that changes icon keeps its tile, and one that's gone its place`() {
    val apps = listOf(App("a/new", "a", "A"), App("b/one", "b", "B"), App("b/two", "b", "B"))
    val home = listOf(Item(listOf("a/old")), Item.group("Mail", listOf("a/old", "b/one")), Item(listOf("b/gone")), Item(listOf("c/x")))
    assertEquals(listOf(Item(listOf("a/new")), Item.group("Mail", listOf("a/new", "b/one")), Item(listOf("b/gone")), Item(listOf("c/x"))), home.renewed(apps))
    assertEquals(listOf(Item(listOf("a/new"))), listOf(Item(listOf("a/old")), Item(listOf("a/new"))).renewed(apps))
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
    val eyes = glyph(picture("gggggg", "gggggg", "gwwwwg", "gwwwwg", "gggggg", "gggggg"), 6)!!
    assertEquals(listOf(13, 14, 15, 16, 19, 20, 21, 22), eyes.indices.filter { eyes[it] == 0 })
    assertEquals("round corners", true, eyes[0] ushr 24 < 255 && eyes[2] ushr 24 == 255)
  }

  @Test
  fun `a gradient stays behind the drawing, known from the app or guessed from the edge`() {
    val size = 40
    fun behind(at: Int) = (0xFF shl 24) or (at / size * 5 shl 16) or 0x80
    val gradient = IntArray(size * size, ::behind)
    val square = (0 until size * size).filter { it / size in 15..24 && it % size in 15..24 }
    val icon = gradient.copyOf().also { for (at in square) it[at] = -1 }
    for (known in listOf(null, gradient)) {
      val drawing = glyph(icon, size, known)!!
      assertEquals(square, drawing.indices.filter { drawing[it] != 0 })
    }
  }

  @Test
  fun `a foreground that fills the icon hides the background`() {
    assertEquals(false, leavesEdge(picture("www", "www", "www"), 3))
    assertEquals(true, leavesEdge(picture("...", ".w.", "..."), 3))
  }

  @Test
  fun `a shadow goes, a drawing stays`() = assertEquals(listOf(0, 255), withoutShadow(intArrayOf(40 shl 24, 255 shl 24)).map { it ushr 24 })

  @Test
  fun `a smaller icon averages what it covers`() {
    val half = picture("ww..", "ww..", "ww..", "ww..").let { shrink(it, 4, Frame(1, 0, 4), 2) }
    assertEquals(listOf(127, 0, 127, 0), half.map { it ushr 24 })
  }

  @Test
  fun `every icon is framed in the middle of its drawing`() {
    assertEquals(Frame(2, 2, 4), frame(picture("......", "......", "......", "..wwww", "..wwww", "......"), 6))
    assertNull(frame(IntArray(36), 6))
  }

  private fun tiles(vararg spans: Int) = spans.mapIndexed { i, span -> Item(listOf("app/$i"), span = span) }

  @Test
  fun `a tile that doesn't fit its row starts the next`() {
    assertEquals(listOf(Cell(0, 0), Cell(0, 2), Cell(0, 3), Cell(1, 0)), tiles(2, 1, 1, 1).cells())
    assertEquals(listOf(Cell(0, 0), Cell(1, 0), Cell(1, 2)), tiles(3, 2, 1).cells())
    assertEquals(listOf(true, false, false), listOf(tiles(4, 4, 4), tiles(4, 4, 4, 1), tiles(3, 2, 3, 2)).map { it.fits() })
  }

  @Test
  fun `a wider tile stays on its row, and those before it make room at the end of one`() {
    val (a, b, c, d) = tiles(1, 1, 1, 1)
    val row = listOf(a, b, c, d)
    assertEquals(listOf(a, b.copy(span = 2), c, d), row.resized(b, 2))
    assertEquals(listOf(a, b, d.copy(span = 2), c), row.resized(d, 2))
    assertEquals(listOf(d.copy(span = 4), a, b, c), row.resized(d, 4))
    assertEquals(row, listOf(a, b.copy(span = 2), c, d).resized(b.copy(span = 2), 1))
  }

  @Test
  fun `a width is saved, and kept by a group made in its place`() {
    val wide = listOf(Item(listOf("a/b"), span = 2), Item(listOf("a/b", "c/d"), "3", 4), Item(listOf("c/d"), "3"))
    assertEquals(wide, wide.map { Item.parse(it.line()) })
    assertEquals(listOf(Item(listOf("a/b", "c/d"), "Mail", 2)), wide.take(1).regrouped(wide[0], Item.group("Mail", listOf("a/b", "c/d"))))
    assertEquals(listOf(wide[0].copy(span = 3)), wide.take(1).arranged(listOf(wide[0].copy(span = 3))))
  }

  @Test
  fun `time in an app, whichever of its screens is up`() {
    fun on(at: Long, screen: String = "feed") = Shown(at, screen, on = true)
    fun off(at: Long, screen: String = "feed") = Shown(at, screen, on = false)
    assertEquals(0, timeInFront(emptyList(), 0, 100))
    assertEquals(30, timeInFront(listOf(on(10), off(20), on(40), off(60)), 0, 100))
    // One screen over another, and still there now.
    assertEquals(90, timeInFront(listOf(on(10), on(20, "story"), off(25), off(30, "story"), on(30)), 0, 100))
    // A pause and then its stop, late: the other screen is still up.
    assertEquals(40, timeInFront(listOf(on(10), off(20), on(20, "story"), off(22), off(50, "story"), off(51, "story")), 0, 100))
    // Already there at midnight.
    assertEquals(15, timeInFront(listOf(off(5), on(20), off(30)), 0, 100))
    // The phone turned off with it up, and before it was ever opened.
    assertEquals(10, timeInFront(listOf(Shown(3, null, on = false), on(10), Shown(20, null, on = false)), 0, 100))
    assertEquals(listOf(null, "1 min", "59 min", "1 h", "2 h 5 min"), listOf(59_999L, 60_000, 3_599_999, 3_600_000, 7_500_000).map(::minutes))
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
