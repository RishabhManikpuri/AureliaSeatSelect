package com.aurelia.seatselect.core.domain.repository

import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.CabinFare
import com.aurelia.seatselect.core.domain.model.Flight
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.model.SeatHold
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.Suite
import kotlinx.coroutines.flow.Flow

/** Contract owned by the domain; :core:data implements it. */
interface FlightRepository {
    suspend fun getFlight(): Flight
    suspend fun getCabinFares(): List<CabinFare>
    suspend fun getSeatMap(cabinClass: CabinClass): SeatMap
    suspend fun getSuites(): List<Suite>
}

interface HoldRepository {
    /** The traveller's current hold, if any. */
    val currentHold: Flow<SeatHold?>
    suspend fun hold(item: Holdable): SeatHold
}
