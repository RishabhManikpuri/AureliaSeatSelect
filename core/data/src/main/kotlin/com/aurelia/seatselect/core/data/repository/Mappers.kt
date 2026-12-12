package com.aurelia.seatselect.core.data.repository

import com.aurelia.seatselect.core.data.source.FareRecord
import com.aurelia.seatselect.core.data.source.FlightRecord
import com.aurelia.seatselect.core.data.source.SeatMapRecord
import com.aurelia.seatselect.core.data.source.SeatRecord
import com.aurelia.seatselect.core.data.source.SuiteRecord
import com.aurelia.seatselect.core.domain.model.Airport
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.CabinFare
import com.aurelia.seatselect.core.domain.model.Flight
import com.aurelia.seatselect.core.domain.model.Money
import com.aurelia.seatselect.core.domain.model.Recline
import com.aurelia.seatselect.core.domain.model.Seat
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.SeatPosition
import com.aurelia.seatselect.core.domain.model.Suite
import com.aurelia.seatselect.core.domain.model.SuiteTier
import com.aurelia.seatselect.core.domain.model.WindowView
import java.time.Duration
import java.time.LocalDateTime

internal fun CabinClass.toRecordKey() = name.uppercase()

internal fun cabinFromRecord(key: String): CabinClass =
    CabinClass.entries.firstOrNull { it.toRecordKey() == key } ?: error("Unknown cabin '$key'")

internal fun FlightRecord.toDomain() = Flight(
    number = number,
    origin = Airport(originCode, originCity),
    destination = Airport(destinationCode, destinationCity),
    departure = LocalDateTime.parse(departureIso),
    arrival = LocalDateTime.parse(arrivalIso),
    duration = Duration.ofMinutes(blockMinutes.toLong()),
    aircraft = aircraft,
    passengers = passengers,
)

internal fun FareRecord.toDomain() = CabinFare(cabinFromRecord(cabin), Money(fromUsd))

internal fun SeatRecord.toDomain() = Seat(
    id = seatId,
    cabinClass = cabinFromRecord(cabin),
    row = row,
    position = SeatPosition.valueOf(position.lowercase().replaceFirstChar { it.uppercase() }),
    pitchInches = pitchIn,
    widthInches = widthIn,
    recline = parseRecline(recline),
    price = Money(priceUsd),
    view = WindowView(landmark, landmarkMinutes),
)

internal fun SeatMapRecord.toDomain(): SeatMap {
    val seats = seats.map { it.toDomain() }
    return SeatMap(
        cabinClass = cabinFromRecord(cabin),
        seats = seats,
        recommendedIndex = seats.indexOfFirst { it.id == recommendedSeatId }.coerceAtLeast(0),
    )
}

internal fun SuiteRecord.toDomain() = Suite(
    tier = when (tier) {
        "FIRST_SUITE" -> SuiteTier.FirstSuite
        "RESIDENCE" -> SuiteTier.Residence
        else -> error("Unknown suite tier '$tier'")
    },
    id = suiteId,
    name = name,
    description = description,
    features = features,
    price = Money(priceUsd),
    maxGuests = maxGuests,
)

internal fun parseRecline(raw: String): Recline = when {
    raw == "bed" -> Recline.FullBed
    raw.startsWith("flat:") -> Recline.FlatBed(raw.substringAfter(':').toInt())
    raw.startsWith("inches:") -> Recline.Inches(raw.substringAfter(':').toFloat())
    else -> error("Unknown recline '$raw'")
}
