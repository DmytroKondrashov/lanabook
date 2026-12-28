package com.dmitrykondar.lanabook.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

/** What quick capture understood in a line of text. */
data class ParsedCapture(
  /** The text with every recognised token removed. */
  val title: String,
  val date: LocalDate? = null,
  val time: LocalTime? = null,
  /** Tag names without '#', lower-case, in the order typed. */
  val tags: List<String> = emptyList(),
  /** A typed folder path without the leading '/', e.g. "Home/Gifts". */
  val folderPath: String? = null,
  /** Where each recognised token sits in the original text, for highlighting. */
  val spans: List<Span> = emptyList(),
) {
  data class Span(val start: Int, val end: Int, val kind: Kind)

  enum class Kind {
    DATE,
    TIME,
    TAG,
    FOLDER,
  }
}

/**
 * Reads days, times, #tags and /folders out of free text, e.g.
 * "Call grandma tomorrow 3pm #family /Home" → title "Call grandma", tomorrow, 15:00, [family], "Home".
 *
 * English only for now. Anything it doesn't recognise stays in the title.
 */
object CaptureParser {
  private data class Token(val text: String, val start: Int, val end: Int)

  private val WORD = Regex("\\S+")
  private val TAG = Regex("^#([\\p{L}\\p{N}_-]+)$")
  private val FOLDER = Regex("^/([\\p{L}\\p{N}_\\-/]+)$")
  private val TIME_AMPM = Regex("^(\\d{1,2})(?::(\\d{2}))?(am|pm)$")
  private val TIME_24 = Regex("^(\\d{1,2}):(\\d{2})$")
  private val DAY_MONTH_NUM = Regex("^(\\d{1,2})[./](\\d{1,2})$")
  private val ISO = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")
  private val DAY_NUM = Regex("^(\\d{1,2})(st|nd|rd|th)?$")
  private val IN_DAYS = Regex("^(\\d{1,3})$")

  private val WEEKDAYS =
    mapOf(
      "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
      "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
      "wed" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
      "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
      "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY,
      "sat" to DayOfWeek.SATURDAY, "saturday" to DayOfWeek.SATURDAY,
      "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY,
    )

  private val MONTHS: Map<String, Month> =
    Month.entries.flatMap { m ->
      val full = m.name.lowercase()
      listOf(full to m, full.take(3) to m) + if (m == Month.SEPTEMBER) listOf("sept" to m) else emptyList()
    }.toMap()

  fun parse(text: String, today: LocalDate): ParsedCapture {
    val tokens = WORD.findAll(text).map { Token(it.value, it.range.first, it.range.last + 1) }.toList()
    val used = BooleanArray(tokens.size)
    val spans = mutableListOf<ParsedCapture.Span>()
    var date: LocalDate? = null
    var time: LocalTime? = null
    val tags = mutableListOf<String>()
    var folder: String? = null

    fun mark(from: Int, to: Int, kind: ParsedCapture.Kind) {
      for (i in from..to) used[i] = true
      spans += ParsedCapture.Span(tokens[from].start, tokens[to].end, kind)
    }

    fun word(i: Int): String? = tokens.getOrNull(i)?.text?.lowercase()?.trimEnd(',', '.', '!', '?')

    var i = 0
    while (i < tokens.size) {
      val raw = tokens[i].text.trimEnd(',', '.', '!', '?')

      val tag = TAG.matchEntire(raw)
      if (tag != null) {
        tags += tag.groupValues[1].lowercase()
        mark(i, i, ParsedCapture.Kind.TAG)
        i++
        continue
      }
      val path = FOLDER.matchEntire(raw)
      if (path != null && folder == null) {
        folder = path.groupValues[1].trim('/')
        mark(i, i, ParsedCapture.Kind.FOLDER)
        i++
        continue
      }
      // Dates. A leading "on" is swallowed with the date.
      if (date == null) {
        val lead = if (word(i) == "on") 1 else 0
        val matched = matchDate(i + lead, ::word, today)
        if (matched != null) {
          date = matched.first
          mark(i, i + lead + matched.second - 1, ParsedCapture.Kind.DATE)
          i += lead + matched.second
          continue
        }
      }
      // Times. A leading "at" is swallowed too, and then a bare "at 9" means 9:00.
      if (time == null) {
        val lead = if (word(i) == "at") 1 else 0
        val matched = matchTime(word(i + lead), allowBareHour = lead == 1)
        if (matched != null) {
          time = matched
          mark(i, i + lead, ParsedCapture.Kind.TIME)
          i += lead + 1
          continue
        }
      }
      i++
    }

    val title = tokens.filterIndexed { idx, _ -> !used[idx] }.joinToString(" ") { it.text }.trim()
    return ParsedCapture(
      title = title,
      // A time with no day means today.
      date = date ?: if (time != null) today else null,
      time = time,
      tags = tags.distinct(),
      folderPath = folder,
      spans = spans.sortedBy { it.start },
    )
  }

