package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable
import com.aviamitech.yogiflight.logic.CalendarFlight

/**
 * Reading the iPhone calendar (EventKit) is not written yet: Add flight tells the user the calendar is not
 * available on this phone. The iPhone code cannot be built on Windows, so it is left for a Mac session.
 */
@Composable
actual fun rememberCalendarReader(onRead: (List<CalendarFlight>?) -> Unit): () -> Boolean = { false }
