package com.dmitrykondar.lanabook.ui.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dmitrykondar.lanabook.data.FolderDeleteMode
import com.dmitrykondar.lanabook.model.Folder
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.ui.components.FolderDeleteDialog
import com.dmitrykondar.lanabook.ui.components.FolderEditDialog
import com.dmitrykondar.lanabook.ui.components.FolderPickerDialog

/** Which folder dialog is open, if any. */
sealed interface FolderDialog {
  data class Create(val parentId: Long?) : FolderDialog

  data class Edit(val folder: Folder) : FolderDialog

  data class Move(val folder: Folder) : FolderDialog

  data class Delete(val folder: Folder) : FolderDialog
}

class FolderDialogState {
  var open by mutableStateOf<FolderDialog?>(null)
}

@Composable fun rememberFolderDialogState() = remember { FolderDialogState() }

@Composable
fun FolderDialogs(state: FolderDialogState, tree: FolderTree, editor: FolderEditor, onDeleted: (Long) -> Unit = {}) {
  val close = { state.open = null }
  when (val d = state.open) {
    is FolderDialog.Create ->
      FolderEditDialog(
        title = if (d.parentId == null) "New folder" else "New folder in ${tree[d.parentId]?.name}",
        initialName = "",
        initialYarn = null,
        confirmLabel = "Create",
        onConfirm = { name, yarn -> editor.create(name, yarn, d.parentId); close() },
        onDismiss = close,
      )
    is FolderDialog.Edit ->
      FolderEditDialog(
        title = "Edit folder",
        initialName = d.folder.name,
        initialYarn = d.folder.yarn,
        confirmLabel = "Save",
        onConfirm = { name, yarn -> editor.edit(d.folder.id, name, yarn); close() },
        onDismiss = close,
      )
    is FolderDialog.Move ->
      FolderPickerDialog(
        tree = tree,
        selectedId = d.folder.parentId,
        title = "Move “${d.folder.name}” into",
        noneLabel = "Top level",
        // A folder can't move into itself or its own subfolders.
        excluded = tree.descendantsAndSelf(d.folder.id),
        onPick = { editor.move(d.folder.id, it); close() },
        onDismiss = close,
      )
    is FolderDialog.Delete ->
      FolderDeleteDialog(
        name = d.folder.name,
        onMoveUp = { editor.delete(d.folder.id, FolderDeleteMode.MOVE_CONTENTS_UP); close(); onDeleted(d.folder.id) },
        onDeleteAll = { editor.delete(d.folder.id, FolderDeleteMode.DELETE_CONTENTS); close(); onDeleted(d.folder.id) },
        onDismiss = close,
      )
    null -> Unit
  }
}
