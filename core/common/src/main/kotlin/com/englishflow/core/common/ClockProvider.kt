package com.englishflow.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Clock abstraction enabling deterministic date/streak/UTC tests. */
interface ClockProvider {
    fun nowUtcMillis(): Long
    fun elapsedRealtimeMillis(): Long = System.nanoTime() / 1_000_000L
    fun zoneId(): ZoneId
    fun currentLocalDate(): LocalDate = Instant.ofEpochMilli(nowUtcMillis()).atZone(zoneId()).toLocalDate()
    fun currentUtcDateString(): String = UtcTimeFormatter.formatUtcDate(nowUtcMillis())
    fun currentLocalDateString(): String = currentLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
}

class SystemClockProvider : ClockProvider {
    override fun nowUtcMillis(): Long = System.currentTimeMillis()
    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}

/**
 * Utilities for storing UTC timestamps/dates while formatting in the user's local timezone.
 */
object UtcTimeFormatter {
    private val localDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

    fun toLocalDate(utcMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(utcMillis).atZone(zoneId).toLocalDate()

    fun formatLocalDateKey(utcMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        toLocalDate(utcMillis, zoneId).format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun formatUtcDate(utcMillis: Long): String =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun formatLocalDateTime(utcMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(utcMillis).atZone(zoneId).format(localDateTimeFormatter)

    fun formatDurationSeconds(seconds: Long): String {
        val safeSeconds = seconds.coerceAtLeast(0L)
        val hours = safeSeconds / 3600
        val minutes = (safeSeconds % 3600) / 60
        val secs = safeSeconds % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m ${secs}s"
            else -> "${secs}s"
        }
    }
}
