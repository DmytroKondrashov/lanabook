# Lanabook (Android)

A planner and notes app in one: each day is a **thread** of tasks, every task can carry a long
description, subtasks and comments, and folders (nested to any depth) hold tasks and notes.

Design and business-logic diagrams: https://claude.ai/artifact/7PwJzbXm9sjrMYM1SWfnae (private canvas).

## What's in v1
- **Today** — the day thread: timed tasks in order with a now-marker, overdue tasks on top, an
  Anytime section, and the day page.
- **Week** — next seven days, a day strip, and the Inbox tray (tap a task to place it on a day).
- **Quick capture** — one line, parsed as you type: `Call grandma tomorrow 3pm #family /Home`
  (days, times, `#tags`, `/Folder/Subfolder`; missing folders are created).
- **Task detail** — title, day/time, folder, tags, long description, subtasks (one level, with
  their own tags and comments), and a comment log. Delete with Undo.
- **Notes** — notes and day pages, filters (day pages / in folders / pinned), pin, folder.
- **Folders** — nested tree with counts, Inbox, tags with counts; create, rename/recolour, move,
  delete (keep contents or delete everything). Folder detail lists subfolders, tasks and notes.
- **Search** — folders, tasks, subtasks, notes and tags; filters for folder (+ subfolders), tags
  (any/all), open/done and type.
- Light and dark themes, Lanabook typography and app icon.

### Rules (see the Business logic page of the canvas)
- Task lifecycle: Inbox (no day) → Scheduled → Done. Overdue is derived, not stored.
- Checking a task with open subtasks asks once (check the rest / leave them); checking the last
  open subtask suggests finishing the parent. Nothing completes silently.
- Subtasks live with their parent: no folder or day of their own; tags are their own.
- Day pages are notes of kind `DAY_PAGE`, one per date, created on first text, removed when
  emptied, never in a folder.
- Deleting a task hides it at once (Undo for ~10 s), then purges it; leftovers are purged on start.

### Not yet (phase 2)
Reminders and notifications · home-screen widgets · repeating tasks · phone calendar events on
the thread · drag-and-drop scheduling · Material You colours · undo for folder deletes ·
full-text index (search uses `LIKE`, fine for personal-sized data).

## Stack
- **UI:** Jetpack Compose + Material 3, Navigation 3, state-based text fields
- **Architecture:** MVVM — `ViewModel` exposing `StateFlow`, single activity, assisted-inject VMs for detail screens
- **Data:** Room (SQLite); schemas exported to `app/schemas/` (commit them — needed for migrations)
- **DI:** Hilt + KSP
- **Fonts:** Bricolage Grotesque and Inter (both SIL Open Font License 1.1), bundled in `res/font`

## Layout
```
app/src/main/kotlin/com/dmitrykondar/lanabook/
  model/          domain models, FolderTree (paths, colours, nesting rules)
  domain/         CaptureParser (quick-capture language)
  data/           repositories: Folder, Task, Tag, Note, Search — the business rules live here
  data/local/     Room entities, DAOs, database
  di/             Hilt modules
  ui/             app shell (LanabookApp), navigation keys, theme, shared components
  ui/<screen>/    today, week, notes, folders, task, search, capture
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
./gradlew connectedDebugAndroidTest     # repository tests on a running device (real SQLite)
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
- Database is at version 1 with no migrations yet — fine while unreleased; add a `Migration`
  (and bump the version) for any schema change after the first release.
