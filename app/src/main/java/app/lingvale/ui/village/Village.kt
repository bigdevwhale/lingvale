package app.lingvale.ui.village

import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import app.lingvale.ui.art.art

import app.lingvale.ui.components.sheetMax
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lingvale.ui.art.MAP_RATIO
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import app.lingvale.ui.components.PaperSection
import app.lingvale.ui.components.paper
import app.lingvale.ui.components.ruled
import app.lingvale.ui.theme.Ink
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lingvale.container
import app.lingvale.data.House
import app.lingvale.data.Status
import app.lingvale.domain.Game
import app.lingvale.domain.MINUTES
import app.lingvale.domain.count
import app.lingvale.domain.fmt
import app.lingvale.domain.mondayOf
import app.lingvale.domain.today
import app.lingvale.domain.tr
import app.lingvale.ui.art.Art
import app.lingvale.ui.art.Sprite
import app.lingvale.ui.art.VillageMap
import app.lingvale.ui.art.DECOR_PICK
import app.lingvale.ui.components.Card
import app.lingvale.ui.components.Dot
import app.lingvale.ui.components.Gap
import app.lingvale.ui.components.Meter
import app.lingvale.ui.components.Sec
import app.lingvale.ui.theme.C
import app.lingvale.ui.theme.T

/** What a house did from [from] on: things done and minutes. */
fun House.since(from: Long): Pair<Int, Int> {
    val d = snap?.days?.filter { it.d >= from } ?: return 0 to 0
    return d.sumOf { it.n } to d.sumOf { it.min }
}

/** A picture from the village's own art, as an icon. */
@Composable
fun ArtIcon(name: String, size: Dp, modifier: Modifier = Modifier) {
    val b = Art.get(LocalContext.current, name) ?: return
    if (name == "g_moon") Box(modifier.size(size).clip(CircleShape).background(Color(0xFF3B4A78)), contentAlignment = Alignment.Center) {
        Image(remember(b) { BitmapPainter(b, filterQuality = FilterQuality.Low) }, null, Modifier.size(size * .78f))
    } else Image(remember(b) { BitmapPainter(b, filterQuality = FilterQuality.Low) }, null, modifier.size(size))
}

