package com.dmitrykondar.lanabook.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
  @Query("SELECT * FROM folders") fun observeAll(): Flow<List<FolderEntity>>

  @Query("SELECT * FROM folders") suspend fun getAll(): List<FolderEntity>

  @Insert suspend fun insert(folder: FolderEntity): Long

  @Update suspend fun update(folder: FolderEntity)

  @Query("DELETE FROM folders WHERE id = :id") suspend fun delete(id: Long)

  @Query("UPDATE folders SET parent_id = :newParent WHERE parent_id = :oldParent")
  suspend fun reparentChildren(oldParent: Long, newParent: Long?)

  @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM folders WHERE parent_id IS :parentId")
  suspend fun nextSortOrder(parentId: Long?): Int
}

@Dao
interface TaskDao {
  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id IS NULL AND (t.date = :date OR (t.date < :date AND t.is_done = 0))")
  fun observeDay(date: LocalDate): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id IS NULL AND t.date BETWEEN :from AND :to")
  fun observeRange(from: LocalDate, to: LocalDate): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id IS NULL AND t.date IS NULL AND t.is_done = 0")
  fun observeInbox(): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id IS NULL AND t.folder_id = :folderId")
  fun observeInFolder(folderId: Long): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id = :parentId")
  fun observeSubtasks(parentId: Long): Flow<List<TaskRow>>

  /** Text search over titles, descriptions and comments. [pattern] is a LIKE pattern. */
  @Query(
    "$TASK_ROW WHERE $ALIVE AND (t.title LIKE :pattern ESCAPE '\\' OR t.description LIKE :pattern ESCAPE '\\' " +
      "OR t.id IN (SELECT c.task_id FROM comments c WHERE c.body LIKE :pattern ESCAPE '\\'))"
  )
  fun search(pattern: String): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE") fun observeAllAlive(): Flow<List<TaskRow>>

  @Query("SELECT * FROM tasks WHERE id = :id") fun observe(id: Long): Flow<TaskEntity?>

  @Query("SELECT * FROM tasks WHERE id = :id") suspend fun get(id: Long): TaskEntity?

  @Query("SELECT * FROM tasks WHERE parent_id = :parentId AND deleted_at IS NULL")
  suspend fun getSubtasks(parentId: Long): List<TaskEntity>

  @Insert suspend fun insert(task: TaskEntity): Long

  @Update suspend fun update(task: TaskEntity)

  @Query("UPDATE tasks SET is_done = :done, done_at = :at WHERE id = :id")
  suspend fun setDone(id: Long, done: Boolean, at: Instant?)

  @Query("UPDATE tasks SET is_done = 1, done_at = :at WHERE parent_id = :parentId AND is_done = 0")
  suspend fun completeSubtasks(parentId: Long, at: Instant)

  @Query("UPDATE tasks SET deleted_at = :at WHERE id = :id") suspend fun markDeleted(id: Long, at: Instant?)

  @Query("DELETE FROM tasks WHERE id = :id AND deleted_at IS NOT NULL") suspend fun purge(id: Long)

  @Query("DELETE FROM tasks WHERE deleted_at IS NOT NULL") suspend fun purgeAll()

  @Query("UPDATE tasks SET folder_id = :newFolder WHERE folder_id = :oldFolder")
  suspend fun moveFolderContents(oldFolder: Long, newFolder: Long?)

  @Query("DELETE FROM tasks WHERE folder_id IN (:folderIds)") suspend fun deleteInFolders(folderIds: List<Long>)

  @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM tasks") suspend fun nextSortOrder(): Long

  /** Live tasks and subtasks a note is attached to. */
  @Query("$TASK_ROW WHERE $ALIVE AND t.id IN (SELECT tn.task_id FROM task_notes tn WHERE tn.note_id = :noteId)")
  fun observeForNote(noteId: Long): Flow<List<TaskRow>>

  @Query("$TASK_ROW WHERE $ALIVE AND bc.board_id = :boardId ORDER BY t.board_position")
  fun observeOnBoard(boardId: Long): Flow<List<TaskRow>>

