package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import dev.eduarddragu.anotherlauncher.data.Icon
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.domain.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a long press offers: a label and what it does. */
typealias Action = Pair<String, () -> Unit>

/** Something to tap, with an optional menu on long press. */
@Composable
fun Pressable(onClick: () -> Unit, modifier: Modifier = Modifier, alignment: Alignment = Alignment.TopStart, menu: List<Action> = emptyList(), content: @Composable BoxScope.() -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box(modifier.combinedClickable(role = Role.Button, onLongClickLabel = "Options".takeIf { menu.isNotEmpty() }, onLongClick = { open = true }.takeIf { menu.isNotEmpty() }, onClick = onClick), alignment) {
    content()
    DropdownMenu(open, { open = false }) {
      menu.forEach { (label, action) ->
        DropdownMenuItem({ Text(label, style = MaterialTheme.typography.bodyLarge) }, {
          open = false
          action()
        })
      }
    }
  }
}

@Composable
fun Tile(onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceVariant, alignment: Alignment = Alignment.TopStart, menu: List<Action> = emptyList(), content: @Composable BoxScope.() -> Unit) =
  Pressable(onClick, modifier.clip(MaterialTheme.shapes.large).background(color), alignment, menu, content)

/** The small mono capitals above a title. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
  Text(text.uppercase(), modifier, color, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** Always in one colour: a home screen of bright icons is an invitation. */
@Composable
fun AppIcon(model: LauncherModel, app: App, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface) {
  // Keyed on the list too: it changes when an app is updated, and its icon may have changed with it.
  val icon by produceState<Icon?>(null, app.id, model.apps) { value = withContext(Dispatchers.IO) { model.icon(app) } }
  Box(modifier) {
    icon?.let {
      val filter = if (it.tintable) ColorFilter.tint(tint) else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
      Image(it.image, contentDescription = null, Modifier.matchParentSize(), colorFilter = filter)
    }
  }
}
