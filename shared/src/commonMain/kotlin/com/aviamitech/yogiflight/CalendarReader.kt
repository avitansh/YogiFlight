package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable
import com.aviamitech.yogiflight.logic.CalendarFlight

/**
 * Gives a function that reads the flights in the phone's calendar, asking for the calendar permission
 * first if needed. Only events whose title starts "Flight to" are read.
 *
 * [onRead] gets the flights, or null when the permission was refused. The function returns false when the
 * phone cannot read a calendar this way.
 */
@Composable
expect fun rememberCalendarReader(onRead: (List<CalendarFlight>?) -> Unit): () -> Boolean
