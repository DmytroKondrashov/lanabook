package com.dmitrykondar.lanabook.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.di.ApplicationScope
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.TaskSummary
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Edits either a note (by id) or the day page for a date. Day pages have no title, folder or pin. */
@OptIn(FlowPreview::class)
@HiltViewModel(assistedFactory = NoteEditorViewModel.Factory::class)
class NoteEditorViewModel
@AssistedInject
constructor(
  @Assisted private val noteId: Long?,
  @Assisted val dayPage: LocalDate?,
  private val notes: NoteRepository,
  tasks: TaskRepository,
  folders: FolderRepository,
  @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(noteId: Long?, dayPage: LocalDate?): NoteEditorViewModel
  }

  val note: StateFlow<Note?> =
    (noteId?.let { notes.observe(it) } ?: dayPage?.let { notes.observeDayPage(it) } ?: flowOf(null))
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val tree: StateFlow<FolderTree> = folders.tree.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderTree(emptyList()))

  /** Tasks this note is attached to. Day pages can't be attached. */
  val attachedTasks: StateFlow<List<TaskSummary>> =
    (noteId?.let { tasks.observeForNote(it) } ?: flowOf(emptyList())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  /** Tasks it could be attached to. */
  val attachableTasks: StateFlow<List<TaskSummary>> =
    (if (noteId == null) flowOf(emptyList()) else combine(tasks.observeAll(), attachedTasks) { all, on -> all.filter { t -> on.none { it.id == t.id } } })
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun attachTo(taskId: Long) {
    noteId?.let { viewModelScope.launch { notes.attach(taskId, it) } }
  }

  fun detachFrom(taskId: Long) {
    noteId?.let { viewModelScope.launch { notes.detach(taskId, it) } }
  }

  /** The text as first loaded, so the editor can seed itself once. Null until known. */
  val initial = MutableStateFlow<Pair<String, String>?>(null)

  private val edits = MutableStateFlow<Pair<String, String>?>(null)

  init {
    viewModelScope.launch {
      initial.value =
        when {
          noteId != null -> notes.observe(noteId).filterNotNull().first().let { it.title to it.body }
          dayPage != null -> "" to (notes.observeDayPage(dayPage).first()?.body ?: "")
          else -> "" to ""
        }
    }
    edits.drop(1).debounce(400).onEach { it?.let { (t, b) -> save(t, b) } }.launchIn(viewModelScope)
  }

  fun edit(title: String, body: String) {
    edits.value = title to body
  }

  fun moveToFolder(folderId: Long?) {
    noteId?.let { viewModelScope.launch { notes.moveToFolder(it, folderId) } }
  }

  fun setPinned(pinned: Boolean) {
    noteId?.let { viewModelScope.launch { notes.setPinned(it, pinned) } }
  }

  /** Deletes the note; returns how to put it back. */
  suspend fun delete(): (suspend () -> Unit)? {
    edits.value = null
    return noteId?.let { notes.delete(it) }
  }

  private suspend fun save(title: String, body: String) {
    when {
      noteId != null -> notes.update(noteId, title, body)
      dayPage != null -> notes.saveDayPage(dayPage, body)
    }
  }

  override fun onCleared() {
    val (title, body) = edits.value ?: initial.value ?: return
    appScope.launch {
      // A note left completely empty (e.g. "New note" then Back) isn't kept.
      if (noteId != null && title.isBlank() && body.isBlank()) notes.delete(noteId) else if (edits.value != null) save(title, body)
    }
  }
}
