package com.dmitrykondar.lanabook.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The four bottom-bar destinations. */
sealed interface TabKey : NavKey

@Serializable data object TodayKey : TabKey

@Serializable data object WeekKey : TabKey

@Serializable data object NotesKey : TabKey

@Serializable data object FoldersKey : TabKey

@Serializable data object BoardsKey : TabKey

@Serializable data class TaskKey(val id: Long) : NavKey

@Serializable data class NoteKey(val id: Long) : NavKey

@Serializable data class DayPageKey(val epochDay: Long) : NavKey

@Serializable data class FolderKey(val id: Long) : NavKey

@Serializable data object InboxKey : NavKey

@Serializable data class SearchKey(val folderId: Long? = null, val tagId: Long? = null) : NavKey

@Serializable data class BoardKey(val id: Long) : NavKey
