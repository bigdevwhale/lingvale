package app.lingvale.ui.art

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.drawText
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.lingvale.BuildConfig
import app.lingvale.data.ArtStore
import app.lingvale.data.House
import app.lingvale.data.Status
import app.lingvale.domain.Chat
import app.lingvale.domain.Game
import app.lingvale.domain.hourFrac
import app.lingvale.domain.Style
import app.lingvale.domain.houseArt
import app.lingvale.Styling
import app.lingvale.container
import androidx.compose.runtime.collectAsState
import app.lingvale.domain.today
import app.lingvale.ui.theme.T
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pictures of the village itself, from res/drawable-nodpi, decoded once. */
object Art {
    private val cache = HashMap<String, ImageBitmap?>()
    @SuppressLint("DiscouragedApi")
    @Synchronized fun get(ctx: Context, name: String): ImageBitmap? = cache.getOrPut(name) {
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        if (id == 0) null else BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()
    }
}

/** The map is the valley picture: 2 wide by 3 tall. */
const val MAP_RATIO = 2f / 3f

/**
 * The clearings for a village of n houses (the build plot counts as one), as fractions of the map: centre x, the line
 * the house stands on. Each count has its own layout spread over the whole valley, around the path and the stream,
 * so a small village doesn't huddle at the top.
 */
private val LAYOUTS = listOf(
    listOf(.72f to .40f),
    listOf(.78f to .27f, .26f to .80f),
    listOf(.27f to .25f, .78f to .60f, .20f to .90f),
    listOf(.28f to .24f, .74f to .40f, .21f to .67f, .74f to .92f),
    listOf(.28f to .23f, .74f to .37f, .21f to .66f, .78f to .79f, .21f to .94f),
    listOf(.29f to .22f, .75f to .30f, .18f to .45f, .74f to .64f, .30f to .79f, .72f to .93f),
    listOf(.29f to .22f, .75f to .32f, .18f to .45f, .75f to .63f, .22f to .71f, .77f to .83f, .21f to .94f),
    listOf(.20f to .22f, .79f to .25f, .20f to .46f, .80f to .445f, .20f to .68f, .79f to .68f, .21f to .905f, .79f to .89f),
    listOf(.20f to .22f, .79f to .25f, .20f to .46f, .80f to .445f, .20f to .68f, .79f to .68f, .21f to .905f, .79f to .89f, .50f to .995f),
)
/** Fewer houses stand a little bigger. */
private val SCALES = floatArrayOf(1.25f, 1.2f, 1.15f, 1.1f, 1.05f)
fun spots(n: Int) = LAYOUTS[n.coerceIn(1, LAYOUTS.size) - 1]

/**
 * How tall a house at [i] of [spots] may stand, as a fraction of the map's height: up to just below the residents
 * walking in front of the house above it in the same column (#2), or no limit when there is none.
 */
fun roomAbove(spots: List<Pair<Float, Float>>, i: Int): Float {
    val (x, y) = spots[i]
    val above = spots.filter { (ox, oy) -> abs(ox - x) < .2f && oy < y }.maxOfOrNull { it.second } ?: return 1f
    return y - above - .06f
}
fun houseScale(n: Int) = SCALES.getOrElse(n.coerceAtLeast(1) - 1) { 1f }
const val HOUSE_W = .30f

/** Where each decoration likes to stand (x, foot line), along the path and the stream. */
val DECOR_SPOTS = mapOf(
    "board" to (.61f to .11f), "flowers" to (.35f to .15f), "bench" to (.61f to .35f), "lamp" to (.62f to .53f),
    "well" to (.36f to .60f), "postbox" to (.41f to .80f), "signpost" to (.70f to .99f), "appletree" to (.07f to .56f),
    "campfire" to (.62f to .75f), "beehives" to (.93f to .58f), "haycart" to (.08f to .32f), "fountain" to (.40f to .29f),
    "gazebo" to (.92f to .15f), "tent" to (.12f to .995f), "windmill" to (.85f to .10f), "balloon" to (.15f to .08f),
    // the seasonal ones (#13); the New Year tree stands on the square in the middle of the village
    "xmastree" to (.50f to .40f), "snowman" to (.38f to .70f), "sled" to (.66f to .45f), "cherry" to (.08f to .80f),
    "birdhouse" to (.90f to .40f), "hammock" to (.88f to .72f), "scarecrow" to (.10f to .44f), "pumpkins" to (.64f to .88f),
)
private val DECOR_W = mapOf("windmill" to .17f, "balloon" to .15f, "gazebo" to .15f, "tent" to .14f, "appletree" to .14f, "fountain" to .11f, "haycart" to .12f, "lamp" to .05f, "postbox" to .06f, "signpost" to .08f, "well" to .09f, "bench" to .09f, "board" to .09f, "flowers" to .1f, "campfire" to .08f, "beehives" to .09f,
    "xmastree" to .14f, "snowman" to .08f, "sled" to .1f, "cherry" to .14f, "birdhouse" to .06f, "hammock" to .12f, "scarecrow" to .09f, "pumpkins" to .1f)
/** How wide decoration [id] stands, in widths of the map. */
fun decorW(id: String) = DECOR_W[id] ?: .1f

/**
 * The grass of the valley picture, 40 cells across by 60 down, a row to a string (hex, the leftmost cell the highest
 * bit): 1 where it's grass, 0 on the path (with its cobbles and bricks), the stream, the bridge and the sky. Read off
 * valley_bg; the seasons are the same valley.
 */
