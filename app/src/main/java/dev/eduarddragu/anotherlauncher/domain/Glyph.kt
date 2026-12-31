package dev.eduarddragu.anotherlauncher.domain

import kotlin.math.sqrt

// Icons as ARGB pixels, square and row by row: plain arrays, so this can be tested without a device.

private fun alpha(pixel: Int) = pixel ushr 24

private fun apart(a: Int, b: Int): Float {
  fun square(shift: Int) = ((a shr shift and 0xFF) - (b shr shift and 0xFF)).let { it * it }
  return sqrt((square(16) + square(8) + square(0)).toFloat())
}

/** How big the part that isn't empty is, and where. */
private class Drawn(val left: Int, val top: Int, val width: Int, val height: Int)

private fun drawn(pixels: IntArray, size: Int): Drawn? {
  val drawn = pixels.indices.filter { alpha(pixels[it]) > 24 }
  if (drawn.isEmpty()) return null
  val left = drawn.minOf { it % size }
  val top = drawn.first() / size
  return Drawn(left, top, drawn.maxOf { it % size } + 1 - left, drawn.last() / size + 1 - top)
}

/**
 * A one-colour drawing out of a full-colour icon: whatever stands out from its commonest colour, which is nearly always the background.
 * A wide, low one (a pair of eyes, a word) would look lost alone, so it's cut out of the background instead.
 * Null when that leaves a blot or next to nothing.
 */
fun glyph(pixels: IntArray, size: Int): IntArray? {
  val solid = pixels.filter { alpha(it) > 200 }
  // Close shades count as one colour: four bits for each channel.
  val background = solid.groupBy { it and 0xF0F0F0 }.maxByOrNull { it.value.size }?.value?.first() ?: return null
  val farthest = solid.maxOf { apart(it, background) }
  if (farthest < 40) return null
  fun draw(cutOut: Boolean) = IntArray(pixels.size) {
    val strength = ((apart(pixels[it], background) / farthest - 0.2f) / 0.4f).coerceIn(0f, 1f)
    (alpha(pixels[it]) * (if (cutOut) 1 - strength else strength)).toInt() shl 24
  }
  val drawing = draw(cutOut = false)
  val share = drawing.count { alpha(it) > 128 }.toFloat() / solid.size
  if (share !in 0.02f..0.6f) return null
  return if (drawn(drawing, size)!!.let { it.width > it.height * 1.8f }) draw(cutOut = true) else drawing
}

/** The square around what's drawn, to show every icon centred and at the same size. [left] and [top] can be outside the picture. */
data class Frame(val left: Int, val top: Int, val side: Int)

fun frame(pixels: IntArray, size: Int): Frame? = drawn(pixels, size)?.run {
  // A speck isn't blown up to the size of the others.
  val side = maxOf(width, height, size / 6)
  Frame(left + (width - side) / 2, top + (height - side) / 2, side)
}
