package com.example.domain

import android.content.Context
import android.text.format.DateFormat
import com.example.data.TimeFormatPreference
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

const val STANDARD_MAX_DURATION_MINUTES = 24 * 60
const val EXTENDED_MAX_DURATION_MINUTES = 30 * 24 * 60
const val DEFAULT_QUICK_LOCK_DURATION_MINUTES = 30
const val MAX_SCHEDULE_EXTRA_DAYS = 29
val DEFAULT_LOCK_DURATION_PRESETS = listOf(5, 10, 15, 30, 45, 60, 120, 480)

enum class Weekday(
  val bit: Int,
  val calendarDay: Int,
  val singleChar: String,
  val shortName: String,
) {
  MONDAY(1 shl 0, Calendar.MONDAY, "M", "Mon"),
  TUESDAY(1 shl 1, Calendar.TUESDAY, "T", "Tue"),
  WEDNESDAY(1 shl 2, Calendar.WEDNESDAY, "W", "Wed"),
  THURSDAY(1 shl 3, Calendar.THURSDAY, "T", "Thu"),
  FRIDAY(1 shl 4, Calendar.FRIDAY, "F", "Fri"),
  SATURDAY(1 shl 5, Calendar.SATURDAY, "S", "Sat"),
  SUNDAY(1 shl 6, Calendar.SUNDAY, "S", "Sun");

  companion object {
    const val ALL_DAYS_MASK: Int = (1 shl 7) - 1
    const val WEEKDAYS_MASK: Int = (1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4)
    const val WEEKENDS_MASK: Int = (1 shl 5) or (1 shl 6)

    fun fromCalendarDay(calendarDay: Int): Weekday =
      entries.firstOrNull { it.calendarDay == calendarDay } ?: MONDAY

    fun previousDay(weekday: Weekday): Weekday {
      val idx = (weekday.ordinal - 1 + entries.size) % entries.size
      return entries[idx]
    }

    fun isDaySelected(mask: Int, weekday: Weekday): Boolean = (mask and weekday.bit) != 0

    fun toggleDay(mask: Int, weekday: Weekday): Int = mask xor weekday.bit

    fun formatDaysSummary(mask: Int): String {
      return when (mask) {
        ALL_DAYS_MASK -> "Every day"
        WEEKDAYS_MASK -> "Weekdays"
        WEEKENDS_MASK -> "Weekends"
        0 -> "No days"
        else -> entries.filter { (mask and it.bit) != 0 }.joinToString(", ") { it.shortName }
      }
    }
  }
}

fun resolveIs24Hour(context: Context, preference: TimeFormatPreference): Boolean =
  when (preference) {
    TimeFormatPreference.SYSTEM -> DateFormat.is24HourFormat(context)
    TimeFormatPreference.H12 -> false
    TimeFormatPreference.H24 -> true
  }

fun formatMinutesAsTime(totalMinutes: Int, is24Hour: Boolean = false): String {
  val clamped = ((totalMinutes % 1440) + 1440) % 1440
  val hour24 = clamped / 60
  val minute = clamped % 60
  if (is24Hour) {
    return String.format(Locale.US, "%02d:%02d", hour24, minute)
  }
  val amPm = if (hour24 < 12) "AM" else "PM"
  val hour12 =
    when {
      hour24 == 0 -> 12
      hour24 > 12 -> hour24 - 12
      else -> hour24
    }
  return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
}

fun formatClockHour(hour: Int, is24Hour: Boolean = false): String =
  formatMinutesAsTime(hour.coerceIn(0, 23) * 60, is24Hour)

fun formatTimestampAsTime(millis: Long, is24Hour: Boolean): String {
  val pattern = if (is24Hour) "HH:mm" else "h:mm a"
  return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

fun formatDurationHuman(minutes: Int): String {
  val d = minutes / STANDARD_MAX_DURATION_MINUTES
  val remAfterDays = minutes % STANDARD_MAX_DURATION_MINUTES
  val h = remAfterDays / 60
  val m = remAfterDays % 60
  return when {
    d > 0 && h > 0 && m > 0 -> "${d}d ${h}h ${m}m"
    d > 0 && h > 0 -> "${d}d ${h}h"
    d > 0 && m > 0 -> "${d}d ${m}m"
    d > 0 -> "${d}d"
    h > 0 && m > 0 -> "${h}h ${m}m"
    h > 0 -> "${h}h 00m"
    else -> "${m}m"
  }
}

fun formatDurationCompact(minutes: Int): String {
  val d = minutes / STANDARD_MAX_DURATION_MINUTES
  val remAfterDays = minutes % STANDARD_MAX_DURATION_MINUTES
  val h = remAfterDays / 60
  val m = remAfterDays % 60
  return when {
    d > 0 && h > 0 && m > 0 -> "${d}d ${h}h ${m}m"
    d > 0 && h > 0 -> "${d}d ${h}h"
    d > 0 && m > 0 -> "${d}d ${m}m"
    d > 0 -> "${d}d"
    h > 0 && m > 0 -> "${h}h ${m}m"
    h > 0 -> "${h}h"
    else -> "${m}m"
  }
}

fun formatRemainingMillis(remainingMillis: Long): String {
  if (remainingMillis <= 0L) return "00:00"
  val totalSeconds = (remainingMillis + 999L) / 1000L
  val days = totalSeconds / 86_400L
  val hours = (totalSeconds % 86_400L) / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return when {
    days > 0L -> String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
    hours > 0L -> String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else -> String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}
