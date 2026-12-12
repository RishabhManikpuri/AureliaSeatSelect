package com.aurelia.seatselect.core.domain.model

/** Cabin classes, front of the aircraft first. */
enum class CabinClass { First, Business, Premium, Economy }

/** What a cabin costs at its cheapest. */
data class CabinFare(val cabinClass: CabinClass, val fromPrice: Money)

enum class SeatPosition { Window, Middle, Aisle }

sealed interface Recline {
    data class Inches(val inches: Float) : Recline
    data class FlatBed(val degrees: Int = 180) : Recline
    data object FullBed : Recline
}

/** A landmark that is visible from the seat, and how long before landing it appears. */
data class WindowView(val landmark: String, val minutesBeforeLanding: Int)

data class Seat(
    val id: String,
    val cabinClass: CabinClass,
    val row: Int,
    val position: SeatPosition,
    val pitchInches: Float,
    val widthInches: Float,
    val recline: Recline,
    val price: Money,
    val view: WindowView,
)

/** Seats the traveller can step between, and the one the camera should land on. */
data class SeatMap(val cabinClass: CabinClass, val seats: List<Seat>, val recommendedIndex: Int) {
    init {
        require(seats.isEmpty() || recommendedIndex in seats.indices) { "recommendedIndex out of range" }
    }
}
