package dev.eduarddragu.anotherlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateSizeAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.data.HomeTile
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.domain.COLUMNS
import dev.eduarddragu.anotherlauncher.domain.Item
import dev.eduarddragu.anotherlauncher.domain.cells
import dev.eduarddragu.anotherlauncher.domain.fits
import dev.eduarddragu.anotherlauncher.domain.moved
import dev.eduarddragu.anotherlauncher.domain.resized
import dev.eduarddragu.anotherlauncher.domain.ungrouped
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** How far to pull for a column more or less: a tile at the edge of the screen hasn't a whole column to go. */
private val Pull = 48.dp

/** Where each tile goes. */
private fun slots(order: List<Item>, width: Float, height: Float, gap: Float): List<Rect> {
  val cells = order.cells()
  val wide = (width - gap * (COLUMNS - 1)) / COLUMNS
  val rows = cells.last().row + 1
  val tall = (height - gap * (rows - 1)) / rows
  return order.zip(cells) { item, at -> Rect(Offset(at.column * (wide + gap), at.row * (tall + gap)), Size(wide * item.span + gap * (item.span - 1), tall)) }
}

/** The apps and groups on Home. Hold a tile for its menu, or keep going and drag it: the others make room, and it stays where it's let go. After "Resize" the same drag, sideways, sets its width. */
@Composable
fun HomeTiles(model: LauncherModel, tiles: List<HomeTile>, modifier: Modifier) =
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val density = LocalDensity.current
    val gap = with(density) { Gap.toPx() }
    fun slots(order: List<Item>) = slots(order, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), gap)
    val saved = tiles.map { it.item }
    var order by remember(tiles) { mutableStateOf(saved) }
    val slots = slots(order)
    var resizing by remember(model.homePressed) { mutableStateOf<Item?>(null) }
    BackHandler(resizing != null) { resizing = null }
    val scope = rememberCoroutineScope()
    tiles.forEach { tile ->
      val self = tile.item.copy(span = 1)
      key(self) {
        val place = order.indexOfFirst { it.copy(span = 1) == self }
        val slot = slots[place]
        val spot = remember { Animatable(slot.topLeft, Offset.VectorConverter) }
        // Its size when it was picked up, kept until it's let go: a place in a shorter row is wider.
        var held by remember { mutableStateOf<Size?>(null) }
        val menuOpen = remember { mutableStateOf(false) }
        LaunchedEffect(slot.topLeft, held) { if (held == null) spot.animateTo(slot.topLeft) }
        val size by animateSizeAsState(held ?: slot.size, label = "size")
        val drag = Modifier.pointerInput(tiles, constraints) {
          var pulled = Offset.Zero
          detectDragGesturesAfterLongPress(
            onDragStart = { pulled = Offset.Zero },
            onDragEnd = {
              if (held != null) model.arrange(order)
              held = null
            },
            onDragCancel = {
              order = saved
              held = null
            },
          ) { _, by ->
            pulled += by
            // A finger that only trembles still wants the menu.
            if (held == null && pulled.getDistance() > viewConfiguration.touchSlop) {
              held = slots(order)[order.indexOf(tile.item)].size
              menuOpen.value = false
            }
            scope.launch {
              val grip = held ?: return@launch
              spot.snapTo(spot.value + by)
              val middle = spot.value + grip.center
              // The nearest place, among the orders with no row too many. It depends only on where the finger is, or a narrow tile over a wide one would swap back and forth.
              order = order.indices.map { order.moved(tile.item, it) }.filter { it.fits() }.minBy { (slots(it)[it.indexOf(tile.item)].center - middle).getDistance() }
            }
          }
        }
        val stretch = Modifier.pointerInput(tiles) {
          var pulled = 0f
          detectHorizontalDragGestures(
            onDragStart = { pulled = 0f },
            onDragEnd = {
              model.arrange(order)
              resizing = null
            },
            onDragCancel = { order = saved },
          ) { change, by ->
            change.consume()
            pulled += by
            // Always from how it was, so pulling back undoes it.
            val span = (tile.item.span + (pulled / Pull.toPx()).roundToInt()).coerceIn(1, COLUMNS)
            saved.resized(tile.item, span).takeIf { it.fits() }?.let { order = it }
          }
        }
        // Dragging is no use without seeing: TalkBack gets the same as actions. From what's saved: while one is pulled, the order has it at another width.
        val steps = buildList {
          val at = saved.indexOf(tile.item)
          if (at > 0) add("Move left" to saved.moved(tile.item, at - 1))
          if (at < saved.lastIndex) add("Move right" to saved.moved(tile.item, at + 1))
          if (tile.item.span < COLUMNS) add("Wider" to saved.resized(tile.item, tile.item.span + 1))
          if (tile.item.span > 1) add("Narrower" to saved.resized(tile.item, tile.item.span - 1))
        }.filter { it.second.fits() }.map { (label, to) ->
          CustomAccessibilityAction(label) {
            model.arrange(to)
            true
          }
        }
        HomeTileView(
          model,
          tile,
          order[place].span,
          canUngroup = saved.ungrouped(tile.item).fits(),
          menuOpen,
          held != null,
          onTap = { if (resizing != null) resizing = null else it() },
          onResize = { resizing = self },
          Modifier.zIndex(if (held != null) 1f else 0f).offset { spot.value.round() }.size(with(density) { size.toDpSize() }).semantics { customActions = steps },
          drag,
          stretch.takeIf { resizing == self },
        )
      }
    }
  }

