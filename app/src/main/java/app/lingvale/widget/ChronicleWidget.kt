package app.lingvale.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.lingvale.MainActivity
import app.lingvale.R
import app.lingvale.container
import app.lingvale.data.EventInfo
import app.lingvale.data.House
import app.lingvale.domain.Game
import app.lingvale.domain.Gazette
import app.lingvale.domain.Lang
import app.lingvale.domain.dayOf
import app.lingvale.domain.today
import app.lingvale.villageName
import kotlinx.coroutines.launch

/**
 * The gazette's «day's chronicle» on the home screen (#23): what was done today in the houses the player built,
 * by the clock, newest at the bottom as in the paper. A tap opens the gazette.
 */
class ChronicleWidget : AppWidgetProvider() {
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, options: android.os.Bundle) = refresh(ctx)

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        draw(ctx, mgr, ids)
        // the apps may have something newer: ask them, then draw again
        val res = goAsync()
        ctx.container.scope.launch {
            try { runCatching { ctx.container.village.refresh() }; draw(ctx, mgr, ids) } finally { res.finish() }
        }
    }

    companion object {
                /** Redraws every chronicle widget, from the snapshots the village already has. */
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ChronicleWidget::class.java))
            if (ids.isNotEmpty()) draw(ctx, mgr, ids)
        }

        /** Today's lines: every event of a built, live house, by the clock. */
        fun lines(houses: List<House>, built: List<String>, day: Long): List<Pair<EventInfo, House>> =
            houses.filter { it.live && it.home.id in built }
                .flatMap { h -> h.snap!!.events.filter { dayOf(it.at) == day }.map { it to h } }
                .sortedBy { it.first.at }

        private fun draw(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            Lang.ru = ctx.resources.configuration.locales[0].language == "ru"
            val c = ctx.container
            val built = c.prefs.built.value
            val live = c.village.houses.value.filter { it.live && it.home.id in built }.sortedBy { built.indexOf(it.home.id) }
            val pr = c.prefs.progress.value
            val day = today()
            val total = Game.gathered(live, pr.start) + pr.bonus
            val village = villageName(c.prefs.name.value)
            val issue = Gazette.issue(live, day, pr.start, Game.level(total).name, null, village)
            val busy = Game.busy(live, day).map { it.home.id }.toSet()
            val lines = lines(c.village.houses.value, built, day)
            val dm = ctx.resources.displayMetrics
            val open = Intent(ctx, MainActivity::class.java).putExtra(GAZETTE, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val tap = PendingIntent.getActivity(ctx, 23, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            ids.forEach { id ->
                // the size the launcher gives the widget in portrait, in dp; pictures are drawn to it, at most ~1100 px wide
                val o = mgr.getAppWidgetOptions(id)
                val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 300
                val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 200
                val density = minOf(dm.density, 1100f / wDp)
                val v = RemoteViews(ctx.packageName, R.layout.widget_chronicle)
                v.setImageViewBitmap(R.id.paper, ChronicleCard.paper(ctx, (wDp * density / 2).toInt(), (hDp * density / 2).toInt(), density / 2))
                // the headline only on a tall widget, so the list keeps room for a few lines
                v.setImageViewBitmap(R.id.header, ChronicleCard.header(ctx, (wDp * density).toInt(), density, issue, village, live, busy,
                    c.prefs.style.value.skins, lines.isEmpty(), roomy = hDp >= 230))
                val rows = Intent(ctx, ChronicleRows::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(ChronicleRows.WIDTH, wDp)
                rows.data = android.net.Uri.parse("lingvale://chronicle/$id/$wDp")
                @Suppress("DEPRECATION") v.setRemoteAdapter(R.id.list, rows)
                v.setOnClickPendingIntent(R.id.root, tap)
                v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(ctx, 24, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))
                mgr.updateAppWidget(id, v)
                mgr.notifyAppWidgetViewDataChanged(id, R.id.list)
            }
        }

        /** The intent extra that opens the gazette. */
        const val GAZETTE = "gazette"
    }
}