private val GRASS = listOf(
    "f800000000", "fc00000003", "fc00000003", "0e0080013f", "0fff0bffff", "bffe1ffffc",
    "fffe3ffffc", "fffe0ffffe", "ffff83ffff", "ffffe1ffff", "fffff1ffff", "fffff0ffff",
    "fffff1ffff", "ffffe1ffff", "ffffc3ffff", "ffff07ffff", "fffe0fffff", "fffc3fffff",
    "fffc7fffff", "fff87ffffc", "fff87ffffe", "fffc3ffffe", "fffe1fffff", "ffff0fffff",
    "ffff83ffff", "7fffc3ffff", "7fffe1ffff", "7fffe1ffe0", "ffffe1ffc0", "ffffe1fc0f",
    "ff07ffc01f", "fc007f83ff", "0020380fff", "03fff87fff", "ffff0ffffe", "fffe0ffffe",
    "fffe1fffff", "fffe1fffff", "fffe1fffff", "fffe0fffff", "ffff83ffff", "ffffc1ffff",
    "ffffe0ffff", "fffff0ffff", "fffff8ffff", "3ffff8ffff", "fffff0ffff", "ffffe0ffff",
    "ffffc1fffe", "ffff83fffe", "ffff07fffe", "fffe1fffff", "fffe1fffff", "fffe3fffff",
    "fffe1fffff", "fffe0fffff", "ffff07ffff", "7fff83ffff", "3fffc3ffff", "3fffc3ffff",
).map { it.toLong(16) }

/** Whether the picture is grass at ([x], [y]), in widths and heights of the map. */
private fun grass(x: Float, y: Float): Boolean {
    val c = (x * 40).toInt(); val r = (y * 60).toInt()
    return c in 0 until 40 && r in GRASS.indices && (GRASS[r] shr (39 - c)) and 1L == 1L
}

/** Whether a decoration [w] wide standing at ([x], [y]) has its feet on the grass; on the lower valley ([mirrored]) the picture is upside down. */
private fun onGrass(x: Float, y: Float, w: Float, mirrored: Boolean): Boolean {
    var dx = -w * .4f
    while (dx <= w * .4f) {
        for (dy in floatArrayOf(.005f, .02f, .035f)) if (!grass(x + dx, if (mirrored) 1f - (y - dy) else y - dy)) return false
        dx += .02f
    }
    return true
}

/** Places on a grid over the grass, for a decoration whose own spot is taken: every 0.025 of the width and 1/60 of the height. */
private val GRID = (2..38).flatMap { c -> (6..59).map { r -> c / 40f to (r + 1) / 60f } }

/**
 * Where the [owned] decorations stand: on the map with its houses at [spots] (scaled by [scale]) and, for a big village,
 * in the lower valley with its first [lower] clearings. Each takes its own spot unless a house is there, else the nearest
 * free place on the grass; the biggest choose first, so a balloon isn't crowded out by benches. What doesn't fit the map
 * goes to the lower valley, and nothing bought is ever left out (#9, #11): at worst it stands close to another one.
 */
fun decorLayout(owned: Set<String>, spots: List<Pair<Float, Float>>, scale: Float, lower: Int?, placed: Map<String, Pair<Float, Float>> = emptyMap(),
                date: java.time.LocalDate = Game.date()): Pair<Map<String, Pair<Float, Float>>, Map<String, Pair<Float, Float>>> {
    val ids = Game.standing(owned, date)
    val mine = placed.filterKeys { it in ids }
    // Put by the player in the lower valley: there if it is open and reaches that far, else it finds a place of its own.
    val lowH = lower?.let { lowerHeight(it) }
    val below = if (lowH == null) emptyMap() else mine.filterValues { it.second >= 1f }.mapValues { (_, at) -> at.first to at.second - 1f }.filterValues { it.second <= lowH }
    val fixedUp = mine.filterValues { it.second < 1f }
    // With the lower valley open, the things that find their own place are shared out between the two stretches by their
    // height (#14), so the map isn't crowded while the valley below stands bare. The big ones (a balloon, the windmill)
    // keep to the map, as before (#9); the rest go down by turns, so both stretches get big and small.
    val down = if (lowH == null) emptySet() else {
        val share = lowH / (1f + lowH)
        ids.filter { it !in below && it !in fixedUp && decorW(it) < .11f }.sortedByDescending { decorW(it) }
            .filterIndexed { j, _ -> ((j + 1) * share).toInt() > (j * share).toInt() }.toSet()
    }
    val up = decorPlaces(ids - below.keys - down, spots, scale, mirrored = false, height = 1f, force = lower == null, fixed = fixedUp)
    if (lower == null) return up to emptyMap()
    return up to decorPlaces(ids - up.keys, lowerSpots(lower), 1f, mirrored = true, height = lowH!!, force = true, fixed = below)
}

/**
 * Whether a decoration [w] wide put by hand with its foot at ([x], [y]) doesn't stand on one of the houses at [spots]: in front
 * of a house or beside it is fine, only not on the house itself.
 */
fun notOnHouse(spots: List<Pair<Float, Float>>, scale: Float, x: Float, y: Float, w: Float): Boolean =
    spots.none { (hx, hy) -> abs(x - hx) < HOUSE_W * scale * .4f + w * .3f && y in (hy - .13f * scale)..(hy + .02f) }

