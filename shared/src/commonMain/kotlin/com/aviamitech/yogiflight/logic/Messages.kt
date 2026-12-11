package com.aviamitech.yogiflight.logic

import com.aviamitech.yogiflight.model.AirportRef
import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.Progress
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Formats times in the airport's own time zone. Output is plain ASCII so a text stays in one SMS segment. */
class TimeFmt(use24h: Boolean) {
    private val timeFormat = LocalDateTime.Format {
        if (use24h) {
            hour(); char(':'); minute()
        } else {
            amPmHour(Padding.NONE); char(':'); minute(); char(' '); amPmMarker("AM", "PM")
        }
    }
    private val dateFormat = LocalDateTime.Format {
        dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); char(' '); day(Padding.NONE); char(' ')
        monthName(MonthNames.ENGLISH_ABBREVIATED)
    }

    fun time(epochMs: Long, timezone: String?): String {
        val zone = zoneOrNull(timezone)
        val text = timeFormat.format(local(epochMs, zone ?: TimeZone.UTC))
        return if (zone == null) "$text UTC" else text
    }

    fun date(epochMs: Long, timezone: String?): String =
        dateFormat.format(local(epochMs, zoneOrNull(timezone) ?: TimeZone.UTC))

    companion object {
        fun zoneOrNull(timezone: String?): TimeZone? = timezone?.let { runCatching { TimeZone.of(it) }.getOrNull() }

        fun local(epochMs: Long, zone: TimeZone): LocalDateTime =
            Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone)
    }
}

/** Wording of every text. Departure times are local to the origin, arrival times local to the destination. */
class Messages(private val fmt: TimeFmt) {

    fun flight(s: FlightSnapshot): String {
        val route = "${s.ident} ${s.origin.code} to ${s.destination.code}"
        if (s.cancelled) return cancelled(s)
        if (s.progress != Progress.NONE) return "Flying $route. ${progress(s)}"
        val dep = s.plannedDeparture
        val arr = s.plannedArrival
        return buildString {
            append("Flying $route")
            if (dep != null) append(" on ${fmt.date(dep, s.origin.timezone)}")
            append(".")
            if (dep != null) append(" Departs ${depTime(s, dep)}${fromGate(s)}")
            if (dep != null && arr != null) append(", arrives ${arrTime(s, arr)}.") else if (dep != null) append(".")
            append(" Updates to follow.")
        }
    }

    fun delay(s: FlightSnapshot, previousDeparture: Long): String {
        val dep = s.plannedDeparture ?: previousDeparture
        val lead = if (dep > previousDeparture) "${s.ident} is delayed. Now departs" else "${s.ident} now departs earlier:"
        return buildString {
            append("$lead ${s.origin.code} at ${depTime(s, dep)} (was ${depTime(s, previousDeparture)})${fromGate(s)}.")
            s.plannedArrival?.let { append(" Arrives ${s.destination.code} about ${arrTime(s, it)}.") }
        }
    }

    fun gate(s: FlightSnapshot, previousGate: String?): String =
        if (previousGate == null) {
            "${s.ident} departs ${s.origin.code} from gate ${s.gateOrigin}."
        } else {
            "${s.ident} gate change at ${s.origin.code}: now gate ${s.gateOrigin} (was $previousGate)."
        }

    fun cancelled(s: FlightSnapshot): String {
        val date = s.scheduledDeparture?.let { " on ${fmt.date(it, s.origin.timezone)}" }.orEmpty()
        return "${s.ident} ${s.origin.code} to ${s.destination.code}$date has been cancelled."
    }

    /** The text for how far the flight has got: departed, landed, or at the gate. */
    fun progress(s: FlightSnapshot): String = when (s.progress) {
        Progress.NONE -> statusLine(s)
        // Pushback and take-off are reported as one "departed" text.
        Progress.LEFT_GATE, Progress.TOOK_OFF -> departed(s)
        Progress.LANDED, Progress.ARRIVED -> landed(s)
    }

    fun departed(s: FlightSnapshot): String = buildString {
        append("${s.ident} departed ${s.origin.code}")
        (s.actualOut ?: s.actualOff)?.let { append(" at ${depTime(s, it)}") }
        append(".")
        s.plannedArrival?.let { append(" Arrives ${s.destination.code} about ${arrTime(s, it)}.") }
    }

