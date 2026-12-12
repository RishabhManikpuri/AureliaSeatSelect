package com.aurelia.seatselect.core.data.repository

import com.aurelia.seatselect.core.data.source.FlightDataSource
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.model.SeatHold
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.repository.FlightRepository
import com.aurelia.seatselect.core.domain.repository.HoldRepository
import com.aurelia.seatselect.core.data.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class DefaultFlightRepository @Inject constructor(
    private val source: FlightDataSource,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : FlightRepository {

    /** Seat maps don't change during a session; fetch each cabin once. */
    private val seatMaps = HashMap<CabinClass, SeatMap>()
    private val seatMapLock = Mutex()

    override suspend fun getFlight() = withContext(io) { source.flight().toDomain() }

    override suspend fun getCabinFares() = withContext(io) { source.fares().map { it.toDomain() } }

    override suspend fun getSeatMap(cabinClass: CabinClass): SeatMap = seatMapLock.withLock {
        seatMaps[cabinClass] ?: withContext(io) { source.seatMap(cabinClass.toRecordKey()).toDomain() }
            .also { seatMaps[cabinClass] = it }
    }

    override suspend fun getSuites() = withContext(io) { source.suites().map { it.toDomain() } }
}

/** Holds live for the session. A real implementation would call the reservation API. */
@Singleton
class InMemoryHoldRepository @Inject constructor(@param:IoDispatcher private val io: CoroutineDispatcher) : HoldRepository {
    private val hold = MutableStateFlow<SeatHold?>(null)
    override val currentHold: StateFlow<SeatHold?> = hold.asStateFlow()

    override suspend fun hold(item: Holdable): SeatHold = withContext(io) {
        SeatHold(item.holdId, item.price, minutesHeld = HOLD_MINUTES).also { hold.value = it }
    }

    private companion object {
        const val HOLD_MINUTES = 15
    }
}
