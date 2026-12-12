package com.aurelia.seatselect.feature.seatselect

import androidx.compose.runtime.Immutable
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.feature.seatselect.model.CabinUi
import com.aurelia.seatselect.feature.seatselect.model.FlightUi
import com.aurelia.seatselect.feature.seatselect.model.SeatUi
import com.aurelia.seatselect.feature.seatselect.model.SuiteUi

/** Everything the screen draws. Produced only by the ViewModel; never mutated by the UI. */
@Immutable
data class SeatSelectionUiState(
    val isLoading: Boolean = true,
    val stage: Stage = Stage.Landing,
    val previewCabin: CabinClass? = null,
    val activeCabin: CabinClass? = null,
    val flight: FlightUi? = null,
    val cabins: List<CabinUi> = emptyList(),
    val seats: List<SeatUi> = emptyList(),
    val seatIndex: Int = 0,
    val seatDirection: Int = 0,
    /** Upgrade offers for the current seat; null when not on the path (First skips the First Suite). */
    val firstSuite: SuiteUi? = null,
    val residence: SuiteUi? = null,
    val upgradeStage: Stage = Stage.FirstSuite,
    val heldId: String? = null,
    /** The one price the chrome must always show. */
    val visiblePrice: String = "",
    /** Bottom-left "you are here": cabin + seat. */
    val breadcrumb: String = "",
) {
    val currentSeat: SeatUi? get() = seats.getOrNull(seatIndex)
    val previousSeat: SeatUi? get() = seats.getOrNull(seatIndex - 1)
    val nextSeat: SeatUi? get() = seats.getOrNull(seatIndex + 1)
    fun cabin(c: CabinClass): CabinUi = cabins.first { it.cabinClass == c }
}

/** Everything the user can do. The screen reports intent; the ViewModel decides what happens. */
sealed interface SeatSelectionAction {
    data object ChooseSeat : SeatSelectionAction
    data class CabinTapped(val cabin: CabinClass) : SeatSelectionAction
    data object ClearPreview : SeatSelectionAction
    data object FlyIntoPreview : SeatSelectionAction
    data object PreviousSeat : SeatSelectionAction
    data object NextSeat : SeatSelectionAction
    data object Select : SeatSelectionAction
    data object Upgrade : SeatSelectionAction
    data object BackToMap : SeatSelectionAction
    data object BackToRoute : SeatSelectionAction
    data object Back : SeatSelectionAction
}

/** One-off events that are not state: consumed once by the screen. */
sealed interface SeatSelectionEffect {
    data class HoldConfirmed(val message: String) : SeatSelectionEffect
    data class Error(val message: String) : SeatSelectionEffect
}