/** Whether a decoration [w] wide with its foot at ([x], [y]) keeps clear of the houses at [spots] (scaled by [scale]). */
fun offHouses(spots: List<Pair<Float, Float>>, scale: Float, x: Float, y: Float, w: Float): Boolean {
    val hw = HOUSE_W * scale / 2
    val top = y - tall(w)
    return spots.none { (hx, hy) -> abs(x - hx) < hw + w / 2 && top < hy + .07f && y > hy - .17f * scale }
}

/** A decoration stands roughly as tall as it is wide. */
private fun tall(w: Float) = w * .9f

/**
 * Where [ids] stand on one stretch of the valley, [height] heights of the map tall, beside houses at [spots]; on the
 * lower valley ([mirrored]) the map is upside down. With [force], one that finds no free place takes the place clear of
 * the houses where it crowds the others least.
 */
private fun decorPlaces(ids: List<String>, spots: List<Pair<Float, Float>>, scale: Float, mirrored: Boolean, height: Float, force: Boolean,
                        fixed: Map<String, Pair<Float, Float>> = emptyMap()): Map<String, Pair<Float, Float>> {
    val taken = mutableListOf<Triple<Float, Float, Float>>()
    val out = LinkedHashMap<String, Pair<Float, Float>>()
    fun offHouses(x: Float, y: Float, w: Float) = offHouses(spots, scale, x, y, w)
    // What the player put somewhere stays there, unless a house has been built over it since.
    for ((id, at) in fixed) if (id in ids && notOnHouse(spots, scale, at.first, at.second, decorW(id))) { taken += Triple(at.first, at.second, decorW(id)); out[id] = at }
    // how much a thing at (x, y) crowds the nearest other one: under 1 they overlap
    fun room(x: Float, y: Float, w: Float) = taken.minOfOrNull { (tx, ty, tw) -> maxOf(abs(x - tx) / ((w + tw) / 2), abs(y - ty) / .06f) } ?: 9f
    // the biggest first; among the same size, shop order (the sort is stable)
    for (id in ids.filter { it !in out }.sortedByDescending { DECOR_W[it] ?: .1f }) {
        val w = DECOR_W[id] ?: .1f
        val own = DECOR_SPOTS[id] ?: continue
        // on the lower valley the spot is upside down too, and a thing's top line there becomes its foot
        val pref = if (mirrored) own.first to (1f - own.second + tall(w)) else own
        val grid = GRID.filter { (x, y) -> x - w / 2 > 0f && x + w / 2 < 1f && y < height - .01f && onGrass(x, y, w, mirrored) }
        val free = (if (mirrored) grid else listOf(own) + grid).filter { (x, y) -> offHouses(x, y, w) }
        fun nearest(l: List<Pair<Float, Float>>) = l.minByOrNull { (x, y) -> (x - pref.first) * (x - pref.first) + (y - pref.second) * (y - pref.second) }
        val spot = nearest(free.filter { (x, y) -> room(x, y, w) >= 1f })
            ?: (if (force) free.maxByOrNull { (x, y) -> room(x, y, w) } ?: pref else null)
            ?: continue
        taken += Triple(spot.first, spot.second, w); out[id] = spot
    }
    return out
}

/** Houses take the clearings from the top: the ones that live here first, then the ones moving in, then empty plots. */
fun layout(houses: List<House>): List<House> = houses.sortedBy { when (it.status) { Status.LIVE -> 0; Status.OLD, Status.LOCKED, Status.ASLEEP -> 1; Status.MISSING -> 2 } }

/** The light through the day, by the phone's clock: an hour and the colour the picture is multiplied by then. */
private val LIGHT = listOf(
    0f to Color(0xFF5A6496), 4.5f to Color(0xFF5A6496), 6f to Color(0xFFFFD2B0), 7.5f to Color(0xFFFFEEDD), 9f to Color.White,
    17f to Color.White, 18.5f to Color(0xFFFFDDB8), 20f to Color(0xFFFFB98E), 21f to Color(0xFF8A90C0), 22.5f to Color(0xFF5A6496), 24f to Color(0xFF5A6496),
)

/** What the time of day [h] (with minutes as a fraction) does to the picture, shading smoothly from one hour to the next. */
private fun tint(h: Float): Color? {
    val k = LIGHT.indexOfLast { it.first <= h }.coerceIn(0, LIGHT.size - 2)
    val (h0, c0) = LIGHT[k]; val (h1, c1) = LIGHT[k + 1]
    val c = androidx.compose.ui.graphics.lerp(c0, c1, ((h - h0) / (h1 - h0)).coerceIn(0f, 1f))
    return if (c == Color.White) null else c
}

/** The picture of this house in the design chosen in the shop: by day (0) or night (1). */
@Composable
fun House.art(n: Int = 0): String {
    val st by LocalContext.current.container.prefs.style.collectAsState()
    return houseArt(home.look, st.skins[home.id] ?: 0, n)
}

private fun House.lit() = live && snap!!.days.any { it.d > today() - 7 }

@Composable
fun rememberTime(): State<Float> = produceState(4f) {
    if (BuildConfig.SHOTS) return@produceState
    val start = withFrameMillis { it }
    while (true) withFrameMillis { value = 4f + (it - start) / 1000f }
}

