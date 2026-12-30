package com.dmitrykondar.lanabook.data

import androidx.room.withTransaction
import com.dmitrykondar.lanabook.data.local.BoardColumnEntity
import com.dmitrykondar.lanabook.data.local.BoardDao
import com.dmitrykondar.lanabook.data.local.BoardEntity
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.data.local.TaskDao
import com.dmitrykondar.lanabook.data.local.toModel
import com.dmitrykondar.lanabook.model.Board
import com.dmitrykondar.lanabook.model.BoardColumn
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class BoardSummary(val board: Board, val columns: List<BoardColumn>, val cardCount: Int)

/** A board with its columns and the cards in each, in order. */
data class BoardState(val board: Board, val columns: List<Pair<BoardColumn, List<TaskSummary>>>)

/** Why a column change was refused. */
enum class ColumnError {
  /** The Done column is part of the board's rules and can't be removed. */
  DONE_COLUMN,

  /** A board needs at least one column besides Done. */
  LAST_COLUMN,
}

/**
 * Kanban boards. Boards stand on their own (a task's folder doesn't matter); a top-level task can
 * sit in one column of one board. Each board has one Done column, always last, tied to the task's
 * done state in both directions.
 */
@Singleton
class BoardRepository
@Inject
constructor(
  private val db: LanabookDatabase,
  private val boardDao: BoardDao,
  private val taskDao: TaskDao,
  private val tasks: TaskRepository,
  private val clock: Clock,
) {
  val boards: Flow<List<BoardSummary>> =
    combine(boardDao.observeBoards(), boardDao.observeAllColumns(), boardDao.observeCounts()) { boards, columns, counts ->
      val byBoard = columns.groupBy { it.boardId }
      val countOf = counts.associate { it.boardId to it.count }
      boards.map { b -> BoardSummary(b.toModel(), byBoard[b.id].orEmpty().map { it.toModel() }, countOf[b.id] ?: 0) }
    }

  fun observe(boardId: Long): Flow<BoardState?> =
    combine(boardDao.observeBoard(boardId), boardDao.observeColumns(boardId), tasks.observeOnBoard(boardId)) { board, columns, cards ->
      board ?: return@combine null
      // Cards arrive sorted by position, so grouping keeps each column's order.
      val byColumn = cards.groupBy { it.columnId }
      BoardState(board.toModel(), columns.map { c -> c.toModel() to byColumn[c.id].orEmpty() })
    }

  /** Creates a board with To do, Doing and Done columns. */
  suspend fun create(name: String, yarn: Yarn?): Long =
    db.withTransaction {
      val id = boardDao.insertBoard(BoardEntity(name = name.trim(), yarn = yarn, sortOrder = boardDao.nextSortOrder(), createdAt = clock.instant()))
      boardDao.insertColumn(BoardColumnEntity(boardId = id, name = "To do", position = 0))
      boardDao.insertColumn(BoardColumnEntity(boardId = id, name = "Doing", position = 1))
      boardDao.insertColumn(BoardColumnEntity(boardId = id, name = "Done", position = 2, isDone = true))
      id
    }

  suspend fun edit(boardId: Long, name: String, yarn: Yarn?) {
    val board = boardDao.getBoard(boardId) ?: return
    boardDao.updateBoard(board.copy(name = name.trim(), yarn = yarn))
  }

  /** Deletes the board. Its tasks stay; they are just no longer on a board. */
  suspend fun delete(boardId: Long) = boardDao.deleteBoard(boardId)

  /** Adds a column just before Done. */
  suspend fun addColumn(boardId: Long, name: String) =
    db.withTransaction {
      val columns = boardDao.getColumns(boardId)
      val done = columns.firstOrNull { it.isDone }
      val position = done?.position ?: columns.size
      boardDao.insertColumn(BoardColumnEntity(boardId = boardId, name = name.trim(), position = position))
      if (done != null) boardDao.updateColumns(done.copy(position = position + 1))
    }

  suspend fun renameColumn(columnId: Long, name: String) {
    val column = boardDao.getColumn(columnId) ?: return
    boardDao.updateColumns(column.copy(name = name.trim()))
  }

  /** Moves a column left (-1) or right (+1) among the other non-Done columns. Done stays last. */
  suspend fun moveColumn(columnId: Long, delta: Int) =
    db.withTransaction {
      val column = boardDao.getColumn(columnId) ?: return@withTransaction
      if (column.isDone) return@withTransaction
      val normal = boardDao.getColumns(column.boardId).filter { !it.isDone }
      val i = normal.indexOfFirst { it.id == columnId }
      val j = i + delta
      if (j !in normal.indices) return@withTransaction
      val other = normal[j]
      boardDao.updateColumns(column.copy(position = other.position), other.copy(position = column.position))
    }

  /** Deletes a column; its cards move to the first remaining column. */
  suspend fun deleteColumn(columnId: Long): ColumnError? =
    db.withTransaction {
      val column = boardDao.getColumn(columnId) ?: return@withTransaction null
      if (column.isDone) return@withTransaction ColumnError.DONE_COLUMN
      val others = boardDao.getColumns(column.boardId).filter { !it.isDone && it.id != columnId }
      val target = others.firstOrNull() ?: return@withTransaction ColumnError.LAST_COLUMN
      var next = taskDao.nextBoardPosition(target.id)
      taskDao.getInColumn(columnId).forEach { taskDao.place(it.id, target.id, next++) }
      boardDao.deleteColumn(columnId)
      null
    }

  /** Puts a task on a board: done tasks go to Done, open ones to the first column. */
  suspend fun place(taskId: Long, boardId: Long) =
    db.withTransaction {
      val task = taskDao.get(taskId) ?: return@withTransaction
      if (task.parentId != null) return@withTransaction
      val columns = boardDao.getColumns(boardId)
      val target = (if (task.isDone) columns.firstOrNull { it.isDone } else columns.firstOrNull { !it.isDone }) ?: return@withTransaction
      taskDao.place(taskId, target.id, taskDao.nextBoardPosition(target.id))
    }

  suspend fun removeFromBoard(taskId: Long) = taskDao.place(taskId, null, 0)

  /**
   * Moves a card to [columnId], at the end (or the top with [toTop]). Into Done marks the task done
   * (with [completeSubtasks] deciding about open subtasks); out of Done reopens it.
   */
  suspend fun moveCard(taskId: Long, columnId: Long, completeSubtasks: Boolean = false, toTop: Boolean = false) =
    db.withTransaction {
      val task = taskDao.get(taskId) ?: return@withTransaction
      val column = boardDao.getColumn(columnId) ?: return@withTransaction
      val position = if (toTop) taskDao.firstBoardPosition(columnId) else taskDao.nextBoardPosition(columnId)
      taskDao.place(taskId, columnId, position)
      val now = clock.instant()
      when {
        column.isDone && !task.isDone -> {
          taskDao.setDone(taskId, true, now)
          if (completeSubtasks) taskDao.completeSubtasks(taskId, now)
        }
        !column.isDone && task.isDone -> taskDao.setDone(taskId, false, null)
      }
    }

  /** Creates a new task straight onto a column. */
  suspend fun addCard(columnId: Long, title: String): Long? {
    if (title.isBlank()) return null
    val id = tasks.add(NewTask(title = title))
    moveCard(id, columnId)
    return id
  }
}
