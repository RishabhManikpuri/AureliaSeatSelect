package com.aurelia.seatselect.core.domain

import com.aurelia.seatselect.core.domain.model.Airport
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.CabinFare
import com.aurelia.seatselect.core.domain.model.Flight
import com.aurelia.seatselect.core.domain.model.Money
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.Suite
import com.aurelia.seatselect.core.domain.model.SuiteTier
import com.aurelia.seatselect.core.domain.repository.FlightRepository
import com.aurelia.seatselect.core.domain.usecase.GetFlightOverviewUseCase
import com.aurelia.seatselect.core.domain.usecase.GetUpgradePathUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class UseCasesTest {
    private val firstSuite = Suite(SuiteTier.FirstSuite, "2A", "The First Suite", "", emptyList(), Money(8_900), 1)
    private val residence = Suite(SuiteTier.Residence, "1A", "The Residence", "", emptyList(), Money(24_800), 2)

    @Test fun `upgrade path from business goes first suite then residence, priced against the seat`() {
        val offers = GetUpgradePathUseCase()(CabinClass.Business, Money(3_460), listOf(residence, firstSuite))
        assertEquals(listOf(SuiteTier.FirstSuite, SuiteTier.Residence), offers.map { it.suite.tier })
        assertEquals(listOf(Money(5_440), Money(21_340)), offers.map { it.extra })
    }

    @Test fun `upgrade path from first skips the first suite`() {
        val offers = GetUpgradePathUseCase()(CabinClass.First, Money(8_900), listOf(firstSuite, residence))
        assertEquals(listOf(SuiteTier.Residence), offers.map { it.suite.tier })
    }

    @Test fun `overview sorts fares front to back and finds the lowest`() = runTest {
        val repo = object : FlightRepository {
            override suspend fun getFlight() = Flight("X1", Airport("A", "a"), Airport("B", "b"), LocalDateTime.MIN, LocalDateTime.MIN, Duration.ZERO, "t", 1)
            override suspend fun getCabinFares() = listOf(CabinFare(CabinClass.Economy, Money(640)), CabinFare(CabinClass.First, Money(8_900)))
            override suspend fun getSeatMap(cabinClass: CabinClass) = SeatMap(cabinClass, emptyList(), 0)
            override suspend fun getSuites() = listOf(residence, firstSuite)
        }
        val overview = GetFlightOverviewUseCase(repo)()
        assertEquals(listOf(CabinClass.First, CabinClass.Economy), overview.fares.map { it.cabinClass })
        assertEquals(listOf(SuiteTier.FirstSuite, SuiteTier.Residence), overview.suites.map { it.tier })
        assertEquals(Money(640), overview.lowestFare)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `money refuses to mix currencies`() {
        Money(1, "USD") - Money(1, "EUR")
    }
}
