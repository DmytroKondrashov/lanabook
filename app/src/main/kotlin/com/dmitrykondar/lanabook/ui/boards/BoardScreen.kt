package com.dmitrykondar.lanabook.ui.boards

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.ColumnError
import com.dmitrykondar.lanabook.model.BoardColumn
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.metaLine
import com.dmitrykondar.lanabook.ui.common.whenLabel
import com.dmitrykondar.lanabook.ui.components.CompletionDialog
import com.dmitrykondar.lanabook.ui.components.FolderEditDialog
import com.dmitrykondar.lanabook.ui.components.Knot
import com.dmitrykondar.lanabook.ui.components.BackPill
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.TextInputDialog
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme
import com.dmitrykondar.lanabook.ui.theme.colors
import kotlinx.coroutines.launch

private const val DRAG_LABEL = "lanabook-task"
private val ColumnWidth = 288.dp

private sealed interface BoardDialog {
  data object EditBoard : BoardDialog

  data object DeleteBoard : BoardDialog

  data object AddColumn : BoardDialog

  data object AddExisting : BoardDialog

  data class RenameColumn(val column: BoardColumn) : BoardDialog
}

@Composable
fun BoardScreen(boardId: Long) {
  val viewModel = hiltViewModel<BoardViewModel, BoardViewModel.Factory>(creationCallback = { it.create(boardId) })
  val state by viewModel.state.collectAsStateWithLifecycle()
  val pendingMove by viewModel.pendingMove.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val scope = rememberCoroutineScope()
  var dialog by remember { mutableStateOf<BoardDialog?>(null) }
  var menu by remember { mutableStateOf(false) }
  var seen by remember { mutableStateOf(false) }
  CompletionPrompts(viewModel.completion, actions)

  val s = state
  // Once loaded, a missing board means it was deleted (here or elsewhere): leave.
  LaunchedEffect(s == null) { if (s != null) seen = true else if (seen) actions.back() }
  if (s == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val columns = s.columns.map { it.first }

  Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      BackPill("Boards", onClick = actions::back)
      Box(Modifier.weight(1f))
      Box {
        IconButton(onClick = { menu = true }) { LanaIcon(R.drawable.ic_more, "Board options") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
          DropdownMenuItem(text = { Text("Add existing task…") }, leadingIcon = { LanaIcon(R.drawable.ic_plus, null, size = 20.dp) }, onClick = { menu = false; dialog = BoardDialog.AddExisting })
          DropdownMenuItem(text = { Text("Add column") }, leadingIcon = { LanaIcon(R.drawable.ic_board, null, size = 20.dp) }, onClick = { menu = false; dialog = BoardDialog.AddColumn })
          DropdownMenuItem(text = { Text("Rename or recolour") }, leadingIcon = { LanaIcon(R.drawable.ic_edit, null, size = 20.dp) }, onClick = { menu = false; dialog = BoardDialog.EditBoard })
          DropdownMenuItem(text = { Text("Delete board…") }, leadingIcon = { LanaIcon(R.drawable.ic_trash, null, size = 20.dp) }, onClick = { menu = false; dialog = BoardDialog.DeleteBoard })
        }
      }
    }
    Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      YarnTile(R.drawable.ic_board, s.board.yarn, size = 40.dp)
      Column {
        Text(s.board.name, style = MaterialTheme.typography.headlineMedium)
        Text("Hold a card to move it to another column.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }

    LazyRow(
      Modifier.weight(1f).padding(top = 12.dp),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(s.columns, key = { it.first.id }) { (column, cards) ->
        val normal = columns.filter { !it.isDone }
        val index = normal.indexOf(column)
        BoardColumnView(
          column = column,
          cards = cards,
          allColumns = columns,
          today = viewModel.today,
          canMoveLeft = !column.isDone && index > 0,
          canMoveRight = !column.isDone && index < normal.lastIndex,
          onDrop = viewModel::moveById,
          onOpen = { actions.navigate(TaskKey(it.id)) },
          onToggle = viewModel.completion::toggle,
          onMove = { task, to -> viewModel.move(task, to) },
          onToTop = { viewModel.move(it, column, toTop = true) },
          onRemove = { task ->
            viewModel.removeFromBoard(task)
            actions.showMessage("“${task.title}” taken off the board", "Undo") { viewModel.addExisting(task) }
          },
          onAddCard = { viewModel.addCard(column, it) },
          onRename = { dialog = BoardDialog.RenameColumn(column) },
          onMoveColumn = { viewModel.moveColumn(column, it) },
          onDeleteColumn = {
            scope.launch {
              when (viewModel.deleteColumn(column)) {
                ColumnError.DONE_COLUMN -> actions.showMessage("The Done column stays: it’s where finished tasks go.")
                ColumnError.LAST_COLUMN -> actions.showMessage("A board needs at least one column besides Done.")
                null -> Unit
              }
            }
          },
        )
      }
      item(key = "add-column") {
        Surface(
          onClick = { dialog = BoardDialog.AddColumn },
          shape = RoundedCornerShape(28.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.width(160.dp).heightIn(min = 56.dp),
        ) {
          Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanaIcon(R.drawable.ic_plus, null, tint = MaterialTheme.colorScheme.primary, size = 18.dp)
            Text("Add column", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }

  pendingMove?.let { move ->
    CompletionDialog(move.task, onCheckRest = { viewModel.confirmMove(true) }, onLeave = { viewModel.confirmMove(false) }, onDismiss = viewModel::cancelMove)
  }
  when (val d = dialog) {
    BoardDialog.EditBoard ->
      FolderEditDialog("Edit board", s.board.name, s.board.yarn, "Save", onConfirm = { name, yarn -> viewModel.edit(name, yarn); dialog = null }, onDismiss = { dialog = null })
    BoardDialog.DeleteBoard ->
      AlertDialog(
        onDismissRequest = { dialog = null },
        title = { Text("Delete “${s.board.name}”?") },
        text = { Text("The board and its columns go. Its tasks stay where they are in your folders and days.") },
        confirmButton = { TextButton(onClick = { dialog = null; viewModel.delete() }) { Text("Delete board", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
      )
    BoardDialog.AddColumn ->
      TextInputDialog("New column", "", "Add", onConfirm = { viewModel.addColumn(it); dialog = null }, onDismiss = { dialog = null }, placeholder = "e.g. Review")
    is BoardDialog.RenameColumn ->
      TextInputDialog("Rename column", d.column.name, "Save", onConfirm = { viewModel.renameColumn(d.column, it); dialog = null }, onDismiss = { dialog = null })
    BoardDialog.AddExisting -> {
      val offBoard by viewModel.offBoard.collectAsStateWithLifecycle()
      AddExistingDialog(offBoard, onPick = { viewModel.addExisting(it) }, onDismiss = { dialog = null })
    }
    null -> Unit
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoardColumnView(
  column: BoardColumn,
  cards: List<TaskSummary>,
  allColumns: List<BoardColumn>,
  today: java.time.LocalDate,
  canMoveLeft: Boolean,
  canMoveRight: Boolean,
  onDrop: (Long, BoardColumn) -> Unit,
  onOpen: (TaskSummary) -> Unit,
  onToggle: (TaskSummary) -> Unit,
  onMove: (TaskSummary, BoardColumn) -> Unit,
  onToTop: (TaskSummary) -> Unit,
  onRemove: (TaskSummary) -> Unit,
  onAddCard: (String) -> Unit,
  onRename: () -> Unit,
  onMoveColumn: (Int) -> Unit,
  onDeleteColumn: () -> Unit,
) {
  var hovering by remember { mutableStateOf(false) }
  var menu by remember { mutableStateOf(false) }
  val target =
    remember(column) {
      object : DragAndDropTarget {
        override fun onDrop(event: DragAndDropEvent): Boolean {
          hovering = false
          val clip = event.toAndroidDragEvent().clipData ?: return false
          val id = clip.getItemAt(0)?.text?.toString()?.toLongOrNull() ?: return false
          onDrop(id, column)
          return true
        }

        override fun onEntered(event: DragAndDropEvent) {
          hovering = true
        }

        override fun onExited(event: DragAndDropEvent) {
          hovering = false
        }

        override fun onEnded(event: DragAndDropEvent) {
          hovering = false
        }
      }
    }
  Column(
    Modifier.width(ColumnWidth)
      .fillMaxHeight()
      .clip(RoundedCornerShape(28.dp))
      .background(if (hovering) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
      .then(if (hovering) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(28.dp)) else Modifier)
      .dragAndDropTarget(shouldStartDragAndDrop = { e -> e.mimeTypes().contains(ClipDescription.MIMETYPE_TEXT_PLAIN) }, target = target),
  ) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
      if (column.isDone) LanaIcon(R.drawable.ic_check, null, tint = MaterialTheme.colorScheme.primary, size = 16.dp, modifier = Modifier.padding(end = 6.dp))
      Text(column.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        cards.size.toString(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(horizontal = 9.dp, vertical = 3.dp),
      )
      Box {
        IconButton(onClick = { menu = true }) { LanaIcon(R.drawable.ic_more, "${column.name} column options", size = 20.dp) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
          DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
          if (canMoveLeft) DropdownMenuItem(text = { Text("Move left") }, onClick = { menu = false; onMoveColumn(-1) })
          if (canMoveRight) DropdownMenuItem(text = { Text("Move right") }, onClick = { menu = false; onMoveColumn(1) })
          if (!column.isDone) DropdownMenuItem(text = { Text("Delete column") }, onClick = { menu = false; onDeleteColumn() })
        }
      }
    }
    LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (cards.isEmpty()) {
        item(key = "empty") {
          Text(
            if (column.isDone) "Drop cards here to finish them." else "Nothing here yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
          )
        }
      }
      items(cards, key = { it.id }) { card ->
        BoardCard(card, column, allColumns, today, onOpen, onToggle, onMove, onToTop, onRemove)
      }
    }
    AddCardField(onAddCard)
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoardCard(
  card: TaskSummary,
  column: BoardColumn,
  allColumns: List<BoardColumn>,
  today: java.time.LocalDate,
  onOpen: (TaskSummary) -> Unit,
  onToggle: (TaskSummary) -> Unit,
  onMove: (TaskSummary, BoardColumn) -> Unit,
  onToTop: (TaskSummary) -> Unit,
  onRemove: (TaskSummary) -> Unit,
) {
  var menu by remember { mutableStateOf(false) }
  val c = card.yarn.colors()
  Box {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      shadowElevation = 1.dp,
      modifier =
        Modifier.fillMaxWidth()
          // A tap opens the task; a long-press starts a drag carrying the task id. The drag source
          // sits inside the click so it sees the long-press first.
          .clickable { onOpen(card) }
          .dragAndDropSource { _ -> DragAndDropTransferData(ClipData.newPlainText(DRAG_LABEL, card.id.toString())) },
    ) {
      Row(Modifier.padding(end = 2.dp, top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.Top) {
        Knot(card.isDone, card.yarn, card.title, onToggle = { onToggle(card) }, size = 20.dp)
        Column(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            card.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = MaterialTheme.typography.titleMedium.fontWeight),
            color = if (card.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (card.isDone) TextDecoration.LineThrough else null,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
          val meta = listOfNotNull(whenLabel(card.date, card.time, today), card.metaLine().ifBlank { null }).joinToString(" · ")
          if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { LanaIcon(R.drawable.ic_more, "Move ${card.title}", size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
      }
    }
    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
      allColumns.filter { it.id != column.id }.forEach { to ->
        DropdownMenuItem(text = { Text("Move to ${to.name}") }, onClick = { menu = false; onMove(card, to) })
      }
      DropdownMenuItem(text = { Text("Move to top") }, onClick = { menu = false; onToTop(card) })
      HorizontalDivider()
      DropdownMenuItem(text = { Text("Take off the board") }, onClick = { menu = false; onRemove(card) })
    }
  }
}

/** "+ Add card" at the foot of a column; Enter adds and keeps the field open for the next one. */
@Composable
private fun AddCardField(onAdd: (String) -> Unit) {
  val text = rememberTextFieldState()
  var open by rememberSaveable { mutableStateOf(false) }
  val focus = remember { FocusRequester() }
  // Opening the field puts the cursor in it, ready to type.
  LaunchedEffect(open) { if (open) focus.requestFocus() }
  if (!open) {
    TextButton(onClick = { open = true }, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
      LanaIcon(R.drawable.ic_plus, null, size = 18.dp)
      Text("Add card", modifier = Modifier.padding(start = 6.dp))
    }
    return
  }
  Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(horizontal = 12.dp, vertical = 12.dp)) {
      BasicTextField(
        state = text,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        onKeyboardAction = {
          if (text.text.isBlank()) open = false else onAdd(text.text.toString())
          text.clearText()
        },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorator = { inner ->
          if (text.text.isEmpty()) Text("Card title", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          inner()
        },
      )
    }
    IconButton(onClick = { open = false; text.clearText() }) { LanaIcon(R.drawable.ic_close, "Stop adding cards", size = 18.dp) }
  }
}

/** Pick open tasks that aren't on any board yet. */
@Composable
private fun AddExistingDialog(tasks: List<TaskSummary>, onPick: (TaskSummary) -> Unit, onDismiss: () -> Unit) {
  var query by rememberSaveable { mutableStateOf("") }
  val shown = tasks.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add to this board") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Find a task") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (shown.isEmpty()) Text("No open tasks off a board.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.heightIn(max = 360.dp)) {
          items(shown, key = { it.id }) { t ->
            Column(Modifier.fillMaxWidth().clickable { onPick(t) }.heightIn(min = 52.dp).padding(vertical = 8.dp)) {
              Text(t.title, style = MaterialTheme.typography.bodyLarge)
              val meta = t.metaLine()
              if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
  )
}
