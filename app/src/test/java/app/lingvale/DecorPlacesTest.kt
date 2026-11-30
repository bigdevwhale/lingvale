package app.lingvale

import app.lingvale.domain.Game
import app.lingvale.ui.art.decorLayout
import app.lingvale.ui.art.houseScale
import app.lingvale.ui.art.spots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Everything bought stands somewhere on the map, however many houses there are (#9, #11). */
class DecorPlacesTest {
    private val ids = Game.decor.map { it.id }

    /** Every count of houses on one map, and the big villages with one to six clearings in the lower valley. */
    @Test fun everyDecorationFindsAPlace() {
        val missing = mutableListOf<String>()
        // the shop bought up to some point, as players do: #11 had everything up to the fountain
        for (k in 1..ids.size) {
            val owned = ids.take(k).toSet()
            for (n in 1..9) {
                val (up, low) = decorLayout(owned, spots(n), houseScale(n), null)
                assertTrue(low.isEmpty())
                if (up.keys != owned) missing += "$n houses, ${owned.size} bought: ${owned - up.keys}"
            }
            for (m in 1..6) {
                val (up, low) = decorLayout(owned, spots(8), 1f, m)
                assertEquals("nothing stands twice", emptySet<String>(), up.keys intersect low.keys)
                if (up.keys + low.keys != owned) missing += "8+$m clearings, ${owned.size} bought: ${owned - up.keys - low.keys}"
            }
        }
        assertTrue(missing.joinToString("\n"), missing.isEmpty())
    }

    /** With the whole shop bought, there is room enough that no two things stand on top of each other. */
    @Test fun nothingStandsOnAnother() {
        val crowded = mutableListOf<String>()
        fun check(where: String, m: Map<String, Pair<Float, Float>>) {
            val l = m.entries.toList()
            for (a in l.indices) for (b in a + 1 until l.size) {
                val (ax, ay) = l[a].value; val (bx, by) = l[b].value
                if (abs(ax - bx) < .04f && abs(ay - by) < .03f) crowded += "$where: ${l[a].key} on ${l[b].key}"
            }
        }
        for (n in 1..9) check("$n houses", decorLayout(ids.toSet(), spots(n), houseScale(n), null).first)
        for (m in 1..6) decorLayout(ids.toSet(), spots(8), 1f, m).let { (up, low) -> check("8+$m map", up); check("8+$m below", low) }
        assertTrue(crowded.joinToString("\n"), crowded.isEmpty())
    }

    private val december = java.time.LocalDate.of(2026, 12, 15)
    private val july = java.time.LocalDate.of(2026, 7, 15)

    /** Seasonal things stand only in their season (#13), and then every one of them finds a place too. */
    @Test fun seasonalOnlyInSeason() {
        val all = Game.allDecor.map { it.id }.toSet()
        val (up, low) = decorLayout(all, spots(8), 1f, 2, date = december)
        val out = up.keys + low.keys
        assertTrue("xmastree" in out && "snowman" in out && "sled" in out)
        assertTrue(out.none { it in setOf("cherry", "birdhouse", "hammock", "scarecrow", "pumpkins") })
        assertEquals(ids.toSet() + setOf("xmastree", "snowman", "sled"), out)
        val summer = decorLayout(all, spots(5), houseScale(5), null, date = july).first.keys
        assertTrue("hammock" in summer && "xmastree" !in summer)
    }

    /** What the player put somewhere stays exactly there (#14); the rest keep out of its way. */
    @Test fun placedStaysPut() {
        val at = .5f to .55f
        val (up, _) = decorLayout(ids.toSet(), spots(4), houseScale(4), null, mapOf("balloon" to at))
        assertEquals(at, up["balloon"])
        assertTrue(up.filterKeys { it != "balloon" }.values.none { abs(it.first - at.first) < .04f && abs(it.second - at.second) < .03f })
        // put in the lower valley: there while it is open, back on the map when it isn't
        val below = mapOf("bench" to (.5f to 1.2f))
        val (u2, l2) = decorLayout(ids.toSet(), spots(8), 1f, 2, below)
        assertEquals(.2f, l2["bench"]!!.second, 1e-4f); assertTrue("bench" !in u2)
        assertTrue("bench" in decorLayout(ids.toSet(), spots(4), houseScale(4), null, below).first)
        // a house built over it since: it finds a place of its own
        val (hx, hy) = spots(4)[0]
        val moved = decorLayout(setOf("bench"), spots(4), houseScale(4), null, mapOf("bench" to (hx to hy))).first["bench"]
        assertTrue(moved != null && moved != (hx to hy))
    }

    /** The big things are never pushed off the map for small ones: the balloon of #9 stays on the main map. */
    @Test fun bigThingsStayOnTheMap() {
        for (m in 1..6) {
            val (up, _) = decorLayout(ids.toSet(), spots(8), 1f, m)
            for (big in listOf("balloon", "windmill", "tent", "gazebo", "fountain")) assertTrue("$big, $m below", big in up)
        }
    }
}