private fun DrawScope.img(b: ImageBitmap, cx: Float, foot: Float, w: Float, filter: ColorFilter? = null, flip: Boolean = false, alpha: Float = 1f) {
    val h = w * b.height / b.width
    val dst = IntOffset((cx - w / 2).roundToInt(), (foot - h).roundToInt())
    val sz = IntSize(w.roundToInt(), h.roundToInt())
    if (flip) withTransform({ scale(-1f, 1f, Offset(cx, foot)) }) { drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), dst, sz, alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.Low) }
    else drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), dst, sz, alpha = alpha, colorFilter = filter, filterQuality = FilterQuality.Low)
}


/** The painted part of a resident's picture, so every kind stands the same height however much air its frame has (#21). */
private val painted = java.util.IdentityHashMap<ImageBitmap, android.graphics.Rect>()
private fun paintedPart(b: ImageBitmap): android.graphics.Rect = synchronized(painted) {
    painted.getOrPut(b) {
        val bm = b.asAndroidBitmap(); val w = bm.width; val h = bm.height
        val px = IntArray(w * h); bm.getPixels(px, 0, w, 0, 0, w, h)
        var l = w; var t = h; var r = -1; var btm = -1
        for (y in 0 until h) for (x in 0 until w) if ((px[y * w + x] ushr 24) > 40) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > btm) btm = y }
        if (r < 0) android.graphics.Rect(0, 0, w, h) else android.graphics.Rect(l, t, r + 1, btm + 1)
    }
}

/** Draws the painted part [src] of [b] [h] tall, its feet at ([cx], [foot]). */
private fun DrawScope.part(b: ImageBitmap, src: android.graphics.Rect, cx: Float, foot: Float, w: Float, h: Float, filter: ColorFilter?, flip: Boolean) {
    val dst = IntOffset((cx - w / 2).roundToInt(), (foot - h).roundToInt())
    val sz = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1))
    val draw: DrawScope.() -> Unit = { drawImage(b, IntOffset(src.left, src.top), IntSize(src.width(), src.height()), dst, sz, colorFilter = filter, filterQuality = FilterQuality.Low) }
    if (flip) withTransform({ scale(-1f, 1f, Offset(cx, foot)) }, draw) else draw()
}

/**
 * The lower valley, below the end of the picture, for a village of more houses than the map holds: the same valley
 * mirrored, so the path and the stream run on, with three rows of clearings (centre x, foot line in heights of the map)
 * and a seventh at the end of the path, at the very bottom, as on the map above. An eighth stands below the end of the
 * path, on a strip of meadow that lengthens the valley (see [MEADOW_BELOW]), and a ninth beside it on the same meadow, so all eighteen houses fit.
 */
private val LOWER = listOf(.21f to .30f, .79f to .31f, .20f to .60f, .80f to .59f, .21f to .88f, .79f to .87f, .50f to .985f, .30f to 1.19f, .70f to 1.20f)
/** The first [n] clearings of the lower valley. */
private fun lowerSpots(n: Int) = LOWER.take(n)
/** How far the lower valley reaches for [n] clearings, in heights of the map: just past their residents; the whole picture for the seventh, the meadow below for the eighth and the ninth. */
private fun lowerHeight(n: Int) = when (n) { 1, 2 -> .40f; 3, 4 -> .69f; 5, 6 -> .95f; 7 -> 1f; else -> 1f + MEADOW_BELOW }
/** How far the meadow below the lower valley reaches, for the eighth and ninth houses, in heights of the map. */
private const val MEADOW_BELOW = .27f
/** How many houses stand on the map before the lower valley opens: with its nine clearings, the whole family of 18 fits (#20). */
private const val UPPER = 9

/**
 * The village map. [owned] decorations stand where they belong (out of the houses' way); [fair] hangs flags; [chats]
 * float over the houses one at a time. Tapping a house calls [onHouse]. When the houses and the build plot don't fit
 * the map, the first [UPPER] stay on it and the rest go to the lower valley right below, reached by scrolling.
 */
@Composable
fun VillageMap(houses: List<House>, art: ArtStore, owned: Set<String>, fair: Boolean, chats: List<Chat>, onHouse: (House) -> Unit, modifier: Modifier = Modifier, onBuild: (() -> Unit)? = null, style: Styling = Styling(),
               onHouseLong: ((House) -> Unit)? = null, picked: String? = null, placed: Map<String, Pair<Float, Float>> = emptyMap(),
               onDecor: ((String) -> Unit)? = null, onDecorLong: ((String) -> Unit)? = null, onSpot: ((Float, Float) -> Unit)? = null, onBlocked: (() -> Unit)? = null) {
    val taps = Taps(onDecor, onDecorLong, onSpot, onBlocked)
    var n by remember(chats) { mutableIntStateOf(0) }
    LaunchedEffect(chats) { if (!BuildConfig.SHOTS) while (true) { delay(5200); n++ } }
    val chat = if (chats.isEmpty()) null else chats[n % chats.size]
    val count = houses.size + if (onBuild != null) 1 else 0
    if (count <= LAYOUTS.size) {
        val decor = remember(owned, count, placed) { decorLayout(owned, spots(count), houseScale(count), null, placed).first }
        Valley(houses, if (onBuild != null) houses.size else -1, spots(count), houseScale(count), 1f, false, art, decor, fair, chat, onHouse, onBuild, style, modifier, onHouseLong, picked, taps, 0f)
        return
    }
    val rest = houses.drop(UPPER).take(LOWER.size)
    val free = if (onBuild != null && rest.size < LOWER.size) rest.size else -1
    val m = rest.size + if (free >= 0) 1 else 0
    val (up, low) = remember(owned, m, placed) { decorLayout(owned, LAYOUTS[UPPER - 1], 1f, m, placed) }
    Column(modifier) {
        Valley(houses.take(UPPER), -1, LAYOUTS[UPPER - 1], 1f, 1f, false, art, up, fair, chat, onHouse, null, style, onHouseLong = onHouseLong, picked = picked, taps = taps, yBase = 0f)
        Valley(rest, free, lowerSpots(m), 1f, lowerHeight(m), true, art, low, false, chat, onHouse, onBuild, style, onHouseLong = onHouseLong, picked = picked, taps = taps, yBase = 1f)
    }
}

