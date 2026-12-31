package com.dmitrykondar.lanabook.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.dayMonth
import com.dmitrykondar.lanabook.ui.common.weekdayName
import com.dmitrykondar.lanabook.ui.components.FolderPickerDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.Pill
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.colors
import java.time.LocalDate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(noteId: Long?, dayPage: LocalDate?) {
  val viewModel = hiltViewModel<NoteEditorViewModel, NoteEditorViewModel.Factory>(key = "note-$noteId-$dayPage", creationCallback = { it.create(noteId, dayPage) })
  val note by viewModel.note.collectAsStateWithLifecycle()
  val tree by viewModel.tree.collectAsStateWithLifecycle()
  val initial by viewModel.initial.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val scope = rememberCoroutineScope()
  var menu by remember { mutableStateOf(false) }
  var pickingFolder by remember { mutableStateOf(false) }
  var pickingTask by remember { mutableStateOf(false) }
  val attachedTasks by viewModel.attachedTasks.collectAsStateWithLifecycle()

  val seed = initial
  if (seed == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val title = rememberTextFieldState(seed.first)
  val body = rememberTextFieldState(seed.second)
  LaunchedEffect(title, body) { snapshotFlow { title.text.toString() to body.text.toString() }.drop(1).collect { (t, b) -> viewModel.edit(t, b) } }
  val isDayPage = dayPage != null

  Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = actions::back) {
        LanaIcon(R.drawable.ic_back, null, size = 24.dp)
        Text("Back", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      }
      Box(Modifier.weight(1f))
      if (!isDayPage) {
        val pinned = note?.pinned == true
        IconToggleButton(checked = pinned, onCheckedChange = viewModel::setPinned) {
          LanaIcon(R.drawable.ic_pin, if (pinned) "Unpin" else "Pin", tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
          IconButton(onClick = { menu = true }) { LanaIcon(R.drawable.ic_more, "More options") }
          DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
              text = { Text("Delete note") },
              leadingIcon = { LanaIcon(R.drawable.ic_trash, null, size = 20.dp) },
              onClick = {
                menu = false
                scope.launch {
                  val undo = viewModel.delete()
                  actions.back()
                  if (undo != null) actions.showUndo("Note deleted", onUndo = undo, onCommit = {})
                }
              },
            )
          }
        }
      }
    }

    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (isDayPage) {
        SectionLabel("Day page", modifier = Modifier.padding(top = 4.dp))
        Text("${dayPage.weekdayName()}, ${dayPage.dayMonth()}", style = MaterialTheme.typography.headlineMedium)
      } else {
        val folderId = note?.folderId
        val node = folderId?.let { tree[it] }?.let { tree.node(it) }
        val c = node?.yarn?.colors()
        Pill(
          node?.path ?: "No folder",
          icon = R.drawable.ic_folder,
          container = c?.fill ?: MaterialTheme.colorScheme.surfaceVariant,
          content = c?.ink ?: MaterialTheme.colorScheme.onSurfaceVariant,
          dashed = node == null,
          onClick = { pickingFolder = true },
          modifier = Modifier.padding(top = 4.dp),
        )
        // The tasks this note is attached to; tap one to open it.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          attachedTasks.forEach { t ->
            Pill(t.title, icon = R.drawable.ic_check, container = t.yarn.colors().fill, content = t.yarn.colors().ink, onClick = { actions.navigate(TaskKey(t.id)) })
          }
          Pill(if (attachedTasks.isEmpty()) "Attach to a task" else "Attach", icon = R.drawable.ic_plus, dashed = true, onClick = { pickingTask = true })
        }
        BasicTextField(
          state = title,
          textStyle = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
          modifier = Modifier.fillMaxWidth(),
          decorator = { inner ->
            if (title.text.isEmpty()) Text("Title", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            inner()
          },
        )
      }
      BasicTextField(
        state = body,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp).padding(bottom = 24.dp),
        decorator = { inner ->
          if (body.text.isEmpty()) {
            Text(
              if (isDayPage) "How’s the day going? Plans, thoughts, anything." else "Write something…",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          inner()
        },
      )
    }
  }

  if (pickingTask) {
    val attachable by viewModel.attachableTasks.collectAsStateWithLifecycle()
    TaskAttachDialog(attachable, attachedTasks, onAttach = viewModel::attachTo, onDetach = viewModel::detachFrom, onDismiss = { pickingTask = false })
  }
  if (pickingFolder) {
    FolderPickerDialog(tree, note?.folderId, "Move to folder", onPick = { viewModel.moveToFolder(it); pickingFolder = false }, onDismiss = { pickingFolder = false })
  }
}

/** Attach this note to tasks, or detach it. Stays open so several can be changed. */
@Composable
private fun TaskAttachDialog(
  attachable: List<TaskSummary>,
  attached: List<TaskSummary>,
  onAttach: (Long) -> Unit,
  onDetach: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by rememberSaveable { mutableStateOf("") }
  val q = query.trim()
  val shown = attachable.filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) }.sortedBy { it.isDone }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Attached to") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attached.forEach { t ->
          Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { onDetach(t.id) }) { Text("Detach") }
          }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Find a task") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
          items(shown, key = { it.id }) { t ->
            Column(Modifier.fillMaxWidth().clickable { onAttach(t.id) }.heightIn(min = 52.dp).padding(vertical = 8.dp)) {
              Text(t.title, style = MaterialTheme.typography.bodyLarge)
              val meta = listOfNotNull(t.parentTitle?.let { "in $it" }, t.folderPath).joinToString(" · ")
              if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}
