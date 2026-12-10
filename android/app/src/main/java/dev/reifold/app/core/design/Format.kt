package dev.reifold.app.core.design

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The date picker reports a moment at midnight in UTC, while a due date is a
 * date without a time zone. Converting through UTC on both sides keeps the
 * chosen day from moving when the device zone is west of Greenwich.
 */
fun localDateToUtcMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** A date in the device locale, without a time or a zone. */
fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** A time in the device locale, without a date or a zone. */
fun formatTime(time: LocalTime): String =
    time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/**
 * A deadline that carries a time. The time is shown beside the day because the
 * two are one deadline, not two facts the person has to join up.
 */
fun formatDateTime(date: LocalDate, time: LocalTime?): String =
    if (time == null) formatDate(date) else "${formatDate(date)}, ${formatTime(time)}"
