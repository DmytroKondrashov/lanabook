package com.dmitrykondar.lanabook.ui.boards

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.data.BoardRepository
import com.dmitrykondar.lanabook.data.BoardSummary
import com.dmitrykondar.lanabook.model.Yarn
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.common.count
import com.dmitrykondar.lanabook.ui.components.EmptyHint
import com.dmitrykondar.lanabook.ui.components.FolderEditDialog
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.components.ScreenHeader
import com.dmitrykondar.lanabook.ui.components.SectionLabel
import com.dmitrykondar.lanabook.ui.components.YarnTile
import com.dmitrykondar.lanabook.ui.navigation.BoardKey
import com.dmitrykondar.lanabook.ui.theme.LanabookTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class BoardsViewModel @Inject constructor(private val boards: BoardRepository) : ViewModel() {
  val list: StateFlow<List<BoardSummary>?> = boards.boards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Creates the board and hands back its id so the screen can open it. */
  fun create(name: String, yarn: Yarn?, then: (Long) -> Unit) {
    viewModelScope.launch { then(boards.create(name, yarn)) }
  }
}

@Composable
fun BoardsScreen(viewModel: BoardsViewModel = hiltViewModel()) {
  val list by viewModel.list.collectAsStateWithLifecycle()
  val actions = LocalAppActions.current
  var creating by remember { mutableStateOf(false) }
  val boards = list
  if (boards == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
    item { ScreenHeader("Boards", count(boards.size, "board"), modifier = Modifier.padding(top = 24.dp)) }
    item {
      SectionLabel("Your boards", modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 16.dp)) {
        TextButton(onClick = { creating = true }) { Text("+ New board") }
      }
    }
    if (boards.isEmpty()) {
      item { EmptyHint("No boards yet", "A board moves tasks through columns like To do → Doing → Done. Any task can join one.") }
    }
    items(boards, key = { it.board.id }) { b -> BoardRow(b) { actions.navigate(BoardKey(b.board.id)) } }
  }
  if (creating) {
    FolderEditDialog(
      title = "New board",
      initialName = "",
      initialYarn = Yarn.SKY,
      confirmLabel = "Create",
      onConfirm = { name, yarn ->
        creating = false
        viewModel.create(name, yarn) { actions.navigate(BoardKey(it)) }
      },
      onDismiss = { creating = false },
    )
  }
}

@Composable
private fun BoardRow(summary: BoardSummary, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = androidx.compose.foundation.BorderStroke(1.dp, LanabookTheme.colors.line),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
  ) {
    Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      YarnTile(R.drawable.ic_board, summary.board.yarn, size = 40.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(summary.board.name, style = MaterialTheme.typography.titleSmall)
        Text(
          "${count(summary.cardCount, "card")} · " + summary.columns.joinToString(" → ") { it.name },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      LanaIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
  }
}
