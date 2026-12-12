package com.aurelia.seatselect.feature.seatselect

import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.domain.model.Flight
import com.aurelia.seatselect.core.domain.model.Money
import com.aurelia.seatselect.core.domain.model.Recline
import com.aurelia.seatselect.core.domain.model.Seat
import com.aurelia.seatselect.core.domain.model.SeatHold
import com.aurelia.seatselect.core.domain.model.SeatMap
import com.aurelia.seatselect.core.domain.model.SuiteTier
import com.aurelia.seatselect.core.domain.model.UpgradeOffer
import com.aurelia.seatselect.core.domain.model.Holdable
import com.aurelia.seatselect.core.domain.usecase.FlightOverview
import com.aurelia.seatselect.core.domain.usecase.GetUpgradePathUseCase
import com.aurelia.seatselect.feature.seatselect.model.CabinUi
import com.aurelia.seatselect.feature.seatselect.model.FlightUi
import com.aurelia.seatselect.feature.seatselect.model.SeatUi
import com.aurelia.seatselect.feature.seatselect.model.SuiteUi
import com.aurelia.seatselect.feature.seatselect.model.WindowScene
import com.aurelia.seatselect.feature.seatselect.model.label
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

/**
 * Domain → screen. Pure and synchronous: all formatting and copy decisions live here, so the
 * composables only lay out strings and the whole mapping is unit-testable.
 */
class SeatSelectionUiMapper(
    private val getUpgradePath: GetUpgradePathUseCase,
    private val locale: Locale,
) {
    @Inject constructor(getUpgradePath: GetUpgradePathUseCase) : this(getUpgradePath, Locale.UK)

    fun map(journey: Journey, overview: FlightOverview?, seatMap: SeatMap?, hold: SeatHold?): SeatSelectionUiState {
        overview ?: return SeatSelectionUiState(isLoading = true, stage = journey.stage)

        val seats = seatMap?.seats.orEmpty()
        val currentSeat = seats.getOrNull(journey.seatIndex)
        val activeCabin = journey.activeCabin ?: CabinClass.Business
        val basePrice = currentSeat?.price ?: overview.fareFor(activeCabin).fromPrice
        val baseLabel = currentSeat?.id ?: activeCabin.label
        val offers = getUpgradePath(activeCabin, basePrice, overview.suites)
        val firstSuite = offers.firstOrNull { it.suite.tier == SuiteTier.FirstSuite }?.let { suiteUi(it, baseLabel) }
        val residence = offers.firstOrNull { it.suite.tier == SuiteTier.Residence }?.let { suiteUi(it, baseLabel) }

        val visiblePrice: Money = when (journey.stage) {
            Stage.Landing -> overview.lowestFare
            Stage.CabinMap -> journey.previewCabin?.let { overview.fareFor(it).fromPrice } ?: overview.lowestFare
            Stage.Seat -> currentSeat?.price ?: overview.lowestFare
            Stage.FirstSuite -> offers.firstOrNull { it.suite.tier == SuiteTier.FirstSuite }?.suite?.price ?: overview.lowestFare
            Stage.Residence -> offers.firstOrNull { it.suite.tier == SuiteTier.Residence }?.suite?.price ?: overview.lowestFare
        }
        val flight = overview.flight
        val breadcrumb = when (journey.stage) {
            Stage.Landing -> "Route  /  ${flight.origin.code} → ${flight.destination.code}"
            Stage.CabinMap -> "Cabin map" + (journey.previewCabin?.let { "  /  ${it.label}" } ?: "")
            Stage.Seat -> "${journey.activeCabin?.label}  /  Seat ${currentSeat?.id}"
            Stage.FirstSuite -> "First  /  Suite ${firstSuite?.id}"
            Stage.Residence -> "Residence  /  Suite ${residence?.id}"
        }

        return SeatSelectionUiState(
            isLoading = false,
            stage = journey.stage,
            previewCabin = journey.previewCabin,
            activeCabin = journey.activeCabin,
            flight = flightUi(flight),
            cabins = overview.fares.map { CabinUi(it.cabinClass, money(it.fromPrice)) },
            seats = seats.mapIndexed(::seatUi),
            seatIndex = journey.seatIndex,
            seatDirection = journey.seatDirection,
            firstSuite = firstSuite,
            residence = residence,
            upgradeStage = journey.upgradeStage,
            heldId = hold?.holdId,
            visiblePrice = money(visiblePrice),
            breadcrumb = breadcrumb,
        )
    }

    fun holdMessage(hold: SeatHold, what: String) = "$what held for ${hold.minutesHeld} minutes"

    fun money(m: Money): String =
        if (m.currency == "USD") "$" + NumberFormat.getIntegerInstance(Locale.US).format(m.amount)
        else NumberFormat.getIntegerInstance(locale).format(m.amount) + " " + m.currency

    private fun flightUi(f: Flight): FlightUi {
        val time = DateTimeFormatter.ofPattern("HH:mm", locale)
        val dayShift = ChronoUnit.DAYS.between(f.departure.toLocalDate(), f.arrival.toLocalDate())
        return FlightUi(
            originCity = f.origin.city,
            destinationCity = f.destination.city,
            originCode = f.origin.code,
            destinationCode = f.destination.code,
            departure = f.departure.format(time),
            arrival = f.arrival.format(time) + if (dayShift > 0) " +$dayShift" else "",
            date = f.departure.format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy", locale)).uppercase(locale),
            duration = "${f.duration.toHours()}h ${f.duration.toMinutesPart()}m",
            passengers = "${f.passengers} ADULT" + if (f.passengers > 1) "S" else "",
            aircraft = f.aircraft,
        )
    }

    private fun seatUi(index: Int, s: Seat) = SeatUi(
        id = s.id,
        holdId = Holdable.SeatChoice(s).holdId,
        cabinClass = s.cabinClass,
        position = s.position.name.uppercase(locale),
        pitch = inches(s.pitchInches),
        recline = when (val r = s.recline) {
            is Recline.Inches -> inches(r.inches)
            is Recline.FlatBed -> "${r.degrees}° flat"
            Recline.FullBed -> "Bed"
        },
        width = inches(s.widthInches),
        price = money(s.price),
        view = WindowScene.entries[index % WindowScene.entries.size],
        viewCaption = "REAL VIEW · ${s.view.landmark.uppercase(locale)}, T−${s.view.minutesBeforeLanding} MIN",
    )

    private fun suiteUi(offer: UpgradeOffer, baseLabel: String): SuiteUi {
        val s = offer.suite
        return SuiteUi(
            tier = s.tier,
            id = s.id,
            holdId = Holdable.SuiteChoice(s).holdId,
            title = s.name,
            eyebrow = when (s.tier) {
                SuiteTier.FirstSuite -> "FIRST · SUITE ${s.id}"
                SuiteTier.Residence -> "${s.name.uppercase(locale)} · ${s.id}"
            },
            description = s.description,
            features = s.features,
            price = money(s.price),
            priceNote = if (s.maxGuests <= 1) "ONE WAY, PER TRAVELLER" else "ONE WAY, UP TO ${guests(s.maxGuests)} GUESTS",
            cta = when (s.tier) {
                SuiteTier.FirstSuite -> "Select Suite ${s.id}"
                SuiteTier.Residence -> "Reserve ${s.name}"
            },
            extra = "+${money(offer.extra)} vs $baseLabel",
        )
    }

    private fun inches(v: Float) = (if (v % 1f == 0f) v.toInt().toString() else v.toString()) + "″"

    private fun guests(n: Int) = listOf("ZERO", "ONE", "TWO", "THREE", "FOUR").getOrElse(n) { n.toString() }
}
