package com.aurelia.seatselect.feature.seatselect.scene

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.aurelia.seatselect.core.domain.model.CabinClass
import com.aurelia.seatselect.feature.seatselect.scene.Aircraft.R
import com.aurelia.seatselect.core.designsystem.theme.Aurelia
import com.aurelia.seatselect.feature.seatselect.model.color
import kotlin.math.cos
import kotlin.math.sin

/** Per-cabin animated look on the x-ray: [lift] 0..1 (hovered), [dim] 0..1 (another cabin hovered). */
data class ZoneVisual(val lift: Float = 0f, val dim: Float = 0f)

private val GlassTint = Color(0xFF9FB7D6)
private val GlassEdge = Color(0xFFCFE0F5)

/**
 * Draws the aircraft. [glass] cross-fades the solid livery (0) into the x-ray glass shell (1),
 * so the roof turning transparent is the same camera move as the dive above the cabins.
 */
/**
 * [moving] = the camera is mid-move: big shapes are drawn as GPU triangle meshes instead of
 * anti-aliased paths. Meshes are several times cheaper but have hard edges, which motion hides;
 * once the camera settles the next frame is drawn with full-quality paths.
 */
fun DrawScope.drawAircraft(pr: Projector, glass: Float, detail: Float, moving: Boolean = false) {
    val solid = 1f - glass
    val u = pr.unit
    val near = 1
    val wingZ = R * 0.42f

    fun wing(side: Int) {
        val top = pr.plan(Aircraft.mirror(Aircraft.Wing, side), wingZ)
        if (solid > 0f) {
            drawPath(pr.plan(Aircraft.mirror(Aircraft.Wing, side), wingZ - 7f).toPath(), Color(0xFF7E8996), alpha = solid)
            drawPath(top.toPath(), Brush.linearGradient(listOf(Color(0xFFF7F9FB), Color(0xFFBCC6D1)), top[0], top[2]), alpha = solid)
            val fl0 = pr.p(430f - 130f * 0.05f, side * 520f * 0.05f, wingZ + 0.5f)
            val fl1 = pr.p(430f - 130f * 0.93f, side * 520f * 0.93f, wingZ + 0.5f)
            drawLine(Color(0xFF8F9AA7), fl0, fl1, strokeWidth = 1.1f * u * detail, alpha = solid)
            val tip = listOf(pr.p(338f, side * 520f, wingZ), pr.p(284f, side * 528f, wingZ), pr.p(300f, side * 534f, wingZ + 70f), pr.p(318f, side * 532f, wingZ + 70f))
            drawPath(tip.toPath(), Color(0xFF20232A), alpha = solid)
        }
        if (glass > 0f) {
            val p = top.toPath()
            drawPath(p, GlassTint, alpha = 0.16f * glass)
            drawPath(p, GlassEdge, alpha = glass * 0.9f, style = Stroke(u))
        }
    }

    fun engine(side: Int) {
        val yc = side * 205f
        val zc = wingZ - 36f
        val xs = FloatArray(21) { 470f + it * 6f }
        val outline = pr.memo("engine$side") { Aircraft.silhouette(pr, xs, { 27f }, { zc }, yc, ringPoints = 16) }
        if (solid > 0f) {
            val py = listOf(pr.p(505f, yc, wingZ - 6f), pr.p(585f, yc, wingZ - 6f), pr.p(575f, yc, wingZ - 12f), pr.p(515f, yc, wingZ - 12f))
            drawPath(py.toPath(), Color(0xFF8C97A4), alpha = solid)
            drawPath(
                outline.toPath(),
                Brush.linearGradient(listOf(Color(0xFFE9EDF1), Color(0xFFA8B2BE), Color(0xFF5D6774)), pr.p(530f, yc, wingZ - 9f), pr.p(530f, yc, wingZ - 63f)),
                alpha = solid,
            )
            val ring = (0 until 24).map { val a = it * Math.PI.toFloat() / 12f; pr.p(590f, yc + 24f * cos(a), zc + 24f * sin(a)) }
            drawPath(ring.toPath(), Color(0xFF1A1D22), alpha = solid)
            val spin = (0 until 24).map { val a = it * Math.PI.toFloat() / 12f; pr.p(590.5f, yc + 14f * cos(a), zc + 14f * sin(a)) }
            drawPath(spin.toPath(), Color(0xFF4A525D), alpha = solid)
        }
        if (glass > 0f) {
            val p = outline.toPath()
            drawPath(p, GlassTint, alpha = 0.08f * glass)
            drawPath(p, GlassEdge, alpha = 0.6f * glass, style = Stroke(u))
        }
    }

    fun stab(side: Int) {
        val z = Aircraft.centreZ(110f) + 6f
        val top = pr.plan(Aircraft.mirror(Aircraft.Stab, side), z)
        if (solid > 0f) {
            drawPath(pr.plan(Aircraft.mirror(Aircraft.Stab, side), z - 4f).toPath(), Color(0xFF7E8996), alpha = solid)
            drawPath(top.toPath(), Brush.linearGradient(listOf(Color(0xFFF4F6F8), Color(0xFFC2CBD5)), top[0], top[2]), alpha = solid)
        }
        if (glass > 0f) {
            drawPath(top.toPath(), GlassTint, alpha = 0.16f * glass)
            drawPath(top.toPath(), GlassEdge, alpha = 0.9f * glass, style = Stroke(u))
        }
    }

    engine(-near); wing(-near); stab(-near)

    // Fuselage
    val outline = Aircraft.fuselage(pr)
    val fusPath = outline.toPath()
    val tail = pr.p(0f, 0f, Aircraft.centreZ(0f))
    val nose = pr.p(1000f, 0f, Aircraft.centreZ(1000f))
    val ax = nose - tail
    val len = ax.getDistance().coerceAtLeast(1f)
    val n = Offset(-ax.y / len, ax.x / len)
    val mid = pr.p(600f, 0f, Aircraft.centreZ(600f))
    val reach = R * pr.s * u * 1.1f
    val ga = mid - n * reach
    val gb = mid + n * reach
    if (solid > 0f) {
        val body = Brush.linearGradient(0f to Color.White, 0.45f to Color(0xFFEEF2F6), 0.78f to Color(0xFFB4BFCB), 1f to Color(0xFF7F8B99), start = ga, end = gb)
        if (moving) drawMesh(fuselageStrip(pr, outline), body, solid) else drawPath(fusPath, body, alpha = solid)
        val cheat = (200..900 step 10).map { x -> val r = Aircraft.radius(x.toFloat()); pr.p(x.toFloat(), r * cos(-0.32f), Aircraft.centreZ(x.toFloat()) + r * sin(-0.32f)) }
        drawPath(cheat.toPath(close = false), Aurelia.Brass, alpha = solid, style = Stroke(2f * u * detail))
        val w = 3.2f * pr.s * u * detail * 2.2f
        val windows = ArrayList<Offset>(50)
        for (x in 215 until 860 step 13) {
            if (x in 419..439 || x in 791..805) continue
            windows += pr.p(x.toFloat(), R * cos(-0.05f), Aircraft.centreZ(x.toFloat()) + R * sin(-0.05f))
        }
        if (moving) {
            val tri = FloatArray(windows.size * 12)
            var o = 0
            for (c in windows) {
                val l = c.x - w / 2; val r = c.x + w / 2; val t = c.y - w * 0.7f; val b = c.y + w * 0.7f
                floatArrayOf(l, t, r, t, r, b, l, t, r, b, l, b).copyInto(tri, o); o += 12
            }
            drawTriangles(tri, Color(0xFF2A3442).copy(alpha = solid))
        } else {
            val winPath = Path()
            for (c in windows) winPath.addRect(androidx.compose.ui.geometry.Rect(c.x - w / 2, c.y - w * 0.7f, c.x + w / 2, c.y + w * 0.7f))
            drawPath(winPath, Color(0xFF2A3442), alpha = solid)
        }
        val ck = (932 until 966 step 2).map { x -> val r = Aircraft.radius(x.toFloat()); pr.p(x.toFloat(), r * cos(0.62f), Aircraft.centreZ(x.toFloat()) + r * sin(0.62f)) } +
            (964 downTo 932 step 2).map { x -> val r = Aircraft.radius(x.toFloat()); pr.p(x.toFloat(), r * cos(0.3f), Aircraft.centreZ(x.toFloat()) + r * sin(0.3f)) }
        drawPath(ck.toPath(), Color(0xFF1C232D), alpha = solid)
    }
    if (glass > 0f) {
        val shell = Brush.linearGradient(0f to Color(0x38FFFFFF), 0.5f to Color(0x14BFD6F2), 1f to Color(0x2EFFFFFF), start = ga, end = gb)
        if (moving) drawMesh(fuselageStrip(pr, outline), shell, glass) else drawPath(fusPath, shell, alpha = glass)
        drawPath(fusPath, Color(0xFFE4F0FF), alpha = glass, style = Stroke(1.4f * u))
    }
    // Crown highlight / glass specular
    val hl = (230..880 step 10).map { x -> val r = Aircraft.radius(x.toFloat()); pr.p(x.toFloat(), r * cos(1.22f), Aircraft.centreZ(x.toFloat()) + r * sin(1.22f)) }
    drawPath(hl.toPath(close = false), Color.White, alpha = 0.8f * solid + 0.5f * glass, style = Stroke(2.5f * u * detail.coerceAtLeast(0.6f), cap = StrokeCap.Round))

    // Fin
    val fin = Aircraft.Fin.map { (x, h) -> pr.p(x, 0f, Aircraft.crown(x) - 4f + h) }
    if (solid > 0f) {
        drawPath(fin.toPath(), Brush.linearGradient(listOf(Color(0xFF2A2D33), Color(0xFF121418)), fin[0], fin[1]), alpha = solid)
        val stripe = listOf(170f to 30f, 92f to 150f, 82f to 150f, 158f to 30f).map { (x, h) -> pr.p(x, 0.5f, Aircraft.crown(x) - 4f + h) }
        drawPath(stripe.toPath(), Aurelia.Brass, alpha = solid)
    }
    if (glass > 0f) {
        drawPath(fin.toPath(), GlassTint, alpha = 0.2f * glass)
        drawPath(fin.toPath(), GlassEdge, alpha = 0.9f * glass, style = Stroke(u))
    }
    engine(near); wing(near); stab(near)
}

