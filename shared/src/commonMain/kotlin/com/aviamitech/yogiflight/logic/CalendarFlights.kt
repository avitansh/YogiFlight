package com.aviamitech.yogiflight.logic

import com.aviamitech.yogiflight.model.TrackedFlight
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * A flight found in the phone's calendar, such as the "Flight to Denver (UA 486)" events Gmail adds for
 * bookings. [origin] is the departure airport code from the event's location, when it has one.
 */
data class CalendarFlight(
    val airline: String,
    val number: String,
    val origin: String?,
    val originCity: String?,
    val destination: String,
    val departure: Long,
    val timezone: String?,
) {
    val ident: String get() = FlightMatcher.normaliseIdent(airline + number)

    /** The departure date in the event's own time zone, else [fallback]. Gmail uses the calendar's zone, not the airport's. */
    fun date(fallback: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
        Instant.fromEpochMilliseconds(departure).toLocalDateTime(TimeFmt.zoneOrNull(timezone) ?: fallback).date
}

object CalendarFlights {
    private val title = Regex("""^Flight to (.+) \(([A-Z0-9]{2}) ?(\d{1,4})\)$""")
    private val place = Regex("""^(.*?)\s*\b([A-Z]{3})$""")
    private val airportSuffix = Regex("""-[\w ]*Intl$""")

    /** Null when the event is not a flight in that format. */
    fun parse(title: String?, location: String?, start: Long, timezone: String?): CalendarFlight? {
        val match = this.title.matchEntire(title?.trim().orEmpty()) ?: return null
        val (destination, airline, number) = match.destructured
        val from = location?.trim()?.let { place.matchEntire(it) }
        return CalendarFlight(
            airline = airline,
            number = number,
            origin = from?.groupValues?.get(2),
            originCity = from?.groupValues?.get(1)?.takeIf { it.isNotEmpty() },
            destination = destination.replace(airportSuffix, ""),
            departure = start,
            timezone = timezone,
        )
    }

    /** Earliest first, with repeats of one flight on one day dropped, and flights that are already tracked left out. */
    fun untracked(
        found: List<CalendarFlight>,
        tracked: List<TrackedFlight>,
        fallback: TimeZone = TimeZone.currentSystemDefault(),
    ): List<CalendarFlight> {
        val have = tracked.map { FlightMatcher.normaliseIdent(it.ident) to it.date }.toSet()
        return found.sortedBy { it.departure }
            .distinctBy { it.ident to it.date(fallback) }
            .filter { (it.ident to it.date(fallback).toString()) !in have }
    }
}
