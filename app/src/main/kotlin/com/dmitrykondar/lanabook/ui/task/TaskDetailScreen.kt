package com.dmitrykondar.lanabook.ui.task

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.Comment
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.displayTitle
import com.dmitrykondar.lanabook.ui.common.preview
import com.dmitrykondar.lanabook.ui.common.label
import com.dmitrykondar.lanabook.ui.common.relativeLabel
import com.dmitrykondar.lanabook.ui.components.FolderPickerDialog
import com.dmitrykondar.lanabook.ui.components.Knot
import com.dmitrykondar.lanabook.ui.components.LanaDatePickerDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.LanaTimePickerDialog
import com.dmitrykondar.lanabook.ui.components.Pill
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.TagChip
import com.dmitrykondar.lanabook.ui.components.TagPickerDialog
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.BoardKey
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.colors
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private enum class Picker {
  NONE,
  DATE,
  TIME,
  FOLDER,
  TAGS,
  BOARD,
  NOTE,
}

@Composable
fun TaskDetailScreen(taskId: Long) {
  val viewModel = hiltViewModel<TaskDetailViewModel, TaskDetailViewModel.Factory>(creationCallback = { it.create(taskId) })
  val state by viewModel.state.collectAsStateWithLifecycle()
  val tree by viewModel.tree.collectAsStateWithLifecycle()
  val allTags by viewModel.allTags.collectAsStateWithLifecycle()
  val boards by viewModel.boards.collectAsStateWithLifecycle()
  val notes by viewModel.notes.collectAsStateWithLifecycle()
  val attachable by viewModel.attachableNotes.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val scope = rememberCoroutineScope()
  var picker by remember { mutableStateOf(Picker.NONE) }
  var menu by remember { mutableStateOf(false) }
  CompletionPrompts(viewModel.completion, actions)
  DisposableEffect(Unit) { onDispose { viewModel.flush() } }

  val s = state
  if (s == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val task = s.task
  val summary = s.summary
  val yarn = summary?.yarn ?: Yarn.SKY
  val isSubtask = task.parentId != null

  Column(Modifier.fillMaxSize().statusBarsPadding()) {
    // Top bar
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = actions::back) {
        LanaIcon(R.drawable.ic_back, null, size = 24.dp)
        Text(if (isSubtask) "Task" else "Back", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      }
      Box(Modifier.weight(1f))
      Box {
        IconButton(onClick = { menu = true }) { LanaIcon(R.drawable.ic_more, "More options") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
          DropdownMenuItem(
            text = { Text("Delete ${if (isSubtask) "subtask" else "task"}") },
            leadingIcon = { LanaIcon(R.drawable.ic_trash, null, size = 20.dp) },
            onClick = {
              menu = false
              scope.launch {
                viewModel.delete()
                actions.back()
                actions.showUndo("“${task.title}” deleted", onUndo = { viewModel.restore() }, onCommit = { viewModel.purge() })
              }
            },
          )
        }
      }
    }

    LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
      // Stable keys keep focus in the add-subtask field while the list above it grows.
      // Where it lives
      item(key = "where") {
        FlowRow(Modifier.padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (isSubtask) {
            Pill("in ${s.parent?.title ?: "task"}", icon = R.drawable.ic_subtasks, onClick = { s.parent?.let { actions.navigate(TaskKey(it.id)) } })
          } else {
            val c = yarn.colors()
            Pill(
              summary?.folderPath ?: "No folder",
              icon = R.drawable.ic_folder,
              container = c.fill,
              content = c.ink,
              dashed = summary?.folderPath == null,
              onClick = { picker = Picker.FOLDER },
            )
            // Subtasks travel with their parent, so only top-level tasks get a board.
            Pill(
              summary?.boardName?.let { "$it · ${summary.columnName}" } ?: "Add to board",
              icon = R.drawable.ic_board,
              dashed = summary?.boardName == null,
              onClick = { picker = Picker.BOARD },
            )
          }
        }
      }
      // Title with its knot
      item(key = "title") {
        val title = rememberSaveable(task.id, saver = TextFieldState.Saver) { TextFieldState(task.title) }
        LaunchedEffect(title) { snapshotFlow { title.text.toString() }.drop(1).collect(viewModel::editTitle) }
        Row(verticalAlignment = Alignment.Top) {
          Knot(task.isDone, yarn, task.title, onToggle = { summary?.let(viewModel.completion::toggle) }, modifier = Modifier.padding(top = 0.dp), size = 28.dp)
          BasicTextField(
            state = title,
            textStyle =
              MaterialTheme.typography.headlineMedium.copy(
                color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
              ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).padding(top = 4.dp, start = 4.dp),
          )
        }
      }
      // When and tags
      item(key = "when") {
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!isSubtask) {
            Pill(task.date?.relativeLabel(viewModel.today) ?: "No day · Inbox", icon = R.drawable.ic_calendar, dashed = task.date == null, onClick = { picker = Picker.DATE })
            if (task.date != null) Pill(task.time?.label() ?: "Anytime", icon = R.drawable.ic_clock, dashed = task.time == null, onClick = { picker = Picker.TIME })
          }
          s.tags.forEach { tag ->
            TagChip(tag, onClick = { viewModel.setTag(tag, false) }) { LanaIcon(R.drawable.ic_close, "Remove #${tag.name}", tint = (tag.yarn ?: Yarn.BLUSH).colors().ink, size = 14.dp) }
          }
          Pill("Tag", icon = R.drawable.ic_plus, dashed = true, onClick = { picker = Picker.TAGS })
        }
      }
      // Description
      item(key = "description") {
        val text = rememberSaveable(task.id, saver = TextFieldState.Saver) { TextFieldState(task.description) }
        LaunchedEffect(text) { snapshotFlow { text.text.toString() }.drop(1).collect(viewModel::editDescription) }
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          SectionLabel("Description")
          BasicTextField(
            state = text,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            decorator = { inner ->
              if (text.text.isEmpty()) Text("Add details, links, anything longer…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
              inner()
            },
          )
        }
      }
      // Subtasks (one level deep: subtasks don't have their own)
      if (!isSubtask) {
        item(key = "subtasks") {
          val done = s.subtasks.count { it.isDone }
          Column(Modifier.padding(top = 22.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(if (s.subtasks.isEmpty()) "Subtasks" else "Subtasks · $done of ${s.subtasks.size}") {
              if (s.subtasks.isNotEmpty()) {
                LinearProgressIndicator(
                  progress = { done.toFloat() / s.subtasks.size },
                  color = yarn.colors().ink,
                  trackColor = MaterialTheme.colorScheme.surfaceVariant,
                  drawStopIndicator = {},
                  modifier = Modifier.width(96.dp),
                )
              }
            }
          }
        }
        items(s.subtasks, key = { "s${it.id}" }) { sub -> SubtaskRow(sub, onToggle = { viewModel.completion.toggle(sub) }, onOpen = { actions.navigate(TaskKey(sub.id)) }) }
        item(key = "add-subtask") { AddLine("Add subtask", onAdd = viewModel::addSubtask) }
      }
      // Notes: attached, not owned. Each still lives in the Notes tab.
      item(key = "notes") {
        SectionLabel(if (notes.isEmpty()) "Notes" else "Notes · ${notes.size}", modifier = Modifier.padding(top = 22.dp, bottom = 4.dp))
      }
      items(notes, key = { "n${it.id}" }) { note ->
        AttachedNoteRow(note, onOpen = { actions.navigate(NoteKey(note.id)) }, onDetach = {
          viewModel.detachNote(note.id)
          actions.showMessage("Note detached. It’s still in Notes.", "Undo") { viewModel.attachNote(note.id) }
        })
      }
      item(key = "note-actions") {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(onClick = { scope.launch { actions.navigate(NoteKey(viewModel.createNote())) } }) {
            LanaIcon(R.drawable.ic_plus, null, size = 18.dp)
            Text("New note", modifier = Modifier.padding(start = 6.dp))
          }
          TextButton(onClick = { picker = Picker.NOTE }) {
            LanaIcon(R.drawable.ic_page, null, size = 18.dp)
            Text("Attach a note", modifier = Modifier.padding(start = 6.dp))
          }
        }
      }
      // Comments
      item(key = "comments") {
        SectionLabel(if (s.comments.isEmpty()) "Comments" else "Comments · ${s.comments.size}", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
      }
      if (s.comments.isEmpty()) {
        item(key = "no-comments") { Text("Keep a running log here: progress, calls made, what’s next.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
      }
      items(s.comments, key = { "c${it.id}" }) { c -> CommentBubble(c, viewModel.today, onDelete = { viewModel.deleteComment(c.id) }) }
    }

    CommentBar(onSend = viewModel::addComment)
  }

  when (picker) {
    Picker.DATE ->
      LanaDatePickerDialog(task.date, onPick = { viewModel.schedule(it, task.time); picker = Picker.NONE }, onDismiss = { picker = Picker.NONE })
    Picker.TIME ->
      LanaTimePickerDialog(task.time, onPick = { viewModel.schedule(task.date, it); picker = Picker.NONE }, onDismiss = { picker = Picker.NONE })
    Picker.FOLDER ->
      FolderPickerDialog(tree, task.folderId, "Move to folder", onPick = { viewModel.moveToFolder(it); picker = Picker.NONE }, onDismiss = { picker = Picker.NONE })
    Picker.TAGS ->
      TagPickerDialog(allTags, s.tags.map { it.id }.toSet(), onToggle = viewModel::setTag, onCreate = viewModel::createTag, onDismiss = { picker = Picker.NONE })
    Picker.BOARD ->
      BoardPickerDialog(
        boards = boards,
        currentBoardId = summary?.boardId,
        onPick = { viewModel.setBoard(it); picker = Picker.NONE },
        onOpen = { id -> picker = Picker.NONE; actions.navigate(BoardKey(id)) },
        onDismiss = { picker = Picker.NONE },
      )
    Picker.NOTE ->
      NotePickerDialog(attachable, onPick = { viewModel.attachNote(it.id) }, onDismiss = { picker = Picker.NONE })
    Picker.NONE -> Unit
  }
}

