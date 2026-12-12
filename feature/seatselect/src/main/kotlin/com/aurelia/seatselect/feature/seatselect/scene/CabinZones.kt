package com.aurelia.seatselect.feature.seatselect.scene

import com.aurelia.seatselect.core.domain.model.CabinClass

/**
 * Where each cabin sits inside the 3D aircraft (fuselage units: 0 = tail, 1000 = nose) and how
 * its seats are drawn on the x-ray. Rendering configuration, so it lives with the scene.
 */
private data class CabinZone(val xStart: Float, val xEnd: Float, val blocks: List<Int>, val rows: Int)

private val zones = mapOf(
    CabinClass.First to CabinZone(802f, 888f, listOf(1, 1, 1), 2),
    CabinClass.Business to CabinZone(636f, 790f, listOf(1, 2, 1), 5),
    CabinClass.Premium to CabinZone(548f, 624f, listOf(2, 4, 2), 4),
    CabinClass.Economy to CabinZone(196f, 536f, listOf(3, 4, 3), 30),
)

private val CabinClass.zone get() = zones.getValue(this)
val CabinClass.xStart get() = zone.xStart
val CabinClass.xEnd get() = zone.xEnd
val CabinClass.blocks get() = zone.blocks
val CabinClass.rows get() = zone.rows
val CabinClass.isSuiteClass get() = this == CabinClass.First || this == CabinClass.Business
