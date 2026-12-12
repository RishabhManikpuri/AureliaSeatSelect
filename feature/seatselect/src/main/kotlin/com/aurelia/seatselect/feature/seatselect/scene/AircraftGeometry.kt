package com.aurelia.seatselect.feature.seatselect.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.aurelia.seatselect.core.domain.model.CabinClass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Scenes are authored on a 412 × 915 design canvas (the Android frames in FigCraft).
 * Plane coordinates: X along the fuselage (0 tail … 1000 nose), Y lateral (+ starboard), Z up.
 */
const val DESIGN_W = 412f
const val DESIGN_H = 915f

data class CameraPose(
    val cx: Float,
    val cy: Float,
    val scale: Float,
    val heading: Float,
    val tilt: Float,
    val depth: Float,
    val x0: Float,
) {
    fun lerp(to: CameraPose, t: Float) = CameraPose(
        cx + (to.cx - cx) * t,
        cy + (to.cy - cy) * t,
        scale + (to.scale - scale) * t,
        heading + (to.heading - heading) * t,
        tilt + (to.tilt - tilt) * t,
        depth + (to.depth - depth) * t,
        x0 + (to.x0 - x0) * t,
    )

    companion object {
        /** Landing: 3/4 view above the clouds, nose climbing to the upper right. */
        val Landing = CameraPose(cx = 226f, cy = 470f, scale = 0.36f, heading = 50f, tilt = 0.5f, depth = 2400f, x0 = 500f)

        /** Cabin x-ray: nose up, looking down through the glass roof. */
        val XRay = CameraPose(cx = 206f, cy = 470f, scale = 0.74f, heading = 90f, tilt = 0.86f, depth = 3400f, x0 = 560f)

        /** Diving down into one cabin: centred on it, close and nearly straight down. */
        fun diveInto(c: CabinClass) =
            XRay.copy(cx = DESIGN_W / 2f, cy = DESIGN_H / 2f, scale = XRay.scale * 4.2f, tilt = 0.975f, x0 = (c.xStart + c.xEnd) / 2f)
    }
}

/** Projects plane coordinates to pixels for one frame. */
class Projector(pose: CameraPose, canvasW: Float, canvasH: Float) {
    /** Pixels per design unit. */
    val unit = canvasW / DESIGN_W
    private val oy = (canvasH - DESIGN_H * unit) / 2f
    private val cx = pose.cx
    private val cy = pose.cy
    val s = pose.scale
    private val ca = cos(Math.toRadians(pose.heading.toDouble())).toFloat()
    private val sa = sin(Math.toRadians(pose.heading.toDouble())).toFloat()
    private val t = pose.tilt
    private val up = sqrt(1f - t * t)
    private val d = pose.depth
    private val x0 = pose.x0

    fun p(x: Float, y: Float, z: Float = 0f): Offset {
        val xc = x - x0
        val u = xc * ca + y * sa
        val v = -xc * sa + y * ca
        val k = d / (d - v * 0.9f)
        return Offset(
            (cx + u * s * k) * unit,
            oy + (cy + (v * t - z * up) * s * k) * unit,
        )
    }

    fun plan(points: List<Pair<Float, Float>>, z: Float) = points.map { (x, y) -> p(x, y, z) }

    /** Per-frame memo: every layer drawn with this projector shares the projected geometry. */
    private val memo = HashMap<Any, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> memo(key: Any, compute: () -> T): T = memo.getOrPut(key, compute) as T
}

/** Hands every canvas in a frame the same [Projector] (and so the same memoised geometry). */
class ProjectorCache {
    private var pose: CameraPose? = null
    private var w = 0f
    private var h = 0f
    private var last: Projector? = null

    fun get(pose: CameraPose, w: Float, h: Float): Projector {
        val cached = last
        if (cached != null && pose == this.pose && w == this.w && h == this.h) return cached
        return Projector(pose, w, h).also { last = it; this.pose = pose; this.w = w; this.h = h }
    }
}

object Aircraft {
    const val R = 58f
    const val FLOOR_Z = R * 0.55f
    const val ZONE_LIFT = 16f

    val Wing = listOf(612f to 0f, 338f to 520f, 284f to 528f, 420f to 0f)
    val Stab = listOf(170f to 0f, 52f to 205f, 18f to 208f, 60f to 0f)
    /** (X, height above the crown). */
    val Fin = listOf(196f to 0f, 70f to 175f, 22f to 178f, 40f to 0f)

    fun mirror(plan: List<Pair<Float, Float>>, side: Int) = plan.map { (x, y) -> x to y * side }

    fun radius(x: Float): Float = when {
        x < 190f -> {
            val t = x / 190f
            10f + (R - 10f) * (1f - (1f - t).pow(2.2f))
        }
        x > 860f -> {
            val t = (x - 860f) / 140f
            R * sqrt(max(0f, 1f - t * t))
        }
        else -> R
    }

    fun centreZ(x: Float): Float = R + (max(0f, 190f - x) / 190f).pow(1.6f) * 34f

    fun crown(x: Float) = centreZ(x) + radius(x)

