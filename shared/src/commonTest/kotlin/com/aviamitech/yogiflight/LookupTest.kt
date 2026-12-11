package com.aviamitech.yogiflight

import com.aviamitech.yogiflight.api.AirLabsParser
import com.aviamitech.yogiflight.logic.Availability
import com.aviamitech.yogiflight.logic.FlightMatcher
import com.aviamitech.yogiflight.model.AirportRef
import com.aviamitech.yogiflight.model.Progress
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class FlightMatcherTest {
    private val now = Instant.parse("2026-12-07T13:00:00Z")

    @Test
    fun aFlightNumberIsTidiedAndLosesItsLeadingZeros() {
        assertEquals("DL808", FlightMatcher.normaliseIdent("dl 0808"))
        assertEquals("AA1", FlightMatcher.normaliseIdent("AA-0001"))
        // Airline codes with a digit in them keep it; only the flight number is trimmed.
        assertEquals("B6123", FlightMatcher.normaliseIdent("B6 0123"))
        assertEquals("9E5141", FlightMatcher.normaliseIdent("9e5141"))
        assertEquals("UAL123", FlightMatcher.normaliseIdent("UAL0123"))
        assertEquals("DL1080", FlightMatcher.normaliseIdent("DL1080"))
        assertEquals("DL", FlightMatcher.normaliseIdent("dl"))
    }

    @Test
    fun onlyDatesWithinAFewHoursAreListed() {
        assertEquals(Availability.LISTED, FlightMatcher.availability(LocalDate(2026, 12, 7), now))
        // 8 December has already begun in the earliest time zones, so it counts as listed.
        assertEquals(Availability.LISTED, FlightMatcher.availability(LocalDate(2026, 12, 8), now))
        assertEquals(Availability.TOO_EARLY, FlightMatcher.availability(LocalDate(2026, 12, 9), now))
        assertEquals(Availability.TOO_OLD, FlightMatcher.availability(LocalDate(2026, 12, 4), now))
    }

    @Test
    fun candidatesUseTheOriginsLocalDateAndTheAirportFilter() {
        // 11:30 PM on 7 December in Los Angeles is already 8 December in UTC.
        val lateFromLax = sampleFlight().copy(
            id = "late",
            origin = AirportRef("LAX", "KLAX", "Los Angeles", "America/Los_Angeles"),
            scheduledOut = Instant.parse("2026-12-08T07:30:00Z").toEpochMilliseconds(),
        )
        val fromNewark = sampleFlight()
        val all = listOf(lateFromLax, fromNewark, fromNewark)
        val date = LocalDate(2026, 12, 7)

        assertEquals(listOf(fromNewark.id, "late"), FlightMatcher.candidates(all, date, null).map { it.id })
        assertTrue(FlightMatcher.candidates(all, LocalDate(2026, 12, 8), null).isEmpty())
        assertEquals(listOf("late"), FlightMatcher.candidates(all, date, " klax ").map { it.id })
    }

    @Test
    fun anAirportThatMatchesNothingStillReportsTheFlightsFromOtherAirports() {
        val all = listOf(sampleFlight())
        val date = LocalDate(2026, 12, 7)

        assertTrue(FlightMatcher.candidates(all, date, "Newark").isEmpty())
        assertEquals(listOf(sampleFlight().id), FlightMatcher.elsewhere(all, date, "Newark").map { it.id })
        assertTrue(FlightMatcher.elsewhere(all, date, "EWR").isEmpty(), "a matching airport needs no fallback")
        assertTrue(FlightMatcher.elsewhere(all, date, null).isEmpty())
    }
}

class AirLabsParserTest {
    private val body = """
        {"request": {"lang": "en"}, "response": [
          {"flight_iata": "UA123", "flight_icao": "UAL123",
           "dep_iata": "EWR", "dep_icao": "KEWR", "dep_gate": "C92",
           "dep_time": "2026-12-07 14:30", "dep_time_utc": "2026-12-07 19:30", "dep_time_ts": 1796671800,
           "dep_estimated_ts": 1796672100, "dep_actual_ts": 1796672100,
           "arr_iata": "SFO", "arr_icao": "KSFO", "arr_gate": "", "arr_baggage": "4",
           "arr_time": "2026-12-07 17:35", "arr_time_utc": "2026-12-08 01:35", "arr_time_ts": 1796693700,
           "arr_estimated_ts": 1796692800, "status": "active"},
          {"flight_iata": "UA999", "dep_iata": "EWR", "status": "scheduled"}
        ]}
    """.trimIndent()

    @Test
    fun readsAScheduleEntryAndSkipsOnesWithoutTimesOrAirports() {
        val flight = AirLabsParser.parseFlights(body).single()

        assertEquals("UA123", flight.ident)
        assertEquals("EWR", flight.origin.code)
        assertEquals("KEWR", flight.origin.lookupCode)
        assertEquals("-05:00", flight.origin.timezone)
        assertEquals("-08:00", flight.destination.timezone)
        assertEquals("C92", flight.gateOrigin)
        assertNull(flight.gateDestination, "an empty gate is the same as no gate")
        assertEquals("4", flight.baggageClaim)
        assertEquals(1796672100_000L, flight.actualOff)
        assertNull(flight.actualOn)
        assertEquals(Progress.TOOK_OFF, flight.progress)
        assertEquals(1796692800_000L, flight.plannedLanding)
        assertEquals("UA123", AirLabsParser.identOfFlightId(flight.id))
    }

    @Test
    fun anOffsetWorkedOutFromTheFeedFormatsTimesInLocalTime() {
        val flight = AirLabsParser.parseFlights(body).single()
        val fmt = com.aviamitech.yogiflight.logic.TimeFmt(use24h = false)

        assertEquals("2:30 PM", fmt.time(flight.scheduledDeparture!!, flight.origin.timezone))
        assertEquals("Mon 7 Dec", fmt.date(flight.scheduledDeparture!!, flight.origin.timezone))
    }

    @Test
    fun readsErrorsAndTheAirportName() {
        val error = AirLabsParser.parseError("""{"error": {"message": "Unknown API Key", "code": "unknown_api_key"}}""")
        assertEquals("unknown_api_key", error!!.code)
        assertNull(AirLabsParser.parseError(body))
        assertEquals(
            "Newark Liberty International Airport",
            AirLabsParser.parseAirportName("""{"response": [{"name": "Newark Liberty International Airport", "lat": 40.69}]}"""),
        )
        assertNull(AirLabsParser.parseAirportName("""{"response": []}"""))
    }
}
