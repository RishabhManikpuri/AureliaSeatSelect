package com.aurelia.seatselect.feature.seatselect

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.SuiteTier
import com.aurelia.seatselect.core.domain.usecase.FlightOverview
import com.aurelia.seatselect.core.domain.usecase.GetFlightOverviewUseCase
import com.aurelia.seatselect.core.domain.usecase.GetSeatMapUseCase
import com.aurelia.seatselect.core.domain.usecase.HoldSelectionUseCase
import com.aurelia.seatselect.core.domain.usecase.ObserveHoldUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * MVVM with unidirectional data flow: the screen sends [SeatSelectionAction]s, the ViewModel
 * runs use cases and updates its sources, and one [StateFlow] of [SeatSelectionUiState] flows
 * back down. One-off events go through [effects].
 */
@HiltViewModel
class SeatSelectionViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val getFlightOverview: GetFlightOverviewUseCase,
    private val getSeatMap: GetSeatMapUseCase,
    private val holdSelection: HoldSelectionUseCase,
    observeHold: ObserveHoldUseCase,
    private val mapper: SeatSelectionUiMapper,
) : ViewModel() {

    private val journey = MutableStateFlow(savedState.restoreJourney())
    private val overview = MutableStateFlow<FlightOverview?>(null)
    private val seatMap = MutableStateFlow<SeatMap?>(null)

    val uiState: StateFlow<SeatSelectionUiState> =
        combine(journey, overview, seatMap, observeHold()) { j, o, m, h -> mapper.map(j, o, m, h) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mapper.map(journey.value, null, null, null))

    private val _effects = Channel<SeatSelectionEffect>(Channel.BUFFERED)
    val effects: Flow<SeatSelectionEffect> = _effects.receiveAsFlow()

    init {
        safeLaunch {
            overview.value = getFlightOverview()
            // Restored after process death inside a cabin: bring its seat map back too.
            journey.value.activeCabin?.let { seatMap.value = getSeatMap(it) }
        }
    }

    fun onAction(action: SeatSelectionAction) {
        when (action) {
            SeatSelectionAction.ChooseSeat -> move { it.chooseSeat() }
            is SeatSelectionAction.CabinTapped -> {
                // First tap lifts a cabin; tapping the lifted cabin flies into it.
                if (journey.value.previewCabin == action.cabin) enterCabin(action.cabin) else move { it.preview(action.cabin) }
            }
            SeatSelectionAction.ClearPreview -> move { it.preview(null) }
            SeatSelectionAction.FlyIntoPreview -> journey.value.previewCabin?.let(::enterCabin)
            SeatSelectionAction.NextSeat -> move { it.moveSeat(+1, seatMap.value?.seats?.size ?: 0) }
            SeatSelectionAction.PreviousSeat -> move { it.moveSeat(-1, seatMap.value?.seats?.size ?: 0) }
            SeatSelectionAction.Upgrade -> move { it.upgrade() }
            SeatSelectionAction.BackToMap -> move { it.backToMap() }
            SeatSelectionAction.BackToRoute -> move { it.backToRoute() }
            SeatSelectionAction.Back -> move { it.back() ?: it }
            SeatSelectionAction.Select -> select()
        }
    }

    private fun enterCabin(cabin: CabinClass) = safeLaunch {
        val map = getSeatMap(cabin)
        seatMap.value = map
        move { it.enterCabin(cabin, map.recommendedIndex) }
    }

    private fun select() = safeLaunch {
        val j = journey.value
        val o = overview.value ?: return@safeLaunch
        val seat = seatMap.value?.seats?.getOrNull(j.seatIndex)
        val (item, what) = when (j.stage) {
            Stage.Seat -> (seat ?: return@safeLaunch).let { Holdable.SeatChoice(it) to "Seat ${it.id}" }
            Stage.FirstSuite -> o.suites.first { it.tier == SuiteTier.FirstSuite }.let { Holdable.SuiteChoice(it) to it.name }
            Stage.Residence -> o.suites.first { it.tier == SuiteTier.Residence }.let { Holdable.SuiteChoice(it) to it.name }
            else -> return@safeLaunch
        }
        val hold = holdSelection(item)
        _effects.send(SeatSelectionEffect.HoldConfirmed(mapper.holdMessage(hold, what)))
    }

    private inline fun move(step: (Journey) -> Journey) {
        journey.update(step)
        savedState.saveJourney(journey.value)
    }

    private fun safeLaunch(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _effects.send(SeatSelectionEffect.Error(e.message ?: "Something went wrong"))
        }
    }
}

// ---- Survive process death: the journey is a few primitives in SavedStateHandle ---------------

private const val KEY_STAGE = "journey.stage"
private const val KEY_PREVIEW = "journey.preview"
private const val KEY_ACTIVE = "journey.active"
private const val KEY_SEAT = "journey.seat"

private fun SavedStateHandle.saveJourney(j: Journey) {
    this[KEY_STAGE] = j.stage.name
    this[KEY_PREVIEW] = j.previewCabin?.name
    this[KEY_ACTIVE] = j.activeCabin?.name
    this[KEY_SEAT] = j.seatIndex
}

private fun SavedStateHandle.restoreJourney(): Journey {
    val stage = get<String>(KEY_STAGE)?.let { runCatching { Stage.valueOf(it) }.getOrNull() } ?: return Journey()
    return Journey(
        stage = stage,
        previewCabin = get<String>(KEY_PREVIEW)?.let { CabinClass.valueOf(it) },
        activeCabin = get<String>(KEY_ACTIVE)?.let { CabinClass.valueOf(it) },
        seatIndex = get<Int>(KEY_SEAT) ?: 0,
    )
}
