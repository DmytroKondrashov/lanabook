package com.dmitrykondar.lanabook.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.ResultType
import com.dmitrykondar.lanabook.data.StatusFilter
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.displayTitle
import com.dmitrykondar.lanabook.ui.common.whenLabel
import com.dmitrykondar.lanabook.ui.components.FolderPickerDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.TagPickerDialog
import com.dmitrykondar.lanabook.ui.components.TaskListRow
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.DayPageKey
import com.dmitrykondar.lanabook.ui.navigation.FolderKey
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme

private val TYPE_LABELS =
  linkedMapOf(null to "Everything", ResultType.FOLDERS to "Folders", ResultType.TASKS to "Tasks", ResultType.SUBTASKS to "Subtasks", ResultType.NOTES to "Notes", ResultType.TAGS to "Tags")

@Composable
fun SearchScreen(folderId: Long?, tagId: Long?) {
  val viewModel = hiltViewModel<SearchViewModel, SearchViewModel.Factory>(creationCallback = { it.create(folderId, tagId) })
  val query = viewModel.queryState.text.toString()
  val filters by viewModel.filters.collectAsStateWithLifecycle()
  val results by viewModel.results.collectAsStateWithLifecycle()
  val tree by viewModel.tree.collectAsStateWithLifecycle()
  val allTags by viewModel.allTags.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  var picking by remember { mutableStateOf<String?>(null) }
  var typeMenu by remember { mutableStateOf(false) }
  val focus = remember { FocusRequester() }
  CompletionPrompts(viewModel.completion, actions)

  Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
    // Search field
    Row(
      Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(26.dp))
        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(26.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        .heightIn(min = 52.dp)
        .padding(horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = actions::back) { LanaIcon(R.drawable.ic_back, "Back") }
      BasicTextField(
        state = viewModel.queryState,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.weight(1f).focusRequester(focus),
        decorator = { inner ->
          if (query.isEmpty()) Text("Search folders, tasks, notes, tags", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          inner()
        },
      )
      if (query.isNotEmpty()) IconButton(onClick = { viewModel.setQuery("") }) { LanaIcon(R.drawable.ic_close, "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    // Filters
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      item {
        val name = filters.folderId?.let { tree[it]?.name }
        FilterChip(
          selected = name != null,
          onClick = { picking = "folder" },
          label = { Text(name?.let { "$it + subfolders" } ?: "Folder") },
          leadingIcon = { LanaIcon(R.drawable.ic_folder, null, size = 16.dp) },
        )
      }
      item {
        val chosen = allTags.filter { it.id in filters.tagIds }
        FilterChip(selected = chosen.isNotEmpty(), onClick = { picking = "tags" }, label = { Text(if (chosen.isEmpty()) "Tags" else chosen.joinToString(" ") { "#" + it.name }) })
      }
      if (filters.tagIds.size > 1) {
        item { FilterChip(selected = true, onClick = { viewModel.setMatchAll(!filters.matchAllTags) }, label = { Text(if (filters.matchAllTags) "All tags" else "Any tag") }) }
      }
      item {
        FilterChip(
          selected = filters.status != StatusFilter.ALL,
          onClick = viewModel::cycleStatus,
          label = { Text(when (filters.status) { StatusFilter.ALL -> "Open & done"; StatusFilter.OPEN -> "Open"; StatusFilter.DONE -> "Done" }) },
        )
      }
      item {
        Box {
          val only = if (filters.types.size == 1) filters.types.first() else null
          FilterChip(selected = only != null, onClick = { typeMenu = true }, label = { Text(TYPE_LABELS[only] ?: "Everything") })
          DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
            TYPE_LABELS.forEach { (type, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { viewModel.setOnlyType(type); typeMenu = false }) }
          }
        }
      }
    }

    val hasInput = query.isNotBlank() || !filters.isEmpty
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(
        if (!hasInput) "Type to search, or pick a filter." else "${results.total} result${if (results.total == 1) "" else "s"}" + if (filters.tagIds.size > 1) " · tags match ${if (filters.matchAllTags) "all" else "any"}" else "",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      if (!filters.isEmpty) TextButton(onClick = viewModel::clearFilters) { Text("Clear filters") }
    }

    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
      group("Folders", results.folders.size) {
        items(results.folders, key = { "f${it.folder.id}" }) { node ->
          ResultRow(R.drawable.ic_folder, node.yarn, highlight(node.folder.name, query), node.path.takeIf { node.depth > 0 }) { actions.navigate(FolderKey(node.folder.id)) }
        }
      }
      group("Tasks", results.tasks.size) {
        items(results.tasks, key = { "t${it.id}" }) { t ->
          TaskListRow(t, onToggle = { viewModel.completion.toggle(t) }, onClick = { actions.navigate(TaskKey(t.id)) }, trailing = whenLabel(t.date, t.time, viewModel.today), modifier = Modifier.padding(vertical = 3.dp))
        }
      }
      group("Subtasks", results.subtasks.size) {
        items(results.subtasks, key = { "s${it.id}" }) { t ->
          TaskListRow(
            t,
            onToggle = { viewModel.completion.toggle(t) },
            onClick = { actions.navigate(TaskKey(t.id)) },
            subtitle = listOfNotNull("in ${t.parentTitle}", t.tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#" + it.name }).joinToString(" · "),
            modifier = Modifier.padding(vertical = 3.dp),
          )
        }
      }
      group("Notes", results.notes.size) {
        items(results.notes, key = { "n${it.id}" }) { n ->
          val isDay = n.kind == NoteKind.DAY_PAGE
          ResultRow(if (isDay) R.drawable.ic_sun else R.drawable.ic_page, n.folderId?.let { tree.yarnOf(it) }, highlight(n.displayTitle(), query), tree.pathOf(n.folderId) ?: if (isDay) "Day page" else "Note") {
            actions.navigate(if (isDay && n.date != null) DayPageKey(n.date.toEpochDay()) else NoteKey(n.id))
          }
        }
      }
      group("Tags", results.tags.size) {
        items(results.tags, key = { "g${it.tag.id}" }) { usage ->
          ResultRow(R.drawable.ic_tag, usage.tag.yarn, highlight("#" + usage.tag.name, query), "Used ${usage.count} time${if (usage.count == 1) "" else "s"} · tap to filter") {
            viewModel.toggleTag(usage.tag, true)
            viewModel.setQuery("")
          }
        }
      }
    }
  }

  when (picking) {
    "folder" -> FolderPickerDialog(tree, filters.folderId, "Search in", noneLabel = "All folders", onPick = { viewModel.setFolder(it); picking = null }, onDismiss = { picking = null })
    "tags" -> TagPickerDialog(allTags, filters.tagIds, onToggle = viewModel::toggleTag, onCreate = {}, onDismiss = { picking = null })
  }
  LaunchedEffect(Unit) { if (folderId == null && tagId == null) focus.requestFocus() }
}

private fun LazyListScope.group(label: String, count: Int, content: LazyListScope.() -> Unit) {
  if (count == 0) return
  item(key = "h$label") { SectionLabel("$label · $count", modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)) }
  content()
}

@Composable
private fun ResultRow(icon: Int, yarn: com.dmitrykondar.lanabook.model.Yarn?, title: androidx.compose.ui.text.AnnotatedString, subtitle: String?, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .padding(vertical = 3.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLowest)
      .border(1.dp, LanabookTheme.colors.line, RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .heightIn(min = 58.dp)
      .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    YarnTile(icon, yarn)
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

/** Marks every occurrence of [query] in [text]. */
@Composable
private fun highlight(text: String, query: String) =
  buildAnnotatedString {
    val q = query.trim().removePrefix("#")
    if (q.isEmpty()) {
      append(text)
      return@buildAnnotatedString
    }
    var i = 0
    val mark = SpanStyle(background = MaterialTheme.colorScheme.primaryContainer, color = MaterialTheme.colorScheme.onPrimaryContainer)
    while (i < text.length) {
      val hit = text.indexOf(q, i, ignoreCase = true)
      if (hit < 0) {
        append(text.substring(i))
        break
      }
      append(text.substring(i, hit))
      withStyle(mark) { append(text.substring(hit, hit + q.length)) }
      i = hit + q.length
    }
  }

