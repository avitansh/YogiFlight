package com.aviamitech.yogiflight.api

import com.aviamitech.yogiflight.model.AirportRef
import com.aviamitech.yogiflight.model.FlightSnapshot
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A failed flight lookup, with a message fit to show the traveller. */
class FlightApiException(val httpCode: Int, message: String, cause: Throwable? = null) : Exception(message, cause)

/** Turns AirLabs JSON into the app's own model. Kept free of networking so it can be unit tested. */
object AirLabsParser {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Serializable
    private data class ScheduleResponse(val response: List<ScheduleDto> = emptyList())

    @Serializable
    private data class ScheduleDto(
        @SerialName("flight_iata") val flightIata: String? = null,
        @SerialName("flight_icao") val flightIcao: String? = null,
        @SerialName("dep_iata") val depIata: String? = null,
        @SerialName("dep_icao") val depIcao: String? = null,
        @SerialName("dep_gate") val depGate: String? = null,
        @SerialName("dep_time") val depTime: String? = null,
        @SerialName("dep_time_utc") val depTimeUtc: String? = null,
        @SerialName("dep_time_ts") val depTimeTs: Long? = null,
        @SerialName("dep_estimated_ts") val depEstimatedTs: Long? = null,
        @SerialName("dep_actual_ts") val depActualTs: Long? = null,
        @SerialName("arr_iata") val arrIata: String? = null,
        @SerialName("arr_icao") val arrIcao: String? = null,
        @SerialName("arr_gate") val arrGate: String? = null,
        @SerialName("arr_baggage") val arrBaggage: String? = null,
        @SerialName("arr_time") val arrTime: String? = null,
        @SerialName("arr_time_utc") val arrTimeUtc: String? = null,
        @SerialName("arr_time_ts") val arrTimeTs: Long? = null,
        @SerialName("arr_estimated_ts") val arrEstimatedTs: Long? = null,
        @SerialName("arr_actual_ts") val arrActualTs: Long? = null,
        val status: String? = null,
    )

    @Serializable
    private data class AirportResponse(val response: List<AirportDto> = emptyList())

    @Serializable
    private data class AirportDto(val name: String? = null)

    @Serializable
    private data class ErrorResponse(val error: ErrorDto? = null)

    @Serializable
    private data class ErrorDto(val message: String? = null, val code: String? = null)

    class ApiError(val code: String?, val message: String?)

    fun parseFlights(body: String): List<FlightSnapshot> =
        json.decodeFromString<ScheduleResponse>(body).response.mapNotNull { it.toSnapshot() }

    fun parseAirportName(body: String): String? =
        json.decodeFromString<AirportResponse>(body).response.firstOrNull()?.name?.takeIf { it.isNotBlank() }

    /** AirLabs reports some failures, a bad key for one, inside an HTTP 200. */
    fun parseError(body: String): ApiError? = runCatching {
        json.decodeFromString<ErrorResponse>(body).error?.let { ApiError(it.code, it.message) }
    }.getOrNull()

    /** The id used to find the same flight again later; AirLabs has no id of its own. */
    fun flightId(ident: String, departureEpochSeconds: Long): String = "AL:$ident:$departureEpochSeconds"

    fun identOfFlightId(id: String): String? = id.split(':').takeIf { it.size == 3 && it[0] == "AL" }?.get(1)

    private fun ScheduleDto.toSnapshot(): FlightSnapshot? {
        val ident = flightIata?.takeIf { it.isNotBlank() } ?: flightIcao?.takeIf { it.isNotBlank() } ?: return null
        val scheduledDeparture = depTimeTs ?: return null
        val from = airport(depIata, depIcao, zone(depTime, depTimeUtc)) ?: return null
        val to = airport(arrIata, arrIcao, zone(arrTime, arrTimeUtc)) ?: return null
        // The feed gives one "actual" time per end, so treat it as wheels up and wheels down.
        val inAir = status == "active" || status == "landed"
        val departed = depActualTs ?: if (inAir) depEstimatedTs ?: depTimeTs else null
        val landed = arrActualTs ?: if (status == "landed") arrEstimatedTs ?: arrTimeTs else null
        return FlightSnapshot(
            id = flightId(ident, scheduledDeparture),
            ident = ident,
            origin = from,
            destination = to,
            scheduledOff = millis(scheduledDeparture),
            estimatedOff = millis(depEstimatedTs),
            actualOff = millis(departed),
            scheduledOn = millis(arrTimeTs),
            estimatedOn = millis(arrEstimatedTs),
            actualOn = millis(landed),
            gateOrigin = depGate?.takeIf { it.isNotBlank() },
            gateDestination = arrGate?.takeIf { it.isNotBlank() },
            baggageClaim = arrBaggage?.takeIf { it.isNotBlank() },
            cancelled = status == "cancelled",
        )
    }

