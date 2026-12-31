package com.dmitrykondar.lanabook.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.dmitrykondar.lanabook.model.Board
import com.dmitrykondar.lanabook.model.BoardColumn
import com.dmitrykondar.lanabook.model.Comment
import com.dmitrykondar.lanabook.model.Folder
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskDetail
import com.dmitrykondar.lanabook.model.Yarn
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@Entity(
  tableName = "folders",
  foreignKeys = [ForeignKey(FolderEntity::class, ["id"], ["parent_id"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("parent_id")],
)
data class FolderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  @ColumnInfo(name = "parent_id") val parentId: Long?,
  val yarn: Yarn?,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
  @ColumnInfo(name = "created_at") val createdAt: Instant = Instant.now(),
)

/**
 * Tasks and subtasks share this table. A subtask has [parentId] set and no folder or date of its
 * own. Deleting is two-step: [deletedAt] hides the task (so Undo can bring it back), then a purge
 * removes it.
 */
@Entity(
  tableName = "tasks",
  foreignKeys =
    [
      ForeignKey(TaskEntity::class, ["id"], ["parent_id"], onDelete = ForeignKey.CASCADE),
      ForeignKey(FolderEntity::class, ["id"], ["folder_id"], onDelete = ForeignKey.SET_NULL),
      ForeignKey(BoardColumnEntity::class, ["id"], ["board_column_id"], onDelete = ForeignKey.SET_NULL),
    ],
  indices = [Index("parent_id"), Index("folder_id"), Index("date"), Index("board_column_id")],
)
data class TaskEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val description: String = "",
  @ColumnInfo(name = "parent_id") val parentId: Long? = null,
  @ColumnInfo(name = "folder_id") val folderId: Long? = null,
  val date: LocalDate? = null,
  val time: LocalTime? = null,
  @ColumnInfo(name = "is_done") val isDone: Boolean = false,
  @ColumnInfo(name = "done_at") val doneAt: Instant? = null,
  @ColumnInfo(name = "deleted_at") val deletedAt: Instant? = null,
  @ColumnInfo(name = "sort_order") val sortOrder: Long = 0,
  @ColumnInfo(name = "created_at") val createdAt: Instant = Instant.now(),
  /** The kanban column this task sits in, if it is on a board. Only top-level tasks go on boards. */
  @ColumnInfo(name = "board_column_id") val boardColumnId: Long? = null,
  /** Order within its column. */
  @ColumnInfo(name = "board_position", defaultValue = "0") val boardPosition: Long = 0,
)

/** A kanban board. Boards stand on their own: a task's folder and its board are independent. */
@Entity(tableName = "boards")
data class BoardEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val yarn: Yarn?,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
  @ColumnInfo(name = "created_at") val createdAt: Instant = Instant.now(),
)

/**
 * A column on a board. Each board has exactly one [isDone] column, kept last: cards in it are done
 * tasks, and the task's done state and this column move together.
 */
@Entity(
  tableName = "board_columns",
  foreignKeys = [ForeignKey(BoardEntity::class, ["id"], ["board_id"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("board_id")],
)
data class BoardColumnEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "board_id") val boardId: Long,
  val name: String,
  val position: Int,
  @ColumnInfo(name = "is_done") val isDone: Boolean = false,
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val yarn: Yarn? = null)

@Entity(
  tableName = "task_tags",
  primaryKeys = ["task_id", "tag_id"],
  foreignKeys =
    [
      ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.CASCADE),
      ForeignKey(TagEntity::class, ["id"], ["tag_id"], onDelete = ForeignKey.CASCADE),
    ],
  indices = [Index("tag_id")],
)
data class TaskTagEntity(@ColumnInfo(name = "task_id") val taskId: Long, @ColumnInfo(name = "tag_id") val tagId: Long)

@Entity(
  tableName = "comments",
  foreignKeys = [ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("task_id")],
)
data class CommentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "task_id") val taskId: Long,
  val body: String,
  @ColumnInfo(name = "created_at") val createdAt: Instant = Instant.now(),
)

/**
 * Links a note to a task (or subtask). Many-to-many: a note can sit on several tasks and a task can
 * have several notes. Notes still live on their own; deleting either side only removes the link.
 */
@Entity(
  tableName = "task_notes",
  primaryKeys = ["task_id", "note_id"],
  foreignKeys =
    [
      ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.CASCADE),
      ForeignKey(NoteEntity::class, ["id"], ["note_id"], onDelete = ForeignKey.CASCADE),
    ],
  indices = [Index("note_id")],
)
data class TaskNoteEntity(@ColumnInfo(name = "task_id") val taskId: Long, @ColumnInfo(name = "note_id") val noteId: Long)

/** Notes and day pages. A day page has [kind] DAY_PAGE and a unique [date]; it never sits in a folder. */
@Entity(
  tableName = "notes",
  foreignKeys = [ForeignKey(FolderEntity::class, ["id"], ["folder_id"], onDelete = ForeignKey.SET_NULL)],
  indices = [Index("folder_id"), Index(value = ["date"], unique = true)],
)
data class NoteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val body: String,
  @ColumnInfo(name = "folder_id") val folderId: Long? = null,
  val kind: NoteKind = NoteKind.NOTE,
  val date: LocalDate? = null,
  val pinned: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Instant = Instant.now(),
  @ColumnInfo(name = "updated_at") val updatedAt: Instant = Instant.now(),
)

/** A task row plus the counts and parent details lists need. See [TaskDao.TASK_ROW]. */
data class TaskRow(
  @Embedded val task: TaskEntity,
  val subtaskCount: Int,
  val subtaskDone: Int,
  val commentCount: Int,
  val noteCount: Int,
  val parentTitle: String?,
  val parentFolderId: Long?,
  val boardId: Long?,
  val boardName: String?,
  val columnName: String?,
)

/** How many live cards each board holds. */
data class BoardCount(val boardId: Long, val count: Int)

/** One (task, tag) pair, for attaching tags to many rows at once. */
data class TaskTagLink(val taskId: Long, @Embedded val tag: TagEntity)

fun FolderEntity.toModel() = Folder(id, name, parentId, yarn, sortOrder)

fun TagEntity.toModel() = Tag(id, name, yarn)

fun TaskEntity.toDetail() = TaskDetail(id, title, description, parentId, folderId, date, time, isDone, createdAt)

fun CommentEntity.toModel() = Comment(id, taskId, body, createdAt)

fun BoardEntity.toModel() = Board(id, name, yarn, sortOrder)

fun BoardColumnEntity.toModel() = BoardColumn(id, boardId, name, position, isDone)

fun NoteEntity.toModel() = Note(id, title, body, folderId, kind, date, pinned, updatedAt)
