package app.lingvale.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import app.lingvale.R
import app.lingvale.container
import app.lingvale.data.EventInfo
import app.lingvale.data.House
import app.lingvale.domain.Game
import app.lingvale.domain.Lang
import app.lingvale.domain.today

/** The scrolling list of the chronicle widget: today's lines, latest first, each drawn like the gazette. */
class ChronicleRows : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext, intent.getIntExtra(WIDTH, 300))

    private class Factory(private val ctx: Context, private val widthDp: Int) : RemoteViewsFactory {
        private var lines: List<Pair<EventInfo, House>> = emptyList()
        private var busy: Set<String> = emptySet()
        private var skins: Map<String, Int> = emptyMap()

        override fun onCreate() {}
        override fun onDataSetChanged() {
            Lang.ru = ctx.resources.configuration.locales[0].language == "ru"
            val c = ctx.container
            val built = c.prefs.built.value
            lines = ChronicleWidget.lines(c.village.houses.value, built, today()).reversed()
            busy = Game.busy(c.village.houses.value.filter { it.live && it.home.id in built }, today()).map { it.home.id }.toSet()
            skins = c.prefs.style.value.skins
        }
        override fun onDestroy() {}
        override fun getCount() = lines.size
        override fun getViewAt(position: Int): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_chronicle_row)
            val (e, h) = lines.getOrNull(position) ?: return v
            val dm = ctx.resources.displayMetrics
            val density = minOf(dm.density, 1100f / widthDp)
            val w = ((widthDp - 2 * ChronicleCard.PAD) * density).toInt().coerceAtLeast(50)
            v.setImageViewBitmap(R.id.row, ChronicleCard.row(ctx, w, density, e, h, h.home.id in busy, skins[h.home.id] ?: 0))
            v.setContentDescription(R.id.row, app.lingvale.domain.clock(e.at) + " " + e.title.ifBlank { h.home.untitled })
            v.setOnClickFillInIntent(R.id.row, Intent())
            return v
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = lines.getOrNull(position)?.first?.at ?: position.toLong()
        override fun hasStableIds() = true
    }

    companion object { const val WIDTH = "width" }
}
