package com.aviamitech.yogiflight

import com.aviamitech.yogiflight.logic.Messages
import com.aviamitech.yogiflight.logic.Stage
import com.aviamitech.yogiflight.logic.StageState
import com.aviamitech.yogiflight.logic.Stages
import com.aviamitech.yogiflight.logic.TimeFmt
import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.TextKind
import com.aviamitech.yogiflight.model.Told
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessagesTest {
    private val messages = Messages(TimeFmt(use24h = false))

    @Test
    fun flightTextGivesLocalTimesAndStaysPlainAscii() {
        val text = messages.flight(sampleFlight())

        assertEquals(
            "Flying UA123 EWR to SFO on Mon 7 Dec. Departs 2:30 PM from gate C92, arrives 5:45 PM. Updates to follow.",
            text,
        )
        assertTrue(text.all { it.code < 128 }, "texts must stay plain ASCII to fit one SMS")
        assertEquals("14:30", TimeFmt(use24h = true).time(DEPARTURE, "America/New_York"))
        assertEquals("7:30 PM UTC", TimeFmt(use24h = false).time(DEPARTURE, null))
    }

    @Test
    fun stageTextsReadAsTheyDidInFlightLoop() {
        val s = sampleFlight()
        val airborne = s.copy(actualOut = DEPARTURE + 5 * MINUTE, actualOff = DEPARTURE + 25 * MINUTE)
        val landed = airborne.copy(actualOn = ARRIVAL - 15 * MINUTE)
        val atGate = landed.copy(actualIn = ARRIVAL - 5 * MINUTE, gateDestination = "B12", baggageClaim = "5")

        assertEquals("At gate C92 for UA123 to SFO. Departs 2:30 PM.", messages.atGate(s))
        assertEquals("Boarded UA123 to SFO. Departs 2:30 PM, arrives about 5:45 PM.", messages.boarded(s))
        assertEquals("UA123 departed EWR at 2:35 PM. Arrives SFO about 5:45 PM.", messages.departed(airborne))
        assertEquals("UA123 landed in San Francisco (SFO) at 5:30 PM.", messages.landed(landed))
        assertEquals(
            "UA123 landed in San Francisco (SFO) at 5:30 PM and is at gate B12 (5:40 PM). Baggage claim 5.",
            messages.landed(atGate),
        )
        assertEquals("Left SFO airport after UA123.", messages.leftAirport(landed))
        assertEquals(
            "UA123 is delayed. Now departs EWR at 3:10 PM (was 2:30 PM) from gate C92. Arrives SFO about 5:45 PM.",
            messages.delay(s.copy(estimatedOut = DEPARTURE + 40 * MINUTE), DEPARTURE),
        )
        assertEquals("UA123 gate change at EWR: now gate C101 (was C92).", messages.gate(s.copy(gateOrigin = "C101"), "C92"))
        assertEquals("UA123 EWR to SFO on Mon 7 Dec has been cancelled.", messages.cancelled(s.copy(cancelled = true)))
    }

    @Test
    fun landingNamesTheAirportWhenTheCityIsNotKnown() {
        val base = sampleFlight().copy(actualOff = DEPARTURE + 25 * MINUTE, actualOn = ARRIVAL - 15 * MINUTE)
        val named = base.copy(
            destination = base.destination.copy(city = null, name = "S\u00e3o Paulo-Guarulhos International Airport"),
        )
        val unreadable = base.copy(destination = base.destination.copy(city = null, name = "\u6771\u4eac"))

        assertEquals("UA123 landed at Sao Paulo-Guarulhos International Airport (SFO) at 5:30 PM.", messages.landed(named))
        assertEquals("UA123 landed at SFO at 5:30 PM.", messages.landed(unreadable))
    }
}

class StagesTest {
    private val messages = Messages(TimeFmt(use24h = false))

    private fun shown(stages: List<Stage>) = stages.map { "${it.label}:${it.state}" }

