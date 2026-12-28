package com.dmitrykondar.lanabook.ui.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.ResultType
import com.dmitrykondar.lanabook.data.SearchFilters
import com.dmitrykondar.lanabook.data.SearchRepository
import com.dmitrykondar.lanabook.data.SearchResults
import com.dmitrykondar.lanabook.data.StatusFilter
import com.dmitrykondar.lanabook.data.TagRepository
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.ui.common.TaskCompletion
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel(assistedFactory = SearchViewModel.Factory::class)
class SearchViewModel
@AssistedInject
constructor(
  @Assisted("folder") initialFolder: Long?,
  @Assisted("tag") initialTag: Long?,
  search: SearchRepository,
  folders: FolderRepository,
  tags: TagRepository,
  tasks: com.dmitrykondar.lanabook.data.TaskRepository,
  private val clock: Clock,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(@Assisted("folder") folderId: Long?, @Assisted("tag") tagId: Long?): SearchViewModel
  }

  val completion = TaskCompletion(tasks, viewModelScope)

  val today: LocalDate
    get() = LocalDate.now(clock)

  /** The search box's text; [query] follows it. */
  val queryState = TextFieldState()
  private val query = snapshotFlow { queryState.text.toString() }
  val filters = MutableStateFlow(SearchFilters(folderId = initialFolder, tagIds = setOfNotNull(initialTag)))

  val tree: StateFlow<FolderTree> = folders.tree.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderTree(emptyList()))
  val allTags: StateFlow<List<Tag>> = tags.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val results: StateFlow<SearchResults> =
    combine(query.debounce(200), filters, ::Pair)
      .flatMapLatest { (q, f) -> search.search(q, f) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

  fun setQuery(q: String) {
    queryState.setTextAndPlaceCursorAtEnd(q)
  }

  fun setFolder(id: Long?) = update { it.copy(folderId = id) }

  fun toggleTag(tag: Tag, on: Boolean) = update { it.copy(tagIds = if (on) it.tagIds + tag.id else it.tagIds - tag.id) }

  fun setMatchAll(all: Boolean) = update { it.copy(matchAllTags = all) }

  fun cycleStatus() =
    update {
      it.copy(
        status =
          when (it.status) {
            StatusFilter.ALL -> StatusFilter.OPEN
            StatusFilter.OPEN -> StatusFilter.DONE
            StatusFilter.DONE -> StatusFilter.ALL
          }
      )
    }

  fun setOnlyType(type: ResultType?) = update { it.copy(types = type?.let(::setOf) ?: ResultType.entries.toSet()) }

  fun clearFilters() = update { SearchFilters() }

  private fun update(change: (SearchFilters) -> SearchFilters) {
    filters.value = change(filters.value)
  }
}
