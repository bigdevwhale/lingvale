package app.lingvale

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.lingvale.data.DayInfo
import app.lingvale.data.EventInfo
import app.lingvale.data.Family
import app.lingvale.data.House
import app.lingvale.data.PetInfo
import app.lingvale.data.Snap
import app.lingvale.data.SpeciesInfo
import app.lingvale.data.Status
import app.lingvale.domain.Game
import app.lingvale.domain.Lang
import app.lingvale.domain.today
import app.lingvale.ui.Root
import app.lingvale.ui.Start
import app.lingvale.ui.theme.Ink
import app.lingvale.ui.theme.ValeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * The screens for Google Play, in Russian and English, drawn without a phone to app/build/art/store/<lang> (run with
 * `-Prender`), 1080x2400: every house of the family built, the whole shop bought and a lively week, so nothing on them
 * is empty or stale. Pets come from the sibling repos (../puffling …); the four apps that paint their pets in code lend
 * their promo pictures (promo/pets). tools/play.py turns them into the store graphics.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RenderStore {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val repos = File("../..").canonicalFile
    private val promo = File("../promo/pets").canonicalFile

    /** The map's first eight in a pleasing order, then the lower valley. */
    private val order = listOf("questling", "songling", "familiar", "inkling", "reelkin", "puffling", "pumpling", "pennyling", "wildling", "keyling", "roamling", "knackling", "deskling")
    private val painted = setOf("songling", "keyling", "familiar", "reelkin")
    private val scenes = mapOf("puffling" to "room_bg", "pumpling" to "gym_bg", "pennyling" to "burrow_bg", "inkling" to "tower_bg", "questling" to "tavern_bg",
        "wildling" to "house_bg", "roamling" to "den_bg", "knackling" to "room_bg", "deskling" to "room_bg")
    private val deeds = mapOf(
        "puffling" to ("Квадратное дыхание" to "Box breathing"), "pumpling" to ("Ноги и спина" to "Legs and back"),
        "pennyling" to ("Продукты · 1 240 ₽" to "Groceries · $14.20"), "reelkin" to ("Кино вечером" to "Movie night"),
        "inkling" to ("Испанский, 20 слов" to "Spanish, 20 words"), "questling" to ("Партия в стратегию" to "A strategy game"),
        "songling" to ("Альбом целиком" to "A whole album"), "keyling" to ("Глава третья" to "Chapter three"),
        "familiar" to ("40 страниц" to "40 pages"), "wildling" to ("Стакан воды с утра" to "Morning glass of water"),
        "roamling" to ("Прогулка 5 км" to "A 5 km walk"), "knackling" to ("Вязание" to "Knitting"), "deskling" to ("Квартальный отчёт" to "Quarterly report"),
    )
    private val namesRu = listOf("Пуговка", "Ириска", "Шмель", "Тесёмка", "Финик", "Кнопа", "Бублик", "Мята", "Сухарик", "Клёпа", "Жужа", "Пряник", "Фасолька", "Уголёк", "Брусника", "Ватрушка")
    private val namesEn = listOf("Button", "Toffee", "Bumble", "Ribbon", "Date", "Pip", "Bagel", "Mint", "Crumb", "Rivet", "Buzz", "Ginger", "Bean", "Ember", "Berry", "Muffin")

    private fun settle() = repeat(8) { rule.mainClock.advanceTimeBy(400); Thread.sleep(200); org.robolectric.shadows.ShadowLooper.idleMainLooper() }

    private fun res(app: String) = File(repos, "$app/app/src/main/res/drawable-nodpi")

    /** The kinds of pets of [app]: from its pictures, or for the painted ones the promo pictures named after it. */
    private fun kinds(app: String) =
        if (app in painted) promo.list().orEmpty().filter { it.startsWith(app) && it.endsWith(".png") }.map { it.removeSuffix(".png") }.sorted()
        else res(app).list().orEmpty().filter { it.startsWith("pet_") && it.endsWith("_0.webp") }.map { it.removePrefix("pet_").removeSuffix("_0.webp") }.sorted()

    /** The species' own names, read from the app's sources (`sp("bear", "Мишка", "Bear", …)`), so the album speaks the language. */
    private fun titles(app: String): Map<String, Pair<String, String>> {
        val re = Regex("""\("([a-z_]+)", *"([А-ЯЁа-яё][^"]*)", *"([A-Z][^"]*)"""")
        return File(repos, "$app/app/src/main/java").walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> re.findAll(f.readText()).map { it.groupValues[1] to (it.groupValues[2] to it.groupValues[3]) } }
            .distinctBy { it.first }.toMap()
    }

    private fun snap(app: String, r: Random, ru: Boolean): Snap {
        val kinds = kinds(app)
        val own = titles(app)
        val plain = { k: String -> k.substringAfter('_').replace('_', ' ').replaceFirstChar { it.uppercase() } }
        val species = kinds.map { SpeciesInfo(it, own[it]?.first ?: plain(it), own[it]?.second ?: plain(it), 0xFF000000 or r.nextLong(0x404040, 0xC0C0C0), "×1,5 за любимое дело", "×1.5 for its favourite thing", false) }
        val names = if (ru) namesRu else namesEn
        val owned = kinds.shuffled(r).take(maxOf(1, (kinds.size + 1) / 2))
        val pets = owned.mapIndexed { i, k ->
            PetInfo(i + 1L, k, names[(i + app.length) % names.size], if (i < 3) 3 - (i % 2) else 1 + i % 4, r.nextDouble(), if (i < 3) i else -1, i == 4, today() - 90, today() - 80)
        }
        // a lively stretch: most houses busy today (a fair), and on most days of the last months
        val busyToday = app != "keyling" && app != "roamling"
        val dayKs = (0 until 180).filter { k -> if (k == 0) busyToday else r.nextFloat() < .6f }
        val (ru0, en0) = deeds[app]!!
        val zone = ZoneId.systemDefault()
        val events = dayKs.filter { it < 8 }.flatMap { k ->
            val d = LocalDate.now().minusDays(k.toLong())
            (0..r.nextInt(2)).map { EventInfo(d.atTime(7 + r.nextInt(13), r.nextInt(60)).atZone(zone).toInstant().toEpochMilli(), if (app == "pennyling") 0 else 15 + r.nextInt(40), ru0, en0) }
        }
        val days = dayKs.map { k ->
            val ev = events.filter { java.time.Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate().toEpochDay() == today() - k }
            if (k < 8) DayInfo(today() - k, ev.size, ev.sumOf { it.min }) else DayInfo(today() - k, 1 + r.nextInt(3), if (app == "pennyling") 0 else 15 + r.nextInt(45))
        }
        return Snap(app, "1.0", ru, scenes[app].orEmpty(), pets, species, days, events)
    }

    @Test @Config(qualifiers = "ru-w393dp-h873dp-xxhdpi") fun ru() = render(true)
    @Test @Config(qualifiers = "en-w393dp-h873dp-xxhdpi") fun en() = render(false)

    private fun render(ru: Boolean) {
        Lang.ru = ru
        val out = File(System.getProperty("render.out") ?: "build/art", "store/${if (ru) "ru" else "en"}").apply { mkdirs() }
        val c = ApplicationProvider.getApplicationContext<LingvaleApp>().container
        c.prefs.welcomed = true
        c.prefs.askedToBuild = true
        order.forEach { c.prefs.build(it) }
        c.prefs.update { it.copy(owned = Game.decor.map { d -> d.id }.toSet(), bonus = 1500) }
        c.art.source = { pkg, name ->
            val app = pkg.removePrefix("app.").substringBefore('.')
            if (app in painted && name.startsWith("pet_")) File(promo, name.removePrefix("pet_").substringBeforeLast('_') + ".png").takeIf { it.exists() }?.readBytes()
            else File(res(app), "$name.webp").takeIf { it.exists() }?.readBytes()
        }
        val r = Random(7)
        c.village.set(Family.all.map { h -> if (h.id in order) House(h, Status.LIVE, "app.${h.id}", snap(h.id, r, ru)) else House(h, Status.MISSING, null, null) })
        val all = c.village.houses.value
        val live = order.mapNotNull { id -> all.firstOrNull { it.home.id == id } }
        val tavern = live.first { it.home.id == "questling" }
        fun sheet(content: @Composable () -> Unit): @Composable () -> Unit = { Column(Modifier.padding(horizontal = 18.dp).verticalScroll(rememberScrollState())) { content() } }
        val shots: List<Pair<String, @Composable () -> Unit>> = listOf(
            "village" to { Start.tab = 0; Root() },
            "house" to { app.lingvale.ui.village.HouseBody(tavern, startTab = 0) },
            "residents" to { app.lingvale.ui.village.HouseBody(tavern, startTab = 1) },
            "history" to { app.lingvale.ui.village.HouseBody(tavern, startTab = 2) },
            "shop" to { app.lingvale.ui.village.ShopBody(live, startTab = 0) },
            "shop-valley" to { app.lingvale.ui.village.ShopBody(live, startTab = 1) },
            "shop-houses" to { app.lingvale.ui.village.ShopBody(live, startTab = 2) },
            "album" to { Start.tab = 1; Root() },
            "day" to { Start.tab = 2; Start.daysTab = 0; Root() },
            "week" to { Start.tab = 2; Start.daysTab = 1; Root() },
            "links" to { Start.tab = 2; Start.daysTab = 2; Root() },
            "gazette" to { Start.tab = 2; Start.daysTab = 3; Root() },
            "quilt" to { Start.tab = 2; Start.daysTab = 4; Root() },
            "tasks" to sheet {
                app.lingvale.ui.village.Quests(live, openAll = true)
                app.lingvale.ui.village.AchievementList(app.lingvale.domain.Achievements.all(live, 2400, Game.decor.size, 6))
            },
            "achievements" to sheet { app.lingvale.ui.village.AchievementList(app.lingvale.domain.Achievements.all(live, 2400, Game.decor.size, 6)) },
            "arrange" to { app.lingvale.ui.village.VillageScreen(live, {}, {}, {}, arrange = true, startPicked = "inkling") },
            "winter" to {
                c.prefs.setStyle { it.copy(bg = "winter", path = "stone", weather = "snow", skins = mapOf("puffling" to 1, "pumpling" to 2, "pennyling" to 1, "inkling" to 1, "questling" to 2, "familiar" to 1)) }
                Start.tab = 0; Root()
            },
            "autumn" to {
                c.prefs.setStyle { it.copy(bg = "autumn", path = "brick", weather = "leaves", skins = mapOf("puffling" to 2, "reelkin" to 1, "songling" to 2, "pennyling" to 2)) }
                Start.tab = 0; Root()
            },
        )
        var idx by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent { key(idx) { ValeTheme(false) { Box(Modifier.background(Ink.paper)) { shots[idx].second() } } } }
        shots.forEachIndexed { i, (name, _) ->
            if (i > 0) rule.runOnUiThread { idx = i }
            settle()
            val v = rule.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnUiThread { v.draw(android.graphics.Canvas(b)) }
            File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
