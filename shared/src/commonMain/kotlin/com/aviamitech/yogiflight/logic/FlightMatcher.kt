package com.aviamitech.yogiflight.logic

import com.aviamitech.yogiflight.model.FlightSnapshot
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Whether AirLabs can be asked about a travel date yet. It lists flights only a few hours ahead. */
enum class Availability { TOO_EARLY, TOO_OLD, LISTED }

object FlightMatcher {
    private val PAST = 1.days
    private val AHEAD = 10.hours - 10.minutes

    /** Upper case, no spaces, and no leading zeros in the number: "dl 0808" becomes "DL808", as flights are listed. */
    fun normaliseIdent(input: String): String {
        val clean = input.uppercase().filter { it.isLetterOrDigit() }
        // The airline code is two characters (which may include a digit), or three letters in the ICAO form.
        val codeLength = if (clean.length > 3 && clean.take(3).all { it.isLetter() } && clean[3].isDigit()) 3 else 2
        if (clean.length <= codeLength) return clean
        return clean.take(codeLength) + clean.drop(codeLength).trimStart('0').ifEmpty { "0" }
    }

    /** [date] is the departure date at the origin; the span checked covers that date in every time zone. */
    fun availability(date: LocalDate, now: Instant): Availability {
        val start = date.atStartOfDayIn(TimeZone.UTC) - 14.hours
        val end = date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(TimeZone.UTC) + 12.hours
        return when {
            end <= now - PAST -> Availability.TOO_OLD
            start >= now + AHEAD -> Availability.TOO_EARLY
            else -> Availability.LISTED
        }
    }

    /** Flights departing on [date] in the origin's local time, earliest first. */
    fun candidates(flights: List<FlightSnapshot>, date: LocalDate, originFilter: String?): List<FlightSnapshot> {
        val origin = originFilter?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        return flights
            .filter { s ->
                val dep = s.scheduledDeparture ?: return@filter false
                TimeFmt.local(dep, TimeFmt.zoneOrNull(s.origin.timezone) ?: TimeZone.UTC).date == date
            }
            .filter { s -> origin == null || s.origin.code.uppercase() == origin || s.origin.lookupCode.uppercase() == origin }
            .distinctBy { it.id }
            .sortedBy { it.scheduledDeparture }
    }

    /** That day's flights from any airport, for when [originFilter] was given but matched none of them. */
    fun elsewhere(flights: List<FlightSnapshot>, date: LocalDate, originFilter: String?): List<FlightSnapshot> =
        if (originFilter.isNullOrBlank() || candidates(flights, date, originFilter).isNotEmpty()) {
            emptyList()
        } else {
            candidates(flights, date, null)
        }
}
