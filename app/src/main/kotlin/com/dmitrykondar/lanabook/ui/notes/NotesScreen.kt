package com.dmitrykondar.lanabook.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.count
import com.dmitrykondar.lanabook.ui.common.displayTitle
import com.dmitrykondar.lanabook.ui.common.preview
import com.dmitrykondar.lanabook.ui.common.relativeLabel
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.RoundIconButton
import com.dmitrykondar.lanabook.ui.components.ScreenHeader
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.DayPageKey
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme
import com.dmitrykondar.lanabook.ui.theme.colors
import java.time.LocalDate

@Composable
fun NotesScreen(viewModel: NotesViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  val ui = state
  if (ui == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val open = { n: Note -> actions.navigate(if (n.kind == NoteKind.DAY_PAGE && n.date != null) DayPageKey(n.date.toEpochDay()) else NoteKey(n.id)) }

  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 112.dp)) {
    item {
      ScreenHeader(
        "Notes",
        "${count(ui.noteCount, "note")} · ${count(ui.dayPageCount, "day page")}",
        modifier = Modifier.padding(top = 24.dp),
        action = { RoundIconButton(R.drawable.ic_search, "Search", onClick = { actions.navigate(SearchKey()) }) },
      )
    }
    item {
      LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
        items(NoteFilter.entries) { f -> FilterChip(selected = ui.filter == f, onClick = { viewModel.setFilter(f) }, label = { Text(f.label) }) }
      }
    }
    if (ui.pinned.isEmpty() && ui.recent.isEmpty()) {
      item { EmptyHint("No notes yet", "Tap + to write one. Your day pages show up here too.") }
    }
    if (ui.pinned.isNotEmpty()) {
      item { SectionLabel("Pinned", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)) }
      items(ui.pinned.chunked(2)) { pair ->
        Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          pair.forEach { PinnedCard(it, ui.tree, ui.today, Modifier.weight(1f)) { open(it) } }
          if (pair.size == 1) Box(Modifier.weight(1f))
        }
      }
    }
    if (ui.recent.isNotEmpty()) {
      item { SectionLabel("Recent", modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)) }
      items(ui.recent, key = { it.id }) { NoteRow(it, ui.tree, ui.today) { open(it) } }
    }
  }
}

@Composable
private fun PinnedCard(note: Note, tree: FolderTree, today: LocalDate, modifier: Modifier, onClick: () -> Unit) {
  val c = tree.yarnOf(note.folderId).colors()
  Column(
    modifier.height(140.dp).clip(RoundedCornerShape(20.dp)).background(c.fill).clickable(onClick = onClick).padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(note.displayTitle(), style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(note.preview(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    Text(listOfNotNull(tree[note.folderId ?: -1]?.name, note.updatedAt.relativeLabel(today)).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = c.ink, maxLines = 1)
  }
}

@Composable
private fun NoteRow(note: Note, tree: FolderTree, today: LocalDate, onClick: () -> Unit) {
  val isDay = note.kind == NoteKind.DAY_PAGE
  Column {
    Row(
      Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      YarnTile(if (isDay) R.drawable.ic_sun else R.drawable.ic_page, if (isDay) null else note.folderId?.let { tree.yarnOf(it) }, size = 40.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(note.displayTitle(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val sub = listOfNotNull(tree.pathOf(note.folderId), note.preview().ifBlank { null }).joinToString(" · ")
        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Text(note.updatedAt.relativeLabel(today), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = LanabookTheme.colors.line)
  }
}