/** The x-ray backdrop: deep blue, blueprint grid and a glow under the cabin. */
fun DrawScope.drawXRayBackdrop(alpha: Float, unit: Float) {
    if (alpha <= 0f) return
    drawRect(Brush.verticalGradient(listOf(Aurelia.XRayTop, Aurelia.XRayMid, Aurelia.XRayBottom)), alpha = alpha)
    drawCircle(
        Brush.radialGradient(0f to Color(0x593D7CC0), 0.6f to Color(0x143D7CC0), 1f to Color(0x003D7CC0), center = center, radius = size.width * 1.1f),
        radius = size.width * 1.1f,
        alpha = alpha,
    )
    val step = 32f * unit
    var x = 0f
    val grid = Color.White.copy(alpha = 0.05f * alpha)
    while (x <= size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 0.5f * unit); x += step }
    var y = 0f
    while (y <= size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 0.5f * unit); y += step }
}

/** Cabin floor + the four class zones with their seats, lifted / dimmed per [visuals]. */
fun DrawScope.drawCabins(pr: Projector, alpha: Float, visuals: Map<CabinClass, ZoneVisual>) {
    if (alpha <= 0f) return
    val u = pr.unit
    val fz = Aircraft.FLOOR_Z
    val floor = (170..930 step 10).map { pr.p(it.toFloat(), -Aircraft.radius(it.toFloat()) * 0.9f, fz) } +
        (930 downTo 170 step 10).map { pr.p(it.toFloat(), Aircraft.radius(it.toFloat()) * 0.9f, fz) }
    val floorPath = floor.toPath()
    drawPath(floorPath, Color(0xFF0E2038), alpha = 0.85f * alpha)
    drawPath(floorPath, Color(0xFF6E93BD), alpha = alpha, style = Stroke(0.8f * u))

    for (cabin in CabinClass.entries.reversed()) {
        val v = visuals[cabin] ?: ZoneVisual()
        val col = cabin.color
        val lift = Aircraft.ZONE_LIFT * v.lift
        val zone = Aircraft.zoneFloor(pr, cabin, fz + lift).toPath()
        if (v.lift > 0.01f) {
            // Contact shadow under the lifted zone (the soft glow is a separate GPU-blurred layer).
            drawPath(Aircraft.zoneFloor(pr, cabin, fz).toPath(), Color.Black, alpha = 0.35f * v.lift * alpha)
        }
        val fillA = (0.16f + 0.12f * v.lift - 0.08f * v.dim).coerceIn(0f, 1f)
        drawPath(zone, col, alpha = fillA * alpha)
        drawPath(zone, col, alpha = (1f - 0.5f * v.dim) * alpha, style = Stroke((1f + v.lift) * u))
        val seatA = (0.75f + 0.25f * v.lift - 0.53f * v.dim).coerceIn(0f, 1f)
        drawTriangles(Aircraft.seatTriangles(pr, cabin, fz + lift + 0.5f), col.copy(alpha = seatA * alpha))
    }
}


