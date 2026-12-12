package com.aurelia.seatselect.feature.seatselect.model

import androidx.compose.runtime.Immutable
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.SuiteTier

/** Display-ready models: every string is already formatted, so composables stay dumb. */
@Immutable
data class FlightUi(
    val originCity: String,
    val destinationCity: String,
    val originCode: String,
    val destinationCode: String,
    val departure: String,
    val arrival: String,
    val date: String,
    val duration: String,
    val passengers: String,
    val aircraft: String,
)

@Immutable
data class CabinUi(val cabinClass: CabinClass, val fromPrice: String)

/** Which pre-rendered window scene a seat shows (the mountain drifts row by row). */
enum class WindowScene { Row3, Row4, Row5 }

@Immutable
data class SeatUi(
    val id: String,
    val holdId: String,
    val cabinClass: CabinClass,
    val position: String,
    val pitch: String,
    val recline: String,
    val width: String,
    val price: String,
    val view: WindowScene,
    val viewCaption: String,
)

@Immutable
data class SuiteUi(
    val tier: SuiteTier,
    val id: String,
    val holdId: String,
    val title: String,
    val eyebrow: String,
    val description: String,
    val features: List<String>,
    val price: String,
    val priceNote: String,
    val cta: String,
    /** e.g. "+$5,400 vs 5A" */
    val extra: String,
)
