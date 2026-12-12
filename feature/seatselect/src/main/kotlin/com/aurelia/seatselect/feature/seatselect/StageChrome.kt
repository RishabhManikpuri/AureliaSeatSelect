package com.aurelia.seatselect.feature.seatselect

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.feature.seatselect.model.SuiteUi
import com.aurelia.seatselect.feature.seatselect.model.label
import com.aurelia.seatselect.core.designsystem.component.StepIndicator
import com.aurelia.seatselect.core.designsystem.component.BackPill
import com.aurelia.seatselect.core.designsystem.component.Breadcrumb
import com.aurelia.seatselect.core.designsystem.component.ChromeSheet
import com.aurelia.seatselect.core.designsystem.component.Eyebrow
import com.aurelia.seatselect.core.designsystem.component.Motion
import com.aurelia.seatselect.core.designsystem.component.PriceChip
import com.aurelia.seatselect.core.designsystem.component.PriceStack
import com.aurelia.seatselect.core.designsystem.component.PrimaryButton
import com.aurelia.seatselect.core.designsystem.component.SeatArrow
import com.aurelia.seatselect.core.designsystem.component.TextLink
import com.aurelia.seatselect.core.designsystem.component.glass
import com.aurelia.seatselect.feature.seatselect.scene.DesignFrame
import com.aurelia.seatselect.core.designsystem.theme.Aurelia
import com.aurelia.seatselect.core.designsystem.theme.AureliaType
import com.aurelia.seatselect.feature.seatselect.model.color
import kotlin.math.roundToInt

/**
 * The UI chrome for each camera position. At most two persistent controls per stage
 * (back-to-map + the primary action); the price and the breadcrumb are always on screen.
 */
