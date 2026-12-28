package com.dmitrykondar.lanabook.ui.week

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WeekDay(val date: LocalDate, val tasks: List<TaskSummary>)

data class WeekUiState(val today: LocalDate, val days: List<WeekDay>, val inbox: List<TaskSummary>)

@HiltViewModel
class WeekViewModel @Inject constructor(private val tasks: TaskRepository, clock: Clock) : ViewModel() {
  val completion = TaskCompletion(tasks, viewModelScope)
  private val today = LocalDate.now(clock)

  /** The next seven days, starting today. */
  val uiState: StateFlow<WeekUiState?> =
    combine(tasks.observeRange(today, today.plusDays(6)), tasks.observeInbox()) { range, inbox ->
        val byDay = range.groupBy { it.date }
        WeekUiState(
          today = today,
          days =
            (0L..6L).map { offset ->
              val d = today.plusDays(offset)
              WeekDay(d, byDay[d].orEmpty().sortedWith(compareBy({ it.isDone }, { it.time ?: LocalTime.MAX }, { it.id })))
            },
          inbox = inbox,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun schedule(task: TaskSummary, date: LocalDate) {
    viewModelScope.launch { tasks.schedule(task.id, date, null) }
  }
}
