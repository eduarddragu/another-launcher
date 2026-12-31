package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.data.MAX_HOME
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.search
import dev.eduarddragu.anotherlauncher.domain.section

/** Every app that isn't on Home, a card per letter. Search finds them all. Those kept out of sight turn up when searched for, or from the line at the bottom. */
@Composable
fun AppList(model: LauncherModel) {
  var query by remember { mutableStateOf("") }
  var showAway by remember { mutableStateOf(false) }
  val (away, listed) = remember(model.apps, model.hidden) { model.apps.partition { it.pkg in model.hidden } }
  val onHome = remember(model.apps, model.home) { model.idsOnHome() }
  val cards = remember(query, model.apps, listed, onHome, showAway) {
    if (query.isNotBlank()) listOf("Found" to search(model.apps, query)).filter { it.second.isNotEmpty() }
    else listed.filter { it.id !in onHome }.groupBy(::section).toList() + listOf("Out of sight" to away).filter { showAway && away.isNotEmpty() }
  }
  val scroll = rememberLazyListState()
  LaunchedEffect(showAway) { if (showAway) scroll.animateScrollToItem(cards.lastIndex.coerceAtLeast(0)) }
  LaunchedEffect(query) { scroll.scrollToItem(0) }

  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp).padding(top = 16.dp)) {
    SearchField(query, { query = it }) { if (query.isNotBlank()) cards.firstOrNull()?.second?.firstOrNull()?.let(model::open) }
    LazyColumn(Modifier.weight(1f).padding(top = 10.dp), scroll, PaddingValues(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
      items(cards, key = { it.first }) { (title, apps) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Label(title, Modifier.padding(start = 20.dp), MaterialTheme.colorScheme.primary)
          Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 6.dp)) {
            apps.forEach { AppRow(model, it) }
          }
        }
      }
    }
    val center = Modifier.align(Alignment.CenterHorizontally)
    if (query.isNotBlank() && cards.isEmpty()) Label("Nothing by that name", center.padding(vertical = 16.dp))
    if (query.isBlank() && away.isNotEmpty()) {
      Label(
        if (showAway) "Put them away again" else "${away.size} ${if (away.size == 1) "app" else "apps"} kept out of sight",
        center.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { showAway = !showAway }.heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 16.dp),
      )
    }
  }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onGo: () -> Unit) {
  val card = MaterialTheme.colorScheme.surfaceVariant
  TextField(
    query,
    onQuery,
    Modifier.fillMaxWidth(),
    textStyle = MaterialTheme.typography.titleMedium,
    placeholder = { Text("Search apps", style = MaterialTheme.typography.bodyLarge) },
    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, Modifier.padding(start = 8.dp).size(24.dp), MaterialTheme.colorScheme.primary) },
    trailingIcon = { if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(painterResource(R.drawable.ic_close), "Clear", Modifier.size(20.dp)) } },
    singleLine = true,
    shape = MaterialTheme.shapes.large,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
    keyboardActions = KeyboardActions(onGo = { onGo() }),
    colors = TextFieldDefaults.colors(focusedContainerColor = card, unfocusedContainerColor = card, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
  )
}

@Composable
private fun AppRow(model: LauncherModel, app: App) {
  val hidden = app.pkg in model.hidden
  val menu = buildList<Action> {
    if (model.onHome(app)) add("Remove from Home" to { model.toggleHome(app) })
    else if (!hidden && model.homeTiles().size < MAX_HOME) add("Add to Home" to { model.toggleHome(app) })
    add((if (hidden) "Show in the list" else "Keep out of sight") to { model.toggleHidden(app) })
    add("App info" to { model.showInfo(app) })
  }
  Pressable({ model.open(app) }, Modifier.fillMaxWidth(), Alignment.CenterStart, menu) { AppLine(model, app, Modifier.heightIn(min = 56.dp)) }
}

/** An app's icon and name on one line, wherever apps are listed. */
@Composable
fun AppLine(model: LauncherModel, app: App, modifier: Modifier = Modifier) {
  Row(modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
    AppIcon(model, app, Modifier.size(30.dp))
    Text(app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
