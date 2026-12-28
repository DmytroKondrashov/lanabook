package com.dmitrykondar.lanabook.data

import com.dmitrykondar.lanabook.data.local.NoteDao
import com.dmitrykondar.lanabook.data.local.NoteEntity
import com.dmitrykondar.lanabook.data.local.toModel
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class NoteRepository @Inject constructor(private val noteDao: NoteDao, private val clock: Clock) {
  val all: Flow<List<Note>> = noteDao.observeAll().map { list -> list.map { it.toModel() } }

  fun observe(id: Long): Flow<Note?> = noteDao.observe(id).map { it?.toModel() }

  fun observeInFolder(folderId: Long): Flow<List<Note>> = noteDao.observeInFolder(folderId).map { list -> list.map { it.toModel() } }

  fun observeDayPage(date: LocalDate): Flow<Note?> = noteDao.observeDayPage(date).map { it?.toModel() }

  fun search(query: String): Flow<List<Note>> = noteDao.search(likePattern(query)).map { list -> list.map { it.toModel() } }

  suspend fun create(title: String, body: String = "", folderId: Long? = null): Long {
    val now = clock.instant()
    return noteDao.insert(NoteEntity(title = title.trim(), body = body, folderId = folderId, createdAt = now, updatedAt = now))
  }

  suspend fun update(id: Long, title: String, body: String) {
    val note = noteDao.get(id) ?: return
    if (note.title == title && note.body == body) return
    noteDao.update(note.copy(title = title, body = body, updatedAt = clock.instant()))
  }

  /**
   * Saves the day page for [date]. It is created the first time there is something to keep, and
   * removed again if emptied, so empty days leave no trace.
   */
  suspend fun saveDayPage(date: LocalDate, body: String) {
    val existing = noteDao.getDayPage(date)
    val now = clock.instant()
    when {
      existing == null && body.isBlank() -> Unit
      existing == null ->
        noteDao.insert(NoteEntity(title = "", body = body, kind = NoteKind.DAY_PAGE, date = date, createdAt = now, updatedAt = now))
      body.isBlank() -> noteDao.delete(existing.id)
      existing.body != body -> noteDao.update(existing.copy(body = body, updatedAt = now))
    }
  }

  /** Day pages belong to their date and never move into folders. */
  suspend fun moveToFolder(id: Long, folderId: Long?) {
    val note = noteDao.get(id) ?: return
    if (note.kind == NoteKind.DAY_PAGE) return
    noteDao.update(note.copy(folderId = folderId))
  }

  suspend fun setPinned(id: Long, pinned: Boolean) {
    val note = noteDao.get(id) ?: return
    noteDao.update(note.copy(pinned = pinned))
  }

  /** Deletes the note and returns a function that puts it back, for an Undo snackbar. */
  suspend fun delete(id: Long): (suspend () -> Unit)? {
    val note = noteDao.get(id) ?: return null
    noteDao.delete(id)
    return { noteDao.insert(note) }
  }
}
