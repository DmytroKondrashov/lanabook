package com.dmitrykondar.lanabook.ui.folders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.ui.common.CompletionPrompts
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.displayTitle
import com.dmitrykondar.lanabook.ui.common.preview
import com.dmitrykondar.lanabook.ui.common.whenLabel
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.TaskListRow
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.FolderKey
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey

@Composable
fun FolderDetailScreen(folderId: Long) {
  val viewModel = hiltViewModel<FolderDetailViewModel, FolderDetailViewModel.Factory>(creationCallback = { it.create(folderId) })
  val state by viewModel.state.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val dialogs = rememberFolderDialogState()
  var menu by remember { mutableStateOf(false) }
  var showDone by rememberSaveable { mutableStateOf(false) }
  CompletionPrompts(viewModel.completion, actions)

  val s = state
  if (s == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val folder = s.folder
  // The folder was deleted (here or elsewhere): nothing left to show.
  LaunchedEffect(folder == null) { if (folder == null) actions.back() }
  if (folder == null) return

  Column(Modifier.fillMaxSize().statusBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = actions::back) {
        LanaIcon(R.drawable.ic_back, null, size = 24.dp)
        Text("Back", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      }
      Box(Modifier.weight(1f))
      IconButton(onClick = { actions.navigate(SearchKey(folderId = folderId)) }) { LanaIcon(R.drawable.ic_search, "Search in this folder") }
      Box {
        IconButton(onClick = { menu = true }) { LanaIcon(R.drawable.ic_more, "Folder options") }
        FolderMenu(menu, folder, onDismiss = { menu = false }, onAction = { menu = false; dialogs.open = it })
      }
    }

    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 112.dp)) {
      item {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val parents = s.tree.ancestors(folderId).reversed()
          if (parents.isNotEmpty()) {
            Text(parents.joinToString(" › ") { it.name }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            YarnTile(R.drawable.ic_folder, folder.yarn, size = 44.dp)
            Text(folder.folder.name, style = MaterialTheme.typography.headlineMedium)
          }
        }
      }
      if (s.subfolders.isEmpty() && s.open.isEmpty() && s.done.isEmpty() && s.notes.isEmpty()) {
        item { EmptyHint("Empty folder", "Tap + to add a task or note here, or use the menu for a subfolder.") }
      }
      if (s.subfolders.isNotEmpty()) {
        item { SectionLabel("Folders", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) }
        items(s.subfolders, key = { "f${it.folder.id}" }) { sub ->
          Row(
            Modifier.fillMaxWidth().clickable { actions.navigate(FolderKey(sub.folder.id)) }.heightIn(min = 52.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            YarnTile(R.drawable.ic_folder, sub.yarn)
            Text(sub.folder.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            LanaIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
          }
        }
      }
      if (s.open.isNotEmpty()) {
        item { SectionLabel("Tasks · ${s.open.size}", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) }
        items(s.open, key = { "t${it.id}" }) { t ->
          TaskListRow(
            t,
            onToggle = { viewModel.completion.toggle(t) },
            onClick = { actions.navigate(TaskKey(t.id)) },
            showFolder = false,
            trailing = whenLabel(t.date, t.time, viewModel.today),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
          )
        }
      }
      if (s.done.isNotEmpty()) {
        item {
          TextButton(onClick = { showDone = !showDone }, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) {
            Text(if (showDone) "Hide ${s.done.size} done" else "Show ${s.done.size} done")
          }
        }
        if (showDone) {
          items(s.done, key = { "d${it.id}" }) { t ->
            TaskListRow(t, onToggle = { viewModel.completion.toggle(t) }, onClick = { actions.navigate(TaskKey(t.id)) }, showFolder = false, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
          }
        }
      }
      if (s.notes.isNotEmpty()) {
        item { SectionLabel("Notes · ${s.notes.size}", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) }
        items(s.notes, key = { "n${it.id}" }) { n ->
          Row(
            Modifier.fillMaxWidth().clickable { actions.navigate(NoteKey(n.id)) }.heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            YarnTile(if (n.kind == NoteKind.DAY_PAGE) R.drawable.ic_sun else R.drawable.ic_page, folder.yarn, size = 36.dp)
            Column(Modifier.weight(1f)) {
              Text(n.displayTitle(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              val p = n.preview()
              if (p.isNotBlank()) Text(p, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }

  FolderDialogs(dialogs, s.tree, viewModel.editor)
}
