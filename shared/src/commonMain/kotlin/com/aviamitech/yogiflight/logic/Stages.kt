package com.aviamitech.yogiflight.logic

import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.Progress
import com.aviamitech.yogiflight.model.TextKind
import com.aviamitech.yogiflight.model.Told
import kotlin.math.abs

/** SENT: the family has it. READY: tap to send it now. LATER: not yet, shown so the traveller knows it is coming. */
enum class StageState { SENT, READY, LATER }

/** One tab under a flight. [text] is what would be sent, and is set only when the stage is READY. */
data class Stage(val kind: TextKind, val label: String, val state: StageState, val text: String? = null)

/**
 * Works out the row of stages under a flight from its latest reading and what has been sent.
 * Nothing is sent by the app itself: a READY stage is a text waiting for the traveller's tap.
 */
object Stages {
    const val DELAY_THRESHOLD_MS = 15 * 60_000L

    /** The flight-details text is offered this close to departure, so it carries the times as they stand on the day. */
    const val FLIGHT_LEAD_MS = 2 * 60 * 60_000L

    /**
     * [off] holds the kinds switched off in Settings, which are left out. With [now] given, the flight
     * text is shown as LATER until [FLIGHT_LEAD_MS] before departure; without it, it is always ready.
     */
    fun of(s: FlightSnapshot, told: Told, messages: Messages, off: Set<TextKind> = emptySet(), now: Long? = null): List<Stage> =
        all(s, told, messages, off, now).filter { it.kind !in off }

    /** Held back while the flight is far off. A cancellation or a flight already under way is never held. */
    private fun holdingFlightText(s: FlightSnapshot, now: Long?): Boolean {
        val departure = s.plannedDeparture ?: return false
        return now != null && !s.cancelled && s.progress == Progress.NONE && departure - now > FLIGHT_LEAD_MS
    }

    private fun all(s: FlightSnapshot, told: Told, messages: Messages, off: Set<TextKind>, now: Long?): List<Stage> {
        fun sent(kind: TextKind) = kind in told.kinds
        fun done(kind: TextKind, label: String) = Stage(kind, label, StageState.SENT)
        fun ready(kind: TextKind, label: String, text: String) = Stage(kind, label, StageState.READY, text)
        fun later(kind: TextKind, label: String) = Stage(kind, label, StageState.LATER)

        val stages = mutableListOf<Stage>()
        stages += when {
            sent(TextKind.FLIGHT) -> done(TextKind.FLIGHT, "Flight")
            holdingFlightText(s, now) -> later(TextKind.FLIGHT, "Flight")
            else -> ready(TextKind.FLIGHT, "Flight", messages.flight(s))
        }
        // With the flight text switched off, the family is taken to know the flight as it was scheduled.
        val flightKnown = sent(TextKind.FLIGHT) || TextKind.FLIGHT in off

        if (s.cancelled) {
            // Nothing after a cancellation is worth a text.
            if (sent(TextKind.CANCELLED)) {
                stages += done(TextKind.CANCELLED, "Cancelled")
            } else if (flightKnown) {
                stages += ready(TextKind.CANCELLED, "Cancelled", messages.cancelled(s))
            }
            return stages
        }

        val before = s.progress == Progress.NONE
        val landed = s.progress >= Progress.LANDED

        // Changes are only news once the family has the flight's details to compare them with.
        if (before && flightKnown) {
            val planned = s.plannedDeparture
            val toldDeparture = told.departure ?: s.scheduledDeparture
            val delayed = TextKind.DELAY !in off && planned != null && toldDeparture != null &&
                abs(planned - toldDeparture) >= DELAY_THRESHOLD_MS
            if (delayed) stages += ready(TextKind.DELAY, "Delay", messages.delay(s, toldDeparture!!))
            // The delay text names the gate, so a gate change at the same time needs no text of its own.
            val gate = s.gateOrigin
            if (!delayed && gate != null && gate != told.gate) {
                stages += ready(TextKind.GATE, "Gate", messages.gate(s, told.gate))
            }
        }

        when {
            sent(TextKind.AT_GATE) -> stages += done(TextKind.AT_GATE, "At gate")
            before -> stages += ready(TextKind.AT_GATE, "At gate", messages.atGate(s))
        }
        when {
            sent(TextKind.BOARDED) -> stages += done(TextKind.BOARDED, "Boarded")
            before -> stages += ready(TextKind.BOARDED, "Boarded", messages.boarded(s))
        }
        when {
            sent(TextKind.DEPARTED) -> stages += done(TextKind.DEPARTED, "Departed")
            before -> stages += later(TextKind.DEPARTED, "Departed")
            // Once it has landed, "departed" is old news and is left out.
            !landed -> stages += ready(TextKind.DEPARTED, "Departed", messages.departed(s))
        }
        stages += when {
            sent(TextKind.LANDED) -> done(TextKind.LANDED, "Landed")
            landed -> ready(TextKind.LANDED, "Landed", messages.landed(s))
            else -> later(TextKind.LANDED, "Landed")
        }
        stages += when {
            sent(TextKind.LEFT_AIRPORT) -> done(TextKind.LEFT_AIRPORT, "Left airport")
            landed -> ready(TextKind.LEFT_AIRPORT, "Left airport", messages.leftAirport(s))
            else -> later(TextKind.LEFT_AIRPORT, "Left airport")
        }
        return stages
    }

    /** What the family knows once the traveller has sent the text for [kind]. */
    fun afterSending(told: Told, kind: TextKind, s: FlightSnapshot): Told {
        val kinds = told.kinds + kind
        return when (kind) {
            // The flight text describes the flight as it stands, so it covers whatever has already happened.
            TextKind.FLIGHT -> told.copy(
                kinds = kinds +
                    listOfNotNull(
                        TextKind.CANCELLED.takeIf { s.cancelled },
                        TextKind.DEPARTED.takeIf { s.progress >= Progress.LEFT_GATE },
                        TextKind.LANDED.takeIf { s.progress >= Progress.LANDED },
                    ),
                departure = s.plannedDeparture,
                gate = s.gateOrigin,
            )
            // A delay or gate text can be needed again, so only the new baseline is remembered.
            TextKind.DELAY -> told.copy(departure = s.plannedDeparture, gate = s.gateOrigin)
            TextKind.GATE -> told.copy(gate = s.gateOrigin)
            // Boarding means the gate was reached, and landing means it departed.
            TextKind.BOARDED -> told.copy(kinds = kinds + TextKind.AT_GATE)
            TextKind.LANDED -> told.copy(kinds = kinds + TextKind.DEPARTED)
            else -> told.copy(kinds = kinds)
        }
    }
}