    private fun send(told: Told, kind: TextKind, s: FlightSnapshot) = Stages.afterSending(told, kind, s)

    @Test
    fun aNewFlightOffersItsDetailsAndTheTwoGateTextsAndShowsWhatComesLater() {
        val s = sampleFlight()
        val stages = Stages.of(s, Told(), messages)

        assertEquals(
            listOf("Flight:READY", "At gate:READY", "Boarded:READY", "Departed:LATER", "Landed:LATER", "Left airport:LATER"),
            shown(stages),
        )
        assertEquals(messages.flight(s), stages.first().text)
        assertNull(stages.last().text, "a stage that is not ready has no text to send")
    }

    @Test
    fun theFlightTextWaitsUntilTwoHoursBeforeDepartureButABadNewsOrAirborneFlightIsNotHeld() {
        val s = sampleFlight()
        fun flightStage(snapshot: FlightSnapshot, now: Long) = Stages.of(snapshot, Told(), messages, now = now).first()

        assertEquals(StageState.LATER, flightStage(s, DEPARTURE - 5 * HOUR).state)
        assertNull(flightStage(s, DEPARTURE - 5 * HOUR).text)
        assertEquals(StageState.READY, flightStage(s, DEPARTURE - 2 * HOUR).state)
        assertEquals(StageState.READY, flightStage(s.copy(cancelled = true), DEPARTURE - 5 * HOUR).state)
        assertEquals(StageState.READY, flightStage(s.copy(actualOut = DEPARTURE), DEPARTURE - 5 * HOUR).state)
        // Changes are only offered once the family has the details, so none appear while it is held.
        val held = Stages.of(s.copy(estimatedOut = DEPARTURE + 90 * MINUTE), Told(), messages, now = DEPARTURE - 9 * HOUR)
        assertTrue(held.none { it.kind == TextKind.DELAY || it.kind == TextKind.GATE })
    }

    @Test
    fun eachStageTurnsReadyAsTheFlightMovesOnAndGreyOnceSent() {
        val s = sampleFlight()
        var told = send(Told(), TextKind.FLIGHT, s)
        told = send(told, TextKind.BOARDED, s)
        assertEquals(
            listOf("Flight:SENT", "At gate:SENT", "Boarded:SENT", "Departed:LATER", "Landed:LATER", "Left airport:LATER"),
            shown(Stages.of(s, told, messages)),
            "boarding means the gate was reached",
        )

        val airborne = s.copy(actualOff = DEPARTURE + 25 * MINUTE)
        assertEquals("Departed:READY", shown(Stages.of(airborne, told, messages))[3])

        val landed = airborne.copy(actualOn = ARRIVAL - 15 * MINUTE)
        assertEquals(
            listOf("Flight:SENT", "At gate:SENT", "Boarded:SENT", "Landed:READY", "Left airport:READY"),
            shown(Stages.of(landed, told, messages)),
            "a departure that was never texted is old news once the flight has landed",
        )
        told = send(send(told, TextKind.LANDED, landed), TextKind.LEFT_AIRPORT, landed)
        assertTrue(Stages.of(landed, told, messages).all { it.state == StageState.SENT })
    }

