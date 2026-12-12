package com.aurelia.seatselect.core.domain.model

/** Something the traveller can hold while they finish booking. */
sealed interface Holdable {
    val holdId: String
    val price: Money

    data class SeatChoice(val seat: Seat) : Holdable {
        override val holdId get() = "seat-${seat.id}"
        override val price get() = seat.price
    }

    data class SuiteChoice(val suite: Suite) : Holdable {
        override val holdId get() = "${suite.tier.name.lowercase()}-${suite.id}"
        override val price get() = suite.price
    }
}

data class SeatHold(val holdId: String, val price: Money, val minutesHeld: Int)
