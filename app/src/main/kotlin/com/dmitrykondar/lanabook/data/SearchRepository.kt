package com.dmitrykondar.lanabook.data

import com.dmitrykondar.lanabook.model.FolderNode
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

enum class StatusFilter {
  ALL,
  OPEN,
  DONE,
}

enum class ResultType {
  FOLDERS,
  TASKS,
  SUBTASKS,
  NOTES,
  TAGS,
}

data class SearchFilters(
  /** Limits results to this folder and everything inside it. */
  val folderId: Long? = null,
  val tagIds: Set<Long> = emptySet(),
  /** With several tags: true = items need every tag, false = any of them. */
  val matchAllTags: Boolean = false,
  val status: StatusFilter = StatusFilter.ALL,
  val types: Set<ResultType> = ResultType.entries.toSet(),
) {
  val isEmpty: Boolean
    get() = folderId == null && tagIds.isEmpty() && status == StatusFilter.ALL && types.size == ResultType.entries.size
}

data class SearchResults(
  val folders: List<FolderNode> = emptyList(),
  val tasks: List<TaskSummary> = emptyList(),
  val subtasks: List<TaskSummary> = emptyList(),
  val notes: List<Note> = emptyList(),
  val tags: List<TagUsage> = emptyList(),
) {
  val total: Int
    get() = folders.size + tasks.size + subtasks.size + notes.size + tags.size
}

/** One search over folders, tasks, subtasks, notes and tags, narrowed by [SearchFilters]. */
@Singleton
class SearchRepository
@Inject
constructor(
  private val tasks: TaskRepository,
  private val notes: NoteRepository,
  private val folders: FolderRepository,
  private val tags: TagRepository,
) {
  @OptIn(ExperimentalCoroutinesApi::class)
  fun search(query: String, filters: SearchFilters): Flow<SearchResults> {
    val q = query.trim()
    if (q.isEmpty() && filters.isEmpty) return flowOf(SearchResults())
    val taskSource = if (q.isEmpty()) tasks.observeAll() else tasks.search(q)
    val noteSource = if (q.isEmpty()) notes.all else notes.search(q)
    return combine(taskSource, noteSource, folders.tree, tags.usage) { taskList, noteList, tree, tagList ->
      filter(q, filters, taskList, noteList, tree, tagList)
    }
  }

  companion object {
    /** The filtering rules, kept pure so they can be unit-tested. */
    fun filter(
      q: String,
      filters: SearchFilters,
      taskList: List<TaskSummary>,
      noteList: List<Note>,
      tree: FolderTree,
      tagList: List<TagUsage>,
    ): SearchResults {
      val inFolder: Set<Long>? = filters.folderId?.let { tree.descendantsAndSelf(it) }

      fun tagsMatch(itemTags: List<Tag>): Boolean {
        if (filters.tagIds.isEmpty()) return true
        val ids = itemTags.mapTo(mutableSetOf()) { it.id }
        return if (filters.matchAllTags) ids.containsAll(filters.tagIds) else ids.any { it in filters.tagIds }
      }

      val matchingTasks =
        taskList.filter { t ->
          (inFolder == null || t.folderId in inFolder) &&
            tagsMatch(t.tags) &&
            when (filters.status) {
              StatusFilter.ALL -> true
              StatusFilter.OPEN -> !t.isDone
              StatusFilter.DONE -> t.isDone
            }
        }
      val order = compareBy<TaskSummary>({ it.isDone }, { it.date ?: java.time.LocalDate.MAX }, { it.title.lowercase() })

      val matchingNotes =
        if (filters.tagIds.isNotEmpty() || filters.status == StatusFilter.DONE) emptyList()
        else noteList.filter { n -> inFolder == null || (n.kind == NoteKind.NOTE && n.folderId in inFolder) }

      val matchingFolders =
        if (q.isEmpty()) emptyList()
        else
          tree.flatten().filter { n ->
            n.folder.name.contains(q, ignoreCase = true) && (inFolder == null || n.folder.id in inFolder)
          }

      val tagQuery = TagRepository.normalize(q)
      val matchingTags =
        if (tagQuery.isEmpty() || filters.folderId != null) emptyList()
        else tagList.filter { it.tag.name.contains(tagQuery) }

      val types = filters.types
      return SearchResults(
        folders = if (ResultType.FOLDERS in types) matchingFolders else emptyList(),
        tasks = if (ResultType.TASKS in types) matchingTasks.filter { !it.isSubtask }.sortedWith(order) else emptyList(),
        subtasks = if (ResultType.SUBTASKS in types) matchingTasks.filter { it.isSubtask }.sortedWith(order) else emptyList(),
        notes = if (ResultType.NOTES in types) matchingNotes else emptyList(),
        tags = if (ResultType.TAGS in types) matchingTags else emptyList(),
      )
    }
  }
}
