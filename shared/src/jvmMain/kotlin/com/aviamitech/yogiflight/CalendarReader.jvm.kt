package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable
import com.aviamitech.yogiflight.logic.CalendarFlight

/** The PC build exists only to run the shared tests, so it has no calendar to read. */
@Composable
actual fun rememberCalendarReader(onRead: (List<CalendarFlight>?) -> Unit): () -> Boolean = { false }
