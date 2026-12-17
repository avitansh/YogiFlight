package com.aviamitech.yogiflight

import com.aviamitech.yogiflight.api.AirLabsApi
import com.aviamitech.yogiflight.api.FlightApiException
import com.aviamitech.yogiflight.logic.Availability
import com.aviamitech.yogiflight.logic.FlightMatcher
import com.aviamitech.yogiflight.logic.Messages
import com.aviamitech.yogiflight.logic.Stage
import com.aviamitech.yogiflight.logic.Stages
import com.aviamitech.yogiflight.logic.TimeFmt
import com.aviamitech.yogiflight.model.AppState
import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.Person
import com.aviamitech.yogiflight.model.Progress
import com.aviamitech.yogiflight.model.TextKind
import com.aviamitech.yogiflight.model.TrackedFlight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.time.Clock

sealed interface LookupResult {
    data object TooEarly : LookupResult
    data object TooOld : LookupResult

    /** [elsewhere] lists that day's flights from other airports when the airport asked for matched none. */
    data class Found(val flights: List<FlightSnapshot>, val elsewhere: List<FlightSnapshot> = emptyList()) : LookupResult
}

/** Holds the app's state, saves it, and talks to AirLabs. The screens only read from and call into this. */
class AppModel(
    private val platform: Platform,
    private val api: AirLabsApi = AirLabsApi(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val _state = MutableStateFlow(load())

    val state: StateFlow<AppState> = _state.asStateFlow()
    val messages = Messages(TimeFmt(platform.use24h))
    val hasKey: Boolean get() = AppConfig.AIRLABS_API_KEY.isNotBlank()

    private fun load(): AppState =
        platform.loadState()?.let { runCatching { json.decodeFromString<AppState>(it) }.getOrNull() } ?: AppState()

    private fun update(transform: (AppState) -> AppState) {
        val next = transform(_state.value)
        if (next != _state.value) {
            _state.value = next
            platform.saveState(json.encodeToString(AppState.serializer(), next))
        }
    }

    private fun updateFlight(id: String, change: (TrackedFlight) -> TrackedFlight) =
        update { state -> state.copy(flights = state.flights.map { if (it.id == id) change(it) else it }) }

    fun addPerson(name: String, phone: String) {
        val clean = normalisePhone(phone)
        update { it.copy(people = it.people + Person(newId(), name.trim().ifEmpty { clean }, clean)) }
    }

    /** Adds someone chosen from the phone's contacts. Returns what to tell the user when they were not added. */
    fun addContact(contact: PickedContact?): String? {
        val phone = normalisePhone(contact?.phone.orEmpty())
        return when {
            contact == null || phone.count { it.isDigit() } < 5 -> "That contact has no usable phone number."
            _state.value.people.any { it.phone == phone } -> "${contact.name.trim().ifEmpty { phone }} is already on the list."
            else -> {
                addPerson(contact.name, phone)
                null
            }
        }
    }

    /** Remembers the airline chosen when a flight was added, so the next one starts on it. */
    fun setLastAirline(code: String?) = update { it.copy(lastAirline = code) }

    fun setPersonEnabled(id: String, enabled: Boolean) =
        update { state -> state.copy(people = state.people.map { if (it.id == id) it.copy(enabled = enabled) else it }) }

    fun removePerson(id: String) = update { state -> state.copy(people = state.people.filterNot { it.id == id }) }

    /** Finds the flights with this number departing on [date]. */
    suspend fun find(ident: String, date: LocalDate, originFilter: String?): LookupResult =
        when (FlightMatcher.availability(date, Clock.System.now())) {
            Availability.TOO_EARLY -> LookupResult.TooEarly
            Availability.TOO_OLD -> LookupResult.TooOld
            Availability.LISTED -> {
                val listed = api.flightsByIdent(AppConfig.AIRLABS_API_KEY, ident)
                LookupResult.Found(
                    FlightMatcher.candidates(listed, date, originFilter),
                    FlightMatcher.elsewhere(listed, date, originFilter),
                )
            }
        }

    /** [snapshot] is null for a flight saved before AirLabs lists it. */
    fun addFlight(ident: String, date: LocalDate, originFilter: String?, snapshot: FlightSnapshot?) {
        val id = newId()
        update { state ->
            if (snapshot != null && state.flights.any { it.snapshot?.id == snapshot.id }) return@update state
            state.copy(
                flights = state.flights + TrackedFlight(
                    id = id,
                    ident = ident,
                    date = date.toString(),
                    originFilter = originFilter,
                    snapshot = snapshot,
                    lastCheckedAt = if (snapshot != null) now() else null,
                ),
            )
        }
        if (snapshot != null) scope.launch { fetchDestinationName(id) }
    }

    fun removeFlight(id: String) = update { state -> state.copy(flights = state.flights.filterNot { it.id == id }) }

    /** The stages to show under a flight, or none while it is not listed yet. */
    fun stages(flight: TrackedFlight): List<Stage> =
        flight.snapshot?.let { Stages.of(it, flight.told, messages, _state.value.off, now()) }.orEmpty()

    /** Switches a kind of text on or off for every flight. */
    fun setKindEnabled(kind: TextKind, enabled: Boolean) =
        update { it.copy(off = if (enabled) it.off - kind else it.off + kind) }

    /** Opens the messaging app with this stage's text for everyone switched on. */
    fun compose(stage: Stage): Boolean {
        val text = stage.text ?: return false
        val phones = _state.value.activePeople.map { it.phone }
        return phones.isNotEmpty() && platform.composeMessage(phones, text)
    }

    /** Records that the traveller sent the text for [kind]. */
    fun markSent(flightId: String, kind: TextKind) = updateFlight(flightId) { flight ->
        val s = flight.snapshot ?: return@updateFlight flight
        flight.copy(told = Stages.afterSending(flight.told, kind, s))
    }

    /** True once the flight's status can no longer change, so checking it again would waste a request. */
    private fun statusIsFinal(flight: TrackedFlight): Boolean {
        val s = flight.snapshot ?: return false
        return s.cancelled || s.progress >= Progress.LANDED
    }

    /** Checks every flight that can still change. [force] skips the short pause between checks. */
    fun refreshAll(force: Boolean = false) {
        if (!hasKey) return
        for (flight in _state.value.flights) {
            if (statusIsFinal(flight)) continue
            val last = flight.lastCheckedAt
            if (!force && last != null && now() - last < MIN_CHECK_GAP_MS) continue
            scope.launch { refresh(flight.id) }
        }
    }

    private suspend fun refresh(flightId: String) {
        val flight = _state.value.flights.firstOrNull { it.id == flightId } ?: return
        updateFlight(flightId) { it.copy(lastCheckedAt = now()) }
        try {
            val known = flight.snapshot
            val fresh = if (known != null) {
                api.flightById(AppConfig.AIRLABS_API_KEY, known.id)
                    ?: throw FlightApiException(404, "AirLabs no longer lists this flight.")
            } else {
                when (val result = find(flight.ident, LocalDate.parse(flight.date), flight.originFilter)) {
                    LookupResult.TooEarly -> null
                    LookupResult.TooOld -> throw FlightApiException(404, "No flight was found for that date.")
                    is LookupResult.Found -> result.flights.firstOrNull()
                }
            }
            updateFlight(flightId) { current ->
                if (fresh == null) {
                    current.copy(lastError = null)
                } else {
                    current.copy(snapshot = fresh.withDestinationName(current.destinationName), lastError = null)
                }
            }
            if (fresh != null) fetchDestinationName(flightId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = if (e is FlightApiException) e.message else "Could not reach AirLabs."
            updateFlight(flightId) { it.copy(lastError = reason) }
        }
    }

    /** AirLabs gives no city for an airport, so its name is fetched once to make "landed" say where. */
    private suspend fun fetchDestinationName(flightId: String) {
        val flight = _state.value.flights.firstOrNull { it.id == flightId } ?: return
        val s = flight.snapshot ?: return
        if (flight.destinationChecked || !s.destination.city.isNullOrBlank()) return
        val name = try {
            api.airportName(AppConfig.AIRLABS_API_KEY, s.destination.lookupCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }
        updateFlight(flightId) { current ->
            current.copy(
                destinationName = name,
                destinationChecked = true,
                snapshot = current.snapshot?.withDestinationName(name),
            )
        }
    }

    private fun FlightSnapshot.withDestinationName(name: String?): FlightSnapshot =
        if (name == null || destination.name != null) this else copy(destination = destination.copy(name = name))

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private fun newId(): String = "${now().toString(36)}-${Random.nextInt().toUInt().toString(36)}"

    companion object {
        private const val MIN_CHECK_GAP_MS = 60_000L

        fun normalisePhone(phone: String): String = phone.filter { it.isDigit() || it == '+' }
    }
}