@Composable
fun VillageScreen(houses: List<House>, onHouse: (House) -> Unit, onSettings: () -> Unit, onShop: () -> Unit, onBuild: (() -> Unit)? = null,
                  arrange: Boolean = false, onArrangeStarted: () -> Unit = {}, startPicked: String? = null) {
    val c = LocalContext.current.container
    val pr by c.prefs.progress.collectAsState()
    val live = houses.filter { it.live }
    // Moving the houses around (#10) and the decorations (#14): a try-out order of the houses and places of the decorations,
    // kept only when «Done» is tapped; one house picked up to swap, or one decoration to put somewhere else.
    var draft by remember { mutableStateOf<List<String>?>(null) }
    var spots by remember { mutableStateOf<Map<String, Pair<Float, Float>>>(emptyMap()) }
    var picked by remember { mutableStateOf<String?>(null) }
    var blocked by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(picked) { blocked = false }
    val placed by c.prefs.placed.collectAsState()
    fun startArranging(pick: String?) { draft = houses.map { it.home.id }; spots = placed; picked = pick }
    fun stopArranging() { draft = null; picked = null }
    androidx.compose.runtime.LaunchedEffect(arrange) { if (arrange) { startArranging(startPicked); onArrangeStarted() } }
    androidx.activity.compose.BackHandler(draft != null) { stopArranging() }
    val shown = draft?.let { d -> d.mapNotNull { id -> houses.firstOrNull { it.home.id == id } } + houses.filter { it.home.id !in d } } ?: houses
    fun tapWhileArranging(h: House) {
        val d = draft ?: return
        val p = picked
        when {
            p == null || p.startsWith(DECOR_PICK) -> picked = h.home.id
            p == h.home.id -> picked = null
            else -> {
                val a = d.indexOf(p); val b = d.indexOf(h.home.id)
                if (a >= 0 && b >= 0) draft = d.toMutableList().apply { this[a] = h.home.id; this[b] = p }
                picked = null
            }
        }
    }
    val total = Game.gathered(live, pr.start) + pr.bonus
    val balance = total - pr.spent
    val level = Game.level(total); val next = Game.next(total)
    val talk by c.prefs.talk.collectAsState()
    val chats = remember(houses, talk) { if (talk) Game.chat(live) else emptyList() }
    val fair = Game.fair(live)
    var sheet by remember { mutableStateOf<String?>(null) }
    val style by c.prefs.style.collectAsState()
    val achs = remember(houses, total, pr.owned, pr.claimed.size) { app.lingvale.domain.Achievements.all(live, total, Game.decor.count { it.id in pr.owned }, pr.claimed.count { !it.startsWith("ach:") }) }
    // Reached once, kept for good: some achievements stand on last week's events only.
    val reached = achs.filter { it.done && it.id !in pr.got }.map { it.id }
    androidx.compose.runtime.LaunchedEffect(reached) { if (reached.isNotEmpty()) c.prefs.update { it.copy(got = it.got + reached) } }
    val toClaim = achs.count { (it.done || it.id in pr.got) && "ach:${it.id}" !in pr.claimed }
    // One screen: the map takes what's left between the header and the three buttons; details open in sheets.
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF6FA8C8), Color(0xFF8FC0D8), Color(0xFF8DBE6C))))) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val vName by c.prefs.name.collectAsState()
                var naming by remember { mutableStateOf(false) }
                if (naming) app.lingvale.ui.NameDialog { naming = false }
                // tap the name to give the village one of your own (#7)
                Text(tr("${level.name} ${app.lingvale.villageName(vName)}", "${app.lingvale.villageName(vName)} ${level.name.lowercase()}"), modifier = Modifier.clickable { naming = true }, style = T.h2.copy(color = Color.White, shadow = androidx.compose.ui.graphics.Shadow(Color(0x66000000), androidx.compose.ui.geometry.Offset(0f, 2f), 4f)))
                if (next != null) {
                    Box(Modifier.padding(top = 3.dp, bottom = 2.dp).width(150.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x55FFFFFF))) {
                        Box(Modifier.fillMaxWidth(((total - level.from).toFloat() / (next.from - level.from)).coerceIn(0f, 1f)).height(5.dp).background(Color(0xFFFFE08A)))
                    }
                    Text(tr("до уровня «${next.name}» – ${next.from - total}", "${next.from - total} to ${next.name.lowercase()}"), style = T.tiny.copy(color = Color(0xDDFFFFFF)))
                }
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0xCC1E2418)).clickable(onClick = onShop).padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ArtIcon("icon_firefly", 26.dp)
                Text(fmt(balance), style = T.numS.copy(color = Color(0xFFFFE08A)))
            }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(36.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xCC1E2418)).clickable { sheet = "achievements" }, contentAlignment = Alignment.Center) { ArtIcon("g_trophy", 24.dp) }
                if (toClaim > 0) Text("$toClaim", style = T.tiny.copy(color = Color.White), modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color(0xFFC0392B)).padding(horizontal = 5.dp))
            }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xCC1E2418)).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Settings, tr("Настройки", "Settings"), tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val w = minOf(maxWidth, maxHeight * MAP_RATIO)
            // The map fits the screen; a bigger village goes on into the lower valley, scrolled to.
            Column(Modifier.width(w).verticalScroll(rememberScrollState())) {
                if (draft != null) VillageMap(shown, c.art, pr.owned, fair, emptyList(), ::tapWhileArranging, onBuild = onBuild?.let { {} }, style = style, picked = picked,
                    placed = spots, onDecor = { id -> picked = if (picked == DECOR_PICK + id) null else DECOR_PICK + id },
                    onSpot = { x, y -> picked?.takeIf { it.startsWith(DECOR_PICK) }?.let { p -> spots = spots + (p.removePrefix(DECOR_PICK) to (x to y)); picked = null } },
                    onBlocked = { blocked = true })
                else VillageMap(houses, c.art, pr.owned, fair, chats, onHouse, onBuild = onBuild, style = style, placed = placed,
                    // hold a house or a decoration to start moving things around, with that one picked up
                    onHouseLong = if (houses.size >= 2) ({ h -> startArranging(h.home.id) }) else null,
                    onDecorLong = { id -> startArranging(DECOR_PICK + id) })
                // room to scroll the last houses out from under the bar
                if (draft != null) Spacer(Modifier.height(170.dp))
            }
            // Moving the houses: the bar lies over the bottom of the map, so the map keeps its size and place.
            if (draft != null) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().paper().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(when {
                    picked == null -> tr("Нажмите на дом или украшение, которое хотите передвинуть", "Tap the house or decoration you want to move")
                    picked!!.startsWith(DECOR_PICK) && blocked -> tr("Там стоит дом – выберите другое место", "A house stands there: pick another place")
                    picked!!.startsWith(DECOR_PICK) -> tr("Теперь нажмите туда, где ему стоять", "Now tap where it should stand")
                    else -> tr("Теперь на дом, с которым он поменяется местами", "Now tap the house to swap it with")
                }, style = Ink.h3)
                Text(tr("Это примерка: пока не нажали «Готово», можно переставлять сколько угодно.", "Just trying: until you tap «Done», move them as often as you like."), style = Ink.small)
                if (spots.isNotEmpty()) Text(tr("Вернуть украшения на их места", "Put the decorations back in their own places"), style = Ink.small.copy(color = Ink.blue),
                    modifier = Modifier.padding(top = 4.dp).clickable { spots = emptyMap(); if (picked?.startsWith(DECOR_PICK) == true) picked = null })
                Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Отмена", "Cancel"), style = Ink.h3, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Ink.wash(0x14)).clickable { stopArranging() }.padding(vertical = 10.dp))
                    Text(tr("Готово", "Done"), style = Ink.h3.copy(color = Color(0xFFFFF1D6)), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF6B4423)).clickable { draft?.let(c.prefs::arrange); c.prefs.setPlaced(spots); stopArranging() }.padding(vertical = 10.dp))
                }
            }
        }
        if (live.isEmpty()) {
            Text(if (onBuild != null) tr("Долина пока пустая. Нажмите на участок «+ Построить» и выберите первый дом.", "The valley is empty. Tap the «+ Build» plot and pick the first house.")
                else tr("Долина пока пустая: дома можно построить, когда на телефоне появятся приложения семейства новой версии.", "The valley is empty: houses can be built once the family's apps are on the phone."),
                style = Ink.lead, modifier = Modifier.fillMaxWidth().paper().padding(16.dp))
        } else {
            val gain = Game.dayGain(live, today())
            val qs = remember(live) { Game.quests(live) }
            val week = mondayOf(today())
            val ready = qs.count { it.done && "$week:${it.id}" !in pr.claimed }
            Row(Modifier.fillMaxWidth().paper().padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("icon_jar", if (gain > 0) "+$gain" else "0", tr("сегодня", "today")) { sheet = "today" }
                Action("icon_scroll", "${qs.count { "$week:${it.id}" in pr.claimed }}/${qs.size}", if (ready > 0) tr("забрать!", "claim!") else tr("задания", "tasks"), alert = ready > 0) { sheet = "quests" }
                Action("decor_well", fmt(balance), tr("лавка", "shop")) { onShop() }
            }
        }
    }
    when (sheet) {
        "today" -> PaperSheet({ sheet = null }) {
            Today(live, fair)
            if ("postbox" in pr.owned) Letter(live)
            if ("board" in pr.owned) Board(live)
            if ("postbox" !in pr.owned || "board" !in pr.owned) Text(tr("В лавке есть доска объявлений и почтовый ящик: с ними здесь появятся новости деревни и письмо о прошлой неделе.",
                "The shop has a notice board and a post box: with them, village news and a letter about last week appear here."), style = Ink.small, modifier = Modifier.padding(top = 12.dp))
        }
        "quests" -> PaperSheet({ sheet = null }) { Quests(live) }
        "achievements" -> PaperSheet({ sheet = null }) { AchievementList(achs) }
    }
}

