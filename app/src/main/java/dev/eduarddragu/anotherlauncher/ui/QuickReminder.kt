package dev.eduarddragu.anotherlauncher.ui

import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.eduarddragu.anotherlauncher.data.LauncherModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One line and Enter: when and where can wait, and the reminder app keeps it under "To sort". Or straight on to its editor.
 *
 * Not Material's sheet, which stops at the bottom, is covered by the keyboard and climbs over it. This one rises once, with room
 * for the keyboard already under it, and however that one comes, sliding or all at once, it lands on the sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickReminder(model: LauncherModel, onClose: () -> Unit) {
  // Its own copy, with the cursor after what's already there: the draft is emptied once it's saved, and would vanish from a sheet still in sight.
  var field by remember { mutableStateOf(TextFieldValue(model.draft, TextRange(model.draft.length))) }
  var leaving by remember { mutableStateOf(false) }
  fun leave() {
    leaving = true
  }
  Dialog(::leave, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    LaunchedEffect(colors) {
      val window = (view.parent as DialogWindowProvider).window
      window.setDimAmount(0f)
      window.setWindowAnimations(0)
      window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
      WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = colors.background.luminance() > 0.5f
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val target = WindowInsets.imeAnimationTarget.getBottom(density)
    // As tall as last time until it's here, then what it really takes: none, if it's sent away or one is plugged in.
    var settled by remember { mutableStateOf(false) }
    val room by animateIntAsState(if (settled) target else maxOf(target, model.keyboardHeight), tween(200))
    val up = remember { Animatable(0f) }
    LaunchedEffect(target) { if (target > 0 && !leaving) model.keyboardHeight = target }
    LaunchedEffect(Unit) {
      focus.requestFocus()
      up.animateTo(1f, tween(320, easing = EaseScreen))
      delay(500)
      settled = true
    }
    LaunchedEffect(leaving) {
      if (!leaving) return@LaunchedEffect
      keyboard?.hide()
      up.animateTo(0f, tween(220))
      // Closed with the keyboard still on its way out, the window would leave it behind, back in sight for a moment.
      withTimeoutOrNull(300) { snapshotFlow { ime.getBottom(density) }.first { it == 0 } }
      onClose()
    }
    // On the way out the sheet goes down whole, whatever the keyboard does.
    val kept = remember { intArrayOf(0) }
    if (!leaving) kept[0] = room
    val bottom = kept[0]
    fun save() {
      if (leaving) return
      leave()
      model.saveDraft()
    }
    Box(
      Modifier.fillMaxSize().drawBehind { drawRect(colors.scrim, alpha = 0.32f * up.value) }.pointerInput(Unit) { detectTapGestures { leave() } }.semantics { dismiss { leave(); true } },
      Alignment.BottomCenter,
    ) {
      Column(
        Modifier.graphicsLayer { translationY = size.height * (1 - up.value) }.fillMaxWidth().background(colors.background, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
          .pointerInput(Unit) { detectTapGestures {} }.padding(bottom = with(density) { maxOf(bottom, WindowInsets.navigationBars.getBottom(this)).toDp() }).padding(20.dp),
        Arrangement.spacedBy(12.dp),
      ) {
        OutlinedTextField(
          field,
          {
            if (!leaving) {
              field = it
              model.draft = it.text
            }
          },
          Modifier.fillMaxWidth().focusRequester(focus),
          label = { Text("Quick reminder") },
          placeholder = { Text("Remember to…") },
          maxLines = 4,
          shape = MaterialTheme.shapes.medium,
          keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { save() }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          FilledTonalButton({
            if (!leaving) {
              model.finishDraft()
              onClose()
            }
          }, Modifier.weight(1f).heightIn(min = 48.dp), shape = CircleShape, colors = ButtonDefaults.filledTonalButtonColors(colors.surfaceVariant, colors.onSurface), contentPadding = ButtonPadding) { Text("Set time or place", textAlign = TextAlign.Center) }
          MainButton("Sort it later", field.text.isNotBlank(), Modifier.weight(1f), ::save)
        }
      }
    }
  }
}
