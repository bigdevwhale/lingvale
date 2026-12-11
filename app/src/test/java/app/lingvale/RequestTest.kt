package app.lingvale

import app.lingvale.data.DayInfo
import app.lingvale.data.Family
import app.lingvale.data.House
import app.lingvale.data.Snap
import app.lingvale.data.Status
import app.lingvale.domain.Game
import app.lingvale.domain.Lang
import app.lingvale.domain.mondayOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The board's requests (#22): three houses a week, a little over their usual week, counted from Monday. */
class RequestTest {
    @Test fun askOneMoreThanUsual() {
        Lang.ru = true
        val t = 20_434L
        val mon = mondayOf(t)
        // four weeks of three things each, and two this week
        val days = (1..4).flatMap { w -> (0..2).map { DayInfo(mon - 7L * w + it, 1, 10) } } + listOf(DayInfo(mon, 1, 10), DayInfo(mon + 1, 1, 10))
        val live = Family.all.take(5).map { House(it, Status.LIVE, "app.${it.id}", Snap(it.id, "1.0", true, "room_bg", emptyList(), emptyList(), days, emptyList())) }
        val rs = Game.requests(live, t)
        assertEquals(3, rs.size)
        rs.forEach { r ->
            assertEquals(4, r.goal)
            assertEquals(2, r.have)
            assertTrue(r.text, r.text.contains("до воскресенья"))
        }
        assertEquals(rs.map { it.house.home.id }, Game.requests(live, t + 1).map { it.house.home.id })
    }
}
