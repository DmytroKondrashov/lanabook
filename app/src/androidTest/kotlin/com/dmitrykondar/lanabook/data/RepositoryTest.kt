package com.dmitrykondar.lanabook.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dmitrykondar.lanabook.data.local.LanabookDatabase
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.Yarn
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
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

/** The business rules, run against a real in-memory SQLite database on the device. */
class RepositoryTest {
  private val today = LocalDate.of(2026, 12, 27)
  private val clock = Clock.fixed(today.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
  private lateinit var db: LanabookDatabase
  private lateinit var folders: FolderRepository
  private lateinit var tags: TagRepository
  private lateinit var tasks: TaskRepository
  private lateinit var notes: NoteRepository
  private lateinit var search: SearchRepository

  @Before
  fun setUp() {
    db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LanabookDatabase::class.java).build()
    folders = FolderRepository(db, db.folderDao(), db.taskDao(), db.noteDao())
    tags = TagRepository(db, db.tagDao())
    tasks = TaskRepository(db, db.taskDao(), db.tagDao(), db.boardDao(), db.commentDao(), folders, tags, clock)
    notes = NoteRepository(db.noteDao(), clock)
    search = SearchRepository(tasks, notes, folders, tags)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun todayHoldsTodaysTasksAndOpenOverdueOnes() = runTest {
    tasks.add(NewTask("Today, timed", date = today, time = LocalTime.of(9, 0)))
    tasks.add(NewTask("Today, anytime", date = today))
    tasks.add(NewTask("Overdue, open", date = today.minusDays(2)))
    val doneOverdue = tasks.add(NewTask("Overdue, done", date = today.minusDays(1)))
    tasks.setDone(doneOverdue, true)
    tasks.add(NewTask("Tomorrow", date = today.plusDays(1)))
    tasks.add(NewTask("Inbox"))

    val titles = tasks.observeDay(today).first().map { it.title }.toSet()
    assertEquals(setOf("Today, timed", "Today, anytime", "Overdue, open"), titles)
    assertEquals(listOf("Inbox"), tasks.observeInbox().first().map { it.title })
  }

  @Test
  fun subtasksCountUpAndTheLastOneSuggestsFinishing() = runTest {
    val parent = tasks.add(NewTask("Gift list", date = today))
    val a = tasks.add(NewTask("Scarf", parentId = parent, date = today))
    val b = tasks.add(NewTask("Chess set", parentId = parent))

    assertFalse(tasks.setSubtaskDone(a, true))
    val row = tasks.observeDay(today).first().single()
    assertEquals(2, row.subtaskTotal)
    assertEquals(1, row.subtaskDone)
    // Subtasks never get their own day, even if one was passed in.
    assertNull(tasks.observeSubtasks(parent).first().first { it.id == a }.date)

    assertTrue(tasks.setSubtaskDone(b, true))
    // Suggesting is all it does: the parent is still open.
    assertFalse(tasks.observeDay(today).first().single().isDone)
  }

  @Test
  fun finishingAParentCanCheckTheRest() = runTest {
    val parent = tasks.add(NewTask("Pack", date = today))
    tasks.add(NewTask("Socks", parentId = parent))
    tasks.add(NewTask("Charger", parentId = parent))

    tasks.setDone(parent, done = true, completeSubtasks = true)
    assertTrue(tasks.observeSubtasks(parent).first().all { it.isDone })
  }

  @Test
  fun deleteHidesAtOnceAndUndoBringsItBack() = runTest {
    val parent = tasks.add(NewTask("Plan trip"))
    tasks.add(NewTask("Book train", parentId = parent))

    tasks.softDelete(parent)
    assertEquals(emptyList<Any>(), tasks.observeAll().first())

    tasks.restore(parent)
    assertEquals(2, tasks.observeAll().first().size)

    tasks.softDelete(parent)
    tasks.purge(parent)
    tasks.restore(parent)
    // Purged for good, subtasks included.
    assertEquals(emptyList<Any>(), tasks.observeAll().first())
  }

  @Test
  fun deletingAFolderCanKeepItsContents() = runTest {
    val home = folders.create("Home", null, Yarn.SAGE)
    val gifts = folders.create("Gifts", home, null)
    val t = tasks.add(NewTask("Water plants", folderId = home))
    val n = notes.create("Recipes", folderId = home)

    folders.delete(home, FolderDeleteMode.MOVE_CONTENTS_UP)

    val tree = folders.tree.first()
    assertNull(tree[home])
    assertNull(tree[gifts]!!.parentId)
    assertNull(tasks.observeAll().first().single { it.id == t }.folderId)
    assertNull(notes.observe(n).first()!!.folderId)
  }

  @Test
  fun deletingAFolderCanDeleteEverythingInside() = runTest {
    val home = folders.create("Home", null, null)
    val gifts = folders.create("Gifts", home, null)
    val work = folders.create("Work", null, null)
    tasks.add(NewTask("In home", folderId = home))
    tasks.add(NewTask("In gifts", folderId = gifts))
    tasks.add(NewTask("In work", folderId = work))
    notes.create("Gift ideas", folderId = gifts)

    folders.delete(home, FolderDeleteMode.DELETE_CONTENTS)

    assertEquals(listOf("Work"), folders.tree.first().flatten().map { it.folder.name })
    assertEquals(listOf("In work"), tasks.observeAll().first().map { it.title })
    assertEquals(emptyList<Any>(), notes.all.first())
  }

  @Test
  fun foldersCannotMoveIntoTheirOwnSubfolders() = runTest {
    val home = folders.create("Home", null, null)
    val gifts = folders.create("Gifts", home, null)
    val work = folders.create("Work", null, null)

    assertFalse(folders.move(home, gifts))
    assertTrue(folders.move(gifts, work))
    assertEquals("Work › Gifts", folders.tree.first().pathOf(gifts))
  }

  @Test
  fun typedPathsCreateMissingFoldersOnce() = runTest {
    val id = folders.ensurePath("Home/Gifts")
    assertEquals(id, folders.ensurePath("home/gifts"))
    assertEquals(listOf("Home", "Gifts"), folders.tree.first().flatten().map { it.folder.name })
    // New top-level folders take a colour; subfolders inherit it.
    val tree = folders.tree.first()
    assertNull(tree[id!!]!!.yarn)
    assertEquals(tree.yarnOf(tree[id]!!.parentId), tree.yarnOf(id))
  }

  @Test
  fun renamingATagOntoAnotherMergesThem() = runTest {
    val a = tasks.add(NewTask("Call grandma", tagNames = listOf("calls")))
    val b = tasks.add(NewTask("Call bank", tagNames = listOf("Phone")))
    val phone = tags.all.first().single { it.name == "phone" }

    tags.rename(phone.id, "#Calls")

    assertEquals(listOf("calls"), tags.all.first().map { it.name })
    assertEquals(listOf("calls"), tasks.observeTags(a).first().map { it.name })
    assertEquals(listOf("calls"), tasks.observeTags(b).first().map { it.name })
  }

  @Test
  fun searchFindsCommentsAndRespectsTheFolderFilter() = runTest {
    val home = folders.create("Home", null, null)
    val work = folders.create("Work", null, null)
    val t = tasks.add(NewTask("Gift list", folderId = home))
    tasks.addComment(t, "Photo book ordered")
    tasks.add(NewTask("Photo shoot", folderId = work))

    val all = search.search("photo", SearchFilters()).first()
    assertEquals(setOf("Gift list", "Photo shoot"), all.tasks.map { it.title }.toSet())

    val inHome = search.search("photo", SearchFilters(folderId = home)).first()
    assertEquals(listOf("Gift list"), inHome.tasks.map { it.title })
  }

  @Test
  fun aDayPageExistsOnlyWhileItHasText() = runTest {
    notes.saveDayPage(today, "   ")
    assertNull(notes.observeDayPage(today).first())

    notes.saveDayPage(today, "Slow Sunday.")
    val page = notes.observeDayPage(today).first()!!
    assertEquals(NoteKind.DAY_PAGE, page.kind)
    // Day pages stay out of folders.
    notes.moveToFolder(page.id, folders.create("Home", null, null))
    assertNull(notes.observeDayPage(today).first()!!.folderId)

    notes.saveDayPage(today, "")
    assertNull(notes.observeDayPage(today).first())
  }

  @Test
  fun notesAttachToManyTasksAndStayWhenUnlinked() = runTest {
    val trip = folders.create("Trip", null, null)
    val book = tasks.add(NewTask("Book the train", folderId = trip))
    val pack = tasks.add(NewTask("Pack"))
    val ideas = notes.createForTask(book, folderId = trip)
    notes.update(ideas, "Lviv ideas", "Coffee at the old market")
    notes.attach(pack, ideas)

    assertEquals(listOf("Lviv ideas"), notes.observeForTask(book).first().map { it.title })
    assertEquals(setOf("Book the train", "Pack"), tasks.observeForNote(ideas).first().map { it.title }.toSet())
    // A note created from a task is filed with it.
    assertEquals(trip, notes.observe(ideas).first()!!.folderId)
    assertEquals(1, tasks.observeAll().first().single { it.id == book }.noteCount)

    notes.detach(book, ideas)
    assertEquals(emptyList<Any>(), notes.observeForTask(book).first())
    assertEquals(listOf("Pack"), tasks.observeForNote(ideas).first().map { it.title })
  }

  @Test
  fun deletingEitherSideOnlyRemovesTheLink() = runTest {
    val task = tasks.add(NewTask("Plan trip"))
    val note = notes.create("Ideas")
    notes.attach(task, note)

    tasks.softDelete(task)
    // Hidden while Undo is possible, gone after the purge; the note stays.
    assertEquals(emptyList<Any>(), tasks.observeForNote(note).first())
    tasks.purge(task)
    assertEquals("Ideas", notes.observe(note).first()!!.title)
  }

  @Test
  fun undoingANoteDeleteRestoresItsLinks() = runTest {
    val task = tasks.add(NewTask("Plan trip"))
    val note = notes.create("Ideas")
    notes.attach(task, note)

    val undo = notes.delete(note)!!
    assertEquals(emptyList<Any>(), notes.observeForTask(task).first())
    undo()
    assertEquals(listOf("Ideas"), notes.observeForTask(task).first().map { it.title })
  }

  @Test
  fun dayPagesCannotBeAttached() = runTest {
    val task = tasks.add(NewTask("Plan trip"))
    notes.saveDayPage(today, "Slow Sunday.")
    val page = notes.observeDayPage(today).first()!!
    notes.attach(task, page.id)
    assertEquals(emptyList<Any>(), notes.observeForTask(task).first())
  }
}
