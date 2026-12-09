package com.justtrack.app.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

// java.time-style constructors, so the tests read the same as before the move to kotlinx-datetime.

fun LocalDate.Companion.of(year: Int, month: Int, day: Int): LocalDate = LocalDate(year, month, day)

fun LocalDate.Companion.ofEpochDay(epochDay: Long): LocalDate = dateOfEpochDay(epochDay)

fun LocalDate.Companion.now(): LocalDate = todayLocal()

fun YearMonth.Companion.of(year: Int, month: Int): YearMonth = YearMonth(year, month)

fun YearMonth.Companion.from(date: LocalDate): YearMonth = yearMonthOf(date)

fun LocalDateTime.Companion.of(year: Int, month: Int, day: Int, hour: Int, minute: Int): LocalDateTime =
    LocalDateTime(year, month, day, hour, minute)

@OptIn(kotlin.time.ExperimentalTime::class)
fun LocalDate.atTimeUtcMillis(hour: Int, minute: Int): Long =
    atTime(hour, minute).toInstant(TimeZone.UTC).toEpochMilliseconds()

@OptIn(kotlin.time.ExperimentalTime::class)
fun LocalDate.startOfDayUtcMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

fun LocalDateTime.isAfter(other: LocalDateTime): Boolean = this > other
