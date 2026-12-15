package com.aviamitech.yogiflight.logic

import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.Progress
import com.aviamitech.yogiflight.model.TrackedFlight
import kotlin.math.abs

enum class BadgeTone { GOOD, WARN, BAD, QUIET }

/** The flight's state in a word or two, shown in the corner of its card. */
data class FlightBadge(val label: String, val tone: BadgeTone)

/** What a flight's card shows at a glance. Nothing here is sent as a text. */
object FlightSummary {
    fun badge(s: FlightSnapshot): FlightBadge = when {
        s.cancelled -> FlightBadge("Cancelled", BadgeTone.BAD)
        s.progress == Progress.ARRIVED -> FlightBadge("Arrived", BadgeTone.QUIET)
        s.progress == Progress.LANDED -> FlightBadge("Landed", BadgeTone.QUIET)
        s.progress == Progress.TOOK_OFF -> FlightBadge("In the air", BadgeTone.GOOD)
        s.progress == Progress.LEFT_GATE -> FlightBadge("Left the gate", BadgeTone.GOOD)
        s.plannedDeparture == null -> FlightBadge("Scheduled", BadgeTone.QUIET)
        else -> {
            val late = lateBy(s)
            when {
                late >= Stages.DELAY_THRESHOLD_MS -> FlightBadge("Delayed ${duration(late)}", BadgeTone.WARN)
                late <= -Stages.DELAY_THRESHOLD_MS -> FlightBadge("Early ${duration(-late)}", BadgeTone.WARN)
                else -> FlightBadge("On time", BadgeTone.GOOD)
            }
        }
    }

    /** A friendly line for the card, shown in the app only (never texted). Null when the flight is cancelled. */
    fun greeting(flight: TrackedFlight): String? {
        val s = flight.snapshot ?: return "Have a safe trip!"
        return when {
            s.cancelled -> null
            s.progress >= Progress.LANDED -> {
                val city = s.destination.city?.trim()?.takeIf { it.isNotEmpty() }
                (city?.let { "Welcome to $it! " } ?: "Welcome! ") + "Hope you enjoyed the trip."
            }
            s.progress >= Progress.LEFT_GATE -> "Have a safe flight!"
            else -> "Have a safe trip!"
        }
    }

    /**
     * How far the expected departure is from the schedule; negative when it is earlier.
     * Gate times are compared with gate times and take-off times with take-off times, never one with the other.
     */
    fun lateBy(s: FlightSnapshot): Long = when {
        s.estimatedOut != null && s.scheduledOut != null -> s.estimatedOut - s.scheduledOut
        s.estimatedOff != null && s.scheduledOff != null -> s.estimatedOff - s.scheduledOff
        else -> 0
    }

    /** True when the departure has moved enough that the card should also show the scheduled time. */
    fun departureMoved(s: FlightSnapshot): Boolean =
        s.progress == Progress.NONE && !s.cancelled && abs(lateBy(s)) >= Stages.DELAY_THRESHOLD_MS

    /** When it left, once it has; until then, when it is due to. */
    fun departureTime(s: FlightSnapshot): Long? = s.actualOut ?: s.actualOff ?: s.plannedDeparture

    /** When it got in, once it has; until then, when it is due to. */
    fun arrivalTime(s: FlightSnapshot): Long? = s.actualIn ?: s.actualOn ?: s.plannedArrival

    fun duration(ms: Long): String {
        val minutes = ms / 60_000
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours == 0L -> "$minutes min"
            rest == 0L -> "$hours h"
            else -> "$hours h $rest min"
        }
    }

    /** The stages that make up the journey line; Delay, Gate and Cancelled are news, not places along it. */
    val JOURNEY = setOf(
        com.aviamitech.yogiflight.model.TextKind.FLIGHT,
        com.aviamitech.yogiflight.model.TextKind.AT_GATE,
        com.aviamitech.yogiflight.model.TextKind.BOARDED,
        com.aviamitech.yogiflight.model.TextKind.DEPARTED,
        com.aviamitech.yogiflight.model.TextKind.LANDED,
        com.aviamitech.yogiflight.model.TextKind.LEFT_AIRPORT,
    )
}
