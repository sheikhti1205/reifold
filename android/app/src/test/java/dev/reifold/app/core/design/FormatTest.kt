package dev.reifold.app.core.design

import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** The date picker speaks UTC milliseconds; a due date is a day without a zone. */
class FormatTest {

    @Test
    fun aDueDateKeepsItsDayThroughTheDatePicker() {
        val date = LocalDate.of(2027, 3, 28)

        assertEquals(date, utcMillisToLocalDate(localDateToUtcMillis(date)))
    }

    @Test
    fun theDatePickerStartsAtMidnightUtc() {
        assertEquals(
            Instant.parse("2027-03-28T00:00:00Z").toEpochMilli(),
            localDateToUtcMillis(LocalDate.of(2027, 3, 28)),
        )
    }

    @Test
    fun aDueDateIsWrittenWithoutATime() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("Mar 28, 2027", formatDate(LocalDate.of(2027, 3, 28)))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
