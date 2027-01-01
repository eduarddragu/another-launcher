package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.search
import dev.eduarddragu.anotherlauncher.domain.section
import dev.eduarddragu.anotherlauncher.domain.sum
import kotlin.math.exp
import kotlin.math.pow

/** Every app that isn't on Home, a card per letter. Search finds them all, and works out a sum. Those kept out of sight turn up when searched for, or from the button at the bottom. */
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
  val sum = remember(query) { sum(query) }
  val scroll = rememberLazyListState()
  LaunchedEffect(showAway) { if (showAway) scroll.animateScrollToItem(cards.lastIndex.coerceAtLeast(0)) }
  LaunchedEffect(query) { scroll.scrollToItem(0) }
  // Ready to type as soon as it opens; whoever goes through the list instead gets the whole of it.
  val search = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  LaunchedEffect(Unit) { search.requestFocus() }
  val dragged by scroll.interactionSource.collectIsDraggedAsState()
  LaunchedEffect(dragged) { if (dragged) keyboard?.hide() }

  Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 16.dp)) {
    SearchField(query, { query = it }, Modifier.padding(horizontal = 20.dp).focusRequester(search)) {
      if (query.isNotBlank()) cards.firstOrNull()?.second?.firstOrNull()?.let(model::open) ?: sum?.let(model::copy)
    }
    Box(Modifier.weight(1f).padding(top = 10.dp)) {
      LazyColumn(Modifier.fillMaxSize(), scroll, PaddingValues(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (sum != null) {
          item {
            Card("Result") {
              Pressable({ model.copy(sum) }, Modifier.fillMaxWidth(), Alignment.CenterStart) {
                Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                  Text(sum, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Label("Copy")
                }
              }
            }
          }
        }
        items(cards, key = { it.first }) { (title, apps) -> Card(title) { apps.forEach { AppRow(model, it) } } }
      }
      if (query.isBlank()) LetterRail(cards.map { it.first }.filter { it.length == 1 }, Modifier.align(Alignment.CenterEnd)) {
        keyboard?.hide()
        scroll.scrollToItem(it)
      }
    }
    val center = Modifier.align(Alignment.CenterHorizontally)
    if (query.isNotBlank() && cards.isEmpty() && sum == null) Label("Nothing by that name", center.padding(vertical = 16.dp))
    if (query.isBlank() && away.isNotEmpty()) {
      Pill(
        if (showAway) "Put them away again" else "Show ${away.size} ${if (away.size == 1) "app" else "apps"} kept out of sight",
        MaterialTheme.colorScheme.surfaceVariant,
        center.padding(vertical = 8.dp),
        MaterialTheme.colorScheme.onSurface,
      ) { showAway = !showAway }
    }
  }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Label(title, Modifier.padding(start = 20.dp), MaterialTheme.colorScheme.primary)
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 6.dp)) { content() }
  }
}

/** The letters down the right edge: slide along them and the list follows. Those near the finger swell and lean out from under it. */
@Composable
private fun LetterRail(letters: List<String>, modifier: Modifier, onLetter: suspend (Int) -> Unit) {
  val haptic = LocalHapticFeedback.current
  // Where the finger is, counted in letters from the top.
  var finger by remember(letters) { mutableStateOf<Float?>(null) }
  val picked = finger?.toInt()?.coerceIn(letters.indices)
  LaunchedEffect(picked) {
    if (picked == null) return@LaunchedEffect
    haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    onLetter(picked)
  }
  Column(
    // TalkBack scrolls the list itself.
    modifier.width(32.dp).clearAndSetSemantics {}.pointerInput(letters) {
      awaitEachGesture {
        fun follow(change: PointerInputChange) {
          finger = change.position.y / size.height * letters.size
          change.consume()
        }
        val down = awaitFirstDown()
        follow(down)
        drag(down.id, ::follow)
        finger = null
      }
    },
    horizontalAlignment = Alignment.End,
  ) {
    letters.forEachIndexed { i, letter ->
      val near by animateFloatAsState(finger?.let { exp(-(it - i - 0.5f).pow(2) / 4) } ?: 0f, label = "near")
      Box(Modifier.weight(1f, fill = false).size(20.dp, 28.dp), Alignment.Center) {
        Label(
          letter,
          Modifier.graphicsLayer {
            translationX = -48.dp.toPx() * near
            scaleX = 1 + 1.4f * near
            scaleY = scaleX
          },
          if (i == picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier, onGo: () -> Unit) {
  val card = MaterialTheme.colorScheme.surfaceVariant
  TextField(
    query,
    onQuery,
    modifier.fillMaxWidth(),
    textStyle = MaterialTheme.typography.titleMedium,
    placeholder = { Text("Search apps", style = MaterialTheme.typography.bodyLarge) },
    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, Modifier.padding(start = 17.dp, end = 21.dp).size(24.dp), MaterialTheme.colorScheme.primary) },
    trailingIcon = { if (query.isNotEmpty()) IconButton({ onQuery("") }) { Icon(painterResource(R.drawable.ic_close), "Clear", Modifier.size(20.dp)) } },
    singleLine = true,
    shape = MaterialTheme.shapes.large,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, autoCorrectEnabled = false, imeAction = ImeAction.Go),
    keyboardActions = KeyboardActions(onGo = { onGo() }),
    colors = TextFieldDefaults.colors(focusedContainerColor = card, unfocusedContainerColor = card, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
  )
}

@Composable
private fun AppRow(model: LauncherModel, app: App) {
  val hidden = app.pkg in model.hidden
  val menu = buildList<Action> {
    if (model.onHome(app)) add("Remove from Home" to { model.toggleHome(app) })
    else if (!hidden && model.hasRoom()) add("Add to Home" to { model.toggleHome(app) })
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
