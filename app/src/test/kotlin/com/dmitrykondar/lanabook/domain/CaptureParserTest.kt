package com.dmitrykondar.lanabook.domain

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureParserTest {
  // A Sunday.
  private val today = LocalDate.of(2026, 12, 27)

  private fun parse(text: String) = CaptureParser.parse(text, today)

  @Test
  fun fullExample() {
    val p = parse("Call grandma tomorrow 3pm #family /Home")
    assertEquals("Call grandma", p.title)
    assertEquals(LocalDate.of(2026, 12, 28), p.date)
    assertEquals(LocalTime.of(15, 0), p.time)
    assertEquals(listOf("family"), p.tags)
    assertEquals("Home", p.folderPath)
  }

  @Test
  fun plainTextIsJustATitle() {
    val p = parse("Water the plants")
    assertEquals("Water the plants", p.title)
    assertNull(p.date)
    assertNull(p.time)
    assertEquals(emptyList<String>(), p.tags)
    assertNull(p.folderPath)
  }

  @Test
  fun weekdaysCountTodayAndWrapForward() {
    assertEquals(today, parse("Read sunday").date)
    assertEquals(LocalDate.of(2026, 12, 28), parse("Read mon").date)
    assertEquals(LocalDate.of(2027, 1, 1), parse("Read on Friday").date)
    assertEquals(LocalDate.of(2027, 1, 3), parse("Read next sunday").date)
  }

  @Test
  fun leadingOnAndAtAreSwallowed() {
    val p = parse("Dentist on friday at 9")
    assertEquals("Dentist", p.title)
    assertEquals(LocalDate.of(2027, 1, 1), p.date)
    assertEquals(LocalTime.of(9, 0), p.time)
  }

  @Test
  fun explicitDates() {
    assertEquals(LocalDate.of(2026, 12, 31), parse("Party 31 dec").date)
    assertEquals(LocalDate.of(2027, 1, 5), parse("Party jan 5th").date)
    assertEquals(LocalDate.of(2027, 2, 14), parse("Card 14.2").date)
    assertEquals(LocalDate.of(2027, 3, 1), parse("Tax 2027-03-01").date)
    // A day already past this year means next year.
    assertEquals(LocalDate.of(2027, 12, 1), parse("Order 1 dec").date)
  }

  @Test
  fun relativeDates() {
    assertEquals(LocalDate.of(2026, 12, 30), parse("Check in 3 days").date)
    assertEquals(LocalDate.of(2026, 12, 28), parse("Plan next week").date)
    assertEquals(LocalDate.of(2026, 12, 26), parse("Pay the bill yesterday").date)
  }

  @Test
  fun times() {
    assertEquals(LocalTime.of(15, 30), parse("Call 3:30pm").time)
    assertEquals(LocalTime.of(0, 15), parse("Call 12:15am").time)
    assertEquals(LocalTime.of(18, 45), parse("Call 18:45").time)
    assertEquals(LocalTime.NOON, parse("Lunch noon").time)
  }

  @Test
  fun aTimeWithoutADayMeansToday() {
    val p = parse("Stand-up 9am")
    assertEquals(today, p.date)
    assertEquals(LocalTime.of(9, 0), p.time)
  }

  @Test
  fun bareNumbersStayInTheTitle() {
    val p = parse("Buy 3 apples")
    assertEquals("Buy 3 apples", p.title)
    assertNull(p.time)
  }

  @Test
  fun tagsAndNestedFolders() {
    val p = parse("Wrap gifts #Family #shopping #family /Home/Gifts")
    assertEquals("Wrap gifts", p.title)
    assertEquals(listOf("family", "shopping"), p.tags)
    assertEquals("Home/Gifts", p.folderPath)
  }

  @Test
  fun spansPointAtTheOriginalText() {
    val text = "Call grandma tomorrow 3pm #family"
    val p = parse(text)
    val pieces = p.spans.map { text.substring(it.start, it.end) to it.kind }
    assertEquals(
      listOf("tomorrow" to ParsedCapture.Kind.DATE, "3pm" to ParsedCapture.Kind.TIME, "#family" to ParsedCapture.Kind.TAG),
      pieces,
    )
  }
}
