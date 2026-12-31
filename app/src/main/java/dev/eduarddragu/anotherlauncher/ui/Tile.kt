package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.domain.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a long press offers: a label and what it does. */
typealias Action = Pair<String, () -> Unit>

/** Something to tap, with an optional menu on long press. */
@Composable
fun Pressable(onClick: () -> Unit, modifier: Modifier = Modifier, alignment: Alignment = Alignment.TopStart, menu: List<Action> = emptyList(), menuOpen: MutableState<Boolean> = remember { mutableStateOf(false) }, content: @Composable BoxScope.() -> Unit) {
  var open by menuOpen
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
fun Tile(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surfaceVariant,
  alignment: Alignment = Alignment.TopStart,
  menu: List<Action> = emptyList(),
  menuOpen: MutableState<Boolean> = remember { mutableStateOf(false) },
  content: @Composable BoxScope.() -> Unit,
) = Pressable(onClick, modifier.clip(MaterialTheme.shapes.large).background(color), alignment, menu, menuOpen, content)

/** What a sheet is for. Off, it already looks like the button it will be, only not lit yet. */
@Composable
fun MainButton(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Button(onClick, modifier.heightIn(min = 48.dp), enabled, CircleShape, ButtonDefaults.buttonColors(disabledContainerColor = colors.primaryContainer, disabledContentColor = colors.onSurfaceVariant), contentPadding = ButtonPadding) { Text(text, textAlign = TextAlign.Center) }
}

val ButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** The small mono capitals above a title. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
  Text(text.uppercase(), modifier, color, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** Always in one colour: a home screen of bright icons is an invitation. */
@Composable
fun AppIcon(model: LauncherModel, app: App, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface) {
  val icon by produceState(model.drawnIcon(app), app.id, model.iconsRead) { value = withContext(Dispatchers.IO) { model.icon(app) } }
  Box(modifier) {
    icon?.let { Image(it, contentDescription = null, Modifier.matchParentSize(), colorFilter = ColorFilter.tint(tint)) }
  }
}
