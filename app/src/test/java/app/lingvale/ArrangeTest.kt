package app.lingvale

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Moving the houses around (#10): the new order is kept, and a house whose app is away keeps its place for when it's back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ArrangeTest {
    @Test fun swapsAndKeepsTheAbsent() {
        val p = ApplicationProvider.getApplicationContext<LingvaleApp>().container.prefs
        listOf("a", "b", "c", "d").forEach(p::build)
        // "b" is away: the village shows a, c, d, and the player swaps a and d
        p.arrange(listOf("d", "c", "a"))
        assertEquals(listOf("d", "b", "c", "a"), p.built.value)
        // a newly built house still goes up at the end
        p.build("e")
        assertEquals(listOf("d", "b", "c", "a", "e"), p.built.value)
    }
}
