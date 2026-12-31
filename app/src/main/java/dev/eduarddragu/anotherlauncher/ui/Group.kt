package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.data.HomeTile
import dev.eduarddragu.anotherlauncher.data.LauncherModel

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

/** A group's name and its apps. Starting from a single app makes a new group in its place. */
@Composable
fun GroupEditor(model: LauncherModel, tile: HomeTile, onClose: () -> Unit) {
  var name by remember { mutableStateOf(tile.item.name.orEmpty()) }
  var picked by remember { mutableStateOf(tile.item.ids) }
  // The ones already in come first, and stay put while you tick others.
  val apps = remember { model.apps.filter { it.pkg !in model.hidden || it.id in picked }.sortedBy { it.id !in picked } }
  AlertDialog(
    onClose,
    confirmButton = {
      TextButton({
        model.group(tile, name, picked)
        onClose()
      }, enabled = name.isNotBlank() && picked.isNotEmpty()) { Text("Save") }
    },
    dismissButton = { TextButton(onClose) { Text("Cancel") } },
    title = { Text(if (tile.item.name == null) "New group" else "Edit group", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name, like Email") }, singleLine = true, shape = MaterialTheme.shapes.medium)
        LazyColumn(Modifier.weight(1f, fill = false)) {
          items(apps, key = { it.id }) { app ->
            Row(
              Modifier.fillMaxWidth().toggleable(app.id in picked, role = Role.Checkbox) { picked = if (it) picked + app.id else picked - app.id }.heightIn(min = 48.dp),
              Arrangement.spacedBy(12.dp),
              Alignment.CenterVertically,
            ) {
              Checkbox(app.id in picked, onCheckedChange = null)
              Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    },
  )
}
