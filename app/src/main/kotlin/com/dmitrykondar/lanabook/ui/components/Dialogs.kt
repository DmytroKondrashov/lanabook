package com.dmitrykondar.lanabook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.TagRepository
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.theme.colors
import com.dmitrykondar.lanabook.ui.theme.label
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Pick a folder from the tree, or none. Folders in [excluded] (e.g. a folder's own subfolders) are hidden. */
@Composable
fun FolderPickerDialog(
  tree: FolderTree,
  selectedId: Long?,
  title: String,
  onPick: (Long?) -> Unit,
  onDismiss: () -> Unit,
  noneLabel: String = "No folder",
  excluded: Set<Long> = emptySet(),
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      LazyColumn(Modifier.heightIn(max = 420.dp)) {
        item { PickerRow(noneLabel, selected = selectedId == null, depth = 0, yarn = null) { onPick(null) } }
        items(tree.flatten().filter { it.folder.id !in excluded }, key = { it.folder.id }) { node ->
          PickerRow(node.folder.name, selected = node.folder.id == selectedId, depth = node.depth, yarn = node.yarn) { onPick(node.folder.id) }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun PickerRow(name: String, selected: Boolean, depth: Int, yarn: Yarn?, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .clip(MaterialTheme.shapes.small)
      .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
      .clickable(role = Role.RadioButton, onClick = onClick)
      .semantics { this.selected = selected }
      .heightIn(min = 48.dp)
      .padding(start = (8 + depth * 20).dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    YarnTile(if (yarn == null) R.drawable.ic_inbox else R.drawable.ic_folder, yarn, size = 28.dp)
    Text(name, style = MaterialTheme.typography.bodyLarge)
  }
}

/** Choose tags for a task: tick existing ones or create a new one by typing. */
@Composable
fun TagPickerDialog(allTags: List<Tag>, selectedIds: Set<Long>, onToggle: (Tag, Boolean) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
  var query by rememberSaveable { mutableStateOf("") }
  val normalized = TagRepository.normalize(query)
  val shown = allTags.filter { normalized.isEmpty() || it.name.contains(normalized) }
  val canCreate = normalized.isNotEmpty() && allTags.none { it.name == normalized }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Tags") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Find or create a tag") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { if (canCreate) { onCreate(normalized); query = "" } }),
          modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.heightIn(max = 320.dp)) {
          if (canCreate) {
            item {
              TextButton(onClick = { onCreate(normalized); query = "" }) { Text("Create #$normalized") }
            }
          }
          items(shown, key = { it.id }) { tag ->
            val checked = tag.id in selectedIds
            Row(
              Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { onToggle(tag, !checked) }.heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(checked = checked, onCheckedChange = { onToggle(tag, it) })
              TagChip(tag)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanaDatePickerDialog(initial: LocalDate?, onPick: (LocalDate?) -> Unit, onDismiss: () -> Unit) {
  val state = rememberDatePickerState(initialSelectedDateMillis = (initial ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(onClick = { onPick(state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }) }) { Text("Set") }
    },
    dismissButton = {
      Row {
        if (initial != null) TextButton(onClick = { onPick(null) }) { Text("No day") }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  ) {
    DatePicker(state = state)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanaTimePickerDialog(initial: LocalTime?, onPick: (LocalTime?) -> Unit, onDismiss: () -> Unit) {
  val start = initial ?: LocalTime.of(9, 0)
  val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
  AlertDialog(
    onDismissRequest = onDismiss,
    text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) } },
    confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("Set") } },
    dismissButton = {
      Row {
        if (initial != null) TextButton(onClick = { onPick(null) }) { Text("Anytime") }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun TextInputDialog(title: String, initial: String, confirmLabel: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, placeholder: String = "") {
  var text by rememberSaveable { mutableStateOf(initial) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirmLabel) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/** Name plus colour, for creating or editing a folder. */
@Composable
fun FolderEditDialog(title: String, initialName: String, initialYarn: Yarn?, confirmLabel: String, onConfirm: (String, Yarn?) -> Unit, onDismiss: () -> Unit) {
  var name by rememberSaveable { mutableStateOf(initialName) }
  var yarn by remember { mutableStateOf(initialYarn) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Colour", style = MaterialTheme.typography.labelLarge)
        YarnPicker(yarn, onPick = { yarn = it })
      }
    },
    confirmButton = { TextButton(onClick = { onConfirm(name, yarn) }, enabled = name.isNotBlank()) { Text(confirmLabel) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/** The six yarn swatches plus "inherit". */
@Composable
fun YarnPicker(selected: Yarn?, onPick: (Yarn?) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Swatch(null, selected == null, onPick)
    Yarn.entries.forEach { Swatch(it, selected == it, onPick) }
  }
}

@Composable
private fun Swatch(yarn: Yarn?, selected: Boolean, onPick: (Yarn?) -> Unit) {
  val fill = yarn?.colors()?.fill ?: MaterialTheme.colorScheme.surface
  val ink = yarn?.colors()?.ink ?: MaterialTheme.colorScheme.outline
  Box(
    Modifier.size(32.dp)
      .clip(CircleShape)
      .background(fill)
      .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else ink, CircleShape)
      .clickable(role = Role.RadioButton) { onPick(yarn) }
      .semantics {
        contentDescription = yarn?.label ?: "Same as parent"
        this.selected = selected
      }
  )
}

/** Asked once when a task with open subtasks is checked. */
@Composable
fun CompletionDialog(task: TaskSummary, onCheckRest: () -> Unit, onLeave: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Finish “${task.title}”?") },
    text = { Text("${task.openSubtasks} of its ${task.subtaskTotal} subtasks ${if (task.openSubtasks == 1) "is" else "are"} still open.") },
    confirmButton = { TextButton(onClick = onCheckRest) { Text("Check the rest") } },
    dismissButton = { TextButton(onClick = onLeave) { Text("Leave them") } },
  )
}

@Composable
fun FolderDeleteDialog(name: String, onMoveUp: () -> Unit, onDeleteAll: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Delete “$name”?") },
    text = { Text("Keep what’s inside by moving it up a level, or delete the folder with everything in it.") },
    confirmButton = { TextButton(onClick = onMoveUp) { Text("Keep contents") } },
    dismissButton = {
      TextButton(onClick = onDeleteAll) { Text("Delete everything", color = MaterialTheme.colorScheme.error) }
    },
  )
}
