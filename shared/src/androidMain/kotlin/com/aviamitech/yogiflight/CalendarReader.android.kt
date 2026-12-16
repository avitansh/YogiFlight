package com.aviamitech.yogiflight

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.aviamitech.yogiflight.logic.CalendarFlight
import com.aviamitech.yogiflight.logic.CalendarFlights
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val HALF_DAY_MS = 12 * 60 * 60 * 1000L
private const val FOUR_MONTHS_MS = 120 * 24 * 60 * 60 * 1000L

/** Flights leaving from half a day ago to four months ahead. Blocking; call from a background dispatcher. */
private fun readCalendar(context: Context): List<CalendarFlight> {
    val now = System.currentTimeMillis()
    val projection = arrayOf(
        CalendarContract.Events.TITLE,
        CalendarContract.Events.EVENT_LOCATION,
        CalendarContract.Events.DTSTART,
        CalendarContract.Events.EVENT_TIMEZONE,
    )
    val selection = "${CalendarContract.Events.TITLE} LIKE ? AND ${CalendarContract.Events.DTSTART} BETWEEN ? AND ? " +
        "AND ${CalendarContract.Events.DELETED} = 0"
    val args = arrayOf("Flight to %", (now - HALF_DAY_MS).toString(), (now + FOUR_MONTHS_MS).toString())
    val found = mutableListOf<CalendarFlight>()
    runCatching {
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            "${CalendarContract.Events.DTSTART} ASC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                CalendarFlights.parse(cursor.getString(0), cursor.getString(1), cursor.getLong(2), cursor.getString(3))
                    ?.let { found += it }
            }
        }
    }
    return found
}

@Composable
actual fun rememberCalendarReader(onRead: (List<CalendarFlight>?) -> Unit): () -> Boolean {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(onRead)

    fun read() {
        scope.launch { latest.value(withContext(Dispatchers.IO) { readCalendar(context) }) }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) read() else latest.value(null)
    }
    return remember(permission) {
        {
            val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
            if (allowed) read() else permission.launch(Manifest.permission.READ_CALENDAR)
            true
        }
    }
}
