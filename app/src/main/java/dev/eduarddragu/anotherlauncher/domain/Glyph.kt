package dev.eduarddragu.anotherlauncher.domain

import kotlin.math.abs
import kotlin.math.sqrt

// Icons as ARGB pixels, square and row by row: plain arrays, so this can be tested without a device.

private fun alpha(pixel: Int) = pixel ushr 24

private fun apart(a: Int, b: Int): Float {
  fun square(shift: Int) = ((a shr shift and 0xFF) - (b shr shift and 0xFF)).let { it * it }
  return sqrt((square(16) + square(8) + square(0)).toFloat())
}

private fun ramp(value: Float, from: Float, to: Float) = ((value - from) / (to - from)).coerceIn(0f, 1f)

/** Close shades count as one colour: four bits for each channel. */
private fun commonest(pixels: List<Int>) = pixels.groupBy { it and 0xF0F0F0 }.maxBy { it.value.size }.value.first()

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
 * A one-colour drawing out of a full-colour icon: whatever stands out from what's behind it. That's the app's own background layer
 * ([behind]) when it shows ([leavesEdge]), or else a guess from the icon's edge.
 * Null when that leaves a blot, a blur or next to nothing.
 */
fun glyph(icon: IntArray, size: Int, behind: IntArray? = null): IntArray? {
  val solid = icon.indices.filter { alpha(icon[it]) > 200 }
  val edge = solid.filter { at -> around(at, size).let { near -> near.size < 4 || near.any { alpha(icon[it]) <= 200 } } }
  if (edge.isEmpty()) return null
  val layer = behind?.takeIf { it.all { pixel -> alpha(pixel) == 255 } }
  val background = layer ?: background(icon, size, solid, edge)
  val distance = FloatArray(icon.size).also { for (at in solid) it[at] = apart(icon[at], background[at]) }
  val standing = distance.filter { it > 30 }.sorted()
  if (standing.size < solid.size / 100f || standing.isEmpty()) return null
  // Not the farthest: a few odd pixels would make everything else look faint.
  val far = standing[(standing.size * 0.85f).toInt()]
  // A narrow ramp: enough to smooth the edges, too little for a gradient or a shadow to show as grey.
  fun draw(cutOut: Boolean) = IntArray(icon.size) { at -> ramp(distance[at] / far, 0.25f, 0.45f).let { (alpha(icon[at]) * if (cutOut) (1 - it) * rounded(at, size) else it).toInt() shl 24 } }
  val drawing = draw(cutOut = false)
  val share = drawing.count { alpha(it) > 128 }.toFloat() / solid.size
  if (share > 0.6f) return null
  if (layer != null) return drawing
  if (drawing.count { alpha(it) in 40..214 } > drawing.count { alpha(it) > 214 } * 0.25f) return null
  // A wide, low and heavy one (a pair of eyes) would look lost alone, so it's cut out of the background instead. A thin one is a word.
  return if (share > 0.15f && drawn(drawing, size)!!.let { it.width > it.height * 1.6f }) draw(cutOut = true) else drawing
}

/** Whether an app's foreground layer leaves its background in sight. Some are a whole picture, and the layer under them says nothing. */
fun leavesEdge(foreground: IntArray, size: Int): Boolean {
  // Just inside the border: such a picture is often drawn a pixel short of it.
  val inset = size / 24
  val edge = foreground.indices.filter { minOf(it % size, it / size, size - 1 - it % size, size - 1 - it / size) == inset }
  return edge.count { alpha(foreground[it]) < 128 } * 2 > edge.size
}

/** How much of the pixel [at] is inside a square with round corners as large as the picture. */
private fun rounded(at: Int, size: Int): Float {
  val radius = size * 0.28f
  fun beyond(place: Int) = (radius - minOf(place + 0.5f, size - place - 0.5f)).coerceAtLeast(0f)
  val x = beyond(at % size)
  val y = beyond(at / size)
  return (radius - sqrt(x * x + y * y) + 0.5f).coerceIn(0f, 1f)
}

/** The pixels next to [at], four unless it's on the border. */
private fun around(at: Int, size: Int) = buildList(4) {
  if (at % size > 0) add(at - 1)
  if (at % size < size - 1) add(at + 1)
  if (at >= size) add(at - size)
  if (at < size * (size - 1)) add(at + size)
}

