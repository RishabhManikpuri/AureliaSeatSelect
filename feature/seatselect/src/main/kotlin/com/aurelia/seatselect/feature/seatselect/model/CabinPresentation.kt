package com.aurelia.seatselect.feature.seatselect.model

import androidx.compose.ui.graphics.Color
import com.aurelia.seatselect.core.domain.model.CabinClass

/** How each cabin is named and coloured on screen. Presentation-only: the domain has no colours. */
val CabinClass.label: String
    get() = when (this) {
        CabinClass.First -> "First"
        CabinClass.Business -> "Business"
        CabinClass.Premium -> "Premium"
        CabinClass.Economy -> "Economy"
    }

val CabinClass.color: Color
    get() = when (this) {
        CabinClass.First -> Color(0xFFE79A86)
        CabinClass.Business -> Color(0xFFF0B35A)
        CabinClass.Premium -> Color(0xFF6FA8FF)
        CabinClass.Economy -> Color(0xFF5CD6C0)
    }
