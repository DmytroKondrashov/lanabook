package com.dmitrykondar.lanabook.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class TodayUiState(
  val date: LocalDate,
  val now: LocalTime,
  val overdue: List<TaskSummary>,
  /** Today's tasks with a time, in time order. */
  val timed: List<TaskSummary>,
  /** Today's tasks without a time; done ones sink to the bottom. */
  val anytime: List<TaskSummary>,
  val dayPage: String?,
) {
  val openCount: Int
    get() = (overdue + timed + anytime).count { !it.isDone }

  val isEmpty: Boolean
    get() = overdue.isEmpty() && timed.isEmpty() && anytime.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(tasks: TaskRepository, notes: NoteRepository, clock: Clock) : ViewModel() {
  val completion = TaskCompletion(tasks, viewModelScope)

  /** Ticks so the now-marker moves and the day rolls over at midnight. */
  private val now =
    flow {
        while (true) {
          emit(LocalDateTime.now(clock))
          delay(30_000)
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDateTime.now(clock))

  private val today = now.map { it.toLocalDate() }.distinctUntilChanged()

  val uiState: StateFlow<TodayUiState?> =
    combine(now, today.flatMapLatest { tasks.observeDay(it) }, today.flatMapLatest { notes.observeDayPage(it) }) { now, list, page ->
        val date = now.toLocalDate()
        val overdue = list.filter { it.date != null && it.date < date }.sortedWith(compareBy({ it.date }, { it.time }))
        val todays = list.filter { it.date == date }
        TodayUiState(
          date = date,
          now = now.toLocalTime(),
          overdue = overdue,
          timed = todays.filter { it.time != null }.sortedBy { it.time },
          anytime = todays.filter { it.time == null }.sortedWith(compareBy({ it.isDone }, { it.id })),
          dayPage = page?.body?.takeIf { it.isNotBlank() },
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
