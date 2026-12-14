package com.aviamitech.yogiflight.model

import kotlinx.serialization.Serializable

/** [code] is what people recognise (IATA when known); [lookupCode] is what airport lookups prefer (ICAO). */
@Serializable
data class AirportRef(
    val code: String,
    val lookupCode: String,
    val city: String? = null,
    val timezone: String? = null,
    val name: String? = null,
)

enum class Progress { NONE, LEFT_GATE, TOOK_OFF, LANDED, ARRIVED }

/** One reading of a flight's status. All times are epoch milliseconds. */
@Serializable
data class FlightSnapshot(
    val id: String,
    val ident: String,
    val origin: AirportRef,
    val destination: AirportRef,
    val scheduledOut: Long? = null,
    val estimatedOut: Long? = null,
    val actualOut: Long? = null,
    val scheduledOff: Long? = null,
    val estimatedOff: Long? = null,
    val actualOff: Long? = null,
    val scheduledOn: Long? = null,
    val estimatedOn: Long? = null,
    val actualOn: Long? = null,
    val scheduledIn: Long? = null,
    val estimatedIn: Long? = null,
    val actualIn: Long? = null,
    val gateOrigin: String? = null,
    val gateDestination: String? = null,
    val baggageClaim: String? = null,
    val cancelled: Boolean = false,
) {
    val progress: Progress
        get() = when {
            actualIn != null -> Progress.ARRIVED
            actualOn != null -> Progress.LANDED
            actualOff != null -> Progress.TOOK_OFF
            actualOut != null -> Progress.LEFT_GATE
            else -> Progress.NONE
        }

    val scheduledDeparture: Long? get() = scheduledOut ?: scheduledOff
    val plannedDeparture: Long? get() = estimatedOut ?: scheduledOut ?: estimatedOff ?: scheduledOff
    val plannedArrival: Long? get() = estimatedIn ?: scheduledIn ?: estimatedOn ?: scheduledOn
    val plannedLanding: Long? get() = estimatedOn ?: scheduledOn ?: estimatedIn ?: scheduledIn
}

/** The kinds of text the app can prepare. */
enum class TextKind { FLIGHT, CANCELLED, DELAY, GATE, AT_GATE, BOARDED, DEPARTED, LANDED, LEFT_AIRPORT }

/** What the family has already been sent for a flight, so the app knows what is still news. */
@Serializable
data class Told(
    val kinds: Set<TextKind> = emptySet(),
    val departure: Long? = null,
    val gate: String? = null,
)

/** Someone who gets the texts. [enabled] lets them be skipped for a while without being deleted. */
@Serializable
data class Person(val id: String, val name: String, val phone: String, val enabled: Boolean = true)

@Serializable
data class TrackedFlight(
    val id: String,
    val ident: String,
    /** Departure date at the origin airport, ISO format. */
    val date: String,
    val originFilter: String? = null,
    /** Null until AirLabs lists the flight. */
    val snapshot: FlightSnapshot? = null,
    val told: Told = Told(),
    /** The arrival airport's name, looked up once so "landed" can say where. */
    val destinationName: String? = null,
    val destinationChecked: Boolean = false,
    val lastCheckedAt: Long? = null,
    val lastError: String? = null,
)

@Serializable
data class AppState(
    val people: List<Person> = emptyList(),
    val flights: List<TrackedFlight> = emptyList(),
    /** The kinds of text switched off in Settings; they are not offered under a flight. */
    val off: Set<TextKind> = emptySet(),
    /** The airline code last chosen in the Add flight box, so the next flight starts on it. Null means "other". */
    val lastAirline: String? = null,
) {
    val activePeople: List<Person> get() = people.filter { it.enabled }
}
