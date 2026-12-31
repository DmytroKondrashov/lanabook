# Lanabook (Android)

A planner and notes app in one: each day is a **thread** of tasks, every task can carry a long
description, subtasks and comments, and folders (nested to any depth) hold tasks and notes.

Design documents (private links; ask the owner for access):
- **Design canvas** — screens, style foundations and business-logic diagrams:
  https://claude.ai/artifact/7PwJzbXm9sjrMYM1SWfnae
- **Entity map** — interactive diagram of the stored entities: fields, foreign keys, delete
  behaviour and rules (database v3): https://claude.ai/artifact/AoGMUiBh9NpbyzoT8vKghr

## What's in v1
- **Today** — the day thread: timed tasks in order with a now-marker, overdue tasks on top, an
  Anytime section, and the day page.
- **Week** — next seven days, a day strip, and the Inbox tray (tap a task to place it on a day).
- **Quick capture** — one line, parsed as you type: `Call grandma tomorrow 3pm #family /Home`
  (days, times, `#tags`, `/Folder/Subfolder`; missing folders are created).
- **Task detail** — title, day/time, folder, board, tags, long description, subtasks (one level,
  with their own tags and comments), attached notes, and a comment log. Delete with Undo.
- **Notes** — notes and day pages, filters (day pages / in folders / pinned), pin, folder. A note
  can also be attached to tasks: create one from a task ("New note") or attach existing ones, from
  either side.
- **Folders** — nested tree with counts, Inbox, tags with counts; create, rename/recolour, move,
  delete (keep contents or delete everything). Folder detail lists subfolders, tasks and notes.
- **Search** — folders, tasks, subtasks, notes and tags; filters for folder (+ subfolders), tags
  (any/all), open/done and type.
- **Boards (kanban)** — standalone boards with columns (To do → Doing → Done by default). Long-press
  a card to drag it to another column, or use its menu (Move to…, Move to top, Take off the board).
  Add, rename, reorder and delete columns; add cards as new tasks or pick existing ones. Task detail
  shows which board and column a task is in, and can put it on a board or take it off.
- Light and dark themes and Lanabook typography. App icon: a bunny peeking over an open book
  (option A on the canvas's App icon page), with a monochrome layer for Android 13+ themed icons.

### Rules (see the Business logic page of the canvas)
- Task lifecycle: Inbox (no day) → Scheduled → Done. Overdue is derived, not stored.
- Checking a task with open subtasks asks once (check the rest / leave them); checking the last
  open subtask suggests finishing the parent. Nothing completes silently.
- Subtasks live with their parent: no folder or day of their own; tags are their own.
- Day pages are notes of kind `DAY_PAGE`, one per date, created on first text, removed when
  emptied, never in a folder and never attached to a task.
- Notes and tasks link many-to-many (`task_notes`): a note can sit on several tasks and a task can
  have several notes, while every note still lives in Notes on its own. Deleting either side only
  removes the link (Undo on a note delete restores its links). A note created from a task is filed
  in the task's folder; a note left completely empty is discarded when you leave the editor.
- Deleting a task hides it at once (Undo for ~10 s), then purges it; leftovers are purged on start.
- Boards stand apart from folders: a top-level task can sit in one column of one board (subtasks
  stay with their parent). Each board has one **Done** column, always last and never deletable,
  linked both ways to the task's done state: moving a card into Done checks the task (asking first
  if subtasks are open), checking a task anywhere moves its card to Done, and reopening moves it to
  the first column. Deleting a column moves its cards to the first column; deleting a board keeps
  its tasks.

### Not yet (phase 2)
Reminders and notifications · home-screen widgets · repeating tasks · phone calendar events on
the thread · drag-and-drop scheduling · Material You colours · undo for folder deletes ·
full-text index (search uses `LIKE`, fine for personal-sized data).

## Stack
- **UI:** Jetpack Compose + Material 3, Navigation 3, state-based text fields
- **Architecture:** MVVM — `ViewModel` exposing `StateFlow`, single activity, assisted-inject VMs for detail screens
- **Data:** Room (SQLite); schemas exported to `app/schemas/` (commit them — needed for migrations)
- **DI:** Hilt + KSP
- **Design:** v2 “Softer” from the design canvas — pastel yarn palette with a periwinkle accent,
  rounded shapes, floating bottom bar, stitched thread and a yarn-ball mascot in quiet places
