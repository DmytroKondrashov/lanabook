package com.dmitrykondar.lanabook.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class NoteFilter(val label: String) {
  ALL("All"),
  DAY_PAGES("Day pages"),
  IN_FOLDERS("In folders"),
  PINNED("Pinned"),
}

data class NotesUiState(
  val filter: NoteFilter,
  val pinned: List<Note>,
  val recent: List<Note>,
  val noteCount: Int,
  val dayPageCount: Int,
  val tree: FolderTree,
  val today: LocalDate,
)

@HiltViewModel
class NotesViewModel @Inject constructor(notes: NoteRepository, folders: FolderRepository, private val clock: Clock) : ViewModel() {
  private val filter = MutableStateFlow(NoteFilter.ALL)

  val uiState: StateFlow<NotesUiState?> =
    combine(notes.all, folders.tree, filter) { all, tree, f ->
        val shown =
          when (f) {
            NoteFilter.ALL -> all
            NoteFilter.DAY_PAGES -> all.filter { it.kind == NoteKind.DAY_PAGE }
            NoteFilter.IN_FOLDERS -> all.filter { it.folderId != null }
            NoteFilter.PINNED -> all.filter { it.pinned }
          }
        NotesUiState(
          filter = f,
          pinned = if (f == NoteFilter.PINNED) emptyList() else shown.filter { it.pinned },
          recent = if (f == NoteFilter.PINNED) shown else shown.filter { !it.pinned },
          noteCount = all.count { it.kind == NoteKind.NOTE },
          dayPageCount = all.count { it.kind == NoteKind.DAY_PAGE },
          tree = tree,
          today = LocalDate.now(clock),
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun setFilter(f: NoteFilter) {
    filter.value = f
  }
}