@Composable
fun StageChrome(state: SeatSelectionUiState, onAction: (SeatSelectionAction) -> Unit, geometry: SceneGeometry) {
    if (state.isLoading) return
    AnimatedContent(
        targetState = state.stage,
        // The fade is done below with ModulateAlpha instead of fadeIn/fadeOut: those fade a
        // full-screen offscreen layer, which cost the GPU a full extra screen per frame while
        // the camera is moving. The 1 ms fadeOut only keeps the old chrome alive until it has faded.
        transitionSpec = {
            slideInVertically(tween(Motion.Standard, delayMillis = Motion.ChromeDelay)) { it / 14 } togetherWith
                fadeOut(tween(1, delayMillis = Motion.Quick / 2))
        },
        label = "chrome",
    ) { stage ->
        val chromeAlpha by transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) tween(Motion.Standard, delayMillis = Motion.ChromeDelay) else tween(Motion.Quick / 2)
            },
            label = "chromeAlpha",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = chromeAlpha; compositingStrategy = CompositingStrategy.ModulateAlpha }) {
            when (stage) {
                Stage.Landing -> LandingChrome(state, onAction)
                Stage.CabinMap -> CabinMapChrome(state, onAction, geometry)
                Stage.Seat -> SeatChrome(state, onAction)
                Stage.FirstSuite -> state.firstSuite?.let { SuiteChrome(state, it, step = 1, onAction) }
                Stage.Residence -> state.residence?.let { SuiteChrome(state, it, step = 2, onAction) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------- 1. Landing
@Composable
private fun BoxScope.LandingChrome(state: SeatSelectionUiState, onAction: (SeatSelectionAction) -> Unit) {
    val f = state.flight ?: return
    Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text("AURELIA", style = AureliaType.Wordmark, color = Aurelia.TextPrimary)
        Spacer(Modifier.height(40.dp))
        Eyebrow("${f.date}  ·  ${f.passengers}", color = Aurelia.TextPrimary.copy(alpha = 0.8f))
        Spacer(Modifier.height(10.dp))
        Text("${f.originCity}\n— ${f.destinationCity}", style = AureliaType.Hero, color = Color.White)
        Spacer(Modifier.height(10.dp))
        Text(
            "${f.originCode} ${f.departure} — ${f.destinationCode} ${f.arrival}  ·  ${f.duration}",
            style = AureliaType.Body.copy(fontSize = AureliaType.Small.fontSize),
            color = Aurelia.TextPrimary.copy(alpha = 0.85f),
        )
    }
    Column(Modifier.align(Alignment.BottomStart)) {
        Breadcrumb(state.breadcrumb, Aurelia.Brass, Modifier.padding(start = 16.dp, bottom = 16.dp))
        ChromeSheet {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                PriceStack("Fares from", state.visiblePrice, large = false)
                Text("${f.aircraft}  ·  ${state.cabins.size} cabins", style = AureliaType.Small, color = Aurelia.TextMuted)
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Choose your seat", { onAction(SeatSelectionAction.ChooseSeat) }, Modifier.fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------------------------- 2. Cabin x-ray
@Composable
private fun BoxScope.CabinMapChrome(state: SeatSelectionUiState, onAction: (SeatSelectionAction) -> Unit, geometry: SceneGeometry) {
    Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        BackPill("Route overview", { onAction(SeatSelectionAction.BackToRoute) })
        Spacer(Modifier.height(22.dp))
        Eyebrow("Cabin x-ray  ·  ${state.flight?.aircraft.orEmpty()}", color = Aurelia.TextPrimary.copy(alpha = 0.7f))
        Spacer(Modifier.height(8.dp))
        Text("Choose\nyour cabin", style = AureliaType.Title, color = Color.White)
    }

    // Floating price chip, hung off the lifted zone's starboard edge.
    val density = LocalDensity.current
    CabinClass.entries.forEach { cabin ->
        AnimatedVisibility(
            visible = state.previewCabin == cabin,
            enter = fadeIn(tween(Motion.Quick)) + scaleIn(tween(Motion.Quick), initialScale = 0.9f),
            exit = fadeOut(tween(Motion.Quick / 2)),
            modifier = Modifier.layout { m, c ->
                val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
                val a = geometry.chipAnchor(cabin)
                val x = (a.x - with(density) { 4.dp.toPx() }).coerceAtMost(geometry.widthPx - p.width - with(density) { 8.dp.toPx() })
                layout(c.maxWidth, c.maxHeight) { p.place(IntOffset(x.roundToInt(), (a.y - p.height / 2f).roundToInt())) }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(Color.White, CircleShape).border(2.dp, cabin.color, CircleShape))
                Box(Modifier.width(12.dp).height(1.dp).background(Color.White.copy(alpha = 0.7f)))
                PriceChip(cabin.label, cabin.color, "from ${state.cabin(cabin).fromPrice}")
            }
        }
    }

    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
        Breadcrumb(state.breadcrumb, state.previewCabin?.color ?: Aurelia.Brass)
        Spacer(Modifier.height(14.dp))
        AnimatedContent(state.previewCabin, transitionSpec = { fadeIn(tween(Motion.Quick)) togetherWith fadeOut(tween(Motion.Quick)) }, label = "cta") { preview ->
            if (preview == null) {
                Text(
                    "Tap a cabin to lift it  ·  tap again to fly in",
                    style = AureliaType.Small,
                    color = Aurelia.TextPrimary.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                )
            } else {
                PrimaryButton("Fly into ${preview.label}  ·  ${state.visiblePrice}", { onAction(SeatSelectionAction.FlyIntoPreview) }, Modifier.fillMaxWidth())
            }
        }
    }
}

// ---------------------------------------------------------------------------------- 3. Seat view
@Composable
private fun BoxScope.SeatChrome(state: SeatSelectionUiState, onAction: (SeatSelectionAction) -> Unit) {
    val seat = state.currentSeat ?: return
    val cabin = seat.cabinClass
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frame = DesignFrame(maxWidth, maxHeight)
        val midY = (DesignFrame.WIN_T + DesignFrame.WIN_B) / 2f
        state.previousSeat?.let {
            SeatArrow("‹", it.id, "Previous seat ${it.id}", { onAction(SeatSelectionAction.PreviousSeat) },
                Modifier.offset(frame.at(DesignFrame.WIN_L, midY).x - 24.dp, frame.at(0f, midY).y - 24.dp))
        }
        state.nextSeat?.let {
            SeatArrow("›", it.id, "Next seat ${it.id}", { onAction(SeatSelectionAction.NextSeat) },
                Modifier.offset(frame.at(DesignFrame.WIN_R, midY).x - 24.dp, frame.at(0f, midY).y - 24.dp))
        }
        AnimatedContent(seat.viewCaption, transitionSpec = { fadeIn(tween(Motion.Standard)) togetherWith fadeOut(tween(Motion.Quick)) }, label = "caption",
            modifier = Modifier.align(Alignment.TopCenter).offset(y = frame.at(0f, DesignFrame.WIN_B - 150f).y)) {
            Row(Modifier.glass(RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(CabinClass.Economy.color, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(it, style = AureliaType.Eyebrow, color = Aurelia.TextPrimary)
            }
        }
    }

    BackPill("Cabin map", { onAction(SeatSelectionAction.BackToMap) }, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp))

    Column(Modifier.align(Alignment.BottomStart)) {
        Breadcrumb(state.breadcrumb, cabin.color, Modifier.padding(start = 16.dp, bottom = 16.dp))
        ChromeSheet {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Eyebrow("${cabin.label}  ·  ${seat.position}", color = cabin.color)
                    AnimatedContent(seat.id, transitionSpec = {
                        (fadeIn(tween(Motion.Standard)) + slideInVertically(tween(Motion.Standard)) { it / 3 }) togetherWith fadeOut(tween(Motion.Quick / 2))
                    }, label = "seatId") { Text(it, style = AureliaType.SeatNumber, color = Aurelia.TextPrimary) }
                }
                PriceStack("One way", state.visiblePrice, alignEnd = true)
            }
            Spacer(Modifier.height(16.dp))
            SpecsRow(
                listOf("Pitch" to seat.pitch, "Recline" to seat.recline, "Width" to seat.width),
                upgradeLabel = if (state.upgradeStage == Stage.Residence) "Residence ↗" else "First ↗",
                onUpgrade = { onAction(SeatSelectionAction.Upgrade) },
            )
            Spacer(Modifier.height(18.dp))
            val held = state.heldId == seat.holdId
            PrimaryButton(if (held) "Seat ${seat.id} held" else "Select seat ${seat.id}", { onAction(SeatSelectionAction.Select) }, Modifier.fillMaxWidth(), confirmed = held)
        }
    }
}

