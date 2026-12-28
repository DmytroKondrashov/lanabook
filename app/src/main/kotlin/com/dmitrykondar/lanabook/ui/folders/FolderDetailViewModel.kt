package com.dmitrykondar.lanabook.ui.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.FolderNode
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class FolderDetailState(
  val tree: FolderTree,
  /** Null once the folder has been deleted. */
  val folder: FolderNode?,
  val subfolders: List<FolderNode>,
  val open: List<TaskSummary>,
  val done: List<TaskSummary>,
  val notes: List<Note>,
)

@HiltViewModel(assistedFactory = FolderDetailViewModel.Factory::class)
class FolderDetailViewModel
@AssistedInject
constructor(@Assisted private val folderId: Long, folders: FolderRepository, tasks: TaskRepository, notes: NoteRepository, private val clock: Clock) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(folderId: Long): FolderDetailViewModel
  }

  val editor = FolderEditor(folders, viewModelScope)
  val completion = TaskCompletion(tasks, viewModelScope)

  val today: LocalDate
    get() = LocalDate.now(clock)

  val state: StateFlow<FolderDetailState?> =
    combine(folders.tree, tasks.observeInFolder(folderId), notes.observeInFolder(folderId)) { tree, list, folderNotes ->
        val folder = tree[folderId]?.let { tree.node(it) }
        FolderDetailState(
          tree = tree,
          folder = folder,
          subfolders = tree.childrenOf(folderId).map { tree.node(it) },
          open = list.filter { !it.isDone }.sortedWith(compareBy({ it.date ?: LocalDate.MAX }, { it.time }, { it.id })),
          done = list.filter { it.isDone },
          notes = folderNotes,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
