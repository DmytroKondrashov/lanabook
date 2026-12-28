package com.dmitrykondar.lanabook.ui.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderDeleteMode
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.TagRepository
import com.dmitrykondar.lanabook.data.TagUsage
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.FolderNode
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Yarn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Open tasks and notes directly in a folder. */
data class FolderCounts(val tasks: Int, val notes: Int)

data class FoldersUiState(
  val tree: FolderTree,
  val rows: List<FolderNode>,
  val collapsed: Set<Long>,
  val counts: Map<Long, FolderCounts>,
  val inboxCount: Int,
  val tags: List<TagUsage>,
  val openTasks: Int,
  val noteCount: Int,
)

/** Create, edit, move and delete folders. Shared by the Folders tab and a folder's own screen. */
class FolderEditor(private val folders: FolderRepository, private val scope: kotlinx.coroutines.CoroutineScope) {
  fun create(name: String, yarn: Yarn?, parentId: Long?) = scope.launch { folders.create(name, parentId, yarn) }

  fun edit(id: Long, name: String, yarn: Yarn?) =
    scope.launch {
      folders.rename(id, name)
      folders.setYarn(id, yarn)
    }

  fun move(id: Long, parentId: Long?) = scope.launch { folders.move(id, parentId) }

  fun delete(id: Long, mode: FolderDeleteMode) = scope.launch { folders.delete(id, mode) }
}

@HiltViewModel
class FoldersViewModel @Inject constructor(folders: FolderRepository, tasks: TaskRepository, notes: NoteRepository, private val tags: TagRepository) : ViewModel() {
  val editor = FolderEditor(folders, viewModelScope)
  private val collapsed = MutableStateFlow(emptySet<Long>())

  val uiState: StateFlow<FoldersUiState?> =
    combine(folders.tree, collapsed, tasks.observeAll(), notes.all, combine(tasks.observeInbox(), tags.usage, ::Pair)) { tree, coll, allTasks, allNotes, (inbox, tagUsage) ->
        val open = allTasks.filter { !it.isSubtask && !it.isDone }
        val taskCounts = open.groupingBy { it.folderId }.eachCount()
        val noteCounts = allNotes.groupingBy { it.folderId }.eachCount()
        val expanded = tree.flatten().map { it.folder.id }.toSet() - coll
        FoldersUiState(
          tree = tree,
          rows = tree.visible(expanded),
          collapsed = coll,
          counts = tree.flatten().associate { it.folder.id to FolderCounts(taskCounts[it.folder.id] ?: 0, noteCounts[it.folder.id] ?: 0) },
          inboxCount = inbox.size,
          tags = tagUsage,
          openTasks = open.size,
          noteCount = allNotes.size,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun toggle(id: Long) {
    collapsed.value = collapsed.value.let { if (id in it) it - id else it + id }
  }

  fun renameTag(id: Long, name: String) = viewModelScope.launch { tags.rename(id, name) }

  fun setTagYarn(id: Long, yarn: Yarn?) = viewModelScope.launch { tags.setYarn(id, yarn) }

  fun deleteTag(id: Long) = viewModelScope.launch { tags.delete(id) }
}
