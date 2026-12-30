package com.dmitrykondar.lanabook.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Kanban rules, against a real in-memory SQLite database. */
class BoardRepositoryTest {
  private val clock = Clock.fixed(LocalDate.of(2026, 12, 28).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
  private lateinit var db: LanabookDatabase
  private lateinit var tasks: TaskRepository
  private lateinit var boards: BoardRepository

  @Before
  fun setUp() {
    db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LanabookDatabase::class.java).build()
    val folders = FolderRepository(db, db.folderDao(), db.taskDao(), db.noteDao())
    val tags = TagRepository(db, db.tagDao())
    tasks = TaskRepository(db, db.taskDao(), db.tagDao(), db.boardDao(), db.commentDao(), folders, tags, clock)
    boards = BoardRepository(db, db.boardDao(), db.taskDao(), tasks, clock)
  }

  @After
  fun tearDown() {
    db.close()
  }

  private suspend fun state(id: Long) = boards.observe(id).first()!!

  private suspend fun titlesByColumn(id: Long) = state(id).columns.associate { (c, cards) -> c.name to cards.map { it.title } }

  @Test
  fun aNewBoardHasToDoDoingAndALastDoneColumn() = runTest {
    val id = boards.create("Renovation", null)
    val columns = state(id).columns.map { it.first }
    assertEquals(listOf("To do", "Doing", "Done"), columns.map { it.name })
    assertEquals(listOf(false, false, true), columns.map { it.isDone })
  }

  @Test
  fun placingPutsOpenTasksFirstAndDoneTasksInDone() = runTest {
    val board = boards.create("Renovation", null)
    val paint = tasks.add(NewTask("Paint the hall"))
    val tiles = tasks.add(NewTask("Order tiles"))
    tasks.setDone(tiles, true)

    boards.place(paint, board)
    boards.place(tiles, board)

    assertEquals(mapOf("To do" to listOf("Paint the hall"), "Doing" to emptyList(), "Done" to listOf("Order tiles")), titlesByColumn(board))
  }

  @Test
  fun movingIntoDoneChecksTheTaskAndOutOfDoneReopensIt() = runTest {
    val board = boards.create("Renovation", null)
    val (todo, _, done) = state(board).columns.map { it.first }
    val paint = tasks.add(NewTask("Paint the hall"))
    boards.place(paint, board)

    boards.moveCard(paint, done.id)
    assertTrue(tasks.observeDetail(paint).first()!!.isDone)

    boards.moveCard(paint, todo.id)
    assertFalse(tasks.observeDetail(paint).first()!!.isDone)
  }

  @Test
  fun checkingATaskElsewhereMovesItsCard() = runTest {
    val board = boards.create("Renovation", null)
    val doing = state(board).columns[1].first
    val paint = tasks.add(NewTask("Paint the hall"))
    boards.place(paint, board)
    boards.moveCard(paint, doing.id)

    tasks.setDone(paint, true)
    assertEquals(listOf("Paint the hall"), titlesByColumn(board)["Done"])

    // Reopening goes back to the first column, not where it was before.
    tasks.setDone(paint, false)
    assertEquals(listOf("Paint the hall"), titlesByColumn(board)["To do"])
  }

  @Test
  fun movingIntoDoneCanFinishOpenSubtasks() = runTest {
    val board = boards.create("Trip", null)
    val done = state(board).columns.last().first
    val pack = tasks.add(NewTask("Pack"))
    tasks.add(NewTask("Socks", parentId = pack))
    boards.place(pack, board)

    boards.moveCard(pack, done.id, completeSubtasks = true)
    assertTrue(tasks.observeSubtasks(pack).first().all { it.isDone })
  }

  @Test
  fun cardsKeepTheirOrderAndCanGoToTheTop() = runTest {
    val board = boards.create("Board", null)
    val todo = state(board).columns.first().first
    val a = boards.addCard(todo.id, "A")!!
    boards.addCard(todo.id, "B")
    val c = boards.addCard(todo.id, "C")!!
    assertEquals(listOf("A", "B", "C"), titlesByColumn(board)["To do"])

    boards.moveCard(c, todo.id, toTop = true)
    assertEquals(listOf("C", "A", "B"), titlesByColumn(board)["To do"])
    assertEquals(board, tasks.observeAll().first().single { it.id == a }.boardId)
  }

  @Test
  fun columnsAreAddedBeforeDoneAndReorderedAroundIt() = runTest {
    val board = boards.create("Board", null)
    boards.addColumn(board, "Review")
    assertEquals(listOf("To do", "Doing", "Review", "Done"), state(board).columns.map { it.first.name })

    val review = state(board).columns[2].first
    boards.moveColumn(review.id, -1)
    assertEquals(listOf("To do", "Review", "Doing", "Done"), state(board).columns.map { it.first.name })
    // Done can't be passed: moving right from the last normal column does nothing.
    val doing = state(board).columns[2].first
    boards.moveColumn(doing.id, +1)
    assertEquals("Done", state(board).columns.last().first.name)
  }

  @Test
  fun deletingAColumnMovesItsCardsAndDoneCannotBeDeleted() = runTest {
    val board = boards.create("Board", null)
    val (todo, doing, done) = state(board).columns.map { it.first }
    boards.addCard(doing.id, "In progress")

    assertEquals(ColumnError.DONE_COLUMN, boards.deleteColumn(done.id))
    assertNull(boards.deleteColumn(doing.id))
    assertEquals(mapOf("To do" to listOf("In progress"), "Done" to emptyList()), titlesByColumn(board))
    assertEquals(ColumnError.LAST_COLUMN, boards.deleteColumn(todo.id))
  }

  @Test
  fun deletingABoardKeepsItsTasks() = runTest {
    val board = boards.create("Board", null)
    val id = boards.addCard(state(board).columns.first().first.id, "Keep me")!!

    boards.delete(board)

    val task = tasks.observeAll().first().single { it.id == id }
    assertNull(task.boardId)
    assertEquals(emptyList<BoardSummary>(), boards.boards.first())
  }

  @Test
  fun subtasksCannotGoOnABoard() = runTest {
    val board = boards.create("Board", null)
    val parent = tasks.add(NewTask("Parent"))
    val sub = tasks.add(NewTask("Sub", parentId = parent))
    boards.place(sub, board)
    assertEquals(0, boards.boards.first().single().cardCount)
  }
}
