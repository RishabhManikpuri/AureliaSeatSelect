package com.aurelia.seatselect.feature.seatselect

import com.aurelia.seatselect.core.domain.model.CabinClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JourneyTest {
    @Test fun `back walks the camera out one step at a time`() {
        var j = Journey().chooseSeat().preview(CabinClass.Business).enterCabin(CabinClass.Business, 1).upgrade().upgrade()
        assertEquals(Stage.Residence, j.stage)
        j = j.back()!!; assertEquals(Stage.FirstSuite, j.stage)
        j = j.back()!!; assertEquals(Stage.Seat, j.stage)
        j = j.back()!!; assertEquals(Stage.CabinMap, j.stage)
        j = j.back()!!; assertEquals(Stage.CabinMap, j.stage); assertNull(j.previewCabin)
        j = j.back()!!; assertEquals(Stage.Landing, j.stage)
        assertNull(j.back())
    }

    @Test fun `first class upgrades straight to the residence and back`() {
        val j = Journey().chooseSeat().enterCabin(CabinClass.First, 0).upgrade()
        assertEquals(Stage.Residence, j.stage)
        assertEquals(Stage.Seat, j.back()!!.stage)
    }

    @Test fun `seat moves stay inside the cabin and record direction`() {
        val j = Journey().chooseSeat().enterCabin(CabinClass.Economy, 1)
        assertEquals(2, j.moveSeat(+1, 3).seatIndex)
        assertEquals(1, j.moveSeat(+1, 3).seatDirection)
        assertEquals(j, j.moveSeat(+1, 3).moveSeat(+1, 3).moveSeat(+1, 3).let { if (it.seatIndex == 2) j else it })
        assertEquals(0, j.moveSeat(-1, 3).seatIndex)
        assertEquals(0, j.moveSeat(-1, 3).moveSeat(-1, 3).seatIndex)
    }

    @Test fun `preview is ignored outside the cabin map`() {
        assertNull(Journey().preview(CabinClass.First).previewCabin)
    }
}
