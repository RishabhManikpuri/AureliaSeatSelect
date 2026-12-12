package com.aurelia.seatselect.feature.seatselect

import com.aurelia.seatselect.core.domain.model.CabinClass

/** Where the camera is. Each stage is a camera position, never a separate page. */
enum class Stage { Landing, CabinMap, Seat, FirstSuite, Residence }

/**
 * The traveller's path through the scene. A pure state machine: every move is a function
 * that returns the next journey, so it is trivially testable and restorable.
 */
data class Journey(
    val stage: Stage = Stage.Landing,
    /** Cabin lifted on the x-ray (first tap). */
    val previewCabin: CabinClass? = null,
    /** Cabin the camera dove into. */
    val activeCabin: CabinClass? = null,
    val seatIndex: Int = 0,
    /** -1 moved toward the nose, +1 toward the tail: drives the slide direction. */
    val seatDirection: Int = 0,
) {
    val upgradeStage: Stage get() = if (activeCabin == CabinClass.First) Stage.Residence else Stage.FirstSuite

    fun chooseSeat() = copy(stage = Stage.CabinMap, previewCabin = null)

    fun preview(cabin: CabinClass?) = if (stage == Stage.CabinMap) copy(previewCabin = cabin) else this

    fun enterCabin(cabin: CabinClass, landingIndex: Int) =
        copy(stage = Stage.Seat, activeCabin = cabin, previewCabin = cabin, seatIndex = landingIndex, seatDirection = 0)

    fun moveSeat(delta: Int, seatCount: Int): Journey {
        val target = seatIndex + delta
        return if (stage != Stage.Seat || target !in 0 until seatCount) this else copy(seatIndex = target, seatDirection = delta)
    }

    fun upgrade() = when (stage) {
        Stage.Seat -> copy(stage = upgradeStage)
        Stage.FirstSuite -> copy(stage = Stage.Residence)
        else -> this
    }

    fun backToMap() = if (stage == Stage.Landing) this else copy(stage = Stage.CabinMap)

    fun backToRoute() = copy(stage = Stage.Landing, previewCabin = null)

    /** One step back out. Null when already on the landing shot (let the system handle it). */
    fun back(): Journey? = when (stage) {
        Stage.Landing -> null
        Stage.CabinMap -> if (previewCabin != null) copy(previewCabin = null) else copy(stage = Stage.Landing)
        Stage.Seat -> copy(stage = Stage.CabinMap)
        Stage.FirstSuite -> copy(stage = Stage.Seat)
        Stage.Residence -> copy(stage = if (activeCabin == CabinClass.First) Stage.Seat else Stage.FirstSuite)
    }
}
