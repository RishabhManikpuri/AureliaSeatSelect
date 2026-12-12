package com.aurelia.seatselect.feature.seatselect

import android.app.Activity
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aurelia.seatselect.feature.seatselect.scene.DESIGN_W
import com.aurelia.seatselect.feature.seatselect.scene.drawCloudShadow
import com.aurelia.seatselect.feature.seatselect.scene.drawScanRing
import com.aurelia.seatselect.feature.seatselect.scene.drawZoneGlow
import com.aurelia.seatselect.feature.seatselect.scene.scanClip
import com.aurelia.seatselect.feature.seatselect.scene.scanStation
import kotlin.math.hypot
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import com.aurelia.seatselect.feature.seatselect.R
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.core.designsystem.component.Motion
import com.aurelia.seatselect.feature.seatselect.scene.Aircraft
import com.aurelia.seatselect.feature.seatselect.scene.CameraPose
import com.aurelia.seatselect.feature.seatselect.scene.InteriorScene
import com.aurelia.seatselect.feature.seatselect.scene.Projector
import com.aurelia.seatselect.feature.seatselect.scene.ProjectorCache
import com.aurelia.seatselect.feature.seatselect.scene.ZoneVisual
import com.aurelia.seatselect.feature.seatselect.scene.containsPoint
import com.aurelia.seatselect.feature.seatselect.scene.drawAircraft
import com.aurelia.seatselect.feature.seatselect.scene.drawCabins
import com.aurelia.seatselect.feature.seatselect.scene.drawXRayBackdrop
import com.aurelia.seatselect.core.designsystem.theme.Aurelia
import kotlin.math.PI
import kotlin.math.sin

/** Slow-in, slow-out camera curve. */
val CameraEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

private val Stage.isInterior get() = this == Stage.Seat || this == Stage.FirstSuite || this == Stage.Residence

/**
 * Stateful entry point: owns the ViewModel, collects state and one-off effects, and hands a
 * plain state + action callback to the stateless [SeatSelectionScreen].
 */
@Composable
fun SeatSelectionRoute(viewModel: SeatSelectionViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    ObserveAsEvents(viewModel.effects) { effect ->
        when (effect) {
            is SeatSelectionEffect.HoldConfirmed -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            is SeatSelectionEffect.Error -> Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
        }
    }
    BackHandler(enabled = state.stage != Stage.Landing) { viewModel.onAction(SeatSelectionAction.Back) }
    SeatSelectionScreen(state = state, onAction = viewModel::onAction)
}

/** Collects one-off events only while the screen is at least STARTED, so none are lost or replayed. */
@Composable
private fun <T> ObserveAsEvents(events: Flow<T>, onEvent: (T) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onEvent)
    LaunchedEffect(events, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) { events.collect { latest(it) } }
        }
    }
}

/** Everything the chrome needs to sit on the 3D scene (zone anchors in px). */
class SceneGeometry(
    val widthPx: Float,
    val heightPx: Float,
    private val lifts: Map<CabinClass, State<Float>>,
) {
    fun xray() = Projector(CameraPose.XRay, widthPx, heightPx)
    fun chipAnchor(c: CabinClass): Offset = Aircraft.chipAnchor(xray(), c, Aircraft.ZONE_LIFT * (lifts[c]?.value ?: 0f))
}