@Composable
private fun SubtaskRow(sub: TaskSummary, onToggle: () -> Unit, onOpen: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Knot(sub.isDone, sub.yarn, sub.title, onToggle, size = 20.dp)
    Column(Modifier.weight(1f)) {
      Text(
        sub.title,
        style = MaterialTheme.typography.bodyMedium,
        color = if (sub.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textDecoration = if (sub.isDone) TextDecoration.LineThrough else null,
      )
      val extra = listOfNotNull(
        if (sub.hasDescription) "notes" else null,
        if (sub.commentCount > 0) "${sub.commentCount} comment${if (sub.commentCount == 1) "" else "s"}" else null,
      ).joinToString(" · ")
      if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    sub.tags.take(2).forEach { TagChip(it, modifier = Modifier.padding(start = 6.dp)) }
  }
}

/** An inline "+ Add subtask" field. */
@Composable
private fun AddLine(hint: String, onAdd: (String) -> Unit) {
  val text = rememberTextFieldState()
  Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { LanaIcon(R.drawable.ic_plus, null, tint = MaterialTheme.colorScheme.primary, size = 20.dp) }
    BasicTextField(
      state = text,
      lineLimits = TextFieldLineLimits.SingleLine,
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
      cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
      // Keep the keyboard up so several subtasks can be typed in a row.
      onKeyboardAction = {
        onAdd(text.text.toString())
        text.clearText()
      },
      modifier = Modifier.weight(1f),
      decorator = { inner ->
        if (text.text.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        inner()
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommentBubble(comment: Comment, today: java.time.LocalDate, onDelete: () -> Unit) {
  var menu by remember { mutableStateOf(false) }
  Box(Modifier.padding(bottom = 8.dp)) {
    Column(
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .combinedClickable(onClick = {}, onLongClick = { menu = true }, onLongClickLabel = "Comment options")
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(comment.createdAt.relativeLabel(today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(comment.body, style = MaterialTheme.typography.bodyMedium)
    }
    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuItem(text = { Text("Delete comment") }, onClick = { menu = false; onDelete() })
    }
  }
}

@Composable
private fun CommentBar(onSend: (String) -> Unit) {
  val text = rememberTextFieldState()
  Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
    Row(
      Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant).heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
        BasicTextField(
          state = text,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
          lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
          modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
          decorator = { inner ->
            if (text.text.isEmpty()) Text("Add a comment…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            inner()
          },
        )
      }
      FilledIconButton(
        onClick = {
          onSend(text.text.toString())
          text.clearText()
        },
        enabled = text.text.isNotBlank(),
        modifier = Modifier.size(44.dp),
      ) {
        LanaIcon(R.drawable.ic_send, "Send comment", size = 20.dp)
      }
    }
  }
}

/** Choose which board the task sits on, or none. */
@Composable
private fun BoardPickerDialog(
  boards: List<com.dmitrykondar.lanabook.data.BoardSummary>,
  currentBoardId: Long?,
  onPick: (Long?) -> Unit,
  onOpen: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Board") },
    text = {
      Column {
        if (boards.isEmpty()) {
          Text("No boards yet. Create one in the Boards tab.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val options = listOf<Pair<Long?, String>>(null to "Not on a board") + boards.map { it.board.id to it.board.name }
        options.forEach { (id, name) ->
          Row(
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(if (id == currentBoardId) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
              .clickable { onPick(id) }
              .heightIn(min = 48.dp)
              .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (id != null && id == currentBoardId) TextButton(onClick = { onOpen(id) }) { Text("Open") }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

@Composable
private fun AttachedNoteRow(note: Note, onOpen: () -> Unit, onDetach: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen).heightIn(min = 56.dp).padding(start = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    YarnTile(R.drawable.ic_page, null, size = 32.dp)
    Column(Modifier.weight(1f)) {
      Text(note.displayTitle(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
      val preview = note.preview()
      if (preview.isNotBlank()) {
        Text(preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
      }
    }
    IconButton(onClick = onDetach) { LanaIcon(R.drawable.ic_close, "Detach ${note.displayTitle()}", size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
  }
}

/** Pick existing notes to attach. Stays open so several can be added. */
@Composable
private fun NotePickerDialog(notes: List<Note>, onPick: (Note) -> Unit, onDismiss: () -> Unit) {
  var query by rememberSaveable { mutableStateOf("") }
  val shown = notes.filter { query.isBlank() || it.displayTitle().contains(query.trim(), ignoreCase = true) || it.body.contains(query.trim(), ignoreCase = true) }
  androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Attach a note") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Find a note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (shown.isEmpty()) Text("No other notes to attach.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.heightIn(max = 360.dp)) {
          items(shown, key = { it.id }) { n ->
            Column(Modifier.fillMaxWidth().clickable { onPick(n) }.heightIn(min = 52.dp).padding(vertical = 8.dp)) {
              Text(n.displayTitle(), style = MaterialTheme.typography.bodyLarge)
              val p = n.preview()
              if (p.isNotBlank()) Text(p, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}