/**
 * What else a tap on the map can do while the village is being arranged: pick a decoration up ([onDecor]; held, [onDecorLong]),
 * or put the one picked up where the finger is ([onSpot]: x and the foot line, in widths and heights of the map, the lower valley from 1 on).
 */
class Taps(val onDecor: ((String) -> Unit)?, val onDecorLong: ((String) -> Unit)?, val onSpot: ((Float, Float) -> Unit)?, val onBlocked: (() -> Unit)? = null)

/** How [VillageMap]'s picked names a decoration, so it can't be taken for a house. */
const val DECOR_PICK = "d:"

/**
 * One stretch of the valley, [height] heights of the map tall; [mirrored] for the lower valley. All the positions
 * are in widths and heights of the whole map, so a house looks the same on either stretch.
 */
@Composable
private fun Valley(placed: List<House>, free: Int, spots: List<Pair<Float, Float>>, sc: Float, height: Float, mirrored: Boolean, art: ArtStore,
                   decor: Map<String, Pair<Float, Float>>, fair: Boolean, chat: Chat?, onHouse: (House) -> Unit, onBuild: (() -> Unit)?, style: Styling, modifier: Modifier = Modifier,
                   onHouseLong: ((House) -> Unit)? = null, picked: String? = null, taps: Taps = Taps(null, null, null), yBase: Float = 0f) {
    val ctx = LocalContext.current
    val ghost = remember { ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(.25f) }) }
    val pickedDecor = picked?.takeIf { it.startsWith(DECOR_PICK) }?.removePrefix(DECOR_PICK)
    // The time of day follows the phone's clock, checked every half minute.
    val clock by produceState(hourFrac()) { if (!BuildConfig.SHOTS) while (true) { delay(30_000); value = hourFrac() } }
    val hour = clock.toInt()
    val night = hour >= 21 || hour < 5
    val sleep = hour >= 23 || hour < 6
    val dimFilter = remember(clock) { tint(clock)?.let { ColorFilter.lighting(it, Color.Black) } }
    val houseW = HOUSE_W * sc
    val time by rememberTime()
    val fire = decor["campfire"]
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val plaqueStyle = T.tiny.copy(color = Color(0xFF3A2E22))
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(MAP_RATIO / height)) {
        Canvas(Modifier.fillMaxSize().clipToBounds().pointerInput(placed, spots, onHouse, onHouseLong, onBuild, decor, taps, pickedDecor) {
            fun houseAt(o: Offset): House? {
                val fx = o.x / size.width; val fy = o.y / (size.width / MAP_RATIO)
                return placed.indices.firstOrNull { i -> val (x, y) = spots[i]; abs(fx - x) < houseW / 2 && fy in (y - .16f * sc)..(y + .03f) }?.let { placed[it] }
            }
            // how tall decoration [id] stands, in heights of the map
            fun tallness(id: String) = decorW(id).let { w -> Art.get(ctx, "decor_$id")?.let { w * MAP_RATIO * it.height / it.width } ?: tall(w) }
            // the decoration under the finger, the one in front first
            fun decorAt(o: Offset): String? {
                val fx = o.x / size.width; val fy = o.y / (size.width / MAP_RATIO)
                return decor.entries.sortedByDescending { it.value.second }.firstOrNull { (id, at) ->
                    abs(fx - at.first) < decorW(id) / 2 && fy in (at.second - tallness(id))..(at.second + .01f)
                }?.key
            }
            detectTapGestures(onLongPress = { o -> houseAt(o)?.let { onHouseLong?.invoke(it); return@detectTapGestures }; decorAt(o)?.let { taps.onDecorLong?.invoke(it) } }) { o ->
                val fx = o.x / size.width; val fy = o.y / (size.width / MAP_RATIO)
                if (free >= 0) { val (x, y) = spots[free]; if (abs(fx - x) < houseW / 2 && fy in (y - .12f * sc)..(y + .03f)) { onBuild?.invoke(); return@detectTapGestures } }
                houseAt(o)?.let { onHouse(it); return@detectTapGestures }
                val onDecor = taps.onDecor ?: return@detectTapGestures
                decorAt(o)?.takeIf { it != pickedDecor }?.let { onDecor(it); return@detectTapGestures }
                // the decoration picked up goes where the finger is: its middle there, its feet a little lower, inside the map and off the houses
                val id = pickedDecor ?: return@detectTapGestures
                val w = decorW(id); val th = tallness(id)
                val x = fx.coerceIn(w / 2 + .01f, 1f - w / 2 - .01f)
                val foot = (fy + th / 2).coerceIn(th + .01f, height - .005f)
                if (notOnHouse(spots, sc, x, foot, w)) taps.onSpot?.invoke(x, yBase + foot) else taps.onBlocked?.invoke()
            }
        }) {
            val w0 = size.width; val h0 = w0 / MAP_RATIO
            // The valley picture, and the path over it, fill the whole map's height. The lower valley has its own picture: the
            // valley upside down with the trees on the edges standing upright (tools/lower.py); the path over it is turned over.
            Art.get(ctx, Style.valley(style.bg) + if (mirrored) "_low" else "")?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(w0.roundToInt(), h0.roundToInt()), colorFilter = dimFilter, filterQuality = FilterQuality.Low) }
            withTransform({ if (mirrored) scale(1f, -1f, Offset(w0 / 2, h0 / 2)) }) {
                Style.paths.firstOrNull { it.id == style.path && it.art.isNotEmpty() }?.let { p ->
                    Art.get(ctx, p.art)?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(w0.roundToInt(), h0.roundToInt()), colorFilter = dimFilter, filterQuality = FilterQuality.Low) }
                }
            }
            // Below the lower valley, for the eighth house: its bottom edge once more, upside down, so the meadow runs on without a seam.
            if (mirrored && height > 1f) Art.get(ctx, Style.valley(style.bg) + "_low")?.let { b ->
                val e = height - 1f
                val src = (b.height * (1f - e)).roundToInt()
                withTransform({ scale(1f, -1f, Offset(w0 / 2, h0)) }) {
                    drawImage(b, IntOffset(0, src), IntSize(b.width, b.height - src), IntOffset(0, (h0 * (1f - e)).roundToInt()), IntSize(w0.roundToInt(), (h0 * e).roundToInt() + 1),
                        colorFilter = dimFilter, filterQuality = FilterQuality.Low)
                }
            }
            val t = time

            // Everything that stands, drawn from the back (top) to the front (bottom).
            class Thing(val foot: Float, val draw: DrawScope.() -> Unit)
            val things = mutableListOf<Thing>()
            val roofs = HashMap<Int, Float>()
            placed.forEachIndexed { i, h ->
                val (x, y) = spots[i]
                val lit = h.lit()
                // a house whose app isn't here (#12) stands pale, waiting for it
                val name = houseArt(h.home.look, style.skins[h.home.id] ?: 0, if (night && lit) 1 else 0)
                val b = Art.get(ctx, name) ?: Art.get(ctx, houseArt(h.home.look, 0, 0)) ?: return@forEachIndexed
                // tall, narrow buildings (a tower, a spire) stand as high as the others, not wider
                val w = (houseW * minOf(1f, 1.05f * b.width / b.height) * w0)
                    // a tall house near the top edge (a weathervane, a spire) shrinks to stay inside the map
                    .coerceAtMost((y - .015f) * h0 * b.width / b.height)
                    // and a wide roof stays clear of the residents of the house above; a slim spire may pass them
                    .let { if (b.width < b.height * .6f) it else it.coerceAtMost(roomAbove(spots, i) * h0 * b.width / b.height) }
                // the house picked up to move hops gently over a golden ring
                val up = if (h.home.id == picked) abs(sin(t * 4f)) * h0 * .012f else 0f
                roofs[i] = y * h0 - w * b.height / b.width - up
                things += Thing(y) {
                    if (h.home.id == picked) {
                        val rw = w * .9f; val rh = h0 * .035f
                        drawOval(Color(0x55FFD54A), Offset(x * w0 - rw / 2, y * h0 - rh / 2), Size(rw, rh))
                        drawOval(Color(0xFFFFD54A), Offset(x * w0 - rw / 2, y * h0 - rh / 2), Size(rw, rh), style = androidx.compose.ui.graphics.drawscope.Stroke(h0 * .004f))
                    }
                    if (!h.live) img(b, x * w0, y * h0 - up, w, ghost, alpha = .5f)
                    else img(b, x * w0, y * h0 - up, w, if (night && lit) null else dimFilter)
                    if (night && lit) drawCircle(Brush.radialGradient(listOf(Color(0x44FFC870), Color.Transparent), Offset(x * w0, (y - .05f) * h0), w * .6f), w * .6f, Offset(x * w0, (y - .05f) * h0))
                }
            }
            for ((id, at) in decor) {
                val (x, y) = at
                val b = Art.get(ctx, "decor_$id") ?: continue
                val w = (DECOR_W[id] ?: .1f) * w0
                val up = if (id == pickedDecor) abs(sin(t * 4f)) * h0 * .01f else 0f
                things += Thing(y) {
                    if (id == pickedDecor) {
                        val rw = w * 1.1f; val rh = h0 * .025f
                        drawOval(Color(0x55FFD54A), Offset(x * w0 - rw / 2, y * h0 - rh / 2), Size(rw, rh))
                        drawOval(Color(0xFFFFD54A), Offset(x * w0 - rw / 2, y * h0 - rh / 2), Size(rw, rh), style = androidx.compose.ui.graphics.drawscope.Stroke(h0 * .004f))
                    }
                    img(b, x * w0, y * h0 - up, w, dimFilter)
                    if (night && id == "xmastree") {
                        val r = w * .9f * (.85f + .15f * sin(t * 3f))
                        drawCircle(Brush.radialGradient(listOf(Color(0x66FFD27A), Color.Transparent), Offset(x * w0, (y - .06f) * h0), r), r, Offset(x * w0, (y - .06f) * h0))
                    }
                    if (night && (id == "lamp" || id == "campfire")) {
                        val r = w * 1.3f * (.85f + .15f * sin(t * 9f + x * 10))
                        drawCircle(Brush.radialGradient(listOf(Color(0x77FFC060), Color.Transparent), Offset(x * w0, (y - .03f) * h0), r), r, Offset(x * w0, (y - .03f) * h0))
                    }
                }
            }
            // The residents: each team walks on the grass in front of its house; after dark by the campfire, if there is one.
            // They come out once the house has worked today (#17); till then they stay in, so an empty doorstep says «not yet».
            val day = today()
            var seat = 0   // the next free place around the fire
            placed.forEachIndexed { i, h ->
                if (!h.live || h.pkg == null) return@forEachIndexed
                if (!BuildConfig.SHOTS && h.snap!!.days.none { it.d == day && (it.n > 0 || it.min > 0) }) return@forEachIndexed
                val (x, y) = spots[i]
                h.snap!!.walkers.take(3).forEachIndexed { k, p ->
                    val seed = (p.id * 31 + i * 7 + k).toInt()
                    val ph = (seed % 11) / 11f * 6.28f
                    val sp = .25f + (seed % 5) * .05f
                    val atFire = fire != null && night && !sleep
                    val edge = y > .94f   // the house at the bottom edge: its residents stand beside it, not below
                    // around the fire in arcs behind it and at its sides (#25): one row at a fixed step used to line
                    // thirty residents up shoulder to shoulder; a full arc starts a wider one further out
                    val (ringX, ringY) = if (atFire) fireSeat(seat++) else 0f to 0f
                    val baseX = if (atFire) (fire!!.first + ringX).coerceIn(.04f, .96f) else if (edge) x + (if (k % 2 == 0) -1 else 1) * (.2f + (k / 2) * .07f) else x + (k - 1) * .075f
                    val footY = if (atFire) (fire!!.second + ringY).coerceIn(.06f, height - .01f) else if (edge) y - .01f else y + .035f + (k % 2) * .018f
                    val amp = if (sleep || atFire) 0f else .04f + (seed % 3) * .012f
                    val px = baseX + amp * sin(t * sp + ph)
                    val goingLeft = amp > 0 && cos(t * sp + ph) < 0
                    // An app that names the frame has its own pictures past the third (Roamling's grown forms), so no sleeping one.
                    val frame = when { p.frame >= 0 -> p.frame; sleep && p.stage >= 3 -> 5; p.stage <= 1 -> 0; p.stage == 2 -> 1; else -> 2 }
                    val b = art.get(h.pkg, "pet_${p.species}_$frame") ?: return@forEachIndexed
                    // every kind the same height for its stage, measured by what is painted, not by the frame (#21)
                    val src = paintedPart(b)
                    var ph2 = when { p.stage <= 1 -> .034f; p.stage == 2 -> .042f; else -> .05f } * h0
                    var pw = ph2 * src.width() / src.height()
                    // a long, low one (a snake, a dragon lying down) doesn't stretch across the meadow
                    if (pw > ph2 * 1.6f) { pw = ph2 * 1.6f; ph2 = pw * src.height() / src.width() }
                    val bob = if (amp > 0) abs(sin(t * 5f + ph)) * h0 * .003f else 0f
                    things += Thing(footY) {
                        drawOval(Color(0x33000000), Offset(px * w0 - pw * .3f, footY * h0 - h0 * .004f), Size(pw * .6f, h0 * .008f))
                        part(b, src, px * w0, footY * h0 - bob, pw, ph2, if (atFire) null else dimFilter, goingLeft)
                    }
                }
            }
            if (free >= 0) Art.get(ctx, "plot_0")?.let { b ->
                val (x, y) = spots[free]
                val w = houseW * .75f * w0
                things += Thing(y) { img(b, x * w0, y * h0, w, dimFilter) }
                roofs[-1] = y * h0 - w * b.height / b.width
            }
            things.sortedBy { it.foot }.forEach { it.draw(this) }
            clipRect { weather(style.weather, t, night) }
            if (free >= 0) roofs[-1]?.let { roof ->
                val (x, _) = spots[free]
                val label = measurer.measure(if (app.lingvale.domain.Lang.ru) "+ Построить" else "+ Build", plaqueStyle.copy(color = Color(0xFFFFF1D6)), maxLines = 1)
                val pw = label.size.width + 14.dp.toPx(); val phh = label.size.height + 4.dp.toPx()
                val top = roof + phh * .2f; val left = (x * w0 - pw / 2).coerceIn(2f, w0 - pw - 2f)
                drawRoundRect(Color(0xFF6B4423), Offset(left, top), Size(pw, phh), androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()))
                drawText(label, topLeft = Offset(left + 7.dp.toPx(), top + 2.dp.toPx()))
            }
            // Name plaques on the roofs, above everything: residents walk below the houses, so nobody hides behind a name.
            placed.forEachIndexed { i, h ->
                val (x, y) = spots[i]
                val roof = roofs[i] ?: return@forEachIndexed
                val label = measurer.measure(h.home.house, plaqueStyle, maxLines = 1)
                val pw = label.size.width + 12.dp.toPx(); val phh = label.size.height + 2.dp.toPx()
                val top = maxOf(roof, (y - .15f * sc) * h0) + phh * .35f
                val left = (x * w0 - pw / 2).coerceIn(2f, w0 - pw - 2f)
                drawRoundRect(Color(0xE6FFF6E2), Offset(left, top), Size(pw, phh), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), alpha = if (h.live) 1f else .7f)
                drawText(label, topLeft = Offset(left + 6.dp.toPx(), top + 1.dp.toPx()), alpha = if (h.live) 1f else .7f)
            }

            // A fair: strings of flags across the valley.
            if (fair) Art.get(ctx, "icon_flags")?.let { f ->
                for (row in listOf(.07f)) for (k in 0 until 5) {
                    val sway = sin(t * 1.3f + k + row * 9) * h0 * .002f
                    img(f, w0 * (.1f + k * .2f), h0 * row + sway, w0 * .2f, dimFilter)
                }
            }
            // Fireflies after dark.
            if (night) for (k in 0 until 22) {
                val fx = (k * 0.137f + .05f * sin(t * .4f + k) + 1f) % 1f
                val fy = .12f + ((k * 0.311f) % .82f) + .01f * cos(t * .7f + k * 2)
                val a = (.5f + .5f * sin(t * 2.2f + k * 1.7f)).coerceIn(0f, 1f)
                drawCircle(Color(1f, .9f, .5f, a * .35f), w0 * .012f, Offset(fx * w0, fy * h0))
                drawCircle(Color(1f, .95f, .6f, a), w0 * .004f, Offset(fx * w0, fy * h0))
            }
        }
        // A resident speaks: one line at a time over its house, on whichever stretch of the valley it lives.
        if (chat != null) {
            val c = chat
            val i = placed.indexOfFirst { it.home.id == c.house }
            if (i >= 0) {
                val (x, y) = spots[i]
                AnimatedContent(c, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "chat",
                    modifier = Modifier.offset(x = maxWidth * (x - .26f).coerceIn(.02f, .46f), y = (maxWidth / MAP_RATIO * (y - .22f * sc)).coerceAtLeast(6.dp))) { cc ->
                    Text(cc.text, style = T.smallB.copy(color = Color(0xFF2B2A25)), textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = maxWidth * .52f).clip(RoundedCornerShape(12.dp)).background(Color(0xF2FFFBEF)).padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
    }
}

/**
 * The [n]th seat around the campfire, as an offset from it (x in widths, y in heights of the map): arcs from the
 * fire's left round behind it to its right, nobody in front, so the fire stays in sight. The first arc holds seven,
 * every next one four more, a step further out and a little further back.
 */
internal fun fireSeat(n: Int): Pair<Float, Float> {
    var ring = 0; var left = n
    while (left >= 7 + 4 * ring) { left -= 7 + 4 * ring; ring++ }
    val size = 7 + 4 * ring
    // from 200° (left, a touch in front) over the top to -20° (right): y grows downwards, so behind is minus
    val a = Math.toRadians(200.0 - 220.0 * (left + .5) / size)
    val rx = .11f + ring * .07f; val ry = .035f + ring * .025f
    return (rx * kotlin.math.cos(a)).toFloat() to (-ry * kotlin.math.sin(a)).toFloat() - .01f
}

/** What falls from the sky (or flutters over the meadow), bought in the shop. */
private fun DrawScope.weather(kind: String, t: Float, night: Boolean) {
    val w0 = size.width; val h0 = size.height
    fun fall(k: Int, speed: Float) = ((k * .0713f + t * speed) % 1.08f) - .04f
    when (kind) {
        "snow" -> for (k in 0 until 70) {
            val x = (k * .137f + .015f * sin(t * .6f + k)) % 1f
            drawCircle(Color(1f, 1f, 1f, .88f), w0 * (.0035f + .0018f * (k % 3)), Offset(x * w0, fall(k, .025f + .008f * (k % 3)) * h0))
        }
        "leaves", "petals" -> {
            val colors = if (kind == "leaves") listOf(Color(0xFFD9822B), Color(0xFFB8452C), Color(0xFFE3B341), Color(0xFF9C5B2E))
                else listOf(Color(0xFFF7C6D9), Color(0xFFF2A7C3), Color(0xFFFFE1EC))
            val n = if (kind == "leaves") 22 else 34
            for (k in 0 until n) {
                val x = (k * .173f + .05f * sin(t * .5f + k * 1.3f) + t * .006f) % 1f
                val y = fall(k, if (kind == "leaves") .03f else .02f)
                val sz = w0 * (if (kind == "leaves") .016f else .011f)
                withTransform({ rotate((t * 60f + k * 47f) % 360f, Offset(x * w0, y * h0)); scale(1f, .45f + .4f * abs(sin(t * 2f + k)), Offset(x * w0, y * h0)) }) {
                    drawOval(colors[k % colors.size], Offset(x * w0 - sz / 2, y * h0 - sz / 4), Size(sz, sz / 2))
                }
            }
        }
        "butterflies" -> if (!night) for (k in 0 until 7) {
            val cx = (.5f + .42f * sin(t * (.07f + k * .011f) + k * 2.1f)) * w0
            val cy = (.15f + (k * .13f) % .8f + .03f * sin(t * .5f + k)) * h0
            val flap = .25f + .75f * abs(sin(t * 11f + k))
            val wing = w0 * .012f
            val c = listOf(Color(0xFFF4D03F), Color(0xFFFFFFFF), Color(0xFF8EC9F0), Color(0xFFF5A3C7))[k % 4]
            drawOval(c, Offset(cx - wing * flap, cy - wing / 2), Size(wing * flap, wing))
            drawOval(c, Offset(cx, cy - wing / 2), Size(wing * flap, wing))
            drawOval(Color(0xFF3B2A1E), Offset(cx - wing * .12f, cy - wing * .45f), Size(wing * .24f, wing * .9f))
        }
    }
}
