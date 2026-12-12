package com.aurelia.seatselect.core.data.source

import javax.inject.Inject
/**
 * Raw records, shaped like an API payload. Only :core:data sees these; repositories map
 * them to domain models.
 */
data class FlightRecord(
    val number: String,
    val originCode: String,
    val originCity: String,
    val destinationCode: String,
    val destinationCity: String,
    val departureIso: String,
    val arrivalIso: String,
    val blockMinutes: Int,
    val aircraft: String,
    val passengers: Int,
)

data class FareRecord(val cabin: String, val fromUsd: Int)

data class SeatRecord(
    val seatId: String,
    val cabin: String,
    val row: Int,
    val position: String,
    val pitchIn: Float,
    val widthIn: Float,
    /** "inches:8", "flat:180" or "bed". */
    val recline: String,
    val priceUsd: Int,
    val landmark: String,
    val landmarkMinutes: Int,
)

data class SeatMapRecord(val cabin: String, val seats: List<SeatRecord>, val recommendedSeatId: String)

data class SuiteRecord(
    val tier: String,
    val suiteId: String,
    val name: String,
    val description: String,
    val features: List<String>,
    val priceUsd: Int,
    val maxGuests: Int,
)

/** Where flight data comes from. Swap [DemoFlightDataSource] for a network-backed one. */
interface FlightDataSource {
    suspend fun flight(): FlightRecord
    suspend fun fares(): List<FareRecord>
    suspend fun seatMap(cabin: String): SeatMapRecord
    suspend fun suites(): List<SuiteRecord>
}

/** Demo data for LHR → HND on the A350-1000. */
class DemoFlightDataSource @Inject constructor() : FlightDataSource {

    override suspend fun flight() = FlightRecord(
        number = "AU 041",
        originCode = "LHR", originCity = "London",
        destinationCode = "HND", destinationCity = "Tokyo",
        departureIso = "2027-02-18T11:40", arrivalIso = "2027-02-19T08:25",
        blockMinutes = 13 * 60 + 45,
        aircraft = "A350-1000",
        passengers = 1,
    )

    private val fares = listOf(
        FareRecord("FIRST", 8_900),
        FareRecord("BUSINESS", 3_420),
        FareRecord("PREMIUM", 1_180),
        FareRecord("ECONOMY", 640),
    )

    override suspend fun fares() = fares

    override suspend fun seatMap(cabin: String): SeatMapRecord {
        data class Spec(val rows: List<Int>, val pitch: Float, val recline: String, val width: Float)
        val spec = when (cabin) {
            "FIRST" -> Spec(listOf(1, 2, 3), 82f, "bed", 30f)
            "BUSINESS" -> Spec(listOf(3, 4, 5), 78f, "flat:180", 21.5f)
            "PREMIUM" -> Spec(listOf(20, 21, 22), 38f, "inches:8", 19.5f)
            "ECONOMY" -> Spec(listOf(31, 32, 33), 31f, "inches:6", 18f)
            else -> error("Unknown cabin $cabin")
        }
        val base = fares.first { it.cabin == cabin }.fromUsd
        val seats = spec.rows.mapIndexed { i, row ->
            SeatRecord(
                seatId = "${row}A", cabin = cabin, row = row, position = "WINDOW",
                pitchIn = spec.pitch, widthIn = spec.width, recline = spec.recline,
                priceUsd = base + i * 40,
                landmark = "Mt Fuji", landmarkMinutes = 34 + i * 4,
            )
        }
        return SeatMapRecord(cabin, seats, recommendedSeatId = seats[1].seatId)
    }

    override suspend fun suites() = listOf(
        SuiteRecord(
            tier = "FIRST_SUITE", suiteId = "2A", name = "The First Suite",
            description = "A private room with a lounge chair that becomes an 82″ bed.",
            features = listOf("Fully enclosed, floor-to-ceiling door", "Three windows, 32″ 4K screen", "Dine-for-two table, turndown"),
            priceUsd = 8_900, maxGuests = 1,
        ),
        SuiteRecord(
            tier = "RESIDENCE", suiteId = "1A", name = "The Residence",
            description = "Three rooms in one suite: living area, bedroom and bathroom.",
            features = listOf("Living room with two-seat sofa", "Separate bedroom, double bed", "En-suite shower, butler on call"),
            priceUsd = 24_800, maxGuests = 2,
        ),
    )
}
