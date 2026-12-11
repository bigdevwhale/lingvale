package app.lingvale.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import app.lingvale.R
import app.lingvale.data.EventInfo
import app.lingvale.data.House
import app.lingvale.domain.Issue
import app.lingvale.domain.clock
import app.lingvale.domain.houseArt
import app.lingvale.domain.tr

/**
 * The chronicle widget drawn as a tiny issue of the gazette (#23). A plain widget can't use the app's fonts or
 * pictures, so its pieces are bitmaps: the [paper] sheet behind everything, the [header] (skyline of the built
 * houses with today's busy ones lit, the masthead, the date, the headline) and one [row] per chronicle line,
 * which sit in a scrolling list.
 */
object ChronicleCard {
    private const val INK = 0xFF2E2418.toInt()
    private const val SOFT = 0xFF6E5C45.toInt()
    private const val RULE = 0xFFB8A27C.toInt()
    private const val BLUE = 0xFF2D4A7A.toInt()
    private const val PAPER = 0xFFF2E8D2.toInt()

    /** The side margin of the header and rows, in dp; the layout pads the list by the same. */
    const val PAD = 14

    private val bitmaps = HashMap<String, Bitmap?>()

    @SuppressLint("DiscouragedApi")
    private fun art(ctx: Context, name: String): Bitmap? = synchronized(bitmaps) {
        bitmaps.getOrPut(name) {
            val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
            if (id == 0) null else BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false })
        }
    }

    private class Inks(ctx: Context, val dp: Float) {
        val serif = ResourcesCompat.getFont(ctx, R.font.pt_serif_regular) ?: Typeface.SERIF
        val bold = ResourcesCompat.getFont(ctx, R.font.pt_serif_bold) ?: Typeface.DEFAULT_BOLD
        val hand = ResourcesCompat.getFont(ctx, R.font.caveat) ?: Typeface.SERIF
        fun ink(tf: Typeface, sp: Float, color: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = sp * dp; this.color = color }
    }

    /** The sheet: paper colour, its grain, a thin brown edge. */
    fun paper(ctx: Context, w: Int, h: Int, dp: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = 16 * dp
        val card = RectF(dp, dp, w - dp, h - dp)
        c.save(); c.clipPath(Path().apply { addRoundRect(card, r, r, Path.Direction.CW) })
        c.drawColor(PAPER)
        art(ctx, "paper_tex")?.let { tex -> c.drawRect(card, Paint().apply { shader = BitmapShader(tex, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); alpha = 225 }) }
        c.restore()
        c.drawRoundRect(card, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = RULE })
        return bmp
    }

    /**
     * The top of the issue, [w] px wide (margins included): skyline, masthead, date line, the headline when [roomy],
     * and the «day's chronicle» caps (or the quiet-day line when [empty]).
     */
    fun header(ctx: Context, w: Int, dp: Float, issue: Issue, village: String, houses: List<House>, busy: Set<String>,
               skins: Map<String, Int>, empty: Boolean, roomy: Boolean): Bitmap {
        val k = Inks(ctx, dp)
        val left = PAD * dp; val right = w - PAD * dp; val width = right - left
        val sky = 26 * dp
        val mast = k.ink(k.bold, 17f).apply { letterSpacing = .06f; textAlign = Paint.Align.CENTER }
        // the app's own masthead; a village with a name of its own gets it in the masthead instead
        val title = if (village == "Lingvale") tr("ВЕСТНИК ЛИНГВЕЙЛА", "THE LINGVALE GAZETTE") else tr("ВЕСТНИК · ", "GAZETTE · ") + village.uppercase()
        while (mast.measureText(title) > width && mast.textSize > 11 * dp) mast.textSize -= .5f * dp
        val dateP = k.ink(k.serif, 10.5f, SOFT).apply { textAlign = Paint.Align.CENTER }
        val headP = k.ink(k.bold, 14.5f)
        val capsP = k.ink(k.bold, 9.5f, SOFT).apply { letterSpacing = .14f }
        val quiet = k.ink(k.hand, 19f, BLUE)

        // measure first, then draw into a bitmap of just that height
        fun layout(c: Canvas?): Float {
            var y = 10 * dp
            val shown = houses.take(((width + 4 * dp) / (sky + 4 * dp)).toInt().coerceAtLeast(1))
            if (shown.isNotEmpty()) {
                val step = width / shown.size
                if (c != null) shown.forEachIndexed { i, hs ->
                    val b = art(ctx, houseArt(hs.home.look, skins[hs.home.id] ?: 0, 0)) ?: return@forEachIndexed
                    val bh = sky * b.height / b.width
                    val cx = left + step * (i + .5f)
                    c.drawBitmap(b, null, RectF(cx - sky / 2, y + sky - bh, cx + sky / 2, y + sky), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = if (hs.home.id in busy) 255 else 105 })
                }
                y += sky + 2 * dp
                c?.drawRect(left, y, right, y + 1.2f * dp, Paint().apply { color = INK }); y += 1.2f * dp
            }
            y += 2 * dp - mast.ascent()
            c?.drawText(title, (left + right) / 2, y, mast)
            y += mast.descent() + dp
            c?.let { val rule = Paint().apply { color = INK }; it.drawRect(left, y, right, y + .8f * dp, rule); it.drawRect(left, y + 2.6f * dp, right, y + 3.4f * dp, rule) }
            y += 3.4f * dp
            // the date line: number and day, without the price (the paper's joke stays in the app)
            val date = issue.dateLine.split(" · ").take(2).joinToString(" · ")
            y += 2 * dp - dateP.ascent()
            c?.drawText(TextUtils.ellipsize(date, dateP, width, TextUtils.TruncateAt.END).toString(), (left + right) / 2, y, dateP)
            y += dateP.descent() + 4 * dp
            if (roomy) {
                y -= headP.ascent()
                c?.drawText(TextUtils.ellipsize(issue.headline, headP, width, TextUtils.TruncateAt.END).toString(), left, y, headP)
                y += headP.descent() + 3 * dp
            }
            if (empty) {
                y += 2 * dp - quiet.ascent()
                c?.drawText(TextUtils.ellipsize(tr("Сегодня в деревне пока тихо – редакция пьёт чай.", "All quiet in the village so far – the editors are having tea."), quiet, width, TextUtils.TruncateAt.END).toString(), left, y, quiet)
                y += quiet.descent() + 4 * dp
            } else {
                y -= capsP.ascent()
                c?.drawText(tr("ХРОНИКА ДНЯ · СВЕЖЕЕ СВЕРХУ", "THE DAY'S CHRONICLE · LATEST FIRST"), left, y, capsP)
                y += capsP.descent() + 2 * dp
            }
            return y
        }
        val bmp = Bitmap.createBitmap(w, layout(null).toInt() + 1, Bitmap.Config.ARGB_8888)
        layout(Canvas(bmp))
        return bmp
    }

    /** One chronicle line, [w] px wide without margins: time, the house's picture, what was done, dotted leader, minutes in hand. */
    fun row(ctx: Context, w: Int, dp: Float, e: EventInfo, hs: House, lit: Boolean, skin: Int): Bitmap {
        val k = Inks(ctx, dp)
        val lineH = 21 * dp
        val bmp = Bitmap.createBitmap(w, lineH.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val timeP = k.ink(k.bold, 12.5f)
        val whatP = k.ink(k.serif, 12.5f)
        val minP = k.ink(k.hand, 17f, BLUE)
        val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RULE; strokeWidth = 1.2f * dp; pathEffect = DashPathEffect(floatArrayOf(1.2f * dp, 3f * dp), 0f) }
        val base = lineH * .72f
        c.drawText(clock(e.at), 0f, base, timeP)
        var x = timeP.measureText("00:00") + 6 * dp
        val icon = 18 * dp
        art(ctx, houseArt(hs.home.look, skin, if (lit) 1 else 0))?.let { b ->
            val ih = icon * b.height / b.width
            c.drawBitmap(b, null, RectF(x, base + 3 * dp - ih, x + icon, base + 3 * dp), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        x += icon + 6 * dp
        val min = if (e.min > 0) tr("${e.min} мин", "${e.min} min") else ""
        val minW = if (min.isEmpty()) 0f else minP.measureText(min)
        val what = TextUtils.ellipsize(e.title.ifBlank { hs.home.untitled }, whatP, (w - x - minW - 14 * dp).coerceAtLeast(10 * dp), TextUtils.TruncateAt.END).toString()
        c.drawText(what, x, base, whatP)
        if (min.isNotEmpty()) {
            c.drawLine(x + whatP.measureText(what) + 5 * dp, base, w - minW - 5 * dp, base, dots)
            c.drawText(min, w - minW, base, minP)
        }
        return bmp
    }
}