    private fun airport(iata: String?, icao: String?, timezone: String?): AirportRef? {
        val display = listOf(iata, icao).firstOrNull { !it.isNullOrBlank() } ?: return null
        val lookup = listOf(icao, iata).firstOrNull { !it.isNullOrBlank() } ?: display
        return AirportRef(code = display, lookupCode = lookup, city = null, timezone = timezone)
    }

    /** AirLabs gives no time zone name, but local and UTC times side by side give the offset. */
    private fun zone(local: String?, utc: String?): String? = runCatching {
        val seconds = (instant(local ?: return null) - instant(utc ?: return null)).inWholeSeconds
        UtcOffset(seconds = seconds.toInt()).toString()
    }.getOrNull()

    /** Reads "2026-12-07 14:30" as if it were UTC; only the difference between two of these is used. */
    private fun instant(text: String) = LocalDateTime.parse(text.trim().replace(' ', 'T')).toInstant(TimeZone.UTC)

    private fun millis(epochSeconds: Long?): Long? = epochSeconds?.let { it * 1000 }
}

/** Asks AirLabs about flights. The same code runs on Android and iPhone. */
class AirLabsApi(
    private val client: HttpClient = HttpClient {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
        }
    },
) {
    /** Every listed flight with this number, across the dates AirLabs currently covers. */
    suspend fun flightsByIdent(apiKey: String, ident: String): List<FlightSnapshot> {
        val param = if (ICAO_IDENT.matches(ident)) "flight_icao" else "flight_iata"
        return AirLabsParser.parseFlights(get(apiKey, "/schedules", param, ident))
    }

    /** The latest reading of a flight found earlier, or null when AirLabs no longer lists it. */
    suspend fun flightById(apiKey: String, id: String): FlightSnapshot? {
        val ident = AirLabsParser.identOfFlightId(id) ?: return null
        return flightsByIdent(apiKey, ident).firstOrNull { it.id == id }
    }

    suspend fun airportName(apiKey: String, code: String): String? {
        val param = if (code.length == 4) "icao_code" else "iata_code"
        return AirLabsParser.parseAirportName(get(apiKey, "/airports", param, code))
    }

    private suspend fun get(apiKey: String, path: String, param: String, value: String): String {
        val response = try {
            client.get("$BASE$path") {
                parameter(param, value)
                parameter("api_key", apiKey)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw FlightApiException(0, "Could not reach AirLabs. Check the connection and try again.", e)
        }
        val code = response.status.value
        val body = response.bodyAsText()
        val error = AirLabsParser.parseError(body)
        if (code !in 200..299 || error != null) throw FlightApiException(code, describe(code, error))
        return body
    }

    private fun describe(httpCode: Int, error: AirLabsParser.ApiError?): String {
        val code = error?.code.orEmpty()
        return when {
            httpCode == 401 || httpCode == 403 || code.contains("api_key") || code == "not_authorized" ->
                "AirLabs rejected the API key this app was built with."
            httpCode == 429 || code.contains("limit") -> "AirLabs request limit reached. Try again later."
            else -> error?.message?.takeIf { it.isNotBlank() } ?: "AirLabs returned error $httpCode."
        }
    }

    private companion object {
        const val BASE = "https://airlabs.co/api/v9"
        val ICAO_IDENT = Regex("^[A-Z]{3}\\d.*")
    }
}