/** One of the three buttons under the map: a picture, a figure, a word. */
@Composable
private fun RowScope.Action(icon: String, value: String, label: String, alert: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (alert) Color(0x33A8322A) else Ink.wash(0x14)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        ArtIcon(icon, 34.dp)
        Spacer(Modifier.width(6.dp))
        Column {
            Text(value, style = Ink.h3, maxLines = 1)
            Text(label, style = Ink.small.copy(color = if (alert) Ink.red else Ink.soft), maxLines = 1)
        }
    }
}

/** A paper sheet from the bottom. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PaperSheet(onClose: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Ink.paper, contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0) }) {
        androidx.compose.foundation.layout.Box(Modifier.sheetMax()) {
        Column(Modifier.fillMaxWidth().paper().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding().padding(bottom = 18.dp), content = content)
        }
    }
}

@Composable
private fun Today(live: List<House>, fair: Boolean) {
    val gain = Game.dayGain(live, today())
    val busy = Game.busy(live, today())
    PaperSection(tr("Сегодня в долине", "Today in the valley")) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtIcon("icon_jar", 64.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (gain > 0) "+" + count(gain, app.lingvale.domain.FIREFLIES) else tr("Банка пока пуста", "The jar is empty so far"), style = Ink.head)
                    Text(
                        when {
                            fair -> tr("Ярмарка! Заняты ${busy.size} дома – светлячки летят тучей.", "A fair! ${busy.size} houses busy – the fireflies pour in.")
                            busy.size == 1 -> tr("Светится ${busy[0].home.house.lowercase()}. Займётся второй дом – будет ещё +6.", "The ${busy[0].home.house.lowercase()} is lit. A second busy house brings +6 more.")
                            busy.isEmpty() -> tr("Светлячки прилетают за любым делом в приложениях семейства.", "Fireflies come for anything done in the family's apps.")
                            else -> tr("Заняты ${busy.size} дома. Третий – и начнётся ярмарка.", "${busy.size} houses busy. A third one starts a fair.")
                        }, style = Ink.hand)
                }
            }
            Gap(8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                live.forEach { h -> ArtIcon(h.art(if (h in busy) 1 else 0), 44.dp, Modifier.alpha(if (h in busy) 1f else .45f)) }
            }
        }
    }
}

/** This week's tasks; tap one for how to do it ([openAll] shows every hint, for the screen renders). */
@Composable
internal fun Quests(live: List<House>, openAll: Boolean = false) {
    val c = LocalContext.current.container
    val pr by c.prefs.progress.collectAsState()
    val week = mondayOf(today())
    val qs = remember(live) { Game.quests(live) }
    var open by remember { mutableStateOf<String?>(null) }
    PaperSection(tr("Задания недели", "This week's tasks")) {
        Column {
            Text(tr("Считаются дела в приложениях, чьи дома стоят в деревне, с понедельника по воскресенье. Нажмите на задание – подскажу, как его выполнить.",
                "What counts is what you do in the apps whose houses stand in the village, Monday to Sunday. Tap a task to see how to do it."), style = Ink.small)
            qs.forEach { q ->
                val key = "$week:${q.id}"
                val claimed = key in pr.claimed
                Row(Modifier.fillMaxWidth().clickable { open = if (open == q.id) null else q.id }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtIcon("icon_scroll", 40.dp, Modifier.alpha(if (claimed) .5f else 1f))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(q.title, style = Ink.h3.copy(color = if (claimed) Ink.soft else Ink.ink))
                        Text(tr("${minOf(q.have, q.goal)} из ${q.goal} · награда ${q.reward}", "${minOf(q.have, q.goal)} of ${q.goal} · reward ${q.reward}"), style = Ink.hand.copy(color = if (claimed) Ink.rule else Ink.blue))
                        if (openAll || open == q.id) Text(q.hint, style = Ink.small, modifier = Modifier.padding(top = 4.dp))
                    }
                    when {
                        claimed -> ArtIcon("postmark", 46.dp, Modifier.alpha(.7f))
                        q.done -> Column(Modifier.clickable { c.prefs.update { it.copy(bonus = it.bonus + q.reward, claimed = it.claimed + key) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                            ArtIcon("seal", 40.dp)
                            Text(tr("забрать", "claim"), style = Ink.hand.copy(color = Ink.red))
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}

/** Every achievement by section: reached ones in colour with their reward to claim, the rest greyed with how far along they are. */
@Composable
internal fun AchievementList(achs: List<app.lingvale.domain.Ach>) {
    val c = LocalContext.current.container
    val pr by c.prefs.progress.collectAsState()
    fun got(a: app.lingvale.domain.Ach) = a.done || a.id in pr.got
    Text(tr("Достижения", "Achievements"), style = Ink.head)
    Text(tr("Получено ${achs.count(::got)} из ${achs.size}. За каждое – светлячки в банку.", "${achs.count(::got)} of ${achs.size} reached. Each one brings fireflies."), style = Ink.small)
    app.lingvale.domain.Achievements.groups.forEachIndexed { g, title ->
        val list = achs.filter { it.group == g }.sortedBy { if (got(it)) 0 else 1 }
        if (list.isEmpty()) return@forEachIndexed
        PaperSection("$title · ${list.count(::got)}/${list.size}") {
            Column {
                list.forEach { a ->
                    val key = "ach:${a.id}"
                    val claimed = key in pr.claimed
                    val ok = got(a)
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtIcon(a.icon, 38.dp, Modifier.alpha(if (ok) 1f else .3f))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.title, style = Ink.h3.copy(color = if (ok) Ink.ink else Ink.soft))
                            Text(a.about, style = Ink.small)
                            if (!ok && a.goal > 1) {
                                Meter(a.have.toFloat() / a.goal, Ink.blue, Modifier.padding(top = 3.dp).fillMaxWidth(.8f))
                                Text("${fmt(minOf(a.have, a.goal))} / ${fmt(a.goal)}", style = Ink.small.copy(color = Ink.soft))
                            }
                        }
                        when {
                            claimed -> ArtIcon("postmark", 40.dp, Modifier.alpha(.7f))
                            ok -> Column(Modifier.clickable { c.prefs.update { if (key in it.claimed) it else it.copy(bonus = it.bonus + a.reward, claimed = it.claimed + key) } },
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                ArtIcon("seal", 36.dp)
                                Text("+${a.reward}", style = Ink.hand.copy(color = Ink.red))
                            }
                            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                                ArtIcon("icon_firefly", 20.dp, Modifier.alpha(.5f))
                                Text("${a.reward}", style = Ink.small.copy(color = Ink.soft))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Board(live: List<House>) {
    val c = LocalContext.current.container
    val pr by c.prefs.progress.collectAsState()
    val reqs = remember(live) { Game.requests(live) }
    PaperSection(tr("Доска объявлений", "Notice board")) {
        Column {
            // the residents' requests for the week (#22), each with its reward to claim once done
            if (reqs.isNotEmpty()) {
                Text(tr("ПРОСЬБЫ ЖИТЕЛЕЙ", "RESIDENTS' REQUESTS"), style = Ink.caps)
                reqs.forEach { r ->
                    val claimed = r.key in pr.claimed
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtIcon(r.house.art(0), 40.dp, Modifier.alpha(if (claimed) .5f else 1f))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.text, style = Ink.body.copy(color = if (claimed) Ink.soft else Ink.ink))
                            Text(tr("${minOf(r.have, r.goal)} из ${r.goal} · награда ${r.reward}", "${minOf(r.have, r.goal)} of ${r.goal} · reward ${r.reward}"),
                                style = Ink.hand.copy(color = if (claimed) Ink.rule else Ink.blue))
                        }
                        when {
                            claimed -> ArtIcon("postmark", 46.dp, Modifier.alpha(.7f))
                            r.done -> Column(Modifier.clickable { c.prefs.update { it.copy(bonus = it.bonus + r.reward, claimed = it.claimed + r.key) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                                ArtIcon("seal", 40.dp)
                                Text(tr("забрать", "claim"), style = Ink.hand.copy(color = Ink.red))
                            }
                            else -> {}
                        }
                    }
                }
                Text(tr("Новые просьбы появляются по понедельникам.", "New requests go up on Mondays."), style = Ink.small, modifier = Modifier.padding(bottom = 8.dp))
                Text(tr("НОВОСТИ", "NEWS"), style = Ink.caps)
            }
            Cork(live)
        }
    }
}

/**
 * The news as notes pinned to a cork board: the week's best day with the head count stamped beside it, then small
 * slips for the busiest houses, three to a row; the rest stay folded under «more» so the board doesn't swallow the sheet.
 */
@Composable
private fun Cork(live: List<House>) {
    val notes = remember(live) { Game.notes(live) }
    val best = remember(live) { Game.bestDay(live) }
    var all by remember { mutableStateOf(false) }
    val shown = if (all) notes else notes.take(6)
    val ink = Color(0xFF3B2A1E)
    val cork = if (app.lingvale.ui.theme.C.dark) Color(0xFF5A4630) else Color(0xFFC79E6C)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF6B4423)).padding(5.dp)
        .clip(RoundedCornerShape(3.dp)).background(cork).padding(horizontal = 8.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pinned(Color(0xFFA8322A), -1f, Modifier.weight(1f)) {
                if (best != null) {
                    Text(tr("ЛУЧШИЙ ДЕНЬ · ", "BEST DAY · ") + app.lingvale.domain.dayName(best.first).uppercase(), style = Ink.caps.copy(color = Color(0xFF8A6E52)))
                    Text(tr("${count(best.second, app.lingvale.domain.HOUSES)} в деле · +${best.third} светлячков", "${best.second} houses busy · +${best.third} fireflies"),
                        style = Ink.hand.copy(color = Color(0xFF2D4A7A), fontSize = 18.sp, lineHeight = 20.sp))
                } else Text(tr("На этой неделе пока тихо", "A quiet week so far"), style = Ink.hand.copy(color = Color(0xFF2D4A7A), fontSize = 18.sp))
            }
            // the head count, as a round ink stamp
            val residents = live.sumOf { it.snap!!.hatched.size }
            val stamp = Color(0xCC8A2A22)
            Column(Modifier.padding(start = 8.dp).graphicsLayer { rotationZ = -8f }.size(58.dp).clip(CircleShape)
                .border(2.dp, stamp, CircleShape).padding(3.dp).border(1.dp, stamp.copy(alpha = .6f), CircleShape),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("$residents", style = Ink.h3.copy(color = stamp, fontSize = 15.sp, lineHeight = 16.sp))
                Text(tr("жителей", "residents"), style = Ink.small.copy(color = stamp, fontSize = 9.sp, lineHeight = 10.sp))
            }
        }
        shown.chunked(3).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { i, n ->
                    val tilt = listOf(-1.5f, 1.1f, -.7f, 1.4f, -1.2f, .8f)[(r * 3 + i) % 6]
                    val paper = androidx.compose.ui.graphics.lerp(Color(0xFFFBF3E0), Color(n.house.home.color), .16f)
                    Pinned(Color(n.house.home.color), tilt, Modifier.weight(1f), paper) {
                        // the name gets the slip's whole width, so «Письменный» doesn't break mid-word
                        Text(n.house.home.house, style = Ink.small.copy(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 12.sp, lineHeight = 13.sp),
                            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtIcon(n.house.art(if (n.things > 0) 1 else 0), 22.dp)
                            Spacer(Modifier.width(4.dp))
                            Text(if (n.things > 0) count(n.things, n.house.home.what) else tr("отдыхают", "resting"),
                                style = Ink.hand.copy(color = Color(0xFF2D4A7A), fontSize = 16.sp, lineHeight = 17.sp), maxLines = 1)
                        }
                        val extra = listOfNotNull(n.minutes.takeIf { it > 0 }?.let { tr("$it мин", "$it min") }, n.masters.takeIf { it > 0 }?.let { "★ $it" })
                        if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = Ink.small.copy(color = Color(0xFF8A5A14), fontSize = 11.sp, lineHeight = 12.sp))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (notes.size > 6) Text(if (all) tr("Свернуть", "Fold up") else tr("Ещё ${count(notes.size - 6, app.lingvale.domain.HOUSES)} ›", "${notes.size - 6} more houses ›"),
            style = Ink.small.copy(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.fillMaxWidth().clickable { all = !all }.padding(top = 8.dp, end = 4.dp))
    }
}

/** A slip of paper pinned to the cork: slightly askew, with a coloured pin on top. */
@Composable
private fun Pinned(pin: Color, tilt: Float, modifier: Modifier = Modifier, paper: Color = Color(0xFFFBF3E0), content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(modifier.graphicsLayer { rotationZ = tilt }) {
        Column(Modifier.fillMaxWidth().padding(top = 4.dp).shadow(2.dp, RoundedCornerShape(2.dp)).background(paper).padding(start = 7.dp, end = 7.dp, top = 8.dp, bottom = 6.dp), content = content)
        Box(Modifier.align(Alignment.TopCenter).size(10.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(pin))
    }
}

@Composable
private fun Letter(live: List<House>) {
    PaperSection(tr("Письмо о прошлой неделе", "A letter about last week")) {
        Text(Game.letter(live), style = Ink.hand, modifier = Modifier.fillMaxWidth().background(Ink.note).ruled(24.dp).padding(start = 36.dp, end = 10.dp, top = 2.dp, bottom = 6.dp))
    }
}


/** The building sheet: the family's houses that can go up now, and the ones waiting for their app. */
@Composable
fun BuildSheet(all: List<House>, built: List<String>, onBuild: (House) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val can = all.filter { it.live && it.home.id !in built }
    val later = all.filter { !it.live && it.home.id !in built }
    PaperSheet(onClose) {
        Text(tr("Что построить?", "What to build?"), style = Ink.head)
        Text(tr("Дом встаёт на свободную поляну, и в него сразу переезжают питомцы из приложения.", "The house goes up on a free clearing and the app's pets move straight in."), style = Ink.small)
        Gap(10.dp)
        if (can.isEmpty() && later.isEmpty()) Text(tr("Все дома семейства уже стоят в деревне.", "Every house of the family is already up."), style = Ink.body)
        can.forEach { h ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtIcon(h.art(0), 64.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.home.house, style = Ink.h3)
                    Text("${h.home.app} · ${count(h.snap!!.hatched.size, app.lingvale.domain.PETS)}", style = Ink.small)
                }
                Text(tr("Построить", "Build"), style = Ink.h3.copy(color = Color(0xFFFFF1D6)),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF6B4423)).clickable { onBuild(h) }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        if (later.isNotEmpty()) {
            PaperSection(tr("Ждут приложения", "Waiting for their app")) {
                Column {
                    Text(tr("Такой дом можно поставить заранее: он будет стоять бледным, пока на телефоне не появится его приложение.",
                        "You can put such a house up already: it stands pale until its app is on the phone."), style = Ink.small)
                    later.forEach { h ->
                        Row(Modifier.fillMaxWidth().clickable {
                            runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(h.home.page)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ArtIcon(h.art(0), 40.dp, Modifier.alpha(.45f))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.home.house, style = Ink.body.copy(color = Ink.soft))
                                Text(when (h.status) {
                                    Status.OLD -> tr("обновите ${h.home.app}", "update ${h.home.app}")
                                    Status.LOCKED -> tr("${h.home.app} собран другим ключом", "${h.home.app} is signed differently")
                                    Status.ASLEEP -> tr("откройте ${h.home.app} один раз", "open ${h.home.app} once")
                                    else -> tr("поставьте ${h.home.app} ›", "install ${h.home.app} ›")
                                }, style = Ink.small)
                            }
                            Text(tr("Поставить", "Put up"), style = Ink.h3.copy(color = Ink.ink),
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Ink.wash(0x18)).clickable { onBuild(h) }.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/** A house put up ahead of its app (#12): what it waits for, the way to get it, and taking it down again. */
@Composable
fun WaitingSheet(h: House, onRemove: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    fun open(i: android.content.Intent?) { if (i != null) runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    val store = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(h.home.page))
    PaperSheet(onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtIcon(h.art(0), 72.dp, Modifier.alpha(.5f))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(h.home.house, style = Ink.head)
                Text(tr("ждёт ${h.home.app}", "waiting for ${h.home.app}"), style = Ink.small)
            }
        }
        Gap(10.dp)
        val (say, act, intent) = when (h.status) {
            Status.OLD -> Triple(tr("${h.home.app} стоит на телефоне, но его версия ещё не умеет разговаривать с деревней. Обновите его – и дом оживёт.",
                "${h.home.app} is on the phone, but this version can't talk to the village yet. Update it and the house comes alive."), tr("Обновить ${h.home.app}", "Update ${h.home.app}"), store)
            Status.ASLEEP -> Triple(tr("Телефон не даёт Lingvale разбудить ${h.home.app}. Откройте его один раз – и дом оживёт.",
                "The phone won't let Lingvale wake ${h.home.app}. Open it once and the house comes alive."), tr("Открыть ${h.home.app}", "Open ${h.home.app}"),
                h.pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) })
            Status.LOCKED -> Triple(tr("${h.home.app} собран другим ключом. Поставьте его оттуда же, откуда Lingvale.",
                "${h.home.app} is signed differently. Install it from the same place as Lingvale."), tr("Открыть страницу ${h.home.app}", "Open the ${h.home.app} page"), store)
            else -> Triple(tr("Поставьте ${h.home.app} – и в дом переедут его питомцы, а дела в нём начнут приносить светлячков.",
                "Install ${h.home.app} and its pets move in, and what you do in it starts bringing fireflies."), tr("Поставить ${h.home.app}", "Install ${h.home.app}"), store)
        }
        Text(say, style = Ink.body)
        Gap(12.dp)
        app.lingvale.ui.components.Btn(act, { open(intent) })
        Gap(8.dp)
        app.lingvale.ui.components.Btn(tr("Убрать из деревни", "Take it down"), onRemove, soft = true)
    }
}
