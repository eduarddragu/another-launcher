package dev.eduarddragu.anotherlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.eduarddragu.anotherlauncher.data.LauncherModel

/** One line and Enter: when and where can wait, and the reminder app keeps it under "To sort". Or straight on to its editor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickReminder(model: LauncherModel, onClose: () -> Unit) {
  val focus = remember { FocusRequester() }
  val colors = MaterialTheme.colorScheme
  fun save() {
    model.saveDraft()
    onClose()
  }
  ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
    Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().imePadding().padding(bottom = 20.dp), Arrangement.spacedBy(12.dp)) {
      OutlinedTextField(
        model.draft,
        { model.draft = it },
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
          model.finishDraft()
          onClose()
        }, Modifier.weight(1f).heightIn(min = 48.dp), shape = CircleShape, colors = ButtonDefaults.filledTonalButtonColors(colors.surfaceVariant, colors.onSurface), contentPadding = ButtonPadding) { Text("Set time or place", textAlign = TextAlign.Center) }
        MainButton("Sort it later", model.draft.isNotBlank(), Modifier.weight(1f), ::save)
      }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
  }
}
