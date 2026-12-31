package dev.eduarddragu.anotherlauncher.data

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.util.Log
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class Event(val title: String, val start: LocalDateTime)

private fun Long.toLocal() = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

fun canReadCalendar(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

fun nextAlarm(context: Context): LocalDateTime? = context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime?.toLocal()

/** What's still to come with a time, today and in the six days after: a week from now the weekday would read as today. All-day and declined ones don't count. */
fun nextEvents(context: Context): List<Event> {
  if (!canReadCalendar(context)) return emptyList()
  val now = System.currentTimeMillis()
  val range = Instances.CONTENT_URI.buildUpon().also {
    ContentUris.appendId(it, now)
    ContentUris.appendId(it, LocalDate.now().plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1)
  }.build()
  val selection = "${Instances.ALL_DAY} = 0 AND ${Instances.VISIBLE} = 1 AND ${Instances.BEGIN} >= $now AND ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED}"
  // A calendar provider that fails must not take the home screen down with it.
  return runCatching {
    context.contentResolver.query(range, arrayOf(Instances.TITLE, Instances.BEGIN), selection, null, "${Instances.BEGIN} ASC")?.use {
      generateSequence { if (it.moveToNext()) Event(it.getString(0).orEmpty().ifBlank { "Busy" }, it.getLong(1).toLocal()) else null }.toList()
    }
  }.onFailure { Log.w("Glance", "Calendar query failed", it) }.getOrNull().orEmpty()
}
