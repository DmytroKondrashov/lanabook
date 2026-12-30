package com.dmitrykondar.lanabook.ui.boards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.BoardRepository
import com.dmitrykondar.lanabook.data.BoardState
import com.dmitrykondar.lanabook.data.ColumnError
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.BoardColumn
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A card heading into Done while it still has open subtasks: the user decides first. */
data class PendingMove(val task: TaskSummary, val column: BoardColumn)

@HiltViewModel(assistedFactory = BoardViewModel.Factory::class)
class BoardViewModel
@AssistedInject
constructor(@Assisted private val boardId: Long, private val boards: BoardRepository, tasks: TaskRepository, private val clock: Clock) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(boardId: Long): BoardViewModel
  }

  val completion = TaskCompletion(tasks, viewModelScope)

  val today: LocalDate
    get() = LocalDate.now(clock)

  val state: StateFlow<BoardState?> = boards.observe(boardId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Tasks that could be added to this board. */
  val offBoard: StateFlow<List<TaskSummary>> = tasks.observeOffBoard().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val _pendingMove = MutableStateFlow<PendingMove?>(null)
  val pendingMove: StateFlow<PendingMove?> = _pendingMove.asStateFlow()

  /** Moves a card; into Done with open subtasks it asks first (see [confirmMove]). */
  fun move(task: TaskSummary, column: BoardColumn, toTop: Boolean = false) {
    if (column.isDone && !task.isDone && task.openSubtasks > 0) {
      _pendingMove.value = PendingMove(task, column)
      return
    }
    viewModelScope.launch { boards.moveCard(task.id, column.id, toTop = toTop) }
  }

  /** Moves a dragged card by id, as drag-and-drop only carries the id. */
  fun moveById(taskId: Long, column: BoardColumn) {
    val task = state.value?.columns?.flatMap { it.second }?.firstOrNull { it.id == taskId } ?: return
    if (task.columnId == column.id) return
    move(task, column)
  }

  fun confirmMove(checkRest: Boolean) {
    val pending = _pendingMove.value ?: return
    _pendingMove.value = null
    viewModelScope.launch { boards.moveCard(pending.task.id, pending.column.id, completeSubtasks = checkRest) }
  }

  fun cancelMove() {
    _pendingMove.value = null
  }

  fun addCard(column: BoardColumn, title: String) = launch { boards.addCard(column.id, title) }

  fun addExisting(task: TaskSummary) = launch { boards.place(task.id, boardId) }

  fun removeFromBoard(task: TaskSummary) = launch { boards.removeFromBoard(task.id) }

  fun edit(name: String, yarn: Yarn?) = launch { boards.edit(boardId, name, yarn) }

  fun delete() = launch { boards.delete(boardId) }

  fun addColumn(name: String) = launch { boards.addColumn(boardId, name) }

  fun renameColumn(column: BoardColumn, name: String) = launch { boards.renameColumn(column.id, name) }

  fun moveColumn(column: BoardColumn, delta: Int) = launch { boards.moveColumn(column.id, delta) }

  suspend fun deleteColumn(column: BoardColumn): ColumnError? = boards.deleteColumn(column.id)

  private fun launch(block: suspend () -> Unit) {
    viewModelScope.launch { block() }
  }
}
