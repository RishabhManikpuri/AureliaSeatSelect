package com.aurelia.seatselect.feature.seatselect.scene

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.aurelia.seatselect.feature.seatselect.R
import com.aurelia.seatselect.feature.seatselect.model.WindowScene
import com.aurelia.seatselect.core.designsystem.component.Motion
import com.aurelia.seatselect.feature.seatselect.CameraEasing
import com.aurelia.seatselect.feature.seatselect.SeatSelectionUiState
import com.aurelia.seatselect.feature.seatselect.Stage
import kotlin.math.max

/** Maps 412 × 915 design coordinates onto a ContentScale.Crop'd full-screen layer. */
class DesignFrame(width: Dp, height: Dp) {
    private val scale = max(width.value / DESIGN_W, height.value / DESIGN_H)
    private val ox = (width.value - DESIGN_W * scale) / 2f
    private val oy = (height.value - DESIGN_H * scale) / 2f
    fun at(x: Float, y: Float) = DpOffset((ox + x * scale).dp, (oy + y * scale).dp)
    fun size(v: Float) = (v * scale).dp

    companion object {
        /** Window opening in the seat interiors. */
        const val WIN_L = 45.3f
        const val WIN_T = 109.8f
        const val WIN_R = 366.7f
        const val WIN_B = 567.3f

        /** Room anchors in the Residence cutaway. */
        val Living = 109.6f to 255.7f
        val Bedroom = 168.2f to 361.4f
        val Shower = 207.2f to 457.7f
    }
}

private val WindowScene.drawable
    get() = when (this) {
        WindowScene.Row3 -> R.drawable.seat_row3
        WindowScene.Row4 -> R.drawable.seat_row4
        WindowScene.Row5 -> R.drawable.seat_row5
    }

private fun Stage.depth() = when (this) {
    Stage.Seat -> 0
    Stage.FirstSuite -> 1
    Stage.Residence -> 2
    else -> 0
}

/**
 * The first-person interiors. Moving deeper (upgrade) is a dolly forward: the old room grows
 * past the camera while the new one settles in. Moving back reverses it.
 */
@Composable
fun InteriorScene(state: SeatSelectionUiState) {
    var lastInterior by remember { mutableStateOf(Stage.Seat) }
    if (state.stage == Stage.Seat || state.stage == Stage.FirstSuite || state.stage == Stage.Residence) lastInterior = state.stage

    AnimatedContent(
        targetState = lastInterior,
        transitionSpec = {
            val deeper = targetState.depth() > initialState.depth()
            val spec = tween<Float>(Motion.Camera, easing = CameraEasing)
            if (deeper) {
                (fadeIn(spec) + scaleIn(spec, initialScale = if (targetState == Stage.Residence) 1.3f else 0.82f)) togetherWith
                    (fadeOut(spec) + scaleOut(spec, targetScale = if (targetState == Stage.Residence) 0.75f else 1.45f))
            } else {
                (fadeIn(spec) + scaleIn(spec, initialScale = 1.3f)) togetherWith (fadeOut(spec) + scaleOut(spec, targetScale = 0.85f))
            }
        },
        label = "interior",
    ) { stage ->
        when (stage) {
            Stage.FirstSuite -> FullBleed(R.drawable.suite_first)
            Stage.Residence -> FullBleed(R.drawable.suite_residence)
            else -> SeatWindow(state)
        }
    }
}

@Composable
private fun SeatWindow(state: SeatSelectionUiState) {
    val seat = state.currentSeat ?: return
    AnimatedContent(
        targetState = seat,
        transitionSpec = {
            val dir = if (state.seatDirection >= 0) 1 else -1
            // A camera truck along the cabin wall: the next window slides in while the
            // camera eases back a touch and settles, so it reads as moving, not paging.
            val t = tween<androidx.compose.ui.unit.IntOffset>(Motion.Truck, easing = CameraEasing)
            val f = tween<Float>(Motion.Truck, easing = CameraEasing)
            ContentTransform(
                slideInHorizontally(t) { it * dir * 3 / 4 } + scaleIn(f, initialScale = 0.92f) + fadeIn(tween(Motion.Truck / 2)),
                slideOutHorizontally(t) { -it * dir * 3 / 4 } + scaleOut(f, targetScale = 0.92f) + fadeOut(tween(Motion.Truck, delayMillis = Motion.Truck / 3)),
            )
        },
        label = "seat",
    ) { FullBleed(it.view.drawable) }
}

@Composable
private fun FullBleed(res: Int) =
    Image(painterResource(res), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
