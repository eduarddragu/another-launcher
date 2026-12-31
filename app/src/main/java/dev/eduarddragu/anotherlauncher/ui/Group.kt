package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.data.HomeTile
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.COLUMNS
import dev.eduarddragu.anotherlauncher.domain.search

/** Which app of the group: "Email", then Gmail or Proton. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSheet(model: LauncherModel, tile: HomeTile, onClose: () -> Unit) {
  ModalBottomSheet(onClose, containerColor = MaterialTheme.colorScheme.background) {
    Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
      Text(tile.item.name.orEmpty(), Modifier.padding(start = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleLarge)
      tile.apps.forEach { app ->
        Tile({
          onClose()
          model.open(app)
        }, Modifier.fillMaxWidth(), alignment = Alignment.CenterStart) { AppLine(model, app, Modifier.heightIn(min = 72.dp)) }
      }
    }
  }
}

/** A group's name and its apps: the ones already on Home to tap, any other by its name. Starting from a single app makes a new group in its place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditor(model: LauncherModel, tile: HomeTile, onClose: () -> Unit) {
  var name by remember { mutableStateOf(tile.item.name.orEmpty()) }
  var picked by remember { mutableStateOf(tile.item.ids) }
  var query by remember { mutableStateOf("") }
  // Its own first. They all stay put while you pick.
  val near = remember { (tile.apps + model.homeTiles().filter { it.item.name == null }.flatMap { it.apps }).distinct() }
  val shown =
    if (query.isBlank()) near + model.apps.filter { it.id in picked && it !in near }
    else search(model.apps, query).filter { it.pkg !in model.hidden || it.id in picked }.take(2 * COLUMNS)
  fun pick(app: App) {
    picked = if (app.id in picked) picked - app.id else picked + app.id
    query = ""
  }
  ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
    Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp), Arrangement.spacedBy(16.dp)) {
      OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Group name") }, placeholder = { Text("Email, Music, Travel") }, singleLine = true, shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
      SearchField(query, { query = it }) { if (query.isNotBlank()) shown.firstOrNull()?.let(::pick) }
      Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Gap)) {
        if (shown.isEmpty()) Label("Nothing by that name", Modifier.padding(start = 20.dp))
        shown.chunked(COLUMNS).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            row.forEach { app -> Choice(model, app, app.id in picked, Modifier.weight(1f)) { pick(app) } }
            if (row.size < COLUMNS) Spacer(Modifier.weight((COLUMNS - row.size).toFloat()).padding(start = Gap * (COLUMNS - row.size - 1)))
          }
        }
      }
      MainButton("Save", name.isNotBlank() && picked.isNotEmpty(), Modifier.fillMaxWidth()) {
        model.group(tile, name, picked)
        onClose()
      }
    }
  }
}

/** An app as it looks on Home, lit when it's in the group. */
@Composable
private fun Choice(model: LauncherModel, app: App, on: Boolean, modifier: Modifier, onPick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = MaterialTheme.shapes.large
  Column(
    modifier.height(88.dp).clip(shape).background(if (on) colors.primaryContainer else colors.surfaceVariant).border(1.5.dp, if (on) colors.primary else Color.Transparent, shape)
      .toggleable(on, role = Role.Checkbox) { onPick() }.padding(horizontal = 4.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
  ) {
    AppIcon(model, app, Modifier.size(32.dp))
    Text(app.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
