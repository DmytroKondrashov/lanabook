package com.dmitrykondar.lanabook.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.domain.CaptureParser
import com.dmitrykondar.lanabook.domain.ParsedCapture
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.CaptureMode
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.whenLabel
import com.dmitrykondar.lanabook.ui.components.FolderPickerDialog
import com.dmitrykondar.lanabook.ui.components.Pill
import com.dmitrykondar.lanabook.ui.components.TagChip
import com.dmitrykondar.lanabook.ui.components.YarnBall
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.colors
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureSheet(mode: CaptureMode, folderId: Long?, onDismiss: () -> Unit, viewModel: CaptureViewModel = hiltViewModel()) {
  val actions = LocalAppActions.current
  val scope = rememberCoroutineScope()
  // Full height only: a half-open sheet would hide the parsed chips behind the keyboard.
  val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
  val tree by viewModel.tree.collectAsStateWithLifecycle()
  var currentMode by rememberSaveable { mutableStateOf(mode) }
  val input = rememberTextFieldState()
  val text = input.text.toString()
  var folderChoice by rememberSaveable { mutableStateOf(folderId) }
  var pickingFolder by remember { mutableStateOf(false) }
  val parsed = remember(text) { viewModel.parse(text) }
  val focus = remember { FocusRequester() }
  val highlight = rememberCaptureHighlight(currentMode, viewModel.today)

  fun submit() {
    scope.launch {
      val saved = viewModel.save(currentMode, text, folderChoice) ?: return@launch
      sheet.hide()
      onDismiss()
      actions.showMessage(saved.message, "Open") {
        actions.navigate(
          when (saved) {
            is Captured.TaskSaved -> TaskKey(saved.id)
            is Captured.NoteSaved -> NoteKey(saved.id)
          }
        )
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    Column(
      Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding().imePadding(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
      SingleChoiceSegmentedButtonRow(Modifier.weight(1f, fill = false)) {
        CaptureMode.entries.forEachIndexed { i, m ->
          SegmentedButton(
            selected = currentMode == m,
            onClick = { currentMode = m },
            shape = SegmentedButtonDefaults.itemShape(i, CaptureMode.entries.size),
          ) {
            Text(if (m == CaptureMode.TASK) "Task" else "Note")
          }
        }
      }
      Box(Modifier.weight(1f))
      YarnBall(size = 34.dp)
      }
      BasicTextField(
        state = input,
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        // One line of thought per capture: Enter saves instead of starting a new line.
        inputTransformation = NoNewLines,
        outputTransformation = highlight,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        onKeyboardAction = { submit() },
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 40.dp).focusRequester(focus).onPreviewKeyEvent { e ->
            if (e.key == Key.Enter || e.key == Key.NumPadEnter) {
              if (e.type == KeyEventType.KeyUp) submit()
              true
            } else false
          },
        decorator = { inner ->
          if (text.isEmpty()) {
            Text(
              if (currentMode == CaptureMode.TASK) "Call grandma tomorrow 3pm #family" else "A new note",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
          }
          inner()
        },
      )
      Text(
        if (currentMode == CaptureMode.TASK) "Type naturally — days, times, #tags and /folders are picked up as you go."
        else "Type /Folder to file it straight away.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (currentMode == CaptureMode.TASK) {
          whenLabel(parsed.date, parsed.time, viewModel.today)?.let { Pill(it, icon = R.drawable.ic_calendar) }
          parsed.tags.forEach { TagChip(Tag(0, it, null)) }
        }
        val typedFolder = parsed.folderPath
        when {
          typedFolder != null -> {
            val exists = tree.findByPath(typedFolder) != null
            val sage = Yarn.SAGE.colors()
            Pill(if (exists) typedFolder.replace("/", " / ") else "New folder: $typedFolder", icon = R.drawable.ic_folder, container = sage.fill, content = sage.ink)
          }
          folderChoice != null && tree[folderChoice!!] != null -> {
            val node = tree.node(tree[folderChoice!!]!!)
            val c = node.yarn.colors()
            Pill(node.path, icon = R.drawable.ic_folder, container = c.fill, content = c.ink, onClick = { pickingFolder = true })
          }
          else -> Pill("Folder", icon = R.drawable.ic_folder, dashed = true, onClick = { pickingFolder = true })
        }
      }

      Row(Modifier.fillMaxWidth()) {
        Button(onClick = ::submit, enabled = text.isNotBlank(), modifier = Modifier.weight(1f).heightIn(min = 54.dp), shape = CircleShape) {
          Text(
            when {
              currentMode == CaptureMode.NOTE -> "Save note"
              parsed.date != null -> "Add to ${whenLabel(parsed.date, null, viewModel.today)}"
              else -> "Add to Inbox"
            },
            style = MaterialTheme.typography.titleSmall,
          )
        }
      }
    }
  }

  if (pickingFolder) {
    FolderPickerDialog(tree, folderChoice, "File in", onPick = { folderChoice = it; pickingFolder = false }, onDismiss = { pickingFolder = false })
  }
  LaunchedEffect(Unit) { focus.requestFocus() }
}

/** Capture is one line of thought: newlines (e.g. pasted) become spaces. */
private val NoNewLines = InputTransformation {
  val text = asCharSequence().toString()
  if ('\n' in text) replace(0, length, text.replace('\n', ' '))
}

/**
 * Tints the words the parser understood, without changing the text. It parses the field's own
 * text, so the same instance works for every keystroke (a new instance would restart typing).
 */
@Composable
private fun rememberCaptureHighlight(mode: CaptureMode, today: LocalDate): OutputTransformation {
  val date = MaterialTheme.colorScheme.primary
  val tag = Yarn.BLUSH.colors().ink
  val folder = Yarn.SAGE.colors().ink
  return remember(mode, today, date, tag, folder) {
    OutputTransformation {
    CaptureParser.parse(asCharSequence().toString(), today).spans.forEach { span ->
      if (span.end > length) return@forEach
      if (mode == CaptureMode.NOTE && span.kind != ParsedCapture.Kind.FOLDER) return@forEach
      val color =
        when (span.kind) {
          ParsedCapture.Kind.DATE, ParsedCapture.Kind.TIME -> date
          ParsedCapture.Kind.TAG -> tag
          ParsedCapture.Kind.FOLDER -> folder
        }
      addStyle(SpanStyle(color = color), span.start, span.end)
    }
    }
  }
}
