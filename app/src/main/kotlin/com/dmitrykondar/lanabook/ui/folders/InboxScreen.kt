package com.dmitrykondar.lanabook.ui.folders

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.LanaDatePickerDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.TaskListRow
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class InboxViewModel @Inject constructor(private val tasks: TaskRepository) : ViewModel() {
  val completion = TaskCompletion(tasks, viewModelScope)
  val inbox: StateFlow<List<TaskSummary>?> = tasks.observeInbox().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun schedule(task: TaskSummary, date: LocalDate) {
    viewModelScope.launch { tasks.schedule(task.id, date, null) }
  }
}

/** Everything without a day yet, whatever folder it's in. */
@Composable
fun InboxScreen(viewModel: InboxViewModel = hiltViewModel()) {
  val list by viewModel.inbox.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  var scheduling by remember { mutableStateOf<TaskSummary?>(null) }
  CompletionPrompts(viewModel.completion, actions)
  val tasks = list
  if (tasks == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  Column(Modifier.fillMaxSize().statusBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = actions::back) {
        LanaIcon(R.drawable.ic_back, null, size = 24.dp)
        Text("Back", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
      item {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
          Text("Inbox", style = MaterialTheme.typography.displaySmall)
          Text("No day yet. Tap the date to place one.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      if (tasks.isEmpty()) item { EmptyHint("Inbox zero", "Anything you capture without a day lands here.") }
      items(tasks, key = { it.id }) { t ->
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          TaskListRow(t, onToggle = { viewModel.completion.toggle(t) }, onClick = { actions.navigate(TaskKey(t.id)) }, modifier = Modifier.weight(1f))
          androidx.compose.material3.IconButton(onClick = { scheduling = t }) { LanaIcon(R.drawable.ic_calendar, "Schedule ${t.title}") }
        }
      }
    }
  }
  scheduling?.let { t -> LanaDatePickerDialog(null, onPick = { d -> d?.let { viewModel.schedule(t, it) }; scheduling = null }, onDismiss = { scheduling = null }) }
}