    fun landed(s: FlightSnapshot): String = buildString {
        val landedAt = s.actualOn
        if (s.actualIn == null) {
            append("${s.ident} landed ${place(s.destination)}")
            landedAt?.let { append(" at ${arrTime(s, it)}") }
            append(".")
        } else {
            val gate = s.gateDestination?.let { "gate $it" } ?: "the gate"
            if (landedAt != null) {
                append("${s.ident} landed ${place(s.destination)} at ${arrTime(s, landedAt)} and is at $gate")
            } else {
                append("${s.ident} is at $gate ${place(s.destination)}")
            }
            append(" (${arrTime(s, s.actualIn)}).")
            s.baggageClaim?.let { append(" Baggage claim $it.") }
        }
    }

    fun leftAirport(s: FlightSnapshot): String = "Left ${s.destination.code} airport after ${s.ident}."

    fun atGate(s: FlightSnapshot): String {
        val gate = s.gateOrigin?.let { "gate $it" } ?: "the gate"
        val departs = s.plannedDeparture?.let { " Departs ${depTime(s, it)}." }.orEmpty()
        return "At $gate for ${s.ident} to ${s.destination.code}.$departs"
    }

    fun boarded(s: FlightSnapshot): String = buildString {
        append("Boarded ${s.ident} to ${s.destination.code}.")
        val dep = s.plannedDeparture
        val arr = s.plannedArrival
        if (dep != null) {
            append(" Departs ${depTime(s, dep)}")
            if (arr != null) append(", arrives about ${arrTime(s, arr)}")
            append(".")
        }
    }

    /** Short status for the app screen; never sent as a text on its own. */
    fun statusLine(s: FlightSnapshot): String = when {
        s.cancelled -> "Cancelled"
        s.progress == Progress.NONE -> buildString {
            val dep = s.plannedDeparture
            val arr = s.plannedArrival
            if (dep != null) append("Departs ${depTime(s, dep)}") else append("Departure time not published yet")
            s.gateOrigin?.let { append(", gate $it") }
            if (arr != null) append(". Arrives ${arrTime(s, arr)}")
        }
        s.progress == Progress.LEFT_GATE -> "Left the gate" + s.actualOut?.let { " at ${depTime(s, it)}" }.orEmpty()
        s.progress == Progress.TOOK_OFF ->
            "In the air" + s.plannedLanding?.let { ". Lands about ${arrTime(s, it)}" }.orEmpty()
        s.progress == Progress.LANDED -> "Landed" + s.actualOn?.let { " at ${arrTime(s, it)}" }.orEmpty()
        else -> "Arrived" + s.actualIn?.let { " at ${arrTime(s, it)}" }.orEmpty()
    }

    /** Where the flight came down: the city when known, else the airport's name, else just its code. */
    private fun place(airport: AirportRef): String {
        val city = airport.city?.let(::plain)
        val name = airport.name?.let(::plain)
        return when {
            city != null -> "in $city (${airport.code})"
            name != null -> "at $name (${airport.code})"
            else -> "at ${airport.code}"
        }
    }

    /** Accents are dropped so the text stays in one SMS; a name that still is not ASCII is left out. */
    private fun plain(text: String): String? {
        val stripped = text.trim().map(::unaccent).joinToString("")
        return stripped.takeIf { it.isNotEmpty() && it.all { c -> c.code in 32..126 } }
    }

    private fun unaccent(c: Char): Char {
        val base = ACCENTED.firstOrNull { c.lowercaseChar() in it }?.first() ?: return c
        return if (c.isUpperCase()) base.uppercaseChar() else base
    }

    private fun fromGate(s: FlightSnapshot): String = s.gateOrigin?.let { " from gate $it" }.orEmpty()
    private fun depTime(s: FlightSnapshot, epochMs: Long): String = fmt.time(epochMs, s.origin.timezone)
    private fun arrTime(s: FlightSnapshot, epochMs: Long): String = fmt.time(epochMs, s.destination.timezone)

    private companion object {
        /** Each entry is a plain letter followed by its accented forms. */
        val ACCENTED = listOf("aàáâãäåā", "cç", "eèéêëē", "iìíîïī", "nñ", "oòóôõöøō", "uùúûüū", "yýÿ")
    }
}
