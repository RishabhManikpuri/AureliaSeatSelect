package com.aurelia.seatselect.core.domain.model

import java.time.Duration
import java.time.LocalDateTime

data class Airport(val code: String, val city: String)

/** Times are local to each airport, as printed on a boarding pass. */
data class Flight(
    val number: String,
    val origin: Airport,
    val destination: Airport,
    val departure: LocalDateTime,
    val arrival: LocalDateTime,
    val duration: Duration,
    val aircraft: String,
    val passengers: Int,
)
