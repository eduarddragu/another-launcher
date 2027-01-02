package dev.eduarddragu.anotherlauncher.data

import android.Manifest
import android.app.AlarmManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.util.Log
import dev.eduarddragu.anotherlauncher.domain.Shown
import dev.eduarddragu.anotherlauncher.domain.timeInFront
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class Event(val title: String, val start: LocalDateTime)

private fun Long.toLocal() = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

fun canReadCalendar(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/** What the two top tiles show, read again every minute and whenever Home comes back. */
data class Now(val time: LocalDateTime, val alarm: LocalDateTime? = null, val events: List<Event> = emptyList(), val calendar: Boolean = true)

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

/** How long an app was in front today, however it was opened. Zero without the usage access that's given by hand in Android's settings. */
fun timeToday(context: Context, pkg: String): Long {
  val now = System.currentTimeMillis()
  val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
  return runCatching {
    val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(midnight, now)
    val event = UsageEvents.Event()
    val shown = buildList {
      while (events.getNextEvent(event)) {
        when (event.eventType) {
          UsageEvents.Event.DEVICE_SHUTDOWN -> add(Shown(event.timeStamp, null, on = false))
          // Leaving an app doesn't always record the pause: sometimes only the stop is there.
          // shortcut: two screens of the same class count as one, and the first one's stop ends both. Tell them apart if Android ever makes instanceId public.
          UsageEvents.Event.ACTIVITY_RESUMED, UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED ->
            if (event.packageName == pkg) add(Shown(event.timeStamp, event.className, event.eventType == UsageEvents.Event.ACTIVITY_RESUMED))
        }
      }
    }
    timeInFront(shown, midnight, now)
  }.onFailure { Log.w("Glance", "No usage for $pkg", it) }.getOrDefault(0)
}
