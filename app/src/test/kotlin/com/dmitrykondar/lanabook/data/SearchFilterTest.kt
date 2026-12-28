package com.dmitrykondar.lanabook.data

import com.dmitrykondar.lanabook.model.Folder
import com.dmitrykondar.lanabook.model.FolderTree
import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.Tag
import com.dmitrykondar.lanabook.model.TaskSummary
import com.dmitrykondar.lanabook.model.Yarn
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterTest {
  private val tree = FolderTree(listOf(Folder(1, "Home", null, null, 0), Folder(2, "Gifts", 1, null, 0), Folder(3, "Work", null, null, 1)))
  private val family = Tag(10, "family", null)
  private val shopping = Tag(11, "shopping", null)

  private fun task(id: Long, title: String, folder: Long?, tags: List<Tag> = emptyList(), done: Boolean = false, parent: Long? = null) =
    TaskSummary(id, title, parent, null, folder, null, Yarn.SKY, null, null, done, false, tags, 0, 0, 0)

  private val tasks =
    listOf(
      task(1, "Finish the gift list", 2, listOf(family)),
      task(2, "Wrap the gifts", 2, listOf(family, shopping), done = true),
      task(3, "Gift card for Taras", 2, listOf(shopping), parent = 1),
      task(4, "Quarterly gift budget", 3),
    )
  private val notes =
    listOf(
      Note(1, "Last year's gifts", "", 2, NoteKind.NOTE, null, false, Instant.EPOCH),
      Note(2, "", "gift ideas", null, NoteKind.DAY_PAGE, null, false, Instant.EPOCH),
    )
  private val tags = listOf(TagUsage(Tag(12, "gifts", null), 3), TagUsage(family, 2))

  private fun run(filters: SearchFilters, q: String = "gift") = SearchRepository.filter(q, filters, tasks, notes, tree, tags)

  @Test
  fun queryOnlyGroupsEverything() {
    val r = run(SearchFilters())
    assertEquals(listOf("Gifts"), r.folders.map { it.folder.name })
    assertEquals(listOf(1L, 4L, 2L), r.tasks.map { it.id })
    assertEquals(listOf(3L), r.subtasks.map { it.id })
    assertEquals(2, r.notes.size)
    assertEquals(listOf("gifts"), r.tags.map { it.tag.name })
  }

  @Test
  fun folderFilterIncludesSubfolders() {
    val r = run(SearchFilters(folderId = 1))
    assertEquals(listOf(1L, 2L), r.tasks.map { it.id })
    // Day pages never sit in folders.
    assertEquals(listOf(1L), r.notes.map { it.id })
    assertEquals(emptyList<TagUsage>(), r.tags)
  }

  @Test
  fun tagsAnyVersusAll() {
    val any = run(SearchFilters(tagIds = setOf(family.id, shopping.id)))
    assertEquals(listOf(1L, 2L), any.tasks.map { it.id })
    assertEquals(listOf(3L), any.subtasks.map { it.id })
    val all = run(SearchFilters(tagIds = setOf(family.id, shopping.id), matchAllTags = true))
    assertEquals(listOf(2L), all.tasks.map { it.id })
    assertEquals(emptyList<TaskSummary>(), all.subtasks)
    // Notes have no tags, so a tag filter leaves them out.
    assertEquals(emptyList<Note>(), all.notes)
  }

  @Test
  fun statusAndTypeFilters() {
    assertEquals(listOf(1L, 4L), run(SearchFilters(status = StatusFilter.OPEN)).tasks.map { it.id })
    assertEquals(listOf(2L), run(SearchFilters(status = StatusFilter.DONE)).tasks.map { it.id })
    val onlySubtasks = run(SearchFilters(types = setOf(ResultType.SUBTASKS)))
    assertEquals(1, onlySubtasks.total)
  }
}
