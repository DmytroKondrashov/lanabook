package com.dmitrykondar.lanabook.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dmitrykondar.lanabook.data.FolderRepository
import com.dmitrykondar.lanabook.data.NewTask
import com.dmitrykondar.lanabook.data.NoteRepository
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.domain.CaptureParser
import com.dmitrykondar.lanabook.domain.ParsedCapture
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.ui.common.CaptureMode
import com.dmitrykondar.lanabook.ui.common.relativeLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** What was saved, so the sheet can say where it went and offer to open it. */
sealed interface Captured {
  val message: String

  data class TaskSaved(val id: Long, override val message: String) : Captured

  data class NoteSaved(val id: Long, override val message: String) : Captured
}

@HiltViewModel
class CaptureViewModel
@Inject
constructor(
  private val tasks: TaskRepository,
  private val notes: NoteRepository,
  private val folders: FolderRepository,
  private val clock: Clock,
) : ViewModel() {
  val tree: StateFlow<FolderTree> = folders.tree.stateIn(viewModelScope, SharingStarted.Eagerly, FolderTree(emptyList()))

  val today: LocalDate
    get() = LocalDate.now(clock)

  fun parse(text: String): ParsedCapture = CaptureParser.parse(text, today)

  /**
   * Saves a task or note. A typed /folder wins over [folderId]; folders that don't exist yet are
   * created. Returns null when there is nothing to save.
   */
  suspend fun save(mode: CaptureMode, text: String, folderId: Long?): Captured? {
    val parsed = parse(text)
    val folder = parsed.folderPath?.let { folders.ensurePath(it) } ?: folderId
    return when (mode) {
      CaptureMode.TASK -> {
        if (parsed.title.isBlank()) return null
        val id = tasks.add(NewTask(title = parsed.title, folderId = folder, date = parsed.date, time = parsed.time, tagNames = parsed.tags))
        val where = parsed.date?.let { "Added to ${it.relativeLabel(today)}" } ?: "Added to Inbox"
        Captured.TaskSaved(id, where)
      }
      CaptureMode.NOTE -> {
        // Notes keep their words; only a /folder is taken out.
        val title = parsed.spans.filter { it.kind == ParsedCapture.Kind.FOLDER }.foldRight(text) { span, acc -> acc.removeRange(span.start, span.end) }.trim().replace(Regex("\\s+"), " ")
        if (title.isBlank()) return null
        val id = notes.create(title = title, folderId = folder)
        Captured.NoteSaved(id, "Note saved")
      }
    }
  }
}