    @Test
    fun aDelayOrGateChangeIsOfferedOnlyAfterTheFlightTextAndOnlyWhileItIsNews() {
        val s = sampleFlight()
        val late = s.copy(estimatedOut = DEPARTURE + 40 * MINUTE, gateOrigin = "C101")

        assertTrue(Stages.of(late, Told(), messages).none { it.kind == TextKind.DELAY || it.kind == TextKind.GATE })

        val told = send(Told(), TextKind.FLIGHT, s)
        assertTrue(Stages.of(s.copy(estimatedOut = DEPARTURE + 10 * MINUTE), told, messages).none { it.kind == TextKind.DELAY })

        val offered = Stages.of(late, told, messages)
        assertEquals(listOf("Flight:SENT", "Delay:READY"), shown(offered).take(2))
        assertTrue(offered[1].text!!.contains("3:10 PM (was 2:30 PM) from gate C101"))
        assertTrue(offered.none { it.kind == TextKind.GATE }, "the delay text already names the new gate")

        val after = send(told, TextKind.DELAY, late)
        assertTrue(Stages.of(late, after, messages).none { it.kind == TextKind.DELAY || it.kind == TextKind.GATE })
        // A further delay is news again.
        assertTrue(Stages.of(late.copy(estimatedOut = DEPARTURE + 90 * MINUTE), after, messages).any { it.kind == TextKind.DELAY })

        val gateOnly = Stages.of(s.copy(gateOrigin = "C101"), told, messages)
        assertEquals("UA123 gate change at EWR: now gate C101 (was C92).", gateOnly.single { it.kind == TextKind.GATE }.text)
    }

    @Test
    fun aCancellationReplacesEverythingStillToCome() {
        val s = sampleFlight()
        val cancelled = s.copy(cancelled = true)

        // Never told about the flight: the flight text itself carries the news.
        val fresh = Stages.of(cancelled, Told(), messages)
        assertEquals(listOf("Flight:READY"), shown(fresh))
        assertEquals("UA123 EWR to SFO on Mon 7 Dec has been cancelled.", fresh.single().text)
        assertEquals(listOf("Flight:SENT", "Cancelled:SENT"), shown(Stages.of(cancelled, send(Told(), TextKind.FLIGHT, cancelled), messages)))

        val told = send(Told(), TextKind.FLIGHT, s)
        assertEquals(listOf("Flight:SENT", "Cancelled:READY"), shown(Stages.of(cancelled, told, messages)))
    }

    @Test
    fun aKindSwitchedOffIsNotOfferedAndTheRestStillWork() {
        val s = sampleFlight()
        val late = s.copy(estimatedOut = DEPARTURE + 40 * MINUTE, gateOrigin = "C101")

        assertEquals(
            listOf("Flight:READY", "Boarded:READY", "Departed:LATER", "Landed:LATER"),
            shown(Stages.of(s, Told(), messages, off = setOf(TextKind.AT_GATE, TextKind.LEFT_AIRPORT))),
        )

        // With delays off, a gate change that comes with a delay still gets its own text.
        val told = send(Told(), TextKind.FLIGHT, s)
        val gateOnly = Stages.of(late, told, messages, off = setOf(TextKind.DELAY))
        assertTrue(gateOnly.none { it.kind == TextKind.DELAY })
        assertEquals("UA123 gate change at EWR: now gate C101 (was C92).", gateOnly.single { it.kind == TextKind.GATE }.text)

        // With the flight text off, changes are measured against the schedule instead.
        val noFlightText = Stages.of(late, Told(), messages, off = setOf(TextKind.FLIGHT, TextKind.GATE))
        assertEquals("Delay:READY", shown(noFlightText).first())
        assertTrue(noFlightText.first().text!!.contains("3:10 PM (was 2:30 PM)"))
        assertEquals(
            listOf("Cancelled:READY"),
            shown(Stages.of(s.copy(cancelled = true), Told(), messages, off = setOf(TextKind.FLIGHT))),
        )
    }

    @Test
    fun addingAFlightAlreadyInTheAirCoversWhatHasHappened() {
        val airborne = sampleFlight().copy(actualOff = DEPARTURE + 25 * MINUTE)
        val stages = Stages.of(airborne, Told(), messages)

        assertEquals("Flying UA123 EWR to SFO. UA123 departed EWR at 2:55 PM. Arrives SFO about 5:45 PM.", stages.first().text)
        assertEquals(
            listOf("Flight:SENT", "Departed:SENT", "Landed:LATER", "Left airport:LATER"),
            shown(Stages.of(airborne, send(Told(), TextKind.FLIGHT, airborne), messages)),
        )
    }
}
