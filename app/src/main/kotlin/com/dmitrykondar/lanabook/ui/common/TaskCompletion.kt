package com.dmitrykondar.lanabook.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.components.CompletionDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The checking rules shared by every list:
 * - checking a task with open subtasks asks once (check the rest, or leave them);
 * - checking a subtask that was the last open one suggests finishing its parent.
 *
 * Nothing is ever completed silently.
 */
class TaskCompletion(private val tasks: TaskRepository, private val scope: CoroutineScope) {
  private val _pending = MutableStateFlow<TaskSummary?>(null)
  val pending: StateFlow<TaskSummary?> = _pending.asStateFlow()

  /** Set when a subtask check finished the last one: (parentId, parentTitle). */
  private val _suggestion = MutableStateFlow<Pair<Long, String>?>(null)
  val suggestion: StateFlow<Pair<Long, String>?> = _suggestion.asStateFlow()

  fun toggle(task: TaskSummary) {
    when {
      task.isSubtask ->
        scope.launch {
          val finishedLast = tasks.setSubtaskDone(task.id, !task.isDone)
          if (finishedLast) _suggestion.value = task.parentId!! to (task.parentTitle ?: "the task")
        }
      !task.isDone && task.openSubtasks > 0 -> _pending.value = task
      else -> scope.launch { tasks.setDone(task.id, !task.isDone) }
    }
  }

  fun confirm(checkRest: Boolean) {
    val task = _pending.value ?: return
    _pending.value = null
    scope.launch { tasks.setDone(task.id, done = true, completeSubtasks = checkRest) }
  }

  fun dismiss() {
    _pending.value = null
  }

  fun consumeSuggestion() {
    _suggestion.value = null
  }

  /** Suspends rather than launching, so it still runs from a snackbar after the screen is gone. */
  suspend fun finishParent(parentId: Long) = tasks.setDone(parentId, true)
}

/** Shows the "open subtasks" question and the "mark the task done?" suggestion for [completion]. */
@Composable
fun CompletionPrompts(completion: TaskCompletion, actions: AppActions) {
  val pending by completion.pending.collectAsStateWithLifecycle()
  pending?.let { task ->
    CompletionDialog(task, onCheckRest = { completion.confirm(true) }, onLeave = { completion.confirm(false) }, onDismiss = completion::dismiss)
  }
  val suggestion by completion.suggestion.collectAsStateWithLifecycle()
  LaunchedEffect(suggestion) {
    val (parentId, title) = suggestion ?: return@LaunchedEffect
    completion.consumeSuggestion()
    actions.showMessage("All subtasks done. Mark “$title” done?", "Mark done") { completion.finishParent(parentId) }
  }
}