    /** Silhouette of a body of revolution along X, as the camera sees it. */
    fun silhouette(
        pr: Projector,
        xs: FloatArray,
        r: (Float) -> Float,
        zc: (Float) -> Float,
        yc: Float = 0f,
        ringPoints: Int = 24,
    ): List<Offset> {
        val tail = pr.p(xs.first(), yc, zc(xs.first()))
        val nose = pr.p(xs.last(), yc, zc(xs.last()))
        val ax = nose - tail
        val len = hypot(ax.x, ax.y).coerceAtLeast(1e-3f)
        val n = Offset(-ax.y / len, ax.x / len)
        val upper = ArrayList<Offset>(xs.size)
        val lower = ArrayList<Offset>(xs.size)
        val (cosT, sinT) = ringTable(ringPoints)
        for (x in xs) {
            val rr = r(x)
            val z0 = zc(x)
            var minD = Float.MAX_VALUE
            var maxD = -Float.MAX_VALUE
            var minP = Offset.Zero
            var maxP = Offset.Zero
            for (i in 0 until ringPoints) {
                val q = pr.p(x, yc + rr * cosT[i], z0 + rr * sinT[i])
                val dd = q.x * n.x + q.y * n.y
                if (dd < minD) { minD = dd; minP = q }
                if (dd > maxD) { maxD = dd; maxP = q }
            }
            upper += minP
            lower += maxP
        }
        return upper + lower.asReversed()
    }

    private val ringTables = HashMap<Int, Pair<FloatArray, FloatArray>>()
    private fun ringTable(n: Int) = ringTables.getOrPut(n) {
        FloatArray(n) { cos(it * 2.0 * PI / n).toFloat() } to FloatArray(n) { sin(it * 2.0 * PI / n).toFloat() }
    }

    val FuselageStations = FloatArray(101) { it * 10f }

    fun fuselage(pr: Projector): List<Offset> = pr.memo("fuselage") { silhouette(pr, FuselageStations, ::radius, ::centreZ) }

    // ---- cabin layout -------------------------------------------------------------
    private const val HALF_WIDTH = R * 0.86f - 1.8f

    fun zoneFloor(pr: Projector, c: CabinClass, z: Float) =
        pr.plan(listOf(c.xStart to -HALF_WIDTH, c.xEnd to -HALF_WIDTH, c.xEnd to HALF_WIDTH, c.xStart to HALF_WIDTH), z)

    /**
     * Seats as a flat triangle list (x, y pairs) for Canvas.drawVertices: one GPU draw call,
     * no path rasterising, which is what made the x-ray expensive to animate.
     */
    fun seatTriangles(pr: Projector, c: CabinClass, z: Float): FloatArray = pr.memo(Triple("seats", c, z)) {
        val hw = R * 0.84f
        val big = c.isSuiteClass || c == CabinClass.First
        val aisle = if (big) 12f else 9f
        val total = c.blocks.sum()
        val seatW = (2 * hw - aisle * (c.blocks.size - 1)) / total
        val pitch = (c.xEnd - c.xStart) / c.rows
        val out = FloatArray(c.rows * total * 12)
        var o = 0
        fun put(q: Offset) { out[o++] = q.x; out[o++] = q.y }
        for (r in 0 until c.rows) {
            val xa = c.xStart + r * pitch + pitch * 0.14f
            val xb = xa + pitch * if (big) 0.72f else 0.62f
            var y = -hw
            for (b in c.blocks) {
                repeat(b) {
                    val ya = y + seatW * 0.1f
                    val yb = y + seatW * 0.9f
                    val p1 = pr.p(xa, ya, z); val p2 = pr.p(xb, ya, z); val p3 = pr.p(xb, yb, z); val p4 = pr.p(xa, yb, z)
                    put(p1); put(p2); put(p3); put(p1); put(p3); put(p4)
                    y += seatW
                }
                y += aisle
            }
        }
        out
    }

    /** Where a cabin's price chip hangs: the starboard edge of the zone floor. */
    fun chipAnchor(pr: Projector, c: CabinClass, lift: Float) =
        pr.p((c.xStart + c.xEnd) / 2f, HALF_WIDTH, FLOOR_Z + lift)

    fun zoneCentre(pr: Projector, c: CabinClass) = pr.p((c.xStart + c.xEnd) / 2f, 0f, FLOOR_Z)
}

fun Path.addQuad(a: Offset, b: Offset, c: Offset, d: Offset) {
    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
}

fun List<Offset>.toPath(close: Boolean = true) = Path().also { p ->
    if (isEmpty()) return@also
    p.moveTo(this[0].x, this[0].y)
    for (i in 1 until size) p.lineTo(this[i].x, this[i].y)
    if (close) p.close()
}

/** Even-odd ray cast. */
fun List<Offset>.containsPoint(point: Offset): Boolean {
    var inside = false
    var j = size - 1
    for (i in indices) {
        val a = this[i]
        val b = this[j]
        if ((a.y > point.y) != (b.y > point.y) &&
            point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x
        ) inside = !inside
        j = i
    }
    return inside
}