  /** Open top-level tasks that are on no board yet, for "add existing task". */
  @Query("$TASK_ROW WHERE $ALIVE AND t.parent_id IS NULL AND t.board_column_id IS NULL AND t.is_done = 0")
  fun observeOffBoard(): Flow<List<TaskRow>>

  @Query("UPDATE tasks SET board_column_id = :columnId, board_position = :position WHERE id = :taskId")
  suspend fun place(taskId: Long, columnId: Long?, position: Long)

  @Query("SELECT COALESCE(MAX(board_position), -1) + 1 FROM tasks WHERE board_column_id = :columnId")
  suspend fun nextBoardPosition(columnId: Long): Long

  @Query("SELECT COALESCE(MIN(board_position), 1) - 1 FROM tasks WHERE board_column_id = :columnId")
  suspend fun firstBoardPosition(columnId: Long): Long

  @Query("SELECT * FROM tasks WHERE board_column_id = :columnId ORDER BY board_position")
  suspend fun getInColumn(columnId: Long): List<TaskEntity>

  companion object {
    /** Every list query selects this shape so rows can show counts and their parent. */
    const val TASK_ROW =
      "SELECT t.*, " +
        "(SELECT COUNT(*) FROM tasks s WHERE s.parent_id = t.id AND s.deleted_at IS NULL) AS subtaskCount, " +
        "(SELECT COUNT(*) FROM tasks s WHERE s.parent_id = t.id AND s.deleted_at IS NULL AND s.is_done = 1) AS subtaskDone, " +
        "(SELECT COUNT(*) FROM comments c WHERE c.task_id = t.id) AS commentCount, " +
        "(SELECT COUNT(*) FROM task_notes tn WHERE tn.task_id = t.id) AS noteCount, " +
        "p.title AS parentTitle, p.folder_id AS parentFolderId, " +
        "bc.board_id AS boardId, b.name AS boardName, bc.name AS columnName " +
        "FROM tasks t LEFT JOIN tasks p ON p.id = t.parent_id " +
        "LEFT JOIN board_columns bc ON bc.id = t.board_column_id LEFT JOIN boards b ON b.id = bc.board_id"

    /** Hidden while a delete can still be undone, including subtasks of a deleted task. */
    const val ALIVE = "t.deleted_at IS NULL AND (p.id IS NULL OR p.deleted_at IS NULL)"
  }
}

@Dao
interface TagDao {
  @Query("SELECT * FROM tags ORDER BY name") fun observeAll(): Flow<List<TagEntity>>

  @Query("SELECT tt.task_id AS taskId, tg.* FROM task_tags tt JOIN tags tg ON tg.id = tt.tag_id ORDER BY tg.name")
  fun observeLinks(): Flow<List<TaskTagLink>>

  /** How many live tasks and subtasks use each tag. */
  @Query(
    "SELECT tt.tag_id FROM task_tags tt JOIN tasks t ON t.id = tt.task_id WHERE t.deleted_at IS NULL"
  )
  fun observeUsage(): Flow<List<Long>>

  @Query("SELECT * FROM tags WHERE name = :name") suspend fun findByName(name: String): TagEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(tag: TagEntity): Long

  @Update suspend fun update(tag: TagEntity)

  @Query("DELETE FROM tags WHERE id = :id") suspend fun delete(id: Long)

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun link(link: TaskTagEntity)

  @Query("DELETE FROM task_tags WHERE task_id = :taskId AND tag_id = :tagId") suspend fun unlink(taskId: Long, tagId: Long)

  /** Moves every use of tag [from] onto tag [into]. */
  @Query("INSERT OR IGNORE INTO task_tags (task_id, tag_id) SELECT task_id, :into FROM task_tags WHERE tag_id = :from")
  suspend fun relink(from: Long, into: Long)

  @Query("SELECT * FROM tags WHERE id = :id") suspend fun get(id: Long): TagEntity?

  @Query("SELECT * FROM tags WHERE name LIKE :pattern ESCAPE '\\' ORDER BY name") fun search(pattern: String): Flow<List<TagEntity>>
}

@Dao
interface CommentDao {
  @Query("SELECT * FROM comments WHERE task_id = :taskId ORDER BY created_at")
  fun observeFor(taskId: Long): Flow<List<CommentEntity>>

  @Insert suspend fun insert(comment: CommentEntity): Long