@Composable
private fun HomeTileView(model: LauncherModel, tile: HomeTile, span: Int, canUngroup: Boolean, menuOpen: MutableState<Boolean>, held: Boolean, onTap: (() -> Unit) -> Unit, onResize: () -> Unit, modifier: Modifier, drag: Modifier, stretch: Modifier?) {
  val group = tile.item.name
  var choosing by remember(model.homePressed) { mutableStateOf(false) }
  var editing by remember(model.homePressed) { mutableStateOf(false) }
  val menu = buildList<Action> {
    add("Resize" to onResize)
    add((if (group == null) "Make a group" else "Edit group") to { editing = true })
    if (group != null) {
      if (canUngroup) add("Ungroup" to { model.ungroup(tile) })
    } else {
      add("Remove from Home" to { model.toggleHome(tile.apps.first()) })
      add("App info" to { model.showInfo(tile.apps.first()) })
    }
  }
  val colors = MaterialTheme.colorScheme
  // A column each: no need to ask which.
  val side = tile.apps.size in 2..span
  Tile({ onTap { if (tile.apps.size > 1) choosing = true else model.open(tile.apps.first()) } }, if (side) modifier.semantics { contentDescription = group.orEmpty() } else modifier, if (held) colors.surfaceContainerHighest else colors.surfaceVariant, menu = menu, menuOpen = menuOpen) {
    // The drag sits inside the press, the tile's own or an app's in it, or that one would take every move after the long press.
    if (side) {
      Row(Modifier.fillMaxSize()) {
        tile.apps.forEach { app ->
          Named(app.label, Modifier.weight(1f).combinedClickable(role = Role.Button, onLongClickLabel = "Options", onLongClick = { menuOpen.value = true }) { onTap { model.open(app) } }.then(drag)) {
            AppIcon(model, app, Modifier.size(36.dp))
          }
        }
      }
    } else {
      Named(group ?: tile.apps.first().label, drag) {
        when {
          group == null -> AppIcon(model, tile.apps.first(), Modifier.size(36.dp))
          "mail" in group.lowercase() -> Icon(painterResource(R.drawable.ic_mail), contentDescription = null, Modifier.size(36.dp).scale(1.25f))
          else -> Row(Modifier.height(36.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { tile.apps.take(2).forEach { AppIcon(model, it, Modifier.size(28.dp)) } }
        }
      }
    }
    if (stretch != null) {
      // On top of the apps, that come together or apart under the finger: a gesture on one of them would end with it.
      Box(Modifier.matchParentSize().then(stretch).border(1.5.dp, colors.primary, MaterialTheme.shapes.large))
      for (edge in listOf(Alignment.CenterStart, Alignment.CenterEnd)) Box(Modifier.align(edge).padding(horizontal = 6.dp).size(4.dp, 28.dp).background(colors.primary, CircleShape))
    }
  }
  if (choosing) GroupSheet(model, tile) { choosing = false }
  if (editing) GroupEditor(model, tile) { editing = false }
}

@Composable
private fun Named(name: String, modifier: Modifier, icon: @Composable () -> Unit) =
  Column(modifier.fillMaxSize().padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
    icon()
    Text(name, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
