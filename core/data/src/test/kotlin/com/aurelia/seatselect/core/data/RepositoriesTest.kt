package com.aurelia.seatselect.core.data

import com.aurelia.seatselect.core.data.repository.DefaultFlightRepository
import com.aurelia.seatselect.core.data.repository.InMemoryHoldRepository
import com.aurelia.seatselect.core.data.source.DemoFlightDataSource
import com.aurelia.seatselect.core.data.source.FlightDataSource
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.model.Money
import com.aurelia.seatselect.core.domain.model.Recline
import com.aurelia.seatselect.core.domain.model.SeatPosition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class RepositoriesTest {

    @Test fun `maps flight records to domain types`() = runTest {
        val repo = DefaultFlightRepository(DemoFlightDataSource(), StandardTestDispatcher(testScheduler))
        val flight = repo.getFlight()
        assertEquals("LHR", flight.origin.code)
        assertEquals(Duration.ofMinutes(825), flight.duration)
        assertEquals(19, flight.arrival.dayOfMonth)
    }

    @Test fun `maps seat records, including recline kinds`() = runTest {
        val repo = DefaultFlightRepository(DemoFlightDataSource(), StandardTestDispatcher(testScheduler))
        val business = repo.getSeatMap(CabinClass.Business)
        assertEquals(listOf("3A", "4A", "5A"), business.seats.map { it.id })
        assertEquals(1, business.recommendedIndex)
        assertEquals(Recline.FlatBed(180), business.seats[0].recline)
        assertEquals(SeatPosition.Window, business.seats[0].position)
        assertEquals(Money(3_460), business.seats[1].price)
        assertEquals(Recline.FullBed, repo.getSeatMap(CabinClass.First).seats[0].recline)
        assertEquals(Recline.Inches(6f), repo.getSeatMap(CabinClass.Economy).seats[0].recline)
    }

    @Test fun `seat maps are fetched once per cabin`() = runTest {
        var calls = 0
        val demo = DemoFlightDataSource()
        val counting = object : FlightDataSource by demo {
            override suspend fun seatMap(cabin: String) = demo.seatMap(cabin).also { calls++ }
        }
        val repo = DefaultFlightRepository(counting, StandardTestDispatcher(testScheduler))
        repeat(3) { repo.getSeatMap(CabinClass.Premium) }
        assertEquals(1, calls)
    }

    @Test fun `hold is published to observers`() = runTest {
        val holds = InMemoryHoldRepository(StandardTestDispatcher(testScheduler))
        val seat = DefaultFlightRepository(DemoFlightDataSource(), StandardTestDispatcher(testScheduler)).getSeatMap(CabinClass.Business).seats[1]
        val hold = holds.hold(Holdable.SeatChoice(seat))
        assertEquals("seat-4A", hold.holdId)
        assertEquals(hold, holds.currentHold.first())
    }
}