private val vertexPaint = android.graphics.Paint().apply { style = android.graphics.Paint.Style.FILL }
private val meshPaint = android.graphics.Paint().apply { style = android.graphics.Paint.Style.FILL }

/** Fuselage outline (upper chain + reversed lower chain, one point per station) as a triangle strip. */
private fun fuselageStrip(pr: Projector, outline: List<Offset>): FloatArray = pr.memo("fuselageStrip") {
    val n = outline.size / 2
    val out = FloatArray((n - 1) * 12)
    var o = 0
    fun put(q: Offset) { out[o++] = q.x; out[o++] = q.y }
    for (i in 0 until n - 1) {
        val u0 = outline[i]; val u1 = outline[i + 1]
        val l0 = outline[outline.size - 1 - i]; val l1 = outline[outline.size - 2 - i]
        put(u0); put(l0); put(u1); put(u1); put(l0); put(l1)
    }
    out
}

/** Triangle mesh filled with a brush (the shader is sampled at the vertex positions). */
private fun DrawScope.drawMesh(xy: FloatArray, brush: Brush, alpha: Float) {
    if (alpha <= 0.005f || xy.isEmpty()) return
    val p = androidx.compose.ui.graphics.Paint()
    brush.applyTo(size, p, alpha)
    meshPaint.shader = p.asFrameworkPaint().shader
    meshPaint.color = p.asFrameworkPaint().color
    meshPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
    drawIntoCanvas {
        it.nativeCanvas.drawVertices(
            android.graphics.Canvas.VertexMode.TRIANGLES, xy.size, xy, 0,
            xy, 0, null, 0, null, 0, 0, meshPaint,
        )
    }
}

