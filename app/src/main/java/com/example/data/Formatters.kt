package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.random.Random

private val BASE36_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz"

fun formatRs(amount: Double): String {
  val rounded = amount.roundToLong()
  return formatRs(rounded)
}

fun formatRs(amount: Long): String {
  val formatted = NumberFormat.getNumberInstance(Locale.US).format(abs(amount))
  return if (amount < 0L) "−Rs $formatted" else "Rs $formatted"
}

fun formatDateYmd(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
  val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
  sdf.timeZone = timeZone
  return sdf.format(Date(millis))
}

fun todayYmd(clockMillis: Long = System.currentTimeMillis()): String = formatDateYmd(clockMillis)

fun nowIsoString(clockMillis: Long = System.currentTimeMillis()): String {
  val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
  sdf.timeZone = TimeZone.getTimeZone("UTC")
  return sdf.format(Date(clockMillis))
}

fun newRecordId(clockMillis: Long = System.currentTimeMillis()): String {
  val ts = clockMillis.toString(36)
  val rand = buildString(6) {
    repeat(6) { append(BASE36_CHARS[Random.nextInt(BASE36_CHARS.length)]) }
  }
  return "x$ts$rand"
}

fun formatDisplayDate(ymd: String?, includeYear: Boolean): String {
  if (ymd.isNullOrBlank()) return "—"
  return try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val parsed = parser.parse(ymd.trim()) ?: return ymd
    val pattern = if (includeYear) "d MMM yyyy" else "d MMM"
    SimpleDateFormat(pattern, Locale.US).format(parsed)
  } catch (_: Exception) {
    ymd
  }
}

fun last7DaysDates(clockMillis: Long = System.currentTimeMillis(), timeZone: TimeZone = TimeZone.getDefault()): List<Pair<String, String>> {
  val cal = java.util.Calendar.getInstance(timeZone).apply {
    timeInMillis = clockMillis
    set(java.util.Calendar.HOUR_OF_DAY, 12)
    set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0)
    set(java.util.Calendar.MILLISECOND, 0)
    add(java.util.Calendar.DAY_OF_YEAR, -6)
  }
  val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
  return (0 until 7).map { idx ->
    val ymd = sdf.format(cal.time)
    val dayLetter =
      when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
        java.util.Calendar.MONDAY -> "M"
        java.util.Calendar.TUESDAY -> "T"
        java.util.Calendar.WEDNESDAY -> "W"
        java.util.Calendar.THURSDAY -> "T"
        java.util.Calendar.FRIDAY -> "F"
        java.util.Calendar.SATURDAY -> "S"
        else -> "S"
      }
    if (idx < 6) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
    ymd to dayLetter
  }
}

