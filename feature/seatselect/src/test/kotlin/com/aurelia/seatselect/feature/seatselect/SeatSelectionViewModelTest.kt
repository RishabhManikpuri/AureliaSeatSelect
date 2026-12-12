package com.aurelia.seatselect.feature.seatselect

import androidx.lifecycle.SavedStateHandle
import com.aurelia.seatselect.core.data.repository.DefaultFlightRepository
import com.aurelia.seatselect.core.data.repository.InMemoryHoldRepository
import com.aurelia.seatselect.core.data.source.DemoFlightDataSource
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.usecase.GetFlightOverviewUseCase
import com.aurelia.seatselect.core.domain.usecase.GetSeatMapUseCase
import com.aurelia.seatselect.core.domain.usecase.GetUpgradePathUseCase
import com.aurelia.seatselect.core.domain.usecase.HoldSelectionUseCase
import com.aurelia.seatselect.core.domain.usecase.ObserveHoldUseCase
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.BackToMap
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.CabinTapped
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.ChooseSeat
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.FlyIntoPreview
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.NextSeat
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.Select
import com.aurelia.seatselect.feature.seatselect.SeatSelectionAction.Upgrade
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SeatSelectionViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()): SeatSelectionViewModel {
        val flights = DefaultFlightRepository(DemoFlightDataSource(), main.dispatcher)
        val holds = InMemoryHoldRepository(main.dispatcher)
        return SeatSelectionViewModel(
            saved,
            GetFlightOverviewUseCase(flights), GetSeatMapUseCase(flights),
            HoldSelectionUseCase(holds), ObserveHoldUseCase(holds),
            SeatSelectionUiMapper(GetUpgradePathUseCase()),
        )
    }

    /** uiState is WhileSubscribed: keep a collector alive like the screen would. */
    private fun TestScope.subscribe(vm: SeatSelectionViewModel) = backgroundScope.launch(main.dispatcher) { vm.uiState.collect {} }

    @Test fun `loads the flight and shows the lowest fare on landing`() = runTest {
        val vm = viewModel(); subscribe(vm)
        val s = vm.uiState.value
        assertFalse(s.isLoading)
        assertEquals(Stage.Landing, s.stage)
        assertEquals("$640", s.visiblePrice)
        assertEquals("London", s.flight!!.originCity)
        assertEquals("08:25 +1", s.flight.arrival)
        assertEquals("THU 18 FEB 2027", s.flight.date)
    }

    @Test fun `first tap lifts a cabin, second tap flies into its recommended seat`() = runTest {
        val vm = viewModel(); subscribe(vm)
        vm.onAction(ChooseSeat)
        vm.onAction(CabinTapped(CabinClass.Business))
        assertEquals(CabinClass.Business, vm.uiState.value.previewCabin)
        assertEquals("$3,420", vm.uiState.value.visiblePrice)
        vm.onAction(CabinTapped(CabinClass.Business))
        with(vm.uiState.value) {
            assertEquals(Stage.Seat, stage)
            assertEquals("4A", currentSeat!!.id)
            assertEquals("78″", currentSeat!!.pitch)
            assertEquals("180° flat", currentSeat!!.recline)
            assertEquals("$3,460", visiblePrice)
            assertEquals("Business  /  Seat 4A", breadcrumb)
        }
    }

    @Test fun `upgrade offers are priced against the current seat`() = runTest {
        val vm = viewModel(); subscribe(vm)
        vm.onAction(ChooseSeat); vm.onAction(CabinTapped(CabinClass.Business)); vm.onAction(FlyIntoPreview); vm.onAction(NextSeat)
        vm.onAction(Upgrade)
        with(vm.uiState.value) {
            assertEquals(Stage.FirstSuite, stage)
            assertEquals("$8,900", visiblePrice)
            assertEquals("+$5,400 vs 5A", firstSuite!!.extra)
            assertEquals("ONE WAY, UP TO TWO GUESTS", residence!!.priceNote)
        }
    }

    @Test fun `first class has no first suite offer`() = runTest {
        val vm = viewModel(); subscribe(vm)
        vm.onAction(ChooseSeat); vm.onAction(CabinTapped(CabinClass.First)); vm.onAction(FlyIntoPreview)
        assertNull(vm.uiState.value.firstSuite)
        vm.onAction(Upgrade)
        assertEquals(Stage.Residence, vm.uiState.value.stage)
    }

    @Test fun `select holds the seat and emits a one-off confirmation`() = runTest {
        val vm = viewModel(); subscribe(vm)
        vm.onAction(ChooseSeat); vm.onAction(CabinTapped(CabinClass.Premium)); vm.onAction(FlyIntoPreview)
        vm.onAction(Select)
        assertEquals("seat-21A", vm.uiState.value.heldId)
        assertEquals(SeatSelectionEffect.HoldConfirmed("Seat 21A held for 15 minutes"), vm.effects.first())
    }

    @Test fun `journey survives process death`() = runTest {
        val saved = SavedStateHandle()
        viewModel(saved).apply { subscribe(this); onAction(ChooseSeat); onAction(CabinTapped(CabinClass.Economy)); onAction(FlyIntoPreview); onAction(NextSeat) }
        val restored = viewModel(saved); subscribe(restored)
        with(restored.uiState.value) {
            assertEquals(Stage.Seat, stage)
            assertEquals("33A", currentSeat!!.id)
        }
        restored.onAction(BackToMap)
        assertTrue(restored.uiState.value.stage == Stage.CabinMap)
    }
}