private fun DrawScope.drawTriangles(xy: FloatArray, color: Color) {
    if (color.alpha <= 0.005f || xy.isEmpty()) return
    vertexPaint.color = color.toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawVertices(
            android.graphics.Canvas.VertexMode.TRIANGLES, xy.size, xy, 0,
            null, 0, null, 0, null, 0, 0, vertexPaint,
        )
    }
}

// ---- Layers that are blurred on the GPU (graphicsLayer renderEffect) ----------------------

/** Aircraft silhouette on the cloud deck, drawn sharp: its layer blurs it. */
fun DrawScope.drawCloudShadow(pr: Projector, drop: Float, alpha: Float) {
    if (alpha <= 0f) return
    val shadow = Color(0xFF3B5878)
    for (side in intArrayOf(-1, 1)) drawPath(pr.plan(Aircraft.mirror(Aircraft.Wing, side), -drop).toPath(), shadow, alpha = alpha)
    val body = Aircraft.FuselageStations.map { pr.p(it, Aircraft.radius(it), -drop) } +
        Aircraft.FuselageStations.reversed().map { pr.p(it, -Aircraft.radius(it), -drop) }
    drawPath(body.toPath(), shadow, alpha = alpha)
}

/** Light pooling under a lifted cabin, drawn sharp: its layer blurs it. */
fun DrawScope.drawZoneGlow(pr: Projector, alpha: Float, visuals: Map<CabinClass, ZoneVisual>) {
    if (alpha <= 0f) return
    for ((cabin, v) in visuals) {
        if (v.lift < 0.01f) continue
        val z = Aircraft.FLOOR_Z + Aircraft.ZONE_LIFT * v.lift
        drawPath(Aircraft.zoneFloor(pr, cabin, z).toPath(), cabin.color, alpha = 0.9f * v.lift * alpha)
    }
}

// ---- X-ray scan ---------------------------------------------------------------------------

/** Fuselage station the scan plane has reached: sweeps nose (reveal 0) to tail (reveal 1). */
fun scanStation(reveal: Float) = 1060f - reveal * 1120f

/**
 * Screen half-plane on the nose side of the scan plane at [station]. Everything inside is
 * already x-rayed; everything outside is still solid.
 */
fun scanClip(pr: Projector, station: Float, w: Float, h: Float): Path {
    val a = pr.p(station, -900f, Aircraft.R)
    val b = pr.p(station, 900f, Aircraft.R)
    val ax = b - a
    val len = ax.getDistance().coerceAtLeast(1e-3f)
    val d = Offset(ax.x / len, ax.y / len)
    var n = Offset(-d.y, d.x)
    val toNose = pr.p(station + 200f, 0f, Aircraft.R) - a
    if (toNose.x * n.x + toNose.y * n.y < 0f) n = -n
    val big = (w + h) * 4f
    return listOf(a - d * big, b + d * big, b + d * big + n * big, a - d * big + n * big).toPath()
}

/** The glowing scan ring that travels down the fuselage. */
fun DrawScope.drawScanRing(pr: Projector, station: Float, alpha: Float) {
    if (alpha <= 0f || station !in 0f..1000f) return
    val r = Aircraft.radius(station) + 3f
    val zc = Aircraft.centreZ(station)
    val ring = (0 until 40).map { val a = it * 2f * Math.PI.toFloat() / 40f; pr.p(station, r * cos(a), zc + r * sin(a)) }.toPath()
    val beam = listOf(pr.p(station, -560f, Aircraft.R * 0.42f), pr.p(station, 560f, Aircraft.R * 0.42f))
    val cyan = Color(0xFF8FE3FF)
    drawLine(cyan, beam[0], beam[1], strokeWidth = 10f * pr.unit, alpha = 0.18f * alpha)
    drawLine(Color.White, beam[0], beam[1], strokeWidth = 1.2f * pr.unit, alpha = 0.7f * alpha)
    drawPath(ring, cyan, alpha = 0.25f * alpha, style = Stroke(12f * pr.unit))
    drawPath(ring, Color.White, alpha = 0.95f * alpha, style = Stroke(1.6f * pr.unit))
}