  @Query("DELETE FROM comments WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface NoteDao {
  @Query("SELECT * FROM notes ORDER BY pinned DESC, updated_at DESC") fun observeAll(): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes WHERE folder_id = :folderId ORDER BY pinned DESC, updated_at DESC")
  fun observeInFolder(folderId: Long): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes WHERE id = :id") fun observe(id: Long): Flow<NoteEntity?>

  @Query("SELECT * FROM notes WHERE id = :id") suspend fun get(id: Long): NoteEntity?

  @Query("SELECT * FROM notes WHERE kind = 'DAY_PAGE' AND date = :date") fun observeDayPage(date: LocalDate): Flow<NoteEntity?>

  @Query("SELECT * FROM notes WHERE kind = 'DAY_PAGE' AND date = :date") suspend fun getDayPage(date: LocalDate): NoteEntity?

  @Query(
    "SELECT * FROM notes WHERE title LIKE :pattern ESCAPE '\\' OR body LIKE :pattern ESCAPE '\\' ORDER BY updated_at DESC"
  )
  fun search(pattern: String): Flow<List<NoteEntity>>

  @Insert suspend fun insert(note: NoteEntity): Long

  @Update suspend fun update(note: NoteEntity)

  @Query("DELETE FROM notes WHERE id = :id") suspend fun delete(id: Long)

  @Query(
    "SELECT n.* FROM notes n JOIN task_notes tn ON tn.note_id = n.id WHERE tn.task_id = :taskId ORDER BY n.updated_at DESC"
  )
  fun observeForTask(taskId: Long): Flow<List<NoteEntity>>

  @Query("SELECT task_id FROM task_notes WHERE note_id = :noteId") suspend fun taskIdsFor(noteId: Long): List<Long>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun link(link: TaskNoteEntity)

  @Query("DELETE FROM task_notes WHERE task_id = :taskId AND note_id = :noteId") suspend fun unlink(taskId: Long, noteId: Long)

  @Query("UPDATE notes SET folder_id = :newFolder WHERE folder_id = :oldFolder")
  suspend fun moveFolderContents(oldFolder: Long, newFolder: Long?)

  @Query("DELETE FROM notes WHERE folder_id IN (:folderIds)") suspend fun deleteInFolders(folderIds: List<Long>)
}

@Dao
interface BoardDao {
  @Query("SELECT * FROM boards ORDER BY sort_order, name") fun observeBoards(): Flow<List<BoardEntity>>

  @Query("SELECT * FROM boards WHERE id = :id") fun observeBoard(id: Long): Flow<BoardEntity?>

  @Query("SELECT * FROM boards WHERE id = :id") suspend fun getBoard(id: Long): BoardEntity?

  @Query("SELECT * FROM board_columns ORDER BY board_id, position") fun observeAllColumns(): Flow<List<BoardColumnEntity>>

  @Query("SELECT * FROM board_columns WHERE board_id = :boardId ORDER BY position")
  fun observeColumns(boardId: Long): Flow<List<BoardColumnEntity>>

  @Query("SELECT * FROM board_columns WHERE board_id = :boardId ORDER BY position")
  suspend fun getColumns(boardId: Long): List<BoardColumnEntity>

  @Query("SELECT * FROM board_columns WHERE id = :id") suspend fun getColumn(id: Long): BoardColumnEntity?

  @Query(
    "SELECT bc.board_id AS boardId, COUNT(*) AS count FROM tasks t JOIN board_columns bc ON bc.id = t.board_column_id " +
      "WHERE t.deleted_at IS NULL GROUP BY bc.board_id"
  )
  fun observeCounts(): Flow<List<BoardCount>>

  @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM boards") suspend fun nextSortOrder(): Int

  @Insert suspend fun insertBoard(board: BoardEntity): Long

  @Update suspend fun updateBoard(board: BoardEntity)

  @Query("DELETE FROM boards WHERE id = :id") suspend fun deleteBoard(id: Long)

  @Insert suspend fun insertColumn(column: BoardColumnEntity): Long

  @Update suspend fun updateColumns(vararg columns: BoardColumnEntity)

  @Query("DELETE FROM board_columns WHERE id = :id") suspend fun deleteColumn(id: Long)
}
