package com.dmitrykondar.lanabook.ui.folders

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.TagUsage
import com.dmitrykondar.lanabook.model.FolderNode
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.count
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.YarnPicker
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.RoundIconButton
import com.dmitrykondar.lanabook.ui.components.ScreenHeader
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.TagChip
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.FolderKey
import com.dmitrykondar.lanabook.ui.navigation.InboxKey
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme

@Composable
fun FoldersScreen(viewModel: FoldersViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val dialogs = rememberFolderDialogState()
  var editingTag by remember { mutableStateOf<TagUsage?>(null) }
  val ui = state
  if (ui == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }

  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 112.dp)) {
    item {
      ScreenHeader(
        "Folders",
        "${count(ui.tree.flatten().size, "folder")} · ${ui.openTasks} open · ${count(ui.noteCount, "note")}",
        modifier = Modifier.padding(top = 24.dp),
        action = { RoundIconButton(R.drawable.ic_search, "Search", onClick = { actions.navigate(SearchKey()) }) },
      )
    }
    item { InboxRow(ui.inboxCount) { actions.navigate(InboxKey) } }
    item {
      SectionLabel("Folders", modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 20.dp)) {
        TextButton(onClick = { dialogs.open = FolderDialog.Create(null) }) { Text("+ New folder") }
      }
    }
    if (ui.rows.isEmpty()) {
      item { EmptyHint("No folders yet", "Folders hold tasks, notes and other folders, as deep as you like.") }
    }
    items(ui.rows, key = { it.folder.id }) { node ->
      FolderRow(
        node = node,
        counts = ui.counts[node.folder.id],
        collapsed = node.folder.id in ui.collapsed,
        onToggle = { viewModel.toggle(node.folder.id) },
        onOpen = { actions.navigate(FolderKey(node.folder.id)) },
        onAction = { dialogs.open = it },
      )
    }
    if (ui.tags.isNotEmpty()) {
      item { SectionLabel("Tags", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp)) }
      item {
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ui.tags.forEach { usage ->
            TagChip(usage.tag, modifier = Modifier.combinedTagClick(onClick = { actions.navigate(SearchKey(tagId = usage.tag.id)) }, onLongClick = { editingTag = usage })) {
              Text(usage.count.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
      item {
        Text("Tap a tag to see everything with it. Long-press to rename, recolour or delete.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
      }
    }
  }

  FolderDialogs(dialogs, ui.tree, viewModel.editor)
  editingTag?.let { usage ->
    TagEditDialog(usage, onSave = { name, yarn -> viewModel.renameTag(usage.tag.id, name); viewModel.setTagYarn(usage.tag.id, yarn); editingTag = null }, onDelete = { viewModel.deleteTag(usage.tag.id); editingTag = null }, onDismiss = { editingTag = null })
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedTagClick(onClick: () -> Unit, onLongClick: () -> Unit) =
  this.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Edit tag")

@Composable
private fun InboxRow(count: Int, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
  ) {
    Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      LanaIcon(R.drawable.ic_inbox, null)
      Column(Modifier.weight(1f)) {
        Text("Inbox", style = MaterialTheme.typography.titleSmall)
        Text("Tasks with no day yet", style = MaterialTheme.typography.bodySmall)
      }
      if (count > 0) Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Text(count.toString(), modifier = Modifier.padding(horizontal = 4.dp)) }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(node: FolderNode, counts: FolderCounts?, collapsed: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, onAction: (FolderDialog) -> Unit) {
  var menu by remember { mutableStateOf(false) }
  Box {
    Row(
      Modifier.fillMaxWidth()
        .combinedClickable(onClick = onOpen, onLongClick = { menu = true }, onLongClickLabel = "Folder options")
        .heightIn(min = 52.dp)
        .padding(start = (12 + node.depth * 24).dp, end = 20.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (node.hasChildren) {
        IconButton(
          onClick = onToggle,
          modifier = Modifier.size(32.dp).semantics {
            contentDescription = "${node.folder.name} subfolders"
            stateDescription = if (collapsed) "Collapsed" else "Expanded"
          },
        ) {
          LanaIcon(if (collapsed) R.drawable.ic_chevron_right else R.drawable.ic_chevron_down, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 16.dp)
        }
      } else {
        Box(Modifier.width(32.dp))
      }
      YarnTile(R.drawable.ic_folder, node.yarn)
      Text(node.folder.name, style = if (node.depth == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
      if (counts != null) {
        val label = listOfNotNull(counts.tasks.takeIf { it > 0 }?.toString(), counts.notes.takeIf { it > 0 }?.let { "$it note${if (it == 1) "" else "s"}" }).joinToString(" · ")
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp), color = LanabookTheme.colors.line)
    FolderMenu(menu, node, onDismiss = { menu = false }, onAction = { menu = false; onAction(it) })
  }
}

@Composable
fun FolderMenu(expanded: Boolean, node: FolderNode, onDismiss: () -> Unit, onAction: (FolderDialog) -> Unit) {
  DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
    DropdownMenuItem(text = { Text("New subfolder") }, leadingIcon = { LanaIcon(R.drawable.ic_plus, null, size = 20.dp) }, onClick = { onAction(FolderDialog.Create(node.folder.id)) })
    DropdownMenuItem(text = { Text("Rename or recolour") }, leadingIcon = { LanaIcon(R.drawable.ic_edit, null, size = 20.dp) }, onClick = { onAction(FolderDialog.Edit(node.folder)) })
    DropdownMenuItem(text = { Text("Move to…") }, leadingIcon = { LanaIcon(R.drawable.ic_folder, null, size = 20.dp) }, onClick = { onAction(FolderDialog.Move(node.folder)) })
    DropdownMenuItem(text = { Text("Delete…") }, leadingIcon = { LanaIcon(R.drawable.ic_trash, null, size = 20.dp) }, onClick = { onAction(FolderDialog.Delete(node.folder)) })
  }
}

@Composable
private fun TagEditDialog(usage: TagUsage, onSave: (String, Yarn?) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
  var name by remember { mutableStateOf(usage.tag.name) }
  var yarn by remember { mutableStateOf(usage.tag.yarn) }
  var confirmDelete by remember { mutableStateOf(false) }
  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete #${usage.tag.name}?") },
      text = { Text("It comes off ${usage.count} ${if (usage.count == 1) "item" else "items"}. The tasks themselves stay.") },
      confirmButton = { TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
    return
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit tag") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, prefix = { Text("#") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Renaming to an existing tag merges the two.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        YarnPicker(yarn, onPick = { yarn = it })
      }
    },
    confirmButton = { TextButton(onClick = { onSave(name, yarn) }, enabled = name.isNotBlank()) { Text("Save") } },
    dismissButton = {
      Row {
        TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}