@Composable
private fun SpecsRow(specs: List<Pair<String, String>>, upgradeLabel: String, onUpgrade: () -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Aurelia.Hairline))
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            specs.forEach { (k, v) ->
                Column {
                    Eyebrow(k)
                    Spacer(Modifier.height(3.dp))
                    Text(v, style = AureliaType.Value, color = Aurelia.TextPrimary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Eyebrow("Upgrade")
                TextLink(upgradeLabel, CabinClass.First.color, onUpgrade, Modifier.padding(top = 0.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Aurelia.Hairline))
    }
}

// ---------------------------------------------------------------------------------- 4. Upgrade path
@Composable
private fun BoxScope.SuiteChrome(state: SeatSelectionUiState, suite: SuiteUi, step: Int, onAction: (SeatSelectionAction) -> Unit) {
    Column(Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding().padding(16.dp)) {
        BackPill("Cabin map", { onAction(SeatSelectionAction.BackToMap) })
        Spacer(Modifier.height(12.dp))
        // From First the path skips the First Suite, so the indicator drops that step.
        val fromFirst = state.activeCabin == CabinClass.First
        val steps = if (fromFirst) listOf("First", "Residence") else listOf(state.activeCabin?.label ?: "Seat", "First", "Residence")
        StepIndicator(steps, if (fromFirst) step - 1 else step, CabinClass.First.color, Modifier.align(Alignment.CenterHorizontally))
    }

    if (step == 2) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val frame = DesignFrame(maxWidth, maxHeight)
            listOf("Living room" to DesignFrame.Living, "Bedroom" to DesignFrame.Bedroom, "En-suite" to DesignFrame.Shower).forEach { (label, p) ->
                val at = frame.at(p.first, p.second)
                Row(Modifier.offset(at.x - 5.dp, at.y - 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(Color.White, CircleShape).border(3.dp, CabinClass.First.color, CircleShape))
                    Box(Modifier.width(36.dp).height(1.dp).background(Color.White.copy(alpha = 0.7f)))
                    Text(label.uppercase(), style = AureliaType.Eyebrow, color = Aurelia.TextPrimary,
                        modifier = Modifier.glass(RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }

    val held = state.heldId == suite.holdId
    Column(Modifier.align(Alignment.BottomStart)) {
        Breadcrumb(state.breadcrumb, CabinClass.First.color, Modifier.padding(start = 16.dp, bottom = 16.dp))
        ChromeSheet {
            Eyebrow(suite.eyebrow, color = CabinClass.First.color)
            Spacer(Modifier.height(6.dp))
            Text(suite.title, style = AureliaType.Title, color = Aurelia.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(suite.description, style = AureliaType.Body.copy(fontSize = AureliaType.Small.fontSize), color = Aurelia.TextMuted)
            Spacer(Modifier.height(12.dp))
            suite.features.forEach {
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(12.dp).height(1.dp).background(CabinClass.First.color))
                    Spacer(Modifier.width(12.dp))
                    Text(it, style = AureliaType.Body.copy(fontSize = AureliaType.Small.fontSize), color = Color(0xFFD7D5D0))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                PriceStack(suite.priceNote, state.visiblePrice)
                Text(suite.extra, style = AureliaType.Small, color = CabinClass.First.color, modifier = Modifier.padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(if (held) "${suite.title} held" else suite.cta, { onAction(SeatSelectionAction.Select) }, Modifier.fillMaxWidth(), confirmed = held)
            if (step == 1) {
                TextLink("Continue to The Residence  ↗", Aurelia.TextPrimary.copy(alpha = 0.7f), { onAction(SeatSelectionAction.Upgrade) }, Modifier.padding(top = 6.dp))
            }
        }
    }
}
