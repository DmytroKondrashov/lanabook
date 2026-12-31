package com.dmitrykondar.lanabook.ui.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.BoardRepository
import com.dmitrykondar.lanabook.data.BoardSummary
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.NewTask
import com.dmitrykondar.lanabook.data.TagRepository
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.Comment
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskDetail
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.di.ApplicationScope
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskDetailState(
  val task: TaskDetail,
  /** The task as a list row, with resolved folder path, colour and counts. */
  val summary: TaskSummary?,
  val parent: TaskDetail?,
  val tags: List<Tag>,
  val subtasks: List<TaskSummary>,
  val comments: List<Comment>,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel(assistedFactory = TaskDetailViewModel.Factory::class)
class TaskDetailViewModel
@AssistedInject
constructor(
  @Assisted private val taskId: Long,
  private val tasks: TaskRepository,
  private val tagRepo: TagRepository,
  private val boardRepo: BoardRepository,
  private val noteRepo: NoteRepository,
  folders: FolderRepository,
  private val clock: Clock,
  @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(taskId: Long): TaskDetailViewModel
  }

  val completion = TaskCompletion(tasks, viewModelScope)

  val today: LocalDate
    get() = LocalDate.now(clock)

  val tree: StateFlow<FolderTree> = folders.tree.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderTree(emptyList()))

  val allTags: StateFlow<List<Tag>> = tagRepo.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val boards: StateFlow<List<BoardSummary>> = boardRepo.boards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  /** Notes attached to this task. */
  val notes: StateFlow<List<Note>> = noteRepo.observeForTask(taskId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  /** Notes that could be attached: regular notes not attached yet (day pages stay with their date). */
  val attachableNotes: StateFlow<List<Note>> =
    combine(noteRepo.all, notes) { all, attached ->
        val ids = attached.mapTo(mutableSetOf()) { it.id }
        all.filter { it.kind == NoteKind.NOTE && it.id !in ids }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun attachNote(noteId: Long) = launch { noteRepo.attach(taskId, noteId) }

  fun detachNote(noteId: Long) = launch { noteRepo.detach(taskId, noteId) }

  /** Creates a note attached to this task, filed in the task's folder, and returns its id. */
  suspend fun createNote(): Long = noteRepo.createForTask(taskId, state.value?.summary?.folderId)

  /** Puts the task on a board (first column, or Done if it's done), or takes it off with null. */
  fun setBoard(boardId: Long?) = launch { if (boardId == null) boardRepo.removeFromBoard(taskId) else boardRepo.place(taskId, boardId) }

  private val detail = tasks.observeDetail(taskId)

  /** This task's own row, found among its siblings so counts and folder path come resolved. */
  private val summary =
    detail.flatMapLatest { d ->
      when {
        d == null -> flowOf(null)
        d.parentId != null -> tasks.observeSubtasks(d.parentId).map { list -> list.firstOrNull { it.id == taskId } }
        else -> tasks.observeAll().map { list -> list.firstOrNull { it.id == taskId } }
      }
    }

  private val parent = detail.flatMapLatest { d -> d?.parentId?.let { tasks.observeDetail(it) } ?: flowOf(null) }

  val state: StateFlow<TaskDetailState?> =
    combine(detail, summary, parent, tasks.observeTags(taskId), combine(tasks.observeSubtasks(taskId), tasks.observeComments(taskId), ::Pair)) {
        d, s, p, tags, (subs, comments) ->
        d?.let { TaskDetailState(it, s, p, tags, subs.sortedWith(compareBy({ it.isDone }, { it.id })), comments) }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Typing goes into these right away; they are written to the database after a short pause. */
  private val titleEdits = MutableStateFlow<String?>(null)
  private val descriptionEdits = MutableStateFlow<String?>(null)

  init {
    titleEdits.drop(1).debounce(400).onEach { it?.let { t -> tasks.rename(taskId, t) } }.launchIn(viewModelScope)
    descriptionEdits.drop(1).debounce(400).onEach { it?.let { d -> tasks.setDescription(taskId, d) } }.launchIn(viewModelScope)
  }

  fun editTitle(title: String) {
    titleEdits.value = title
  }

  fun editDescription(text: String) {
    descriptionEdits.value = text
  }

  /** Writes any pending typing at once, e.g. when leaving the screen. */
  fun flush() {
    val t = titleEdits.value
    val d = descriptionEdits.value
    appScope.launch {
      t?.let { tasks.rename(taskId, it) }
      d?.let { tasks.setDescription(taskId, it) }
    }
  }

  fun schedule(date: LocalDate?, time: LocalTime?) = launch { tasks.schedule(taskId, date, time) }

  fun moveToFolder(folderId: Long?) = launch { tasks.moveToFolder(taskId, folderId) }

  fun setTag(tag: Tag, on: Boolean) = launch { if (on) tagRepo.attach(taskId, tag.name) else tagRepo.detach(taskId, tag.id) }

  fun createTag(name: String) = launch { tagRepo.attach(taskId, name) }

  fun addSubtask(title: String) = launch { if (title.isNotBlank()) tasks.add(NewTask(title = title, parentId = taskId)) }

  fun addComment(body: String) = launch { tasks.addComment(taskId, body) }

  fun deleteComment(id: Long) = launch { tasks.deleteComment(id) }

  suspend fun delete() {
    flush()
    tasks.softDelete(taskId)
  }

  suspend fun restore() = tasks.restore(taskId)

  suspend fun purge() = tasks.purge(taskId)

  private fun launch(block: suspend () -> Unit) {
    viewModelScope.launch { block() }
  }

  override fun onCleared() {
    // The screen is gone; save what was typed without waiting for the debounce.
    val t = titleEdits.value
    val d = descriptionEdits.value
    if (t != null || d != null) {
      appScope.launch {
        t?.let { tasks.rename(taskId, it) }
        d?.let { tasks.setDescription(taskId, it) }
      }
    }
  }
}
