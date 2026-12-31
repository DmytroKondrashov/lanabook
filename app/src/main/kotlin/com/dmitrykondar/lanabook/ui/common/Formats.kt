package com.dmitrykondar.lanabook.ui.common

import com.dmitrykondar.lanabook.model.Note
import com.dmitrykondar.lanabook.model.NoteKind
import com.dmitrykondar.lanabook.model.TaskSummary
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d MMM")
private val SHORT_DAY_YEAR = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMMM")
private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE")
private val WEEKDAY_SHORT = DateTimeFormatter.ofPattern("EEE")

fun LocalTime.label(): String = format(TIME)

/** "1 note", "3 notes" */
fun count(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

/** "Today", "Tomorrow", "Yesterday", or "Mon 28 Dec". */
fun LocalDate.relativeLabel(today: LocalDate): String =
  when (ChronoUnit.DAYS.between(today, this)) {
    0L -> "Today"
    1L -> "Tomorrow"
    -1L -> "Yesterday"
    else -> format(if (year == today.year) SHORT_DAY else SHORT_DAY_YEAR)
  }

fun LocalDate.weekdayName(): String = format(WEEKDAY)

fun LocalDate.weekdayShort(): String = format(WEEKDAY_SHORT)

fun LocalDate.dayMonth(): String = format(DAY_MONTH)

fun LocalDate.fullLabel(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

/** "Mon 28 Dec · 15:00" */
fun whenLabel(date: LocalDate?, time: LocalTime?, today: LocalDate): String? =
  date?.let { listOfNotNull(it.relativeLabel(today), time?.label()).joinToString(" · ") }

fun Instant.relativeLabel(today: LocalDate): String {
  val local = atZone(ZoneId.systemDefault())
  val day = local.toLocalDate()
  return if (day == today) local.toLocalTime().label() else day.relativeLabel(today)
}

/** The small line under a task: folder · subtask progress · tags. */
fun TaskSummary.metaLine(showFolder: Boolean = true): String =
  listOfNotNull(
      folderPath?.takeIf { showFolder }?.replace(" › ", " / "),
      if (subtaskTotal > 0) "$subtaskDone of $subtaskTotal" else null,
      tags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#" + it.name },
      if (noteCount > 0) count(noteCount, "note") else null,
      if (commentCount > 0) "$commentCount ${if (commentCount == 1) "comment" else "comments"}" else null,
    )
    .joinToString(" · ")

/** A note's display title: day pages are named after their date. */
fun Note.displayTitle(): String =
  when {
    kind == NoteKind.DAY_PAGE && date != null -> "${date.weekdayName()}, ${date.dayMonth()}"
    title.isNotBlank() -> title
    else -> body.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: "Untitled"
  }

fun Note.preview(): String {
  // An untitled note shows its first line as the title, so the preview starts after it.
  val text = if (kind == NoteKind.NOTE && title.isBlank()) body.lineSequence().dropWhile { it.isBlank() }.drop(1).joinToString(" ") else body
  return text.lines().joinToString(" ").trim()
}
