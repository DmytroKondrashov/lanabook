package com.dmitrykondar.lanabook.ui.common

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey

enum class CaptureMode {
  TASK,
  NOTE,
}

/** App-wide actions any screen can trigger, provided by the app shell. */
interface AppActions {
  fun navigate(key: NavKey)

  fun back()

  /** Opens quick capture, optionally filing into [folderId]. */
  fun openCapture(mode: CaptureMode = CaptureMode.TASK, folderId: Long? = null)

  fun showMessage(text: String, actionLabel: String? = null, onAction: (suspend () -> Unit)? = null)

  /**
   * Shows an Undo snackbar for something already hidden. [onUndo] runs if Undo is tapped,
   * otherwise [onCommit] runs when the snackbar goes away.
   */
  fun showUndo(text: String, onUndo: suspend () -> Unit, onCommit: suspend () -> Unit)
}

val LocalAppActions =
  staticCompositionLocalOf<AppActions> {
    object : AppActions {
      override fun navigate(key: NavKey) = Unit

      override fun back() = Unit

      override fun openCapture(mode: CaptureMode, folderId: Long?) = Unit

      override fun showMessage(text: String, actionLabel: String?, onAction: (suspend () -> Unit)?) = Unit

      override fun showUndo(text: String, onUndo: suspend () -> Unit, onCommit: suspend () -> Unit) = Unit
    }
  }
