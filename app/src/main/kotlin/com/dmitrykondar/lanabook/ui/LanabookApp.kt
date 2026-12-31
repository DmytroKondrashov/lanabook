package com.dmitrykondar.lanabook.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dmitrykondar.lanabook.R
import com.dmitrykondar.lanabook.ui.boards.BoardScreen
import com.dmitrykondar.lanabook.ui.boards.BoardsScreen
import com.dmitrykondar.lanabook.ui.capture.CaptureSheet
import com.dmitrykondar.lanabook.ui.common.AppActions
import com.dmitrykondar.lanabook.ui.common.CaptureMode
import com.dmitrykondar.lanabook.ui.common.LocalAppActions
import com.dmitrykondar.lanabook.ui.components.LanaIcon
import com.dmitrykondar.lanabook.ui.folders.FolderDetailScreen
import com.dmitrykondar.lanabook.ui.folders.FoldersScreen
import com.dmitrykondar.lanabook.ui.folders.InboxScreen
import com.dmitrykondar.lanabook.ui.navigation.BoardKey
import com.dmitrykondar.lanabook.ui.navigation.BoardsKey
import com.dmitrykondar.lanabook.ui.navigation.DayPageKey
import com.dmitrykondar.lanabook.ui.navigation.FolderKey
import com.dmitrykondar.lanabook.ui.navigation.FoldersKey
import com.dmitrykondar.lanabook.ui.navigation.InboxKey
import com.dmitrykondar.lanabook.ui.navigation.NoteKey
import com.dmitrykondar.lanabook.ui.navigation.NotesKey
import com.dmitrykondar.lanabook.ui.navigation.SearchKey
import com.dmitrykondar.lanabook.ui.navigation.TabKey
import com.dmitrykondar.lanabook.ui.navigation.TaskKey
import com.dmitrykondar.lanabook.ui.navigation.TodayKey
import com.dmitrykondar.lanabook.ui.navigation.WeekKey
import com.dmitrykondar.lanabook.ui.notes.NoteEditorScreen
import com.dmitrykondar.lanabook.ui.notes.NotesScreen
import com.dmitrykondar.lanabook.ui.search.SearchScreen
import com.dmitrykondar.lanabook.ui.task.TaskDetailScreen
import com.dmitrykondar.lanabook.ui.today.TodayScreen
import com.dmitrykondar.lanabook.ui.week.WeekScreen
import java.time.LocalDate
import kotlinx.coroutines.launch

private data class CaptureRequest(val mode: CaptureMode, val folderId: Long?)

private data class Tab(val key: TabKey, val label: String, @DrawableRes val icon: Int)

private val TABS =
  listOf(
    Tab(TodayKey, "Today", R.drawable.ic_sun),
    Tab(WeekKey, "Week", R.drawable.ic_calendar),
    Tab(NotesKey, "Notes", R.drawable.ic_page),
    Tab(FoldersKey, "Folders", R.drawable.ic_folder),
    Tab(BoardsKey, "Boards", R.drawable.ic_board),
  )

@Composable
fun LanabookApp() {
  val backStack = rememberNavBackStack(TodayKey)
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var capture by remember { mutableStateOf<CaptureRequest?>(null) }

  val actions =
    remember(backStack) {
      object : AppActions {
        override fun navigate(key: NavKey) {
          if (key is TabKey) selectTab(backStack, key) else backStack.add(key)
        }

        override fun back() {
          if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }

        override fun openCapture(mode: CaptureMode, folderId: Long?) {
          capture = CaptureRequest(mode, folderId)
        }

        override fun showMessage(text: String, actionLabel: String?, onAction: (suspend () -> Unit)?) {
          scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(text, actionLabel, duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onAction?.invoke()
          }
        }

        override fun showUndo(text: String, onUndo: suspend () -> Unit, onCommit: suspend () -> Unit) {
          scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(text, "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onUndo() else onCommit()
          }
        }
      }
    }

  val current = backStack.lastOrNull()
  val tab = current as? TabKey
  val folderForCapture = (current as? FolderKey)?.id
  // Boards add cards inside their columns instead.
  val showFab = (tab != null && tab != BoardsKey) || current is FolderKey || current is InboxKey

  CompositionLocalProvider(LocalAppActions provides actions) {
    Scaffold(
      contentWindowInsets = WindowInsets(0),
      snackbarHost = { SnackbarHost(snackbar, modifier = if (tab == null) Modifier.navigationBarsPadding() else Modifier) },
      bottomBar = { if (tab != null) LanaNavBar(tab) { actions.navigate(it) } },
      floatingActionButton = {
        if (showFab) {
          FloatingActionButton(
            onClick = { actions.openCapture(if (current == NotesKey) CaptureMode.NOTE else CaptureMode.TASK, folderForCapture) },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(60.dp).then(if (tab == null) Modifier.navigationBarsPadding() else Modifier),
          ) {
            LanaIcon(R.drawable.ic_plus, "Quick capture", tint = MaterialTheme.colorScheme.onPrimary, size = 28.dp)
          }
        }
      },
    ) { padding ->
      NavDisplay(
        backStack = backStack,
        modifier = Modifier.padding(padding),
        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider =
          entryProvider {
            entry<TodayKey> { TodayScreen() }
            entry<WeekKey> { WeekScreen() }
            entry<NotesKey> { NotesScreen() }
            entry<FoldersKey> { FoldersScreen() }
            entry<InboxKey> { InboxScreen() }
            entry<TaskKey> { TaskDetailScreen(it.id) }
            entry<NoteKey> { NoteEditorScreen(noteId = it.id, dayPage = null) }
            entry<DayPageKey> { NoteEditorScreen(noteId = null, dayPage = LocalDate.ofEpochDay(it.epochDay)) }
            entry<FolderKey> { FolderDetailScreen(it.id) }
            entry<SearchKey> { SearchScreen(it.folderId, it.tagId) }
            entry<BoardsKey> { BoardsScreen() }
            entry<BoardKey> { BoardScreen(it.id) }
          },
      )
    }
    capture?.let { req -> CaptureSheet(mode = req.mode, folderId = req.folderId, onDismiss = { capture = null }) }
  }
}

/** Tabs keep Today underneath, so Back from any tab lands on Today. */
private fun selectTab(backStack: MutableList<NavKey>, tab: TabKey) {
  backStack.clear()
  backStack.add(TodayKey)
  if (tab != TodayKey) backStack.add(tab)
}

/** A floating, rounded bottom bar; the selected tab sits in a soft bubble. */
@Composable
private fun LanaNavBar(selected: TabKey, onSelect: (TabKey) -> Unit) {
  Surface(
    shape = RoundedCornerShape(34.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shadowElevation = 8.dp,
    modifier = Modifier.navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 12.dp).fillMaxWidth(),
  ) {
    Row(Modifier.height(68.dp).padding(horizontal = 6.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
      TABS.forEach { t ->
        val on = t.key == selected
        Column(
          Modifier.weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .selectable(selected = on, role = Role.Tab, onClick = { onSelect(t.key) }),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(
            Modifier.size(width = 48.dp, height = 30.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
          ) {
            LanaIcon(t.icon, null, tint = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, size = 21.dp)
          }
          Text(
            t.label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
