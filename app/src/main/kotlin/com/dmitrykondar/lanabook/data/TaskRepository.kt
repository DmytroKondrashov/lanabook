package com.dmitrykondar.lanabook.data

import androidx.room.withTransaction
import com.dmitrykondar.lanabook.data.local.BoardDao
import com.dmitrykondar.lanabook.data.local.CommentDao
import com.dmitrykondar.lanabook.data.local.CommentEntity
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.data.local.TagDao
import com.dmitrykondar.lanabook.data.local.TaskDao
import com.dmitrykondar.lanabook.data.local.TaskEntity
import com.dmitrykondar.lanabook.data.local.TaskRow
import com.dmitrykondar.lanabook.data.local.toDetail
import com.dmitrykondar.lanabook.data.local.toModel
import com.dmitrykondar.lanabook.model.Comment
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskDetail
import com.dmitrykondar.lanabook.model.TaskSummary
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** A new task as typed into quick capture or a list's add field. */
data class NewTask(
  val title: String,
  val description: String = "",
  val parentId: Long? = null,
  val folderId: Long? = null,
  val date: LocalDate? = null,
  val time: LocalTime? = null,
  val tagNames: List<String> = emptyList(),
)

@Singleton
class TaskRepository
@Inject
constructor(
  private val db: LanabookDatabase,
  private val taskDao: TaskDao,
  private val tagDao: TagDao,
  private val boardDao: BoardDao,
  private val commentDao: CommentDao,
  private val folders: FolderRepository,
  private val tags: TagRepository,
  private val clock: Clock,
) {
  fun observeDay(date: LocalDate): Flow<List<TaskSummary>> = summaries(taskDao.observeDay(date))

  fun observeRange(from: LocalDate, to: LocalDate): Flow<List<TaskSummary>> = summaries(taskDao.observeRange(from, to))

  fun observeInbox(): Flow<List<TaskSummary>> = summaries(taskDao.observeInbox())

  fun observeInFolder(folderId: Long): Flow<List<TaskSummary>> = summaries(taskDao.observeInFolder(folderId))

  fun observeSubtasks(parentId: Long): Flow<List<TaskSummary>> = summaries(taskDao.observeSubtasks(parentId))

  fun observeAll(): Flow<List<TaskSummary>> = summaries(taskDao.observeAllAlive())

  fun observeOnBoard(boardId: Long): Flow<List<TaskSummary>> = summaries(taskDao.observeOnBoard(boardId))

  /** Tasks and subtasks a note is attached to. */
  fun observeForNote(noteId: Long): Flow<List<TaskSummary>> = summaries(taskDao.observeForNote(noteId))

  /** Open tasks on no board yet. */
  fun observeOffBoard(): Flow<List<TaskSummary>> = summaries(taskDao.observeOffBoard())

  /** Tasks and subtasks whose title, description or comments contain [query]. */
  fun search(query: String): Flow<List<TaskSummary>> = summaries(taskDao.search(likePattern(query)))

  fun observeDetail(id: Long): Flow<TaskDetail?> = taskDao.observe(id).map { it?.takeIf { t -> t.deletedAt == null }?.toDetail() }

  fun observeComments(taskId: Long): Flow<List<Comment>> = commentDao.observeFor(taskId).map { list -> list.map { it.toModel() } }

  fun observeTags(taskId: Long): Flow<List<Tag>> =
    tagDao.observeLinks().map { links -> links.filter { it.taskId == taskId }.map { it.tag.toModel() } }

  suspend fun add(task: NewTask): Long =
    db.withTransaction {
      val id =
        taskDao.insert(
          TaskEntity(
            title = task.title.trim(),
            description = task.description,
            parentId = task.parentId,
            folderId = if (task.parentId == null) task.folderId else null,
            date = if (task.parentId == null) task.date else null,
            time = if (task.parentId == null && task.date != null) task.time else null,
            sortOrder = taskDao.nextSortOrder(),
            createdAt = clock.instant(),
          )
        )
      task.tagNames.forEach { tags.attach(id, it) }
      id
    }

  suspend fun rename(id: Long, title: String) = edit(id) { it.copy(title = title) }

  suspend fun setDescription(id: Long, description: String) = edit(id) { it.copy(description = description) }

  /** Clearing the date also clears the time: a time only means something on a day. */
  suspend fun schedule(id: Long, date: LocalDate?, time: LocalTime?) =
    edit(id) { it.copy(date = date, time = if (date == null) null else time) }

  suspend fun moveToFolder(id: Long, folderId: Long?) = edit(id) { it.copy(folderId = folderId) }

  /**
   * Marks a task done or not. With [completeSubtasks], its open subtasks are checked too. This never
   * decides on its own: callers ask the user first (see TaskCompletion).
   *
   * A task on a board follows along: done moves its card to the Done column, undone moves it from
   * Done back to the first column.
   */
  suspend fun setDone(id: Long, done: Boolean, completeSubtasks: Boolean = false) =
    db.withTransaction {
      val now = clock.instant()
      taskDao.setDone(id, done, if (done) now else null)
      if (done && completeSubtasks) taskDao.completeSubtasks(id, now)
      taskDao.get(id)?.boardColumnId?.let { syncColumn(id, it, done) }
    }

  private suspend fun syncColumn(taskId: Long, columnId: Long, done: Boolean) {
    val column = boardDao.getColumn(columnId) ?: return
    if (column.isDone == done) return
    val columns = boardDao.getColumns(column.boardId)
    val target = (if (done) columns.firstOrNull { it.isDone } else columns.firstOrNull { !it.isDone }) ?: return
    taskDao.place(taskId, target.id, taskDao.nextBoardPosition(target.id))
  }

  /**
   * Checks or unchecks a subtask. Returns true when this was the last open subtask of a parent that
   * is still open, so the caller can suggest finishing the parent.
   */
  suspend fun setSubtaskDone(id: Long, done: Boolean): Boolean =
    db.withTransaction {
      taskDao.setDone(id, done, if (done) clock.instant() else null)
      val parentId = taskDao.get(id)?.parentId ?: return@withTransaction false
      val parent = taskDao.get(parentId) ?: return@withTransaction false
      done && !parent.isDone && taskDao.getSubtasks(parentId).all { it.isDone }
    }

  /** Hides the task at once; [restore] undoes it and [purge] makes it final. */
  suspend fun softDelete(id: Long) = taskDao.markDeleted(id, clock.instant())

  suspend fun restore(id: Long) = taskDao.markDeleted(id, null)

  suspend fun purge(id: Long) = taskDao.purge(id)

  /** Removes anything still waiting for an Undo, e.g. after the app was closed mid-snackbar. */
  suspend fun purgeDeleted() = taskDao.purgeAll()

  suspend fun addComment(taskId: Long, body: String) {
    if (body.isBlank()) return
    commentDao.insert(CommentEntity(taskId = taskId, body = body.trim(), createdAt = clock.instant()))
  }

  suspend fun deleteComment(id: Long) = commentDao.delete(id)

  private suspend fun edit(id: Long, change: (TaskEntity) -> TaskEntity) {
    val current = taskDao.get(id) ?: return
    taskDao.update(change(current))
  }

  /** Resolves folder path, colour and tags for a stream of rows. */
  private fun summaries(rows: Flow<List<TaskRow>>): Flow<List<TaskSummary>> =
    combine(rows, tagDao.observeLinks(), folders.tree) { list, links, tree ->
      val tagsByTask = links.groupBy({ it.taskId }, { it.tag.toModel() })
      list.map { it.toSummary(tree, tagsByTask[it.task.id].orEmpty()) }
    }

  private fun TaskRow.toSummary(tree: FolderTree, tags: List<Tag>): TaskSummary {
    // A subtask lives wherever its parent lives.
    val folderId = task.folderId ?: parentFolderId
    return TaskSummary(
      id = task.id,
      title = task.title,
      parentId = task.parentId,
      parentTitle = parentTitle,
      folderId = folderId,
      folderPath = tree.pathOf(folderId),
      yarn = tree.yarnOf(folderId),
      date = task.date,
      time = task.time,
      isDone = task.isDone,
      hasDescription = task.description.isNotBlank(),
      tags = tags,
      subtaskTotal = subtaskCount,
      subtaskDone = subtaskDone,
      commentCount = commentCount,
      boardId = boardId,
      columnId = task.boardColumnId,
      boardName = boardName,
      columnName = columnName,
      noteCount = noteCount,
    )
  }
}

/** A LIKE pattern that matches [query] anywhere, with LIKE's wildcards escaped. */
fun likePattern(query: String): String =
  "%" + query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

