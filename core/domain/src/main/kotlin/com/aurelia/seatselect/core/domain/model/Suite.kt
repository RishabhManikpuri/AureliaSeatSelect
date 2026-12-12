package com.aurelia.seatselect.core.domain.model

/** The premium products above a seat, in upgrade order. */
enum class SuiteTier { FirstSuite, Residence }

data class Suite(
    val tier: SuiteTier,
    val id: String,
    val name: String,
    val description: String,
    val features: List<String>,
    val price: Money,
    val maxGuests: Int,
)

/** A suite offered on top of what the traveller is looking at, and what it costs extra. */
data class UpgradeOffer(val suite: Suite, val extra: Money)
