package com.aurelia.seatselect.core.domain.usecase

import javax.inject.Inject
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.CabinFare
import com.aurelia.seatselect.core.domain.model.Flight
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.model.Money
import com.aurelia.seatselect.core.domain.model.SeatHold
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.Suite
import com.aurelia.seatselect.core.domain.model.SuiteTier
import com.aurelia.seatselect.core.domain.model.UpgradeOffer
import com.aurelia.seatselect.core.domain.repository.FlightRepository
import com.aurelia.seatselect.core.domain.repository.HoldRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

/** Everything the journey needs before the first frame: the flight, its fares and its suites. */
data class FlightOverview(
    val flight: Flight,
    val fares: List<CabinFare>,
    val suites: List<Suite>,
) {
    val lowestFare: Money get() = fares.minOf { it.fromPrice }
    fun fareFor(cabinClass: CabinClass): CabinFare = fares.first { it.cabinClass == cabinClass }
}

class GetFlightOverviewUseCase @Inject constructor(private val flights: FlightRepository) {
    suspend operator fun invoke(): FlightOverview = coroutineScope {
        val flight = async { flights.getFlight() }
        val fares = async { flights.getCabinFares() }
        val suites = async { flights.getSuites() }
        FlightOverview(
            flight = flight.await(),
            fares = fares.await().sortedBy { it.cabinClass.ordinal },
            suites = suites.await().sortedBy { it.tier.ordinal },
        )
    }
}

class GetSeatMapUseCase @Inject constructor(private val flights: FlightRepository) {
    suspend operator fun invoke(cabinClass: CabinClass): SeatMap = flights.getSeatMap(cabinClass)
}

/**
 * The upgrade path from a cabin: First goes straight to The Residence; every other cabin
 * goes First Suite → The Residence. Each step is priced against [basePrice].
 */
class GetUpgradePathUseCase @Inject constructor() {
    operator fun invoke(from: CabinClass, basePrice: Money, suites: List<Suite>): List<UpgradeOffer> {
        val tiers = if (from == CabinClass.First) listOf(SuiteTier.Residence) else listOf(SuiteTier.FirstSuite, SuiteTier.Residence)
        return tiers.mapNotNull { tier -> suites.firstOrNull { it.tier == tier } }
            .map { UpgradeOffer(it, it.price - basePrice) }
    }
}

class HoldSelectionUseCase @Inject constructor(private val holds: HoldRepository) {
    suspend operator fun invoke(item: Holdable): SeatHold = holds.hold(item)
}

class ObserveHoldUseCase @Inject constructor(private val holds: HoldRepository) {
    operator fun invoke(): Flow<SeatHold?> = holds.currentHold
}