/** What's behind the drawing, pixel by pixel: one colour, or the gradient that comes in from the edge, carried on under the drawing. */
private fun background(icon: IntArray, size: Int, solid: List<Int>, edge: List<Int>): IntArray {
  val open = BooleanArray(icon.size).also { for (at in solid) it[at] = true }
  val reached = ArrayList<Int>(solid.size)
  fun reach(at: Int) {
    open[at] = false
    reached += at
  }
  val start = commonest(edge.map { icon[it] })
  for (at in edge) if (apart(icon[at], start) < 90) reach(at)
  // A gradient changes little from one pixel to the next, a drawing's edge a lot.
  var next = 0
  while (next < reached.size) {
    val at = reached[next++]
    for (to in around(at, size)) if (open[to] && apart(icon[to], icon[at]) < 9) reach(to)
  }
  if (reached.size > solid.size * 0.35f) {
    val smooth = surface(reached, icon, size)
    if (smooth != null && listOf(16, 8, 0).any { shift -> solid.minOf { smooth[it] shr shift and 0xFF } + 45 < solid.maxOf { smooth[it] shr shift and 0xFF } }) return smooth
  }
  return IntArray(icon.size).apply { fill(commonest(solid.map { icon[it] })) }
}

/** The smooth surface (a parabola each way) that comes closest to the colours at [known], everywhere. Least squares, by elimination. */
private fun surface(known: List<Int>, icon: IntArray, size: Int): IntArray? {
  fun terms(at: Int): DoubleArray {
    val x = (at % size).toDouble() / size
    val y = (at / size).toDouble() / size
    return doubleArrayOf(1.0, x, y, x * x, x * y, y * y)
  }
  // Six equations, with red, green and blue as three right-hand sides.
  val rows = Array(6) { DoubleArray(9) }
  for (at in known) {
    val t = terms(at)
    for (r in 0..5) {
      for (c in 0..5) rows[r][c] += t[r] * t[c]
      for (channel in 0..2) rows[r][6 + channel] += t[r] * (icon[at] shr 16 - 8 * channel and 0xFF)
    }
  }
  for (p in 0..5) {
    val best = (p..5).maxBy { abs(rows[it][p]) }
    rows[p] = rows[best].also { rows[best] = rows[p] }
    if (abs(rows[p][p]) < 1e-9) return null
    for (r in 0..5) if (r != p) (rows[r][p] / rows[p][p]).let { by -> for (c in p..8) rows[r][c] -= by * rows[p][c] }
  }
  return IntArray(icon.size) { at ->
    val t = terms(at)
    (6..8).fold(0) { color, c -> color shl 8 or (0..5).sumOf { t[it] * rows[it][c] / rows[it][it] }.toInt().coerceIn(0, 255) }
  }
}

/** An app's own one-colour drawing without the shadow some leave in it. */
fun withoutShadow(pixels: IntArray) = IntArray(pixels.size) { (alpha(pixels[it]) * ramp(alpha(pixels[it]) / 255f, 0.2f, 0.32f)).toInt() shl 24 }

/** The square around what's drawn, to show every icon centred and at the same size. [left] and [top] can be outside the picture. */
data class Frame(val left: Int, val top: Int, val side: Int)

fun frame(pixels: IntArray, size: Int): Frame? = drawn(pixels, size)?.run {
  // A speck isn't blown up to the size of the others.
  val side = maxOf(width, height, size / 6)
  Frame(left + (width - side) / 2, top + (height - side) / 2, side)
}

/** What's in [frame], [to] pixels wide. Each one is the average of what it covers: a plain resize this small leaves jagged edges. */
fun shrink(pixels: IntArray, size: Int, frame: Frame, to: Int): IntArray {
  val samples = 4
  fun sample(x: Int, y: Int): Int {
    val left = frame.left + ((x + 0.5f) * frame.side / (to * samples)).toInt()
    val top = frame.top + ((y + 0.5f) * frame.side / (to * samples)).toInt()
    return if (left in 0 until size && top in 0 until size) alpha(pixels[top * size + left]) else 0
  }
  return IntArray(to * to) { at -> (0 until samples * samples).sumOf { sample(at % to * samples + it % samples, at / to * samples + it / samples) } / (samples * samples) shl 24 }
}