  /** Returns the date and how many words it used, or null. */
  private fun matchDate(i: Int, word: (Int) -> String?, today: LocalDate): Pair<LocalDate, Int>? {
    val w = word(i) ?: return null
    when (w) {
      "today", "tonight" -> return today to 1
      "tomorrow", "tmr", "tmrw" -> return today.plusDays(1) to 1
      "yesterday" -> return today.minusDays(1) to 1
    }
    if (w == "next" && word(i + 1) == "week") return today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) to 2
    if (w == "next") WEEKDAYS[word(i + 1)]?.let { return today.with(TemporalAdjusters.next(it)) to 2 }
    if (w == "in") {
      val n = word(i + 1)?.let { IN_DAYS.matchEntire(it) }?.groupValues?.get(1)?.toLong()
      val unit = word(i + 2)
      if (n != null && (unit == "day" || unit == "days")) return today.plusDays(n) to 3
      if (n != null && (unit == "week" || unit == "weeks")) return today.plusWeeks(n) to 3
    }
    WEEKDAYS[w]?.let { return today.with(TemporalAdjusters.nextOrSame(it)) to 1 }
    ISO.matchEntire(w)?.let { m ->
      return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()?.let { it to 1 }
    }
    DAY_MONTH_NUM.matchEntire(w)?.let { m -> return upcoming(today, m.groupValues[2].toInt(), m.groupValues[1].toInt())?.let { it to 1 } }
    // "28 dec", "28th december"
    DAY_NUM.matchEntire(w)?.let { m ->
      MONTHS[word(i + 1)]?.let { month -> return upcoming(today, month.value, m.groupValues[1].toInt())?.let { it to 2 } }
    }
    // "dec 28", "december 28th"
    MONTHS[w]?.let { month ->
      word(i + 1)?.let { DAY_NUM.matchEntire(it) }?.let { m -> return upcoming(today, month.value, m.groupValues[1].toInt())?.let { it to 2 } }
    }
    return null
  }

  /** The next time this day and month comes round, counting today. */
  private fun upcoming(today: LocalDate, month: Int, day: Int): LocalDate? {
    val thisYear = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
    return if (thisYear.isBefore(today)) runCatching { LocalDate.of(today.year + 1, month, day) }.getOrNull() else thisYear
  }

  private fun matchTime(w: String?, allowBareHour: Boolean): LocalTime? {
    w ?: return null
    when (w) {
      "noon", "midday" -> return LocalTime.NOON
      "midnight" -> return LocalTime.MIDNIGHT
    }
    TIME_AMPM.matchEntire(w)?.let { m ->
      var h = m.groupValues[1].toInt()
      val min = m.groupValues[2].ifEmpty { "0" }.toInt()
      if (h !in 1..12 || min > 59) return null
      if (h == 12) h = 0
      if (m.groupValues[3] == "pm") h += 12
      return LocalTime.of(h, min)
    }
    TIME_24.matchEntire(w)?.let { m ->
      val h = m.groupValues[1].toInt()
      val min = m.groupValues[2].toInt()
      return if (h in 0..23 && min in 0..59) LocalTime.of(h, min) else null
    }
    if (allowBareHour) {
      w.toIntOrNull()?.takeIf { it in 0..23 }?.let { return LocalTime.of(it, 0) }
    }
    return null
  }
}