- **Fonts:** Fredoka (headings) and Nunito (text), both SIL Open Font License 1.1, bundled in `res/font`

## Layout
```
app/src/main/kotlin/com/dmitrykondar/lanabook/
  model/          domain models, FolderTree (paths, colours, nesting rules)
  domain/         CaptureParser (quick-capture language)
  data/           repositories: Folder, Task, Tag, Note, Board, Search — the business rules live here
  data/local/     Room entities, DAOs, database
  di/             Hilt modules
  ui/             app shell (LanabookApp), navigation keys, theme, shared components
  ui/<screen>/    today, week, notes, folders, boards, task, search, capture
```

## Running it locally

### Prerequisites (one-time)
- **Android Studio** (bundles the JDK, SDK and emulator): `brew install --cask android-studio`.
  On first launch let the setup wizard install the SDK, or install it later via the `android` CLI.
- **SDK pieces**: Android platform 37.2, platform-tools, emulator, and a system image, e.g.
  ```sh
  android sdk install platforms/android-37.2 platform-tools emulator \
    system-images/android-37.0/google_apis_playstore/arm64-v8a
  ```
- **Environment** — add to `~/.zshrc`, then open a new terminal:
  ```sh
  export ANDROID_HOME="$HOME/Library/Android/sdk"
  export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator"
  ```
- **JDK for Gradle**: Gradle needs a JDK 17+. Either set `JAVA_HOME`, or point Gradle at Android
  Studio's bundled one in `~/.gradle/gradle.properties`:
  ```properties
  org.gradle.java.home=/Applications/Android Studio.app/Contents/jbr/Contents/Home
  ```
- **A device**: create an emulator once (`android emulator create medium_phone`) or use a phone
  (below).

### Option A — Android Studio
1. **Open** → select this folder; wait for the Gradle sync to finish.
2. Pick a device (e.g. `medium_phone`) in the toolbar's device menu.
3. Press **Run ▶**. Each Run rebuilds and reinstalls; app data is kept.

### Option B — Terminal
```sh
android emulator start medium_phone                         # skip if a device is already running
./gradlew installDebug                                      # build + install
adb shell am start -n com.dmitrykondar.lanabook/.MainActivity   # open the app
```
After a code change, run `./gradlew installDebug` again.

### On a real phone (Android 8.0+)
1. Settings → About phone → tap **Build number** 7 times to unlock Developer options.
2. Settings → System → Developer options → enable **USB debugging**.
3. Plug in, accept the "Allow USB debugging?" prompt, check `adb devices` lists the phone.
4. `./gradlew installDebug`.

### Tests
```sh
./gradlew testDebugUnitTest             # JVM tests: parser, folder tree, search filters
./gradlew connectedDebugAndroidTest     # repository, board and migration tests on a running device (real SQLite)
```
`connectedDebugAndroidTest` uninstalls the app when it finishes; run `installDebug` again afterwards.

### Handy while testing
| What | Command |
|---|---|
| Wipe all app data | `adb shell pm clear com.dmitrykondar.lanabook` |
| Dark mode on / off | `adb shell cmd uimode night yes` / `no` |
| Crash logs | `adb logcat -b crash` |
| Uninstall | `adb uninstall com.dmitrykondar.lanabook` |

Things worth trying: quick capture with `Call grandma tomorrow 3pm #family /Home`, adding several
subtasks in a row, checking a task that still has open subtasks, long-pressing a folder or tag.

### Troubleshooting
- **"Failed to find target android-37…"** — install `platforms/android-37.2` (see prerequisites).
- **"No connected devices"** — start the emulator or plug in a phone; check with `adb devices`.
- **Gradle complains about the Java version** — set `org.gradle.java.home` as above (JDK 17+).
- **Odd build errors after renaming/moving code** — `rm -rf app/build` and build again.

## Notes
- Kotlin is pinned to 2.4.x until Hilt supports Kotlin 2.5 metadata.
- `compileSdk` is 37.2 (required by current Compose); `minSdk` 26.
- Database is at version 3 (v2 added boards, v3 task–note links; both Room auto-migrations, covered
  by `MigrationTest`).
  For each schema change: bump the version, add an `AutoMigration` (or a manual `Migration`), commit
  the new file in `app/schemas/`, and extend `MigrationTest`.
