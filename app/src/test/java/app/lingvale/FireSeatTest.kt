package app.lingvale

import app.lingvale.ui.art.fireSeat
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Residents round the campfire (#25): never shoulder to shoulder in one line, never in front of the fire. */
class FireSeatTest {
    @Test fun fortyResidentsStandApartAndBehind() {
        val seats = (0 until 40).map { fireSeat(it) }
        // only at the far sides may a seat come a little forward, never before the fire itself
        for ((x, y) in seats) assertTrue("in front of the fire: $x, $y", y <= 0f || abs(x) > .1f)
        for (i in seats.indices) for (j in 0 until i) {
            val (ax, ay) = seats[i]; val (bx, by) = seats[j]
            // a resident is about .05 wide; one standing a row behind may overlap a little
            assertTrue("seats $i and $j on top of each other", abs(ax - bx) > .035f || abs(ay - by) > .012f)
        }
    }
}
