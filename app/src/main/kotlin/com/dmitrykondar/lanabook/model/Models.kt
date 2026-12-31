package com.dmitrykondar.lanabook.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** The six category colours. Folders and tags carry one; tasks show their folder's. */
enum class Yarn {
  SAGE,
  SKY,
  SAFFRON,
  BLUSH,
  LILAC,
  CLAY,
}

data class Folder(
  val id: Long,
  val name: String,
  val parentId: Long?,
  val yarn: Yarn?,
  val sortOrder: Int,
)

data class Tag(val id: Long, val name: String, val yarn: Yarn?)

/** A task or subtask as shown in lists: everything a row needs, already resolved. */
data class TaskSummary(
  val id: Long,
  val title: String,
  val parentId: Long?,
  val parentTitle: String?,
  val folderId: Long?,
  val folderPath: String?,
  val yarn: Yarn,
  val date: LocalDate?,
  val time: LocalTime?,
  val isDone: Boolean,
  val hasDescription: Boolean,
  val tags: List<Tag>,
  val subtaskTotal: Int,
  val subtaskDone: Int,
  val commentCount: Int,
  /** Where the task sits on a kanban board, if anywhere. */
  val boardId: Long? = null,
  val columnId: Long? = null,
  val boardName: String? = null,
  val columnName: String? = null,
  /** How many notes are attached. */
  val noteCount: Int = 0,
) {
  val isSubtask: Boolean
    get() = parentId != null

  val openSubtasks: Int
    get() = subtaskTotal - subtaskDone
}

/** A single task with its editable fields. */
data class TaskDetail(
  val id: Long,
  val title: String,
  val description: String,
  val parentId: Long?,
  val folderId: Long?,
  val date: LocalDate?,
  val time: LocalTime?,
  val isDone: Boolean,
  val createdAt: Instant,
)

data class Comment(val id: Long, val taskId: Long, val body: String, val createdAt: Instant)

enum class NoteKind {
  NOTE,
  DAY_PAGE,
}

data class Note(
  val id: Long,
  val title: String,
  val body: String,
  val folderId: Long?,
  val kind: NoteKind,
  val date: LocalDate?,
  val pinned: Boolean,
  val updatedAt: Instant,
)

/** A folder placed in the tree, with what the UI needs to draw it. */
data class FolderNode(
  val folder: Folder,
  val depth: Int,
  val path: String,
  val yarn: Yarn,
  val hasChildren: Boolean,
)

data class Board(val id: Long, val name: String, val yarn: Yarn?, val sortOrder: Int)

data class BoardColumn(val id: Long, val boardId: Long, val name: String, val position: Int, val isDone: Boolean)
