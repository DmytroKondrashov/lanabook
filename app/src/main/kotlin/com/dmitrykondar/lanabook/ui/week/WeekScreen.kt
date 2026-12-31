package com.dmitrykondar.lanabook.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.dayMonth
import com.dmitrykondar.lanabook.ui.common.label
import com.dmitrykondar.lanabook.ui.common.relativeLabel
import com.dmitrykondar.lanabook.ui.common.weekdayShort
import com.dmitrykondar.lanabook.ui.components.LanaDatePickerDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.RoundIconButton
import com.dmitrykondar.lanabook.ui.components.ScreenHeader
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.TaskListRow
import com.dmitrykondar.lanabook.ui.components.YarnBall
import com.dmitrykondar.lanabook.model.Yarn
import androidx.compose.ui.unit.sp
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.colors
import java.time.LocalDate

@Composable
fun WeekScreen(viewModel: WeekViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val list = rememberLazyListState()
  // Tapping a day shows just that day; tapping it again shows the whole week.
  var selected by rememberSaveable { mutableStateOf<Int?>(null) }
  CompletionPrompts(viewModel.completion, actions)
  val ui = state
  if (ui == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val last = ui.days.last().date

  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), state = list, contentPadding = PaddingValues(bottom = 112.dp)) {
    item {
      ScreenHeader(
        "This week",
        "${ui.today.dayMonth()} – ${last.dayMonth()}",
        modifier = Modifier.padding(top = 24.dp),
        action = { RoundIconButton(R.drawable.ic_search, "Search", onClick = { actions.navigate(SearchKey()) }) },
      )
    }
    item {
      DayStrip(ui, selected) { i -> selected = if (selected == i) null else i }
    }
    item { InboxTray(ui.inbox, ui.today, onSchedule = viewModel::schedule, onOpen = { actions.navigate(TaskKey(it.id)) }) }
    val shown = selected?.let { listOf(ui.days[it]) } ?: ui.days
    if (selected != null) {
      item(key = "all") {
        TextButton(onClick = { selected = null }, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) { Text("Show the whole week") }
      }
    }
    shown.forEach { day ->
      item(key = "h${day.date}") {
        SectionLabel(day.date.relativeLabel(ui.today).let { if (it == "Today" || it == "Tomorrow") "$it · ${day.date.weekdayShort()} ${day.date.dayOfMonth}" else it }, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp))
      }
      if (day.tasks.isEmpty()) {
        item(key = "e${day.date}") {
          Text("Nothing planned", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
        }
      }
      items(day.tasks, key = { it.id }) { t ->
        TaskListRow(
          t,
          onToggle = { viewModel.completion.toggle(t) },
          onClick = { actions.navigate(TaskKey(t.id)) },
          trailing = t.time?.label() ?: "Anytime",
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun DayStrip(ui: WeekUiState, selected: Int?, onPick: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    ui.days.forEachIndexed { i, day ->
      val isToday = day.date == ui.today
      val isSelected = selected == i
      // Selected day is filled; today is tinted so it stays findable.
      val bg =
        when {
          isSelected -> MaterialTheme.colorScheme.primary
          isToday -> MaterialTheme.colorScheme.primaryContainer
          else -> MaterialTheme.colorScheme.surfaceContainerLowest
        }
      val fg =
        when {
          isSelected -> MaterialTheme.colorScheme.onPrimary
          isToday -> MaterialTheme.colorScheme.onPrimaryContainer
          else -> MaterialTheme.colorScheme.onSurface
        }
      Column(
        Modifier.weight(1f)
          .height(70.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(bg)
          .selectable(selected = isSelected, role = Role.Tab) { onPick(i) }
          .semantics { contentDescription = "${day.date.weekdayShort()} ${day.date.dayOfMonth}${if (isToday) ", today" else ""}, ${day.tasks.size} tasks" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Text(day.date.weekdayShort(), style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.85f))
        Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = fg)
        Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          day.tasks.filter { !it.isDone }.map { it.yarn }.distinct().take(3).forEach { y ->
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (isSelected) fg else y.colors().ink))
          }
        }
      }
    }
  }
}

@Composable
private fun InboxTray(inbox: List<TaskSummary>, today: LocalDate, onSchedule: (TaskSummary, LocalDate) -> Unit, onOpen: (TaskSummary) -> Unit) {
  if (inbox.isEmpty()) return
  val peach = Yarn.CLAY.colors()
  Surface(
    color = peach.fill,
    contentColor = peach.ink,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
  ) {
    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        YarnBall(size = 26.dp)
        Text("Inbox · ${inbox.size} to place", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text("Tap to pick a day", style = MaterialTheme.typography.bodySmall)
      }
      LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(inbox, key = { it.id }) { t -> InboxChip(t, today, onSchedule, onOpen) }
      }
    }
  }
}

@Composable
private fun InboxChip(task: TaskSummary, today: LocalDate, onSchedule: (TaskSummary, LocalDate) -> Unit, onOpen: (TaskSummary) -> Unit) {
  var menu by remember { mutableStateOf(false) }
  var picking by remember { mutableStateOf(false) }
  Box {
    Surface(
      onClick = { menu = true },
      shape = CircleShape,
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      contentColor = MaterialTheme.colorScheme.onSurface,
      shadowElevation = 1.dp,
    ) {
      Row(Modifier.heightIn(min = 40.dp).padding(start = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(task.yarn.colors().ink))
        Text(task.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
    }
    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
      DropdownMenuItem(text = { Text("Today") }, leadingIcon = { LanaIcon(R.drawable.ic_sun, null, size = 20.dp) }, onClick = { menu = false; onSchedule(task, today) })
      DropdownMenuItem(text = { Text("Tomorrow") }, leadingIcon = { LanaIcon(R.drawable.ic_calendar, null, size = 20.dp) }, onClick = { menu = false; onSchedule(task, today.plusDays(1)) })
      DropdownMenuItem(text = { Text("Pick a day…") }, leadingIcon = { LanaIcon(R.drawable.ic_calendar, null, size = 20.dp) }, onClick = { menu = false; picking = true })
      DropdownMenuItem(text = { Text("Open") }, leadingIcon = { LanaIcon(R.drawable.ic_chevron_right, null, size = 20.dp) }, onClick = { menu = false; onOpen(task) })
    }
  }
  if (picking) LanaDatePickerDialog(null, onPick = { d -> picking = false; d?.let { onSchedule(task, it) } }, onDismiss = { picking = false })
}