@Composable
fun SeatSelectionScreen(state: SeatSelectionUiState, onAction: (SeatSelectionAction) -> Unit) {
    LightStatusBarFor(state.stage)

    // One transition drives every camera value, so each move is choreographed in stages
    // and plays backwards on the way out.
    val transition = updateTransition(state.stage, label = "camera")

    // Orbit: 0 = 3/4 view above the clouds, 1 = overhead. On the way back the scan
    // closes the roof first, then the camera orbits out.
    val camera by transition.animateFloat(
        transitionSpec = {
            if (targetState == Stage.Landing) tween(Motion.CameraMove, delayMillis = Motion.ScanOut - 200, easing = CameraEasing)
            else tween(Motion.CameraMove, easing = CameraEasing)
        },
        label = "orbit",
    ) { if (it == Stage.Landing) 0f else 1f }

    // X-ray scan: the roof dissolves from nose to tail once the orbit is under way.
    val reveal by transition.animateFloat(
        transitionSpec = {
            when {
                targetState == Stage.Landing -> tween(Motion.ScanOut, easing = FastOutSlowInEasing)
                initialState == Stage.Landing -> tween(Motion.ScanIn, delayMillis = Motion.CameraMove / 3, easing = CameraEasing)
                else -> snap()
            }
        },
        label = "scan",
    ) { if (it == Stage.Landing) 0f else 1f }

    // Dive from the cabin map down into the chosen cabin, ending at its window.
    val dive by transition.animateFloat(
        transitionSpec = { tween(Motion.Dive, easing = FastOutSlowInEasing) },
        label = "dive",
    ) { if (it.isInterior) 1f else 0f }

    // Idle float above the clouds. Read only inside graphicsLayer, so it never recomposes or redraws.
    val drift = rememberDrift(active = state.stage == Stage.Landing)
    val lifts = CabinClass.entries.associateWith { c ->
        animateFloatAsState(if (state.previewCabin == c) 1f else 0f, tween(Motion.Lift, easing = CameraEasing), label = "lift$c")
    }
    val dims = CabinClass.entries.associateWith { c ->
        animateFloatAsState(if (state.previewCabin != null && state.previewCabin != c) 1f else 0f, tween(Motion.Lift), label = "dim$c")
    }

    // Layer visibility flips a handful of times per move; reading these instead of the raw
    // animation values keeps the screen from recomposing on every frame.
    val worldVisible by remember { derivedStateOf { dive < 0.999f } }
    val interiorVisible by remember { derivedStateOf { dive > 0.001f } }
    val skyVisible by remember { derivedStateOf { camera < 0.75f } }
    val wispsVisible by remember { derivedStateOf { camera < 0.5f } }
    val shadowVisible by remember { derivedStateOf { camera < 0.35f } }
    val glowVisible by remember { derivedStateOf { lifts.values.any { it.value > 0.001f } } }

    BoxWithConstraints(Modifier.fillMaxSize().background(Aurelia.Ink)) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val geometry = SceneGeometry(wPx, hPx, lifts)
        val focus = state.activeCabin ?: state.previewCabin ?: CabinClass.Business

        val projectors = remember { ProjectorCache() }
        fun pose(): CameraPose {
            val orbit = CameraPose.Landing.lerp(CameraPose.XRay, camera)
            return orbit.lerp(CameraPose.diveInto(focus), (dive / 0.8f).coerceAtMost(1f))
        }
        fun visuals() = CabinClass.entries.associateWith { ZoneVisual(lifts.getValue(it).value, dims.getValue(it).value) }

        // ---- World: sky, aircraft, glass cabin ------------------------------------------
        if (worldVisible) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - smoothstep(0.5f, 0.92f, dive); compositingStrategy = CompositingStrategy.ModulateAlpha }) {
                if (skyVisible) {
                    Image(
                        painterResource(R.drawable.bg_landing_sky), null,
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = 1f - smoothstep(0.15f, 0.75f, camera)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            scaleX = 1f + camera * 0.35f; scaleY = scaleX
                            translationY = camera * size.height * 0.12f
                        },
                        contentScale = ContentScale.Crop,
                    )
                }
                // The aircraft and everything attached to it floats together.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val bob = 1f - camera
                            val d = drift.value
                            translationY = 14f * sin(d * 2f) * bob
                            translationX = 6f * sin(d) * bob
                            rotationZ = 0.8f * sin(d) * bob
                        }
                        .pointerInput(state.stage) {
                            if (state.stage != Stage.CabinMap) return@pointerInput
                            detectTapGestures { tap ->
                                val pr = geometry.xray()
                                val hit = CabinClass.entries.firstOrNull { c ->
                                    Aircraft.zoneFloor(pr, c, Aircraft.FLOOR_Z + Aircraft.ZONE_LIFT * (lifts.getValue(c).value)).containsPoint(tap)
                                }
                                onAction(if (hit != null) SeatSelectionAction.CabinTapped(hit) else SeatSelectionAction.ClearPreview)
                            }
                        },
                ) {
                    // Blue-print backdrop, under everything.
                    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = smoothstep(0.2f, 1f, camera); compositingStrategy = CompositingStrategy.ModulateAlpha }) { drawXRayBackdrop(1f, size.width / DESIGN_W) }
                    // Soft shadow on the clouds: blurred on the GPU.
                    // Frozen at the landing pose and faded with layer alpha, so the blur is
                    // rendered once instead of on every frame of the orbit.
                    if (shadowVisible) {
                        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - smoothstep(0f, 0.35f, camera) }.gpuBlur(18.dp)) {
                            val pr = Projector(CameraPose.Landing, size.width, size.height)
                            drawCloudShadow(pr, drop = 260f, alpha = if (HasGpuBlur) 0.24f else 0.1f)
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val pr = projectors.get(pose(), size.width, size.height)
                        val station = scanStation(reveal)
                        val moving = transition.isRunning
                        when {
                            reveal <= 0.001f -> drawAircraft(pr, glass = 0f, detail = 0.55f, moving = moving)
                            reveal >= 0.999f -> {
                                drawAircraft(pr, glass = 1f, detail = 0.55f, moving = moving)
                                drawCabins(pr, 1f, visuals())
                            }
                            else -> {
                                // Split the frame at the scan plane: x-ray ahead of it, livery behind.
                                val clip = scanClip(pr, station, size.width, size.height)
                                clipPath(clip, ClipOp.Difference) { drawAircraft(pr, glass = 0f, detail = 0.55f, moving = moving) }
                                clipPath(clip) {
                                    drawAircraft(pr, glass = 1f, detail = 0.55f, moving = moving)
                                    drawCabins(pr, 1f, visuals())
                                }
                                drawScanRing(pr, station, alpha = smoothstep(0f, 0.08f, reveal) * (1f - smoothstep(0.9f, 1f, reveal)))
                            }
                        }
                    }
                    // Light pooling under the lifted cabin: blurred on the GPU, added on top.
                    // Only exists while a cabin is lifted, so the orbit never pays for this blur.
                    if (state.previewCabin != null || glowVisible) {
                        Canvas(Modifier.fillMaxSize().gpuBlur(14.dp).graphicsLayer { blendMode = BlendMode.Screen }) {
                            drawZoneGlow(projectors.get(pose(), size.width, size.height), reveal * 0.6f, visuals())
                        }
                    }
                }
                if (wispsVisible) {
                    Image(
                        painterResource(R.drawable.fg_landing_wisps), null,
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = 1f - smoothstep(0f, 0.5f, camera)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            translationY = camera * size.height * 0.45f
                            scaleX = 1f + camera * 0.6f; scaleY = scaleX
                        },
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }

        // ---- Interiors: the window opens like an iris at the end of the dive ---------------
        if (interiorVisible) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = smoothstep(0.3f, 0.7f, dive)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val z = 1.18f - 0.18f * smoothstep(0.4f, 1f, dive)
                        scaleX = z; scaleY = z
                    }
                    .drawWithContent {
                        val open = smoothstep(0.38f, 1f, dive)
                        if (open >= 0.999f) {
                            drawContent()
                        } else {
                            val radius = hypot(size.width, size.height) * 0.5f * open
                            val iris = Path().apply { addOval(Rect(center, radius)) }
                            clipPath(iris) { this@drawWithContent.drawContent() }
                        }
                    },
            ) {
                InteriorScene(state)
            }
        }

        // ---- Chrome --------------------------------------------------------------------
        StageChrome(state, onAction, geometry)
    }
}

private val HasGpuBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** GPU blur of a whole layer (Android 12+); a no-op on older versions. */
private fun Modifier.gpuBlur(radius: Dp) = graphicsLayer {
    if (HasGpuBlur) {
        val r = radius.toPx()
        renderEffect = BlurEffect(r, r, TileMode.Decal)
    }
}

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun rememberDrift(active: Boolean): State<Float> =
    if (active) {
        rememberInfiniteTransition(label = "drift").animateFloat(
            0f, (2 * PI).toFloat(), infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "driftPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

/** Dark status-bar icons over the bright cabin interiors, light ones over sky and x-ray. */
@Composable
private fun LightStatusBarFor(stage: Stage) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = stage == Stage.Seat || stage == Stage.FirstSuite
    }
}
