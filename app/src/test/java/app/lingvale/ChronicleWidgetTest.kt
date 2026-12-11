package app.lingvale

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import app.lingvale.data.EventInfo
import app.lingvale.data.Family
import app.lingvale.data.House
import app.lingvale.data.Snap
import app.lingvale.data.Status
import app.lingvale.widget.ChronicleWidget
import app.lingvale.widget.ChronicleRows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The chronicle widget (#23) lists today's events of the built houses only, by the clock. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w320dp-h200dp-xxhdpi")
class ChronicleWidgetTest {
    @Test fun showsTodayOfBuiltHouses() {
        val ctx = ApplicationProvider.getApplicationContext<LingvaleApp>()
        val c = ctx.container
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        fun snap(id: String, vararg ev: EventInfo) = Snap(id, "1.0", true, "room_bg", emptyList(), emptyList(), emptyList(), ev.toList())
        val (a, b, x) = Family.all.take(3)
        c.prefs.build(a.id); c.prefs.build(b.id)
        val houses = listOf(
            House(a, Status.LIVE, "app.a", snap(a.id, EventInfo(now - 60_000, 25, "Утренняя пробежка", "Утренняя пробежка"), EventInfo(now - 3 * day, 5, "Давнее", "Давнее"))),
            House(b, Status.LIVE, "app.b", snap(b.id, EventInfo(now - 30_000, 0, "Глава седьмая", "Глава седьмая"))),
            House(x, Status.LIVE, "app.x", snap(x.id, EventInfo(now - 10_000, 3, "Не построен", "Не построен"))),
        )
        val mgr = shadowOf(AppWidgetManager.getInstance(ctx))
        val id = mgr.createWidget(ChronicleWidget::class.java, R.layout.widget_chronicle)
        // the widget asks the apps in the background on its first update; there are none here, so wait it out and put ours in
        Thread.sleep(2000); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        c.village.set(houses); ChronicleWidget.refresh(ctx)
        val v = mgr.getViewFor(id)
        fun bmpOf(view: android.view.View, rid: Int) = ((view.findViewById<android.widget.ImageView>(rid)).drawable as android.graphics.drawable.BitmapDrawable).bitmap
        val header = bmpOf(v, R.id.header)
        assertTrue(header.width > 300 && header.height > 80)
        // only built houses, only today, latest first
        val lines = ChronicleWidget.lines(c.village.houses.value, c.prefs.built.value, app.lingvale.domain.today())
        assertTrue(lines.map { it.first.title }.toString(), lines.map { it.first.title } == listOf("Утренняя пробежка", "Глава седьмая"))
        // the card as the launcher would show it: paper, header, then the list rows from the factory
        val dm = ctx.resources.displayMetrics
        val w = (300 * dm.density).toInt(); val h = (200 * dm.density).toInt()
        val sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(sheet)
        cv.drawBitmap(bmpOf(v, R.id.paper), null, android.graphics.Rect(0, 0, w, h), null)
        cv.drawBitmap(header, 0f, 0f, null)
        val svc = org.robolectric.Robolectric.setupService(ChronicleRows::class.java)
        val f = svc.onGetViewFactory(android.content.Intent().putExtra(ChronicleRows.WIDTH, 300)); f.onDataSetChanged()
        assertTrue(f.count == 2)
        var y = header.height.toFloat()
        val host = android.widget.FrameLayout(ctx)
        for (k in 0 until f.count) {
            val rv = f.getViewAt(k).apply(ctx, host)
            val b = bmpOf(rv, R.id.row)
            cv.drawBitmap(b, 14 * dm.density, y, null); y += b.height
        }
        File("build/art/widget").mkdirs()
        File("build/art/widget/chronicle.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
