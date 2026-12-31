package com.dmitrykondar.lanabook.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.dmitrykondar.lanabook.ui.common.weekdayName
import com.dmitrykondar.lanabook.ui.common.weekdayShort
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.YarnBall
import com.dmitrykondar.lanabook.ui.components.Beads
import com.dmitrykondar.lanabook.ui.components.FabClearance
import com.dmitrykondar.lanabook.ui.components.Knot
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.Pill
import com.dmitrykondar.lanabook.ui.components.RoundIconButton
import com.dmitrykondar.lanabook.ui.components.ScreenHeader
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.ThreadCard
import com.dmitrykondar.lanabook.ui.navigation.DayPageKey
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme

// The thread runs down through the knots: side padding + time column + half the knot's touch target.
private val TimeColumn = 48.dp
private val ThreadX = 20.dp + TimeColumn + 22.dp

@Composable
fun TodayScreen(viewModel: TodayViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  CompletionPrompts(viewModel.completion, actions)
  val ui = state
  if (ui == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val open = { t: TaskSummary -> actions.navigate(TaskKey(t.id)) }
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = FabClearance) {
    item {
      val all = ui.overdue + ui.timed + ui.anytime
      val done = all.count { it.isDone }
      ScreenHeader(
        title = greeting(ui.now),
        subtitle = "${ui.date.weekdayName()} · ${ui.date.dayMonth()}",
        modifier = Modifier.padding(top = 24.dp),
        titleTrailing = { YarnBall(size = 30.dp) },
        below = {
          if (all.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Beads(done, all.size, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
              Text("$done of ${all.size} done", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        },
        action = { RoundIconButton(R.drawable.ic_search, "Search", onClick = { actions.navigate(SearchKey()) }) },
      )
    }
    item { DayPageCard(ui.dayPage) { actions.navigate(DayPageKey(ui.date.toEpochDay())) } }

    if (ui.isEmpty) {
      item { EmptyHint("A clear day", "Tap + and type something like “Call grandma 3pm #family”.") }
      return@LazyColumn
    }

    if (ui.overdue.isNotEmpty()) {
      item { SectionTitle("Overdue") }
      items(ui.overdue, key = { "o${it.id}" }) { t ->
        ThreadRow(t, label = t.date!!.weekdayShort(), labelColor = MaterialTheme.colorScheme.error, onToggle = { viewModel.completion.toggle(t) }, onOpen = { open(t) }, extraMeta = t.date.relativeLabel(ui.date))
      }
    }

    item {
      SectionTitle("Your thread") {
        if (ui.anytime.isNotEmpty()) Pill("Anytime · ${ui.anytime.size}")
      }
    }
    if (ui.timed.isEmpty()) {
      item {
        Text(
          "Nothing at a set time. Add a time like “3pm” when you capture.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
      }
    }
    // The now-marker sits between the last past item and the first future one.
    val nowIndex = ui.timed.indexOfFirst { it.time!! > ui.now }.let { if (it == -1) ui.timed.size else it }
    ui.timed.forEachIndexed { index, t ->
      if (index == nowIndex) item(key = "now") { NowMarker(ui.now.label()) }
      item(key = "t${t.id}") { ThreadRow(t, label = t.time!!.label(), onToggle = { viewModel.completion.toggle(t) }, onOpen = { open(t) }) }
    }
    if (ui.timed.isNotEmpty() && nowIndex == ui.timed.size) item(key = "now") { NowMarker(ui.now.label()) }

    if (ui.anytime.isNotEmpty()) {
      item { SectionTitle("Anytime") }
      items(ui.anytime, key = { "a${it.id}" }) { t -> ThreadRow(t, label = "", onToggle = { viewModel.completion.toggle(t) }, onOpen = { open(t) }) }
    }
  }
}

@Composable
private fun DayPageCard(text: String?, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
  ) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center) {
        LanaIcon(R.drawable.ic_sun, null, tint = MaterialTheme.colorScheme.primary)
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("DAY PAGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(
          text ?: "Write a line about today…",
          style = MaterialTheme.typography.bodyMedium,
          color = if (text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      LanaIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
    }
  }
}

@Composable
private fun SectionTitle(text: String, trailing: (@Composable () -> Unit)? = null) {
  Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
    trailing?.invoke()
  }
}

/** The thread runs down behind the knots as a stitched (dashed) line. */
private fun Modifier.thread(color: Color, x: Dp) = drawBehind {
  drawLine(
    color,
    Offset(x.toPx(), 0f),
    Offset(x.toPx(), size.height),
    strokeWidth = 3.dp.toPx(),
    cap = StrokeCap.Round,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
  )
}

@Composable
private fun ThreadRow(
  task: TaskSummary,
  label: String,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
  labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  extraMeta: String? = null,
) {
  Row(
    Modifier.fillMaxWidth().thread(LanabookTheme.colors.threadLine, ThreadX).padding(horizontal = 20.dp, vertical = 5.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = labelColor, modifier = Modifier.width(TimeColumn).padding(top = 14.dp))
    Knot(task.isDone, task.yarn, task.title, onToggle)
    ThreadCard(task, onOpen, modifier = Modifier.weight(1f).padding(start = 4.dp), extraMeta = extraMeta)
  }
}

@Composable
private fun NowMarker(time: String) {
  val primary = MaterialTheme.colorScheme.primary
  Row(Modifier.fillMaxWidth().thread(LanabookTheme.colors.threadLine, ThreadX).padding(horizontal = 20.dp).height(28.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(time, style = MaterialTheme.typography.labelMedium, color = primary, modifier = Modifier.width(TimeColumn))
    Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp).clip(CircleShape).background(primary)) }
    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(primary))
    Text(
      "now",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onPrimary,
      modifier = Modifier.padding(start = 8.dp).clip(CircleShape).background(primary).padding(horizontal = 9.dp, vertical = 3.dp),
    )
  }
}

/** "Good morning", "Good afternoon" or "Good evening". */
private fun greeting(now: java.time.LocalTime): String =
  when (now.hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
  }
