package app.lingvale.ui

import app.lingvale.ui.components.sheetMax
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cottage
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import app.lingvale.ui.components.paper
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lingvale.container
import app.lingvale.currentLanguage
import app.lingvale.data.House
import app.lingvale.domain.tr
import app.lingvale.setLanguage
import app.lingvale.ui.bestiary.BestiaryScreen
import app.lingvale.ui.components.Btn
import app.lingvale.ui.components.Gap
import app.lingvale.ui.components.Pill
import app.lingvale.ui.components.Sec
import app.lingvale.ui.days.DaysScreen
import app.lingvale.ui.theme.C
import app.lingvale.ui.theme.T
import app.lingvale.ui.village.HouseSheet
import app.lingvale.ui.village.VillageScreen

/** Where a demo or screenshot run starts. */
object Start { @Volatile var tab = 0; @Volatile var open: String? = null; @Volatile var daysTab = 0 }

@Composable
fun Root() {
    val c = LocalContext.current.container
    val all by c.village.houses.collectAsState()
    val built by c.prefs.built.collectAsState()
    // The village is what the player built, in building order; a house whose app is gone stays out until it's back.
    val houses = remember(all, built) { built.mapNotNull { id -> all.firstOrNull { it.home.id == id && it.live } } }
    // On the map stand also the houses put up ahead of their app (#12), pale until it comes.
    val showAll by c.prefs.showAll.collectAsState()
    // With «every house» on (#12), the rest of the family stands there too, pale, after the built ones; a tap builds one.
    val village = remember(all, built, showAll) {
        built.mapNotNull { id -> all.firstOrNull { it.home.id == id } } +
            if (showAll) all.filter { it.home.id !in built }.map { it.copy(snap = null) } else emptyList()
    }
    val canBuild = all.any { it.home.id !in built }
    val pr by c.prefs.progress.collectAsState()
    var building by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(Start.tab) }
    var house by remember { mutableStateOf<House?>(Start.open?.let { id -> houses.firstOrNull { it.home.id == id } }) }
    var settings by remember { mutableStateOf(false) }
    var arrange by remember { mutableStateOf(false) }
    var shop by remember { mutableStateOf(Start.open == "shop") }
    var welcome by remember { mutableStateOf(!c.prefs.welcomed) }
    Column(Modifier.fillMaxSize().background(C.bg)) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> VillageScreen(village, { if (it.home.id in built) house = it else building = true }, { settings = true }, { shop = true }, onBuild = if (canBuild && !showAll) ({ building = true }) else null, arrange = arrange, onArrangeStarted = { arrange = false })
                1 -> BestiaryScreen(houses)
                else -> DaysScreen(houses)
            }
        }
        Column(Modifier.fillMaxWidth().paper()) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(androidx.compose.ui.graphics.Color(0xFF8A6440)))
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 4.dp, bottom = 2.dp)) {
                Tab("nav_village", tr("Деревня", "Village"), tab == 0) { tab = 0 }
                Tab("nav_album", tr("Альбом", "Album"), tab == 1) { tab = 1 }
                Tab("nav_days", tr("Дни", "Days"), tab == 2) { tab = 2 }
            }
        }
    }
    house?.let { h ->
        val now = village.firstOrNull { it.home.id == h.home.id } ?: h
        if (now.live) HouseSheet(now, { house = null }, onDemolish = { c.prefs.demolish(h.home.id); house = null })
        else app.lingvale.ui.village.WaitingSheet(now, onRemove = { c.prefs.demolish(h.home.id); house = null }) { house = null }
    }
    if (building) app.lingvale.ui.village.BuildSheet(all, built, { h -> c.prefs.build(h.home.id); building = false }) { building = false }
    // The first time, with nothing built yet, the building sheet opens by itself after the welcome.
    val canBuildNow = all.any { it.live && it.home.id !in built }
    LaunchedEffect(welcome, canBuildNow) { if (!welcome && built.isEmpty() && canBuildNow && !c.prefs.askedToBuild) { c.prefs.askedToBuild = true; building = true } }
    val canArrange = village.size >= 2 || app.lingvale.domain.Game.standing(pr.owned).isNotEmpty()
    if (settings) SettingsSheet({ settings = false }, onArrange = if (canArrange) ({ settings = false; tab = 0; arrange = true }) else null)
    if (shop) app.lingvale.ui.village.ShopSheet(houses) { shop = false }
    if (welcome) Welcome { c.prefs.welcomed = true; welcome = false }
}

/** A tab of the bottom bar: a little picture that sits up when chosen; the others wait in grey. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.Tab(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val lift by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = .45f), label = "nav")
    val grey = remember { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(.15f) }) }
    Column(Modifier.weight(1f).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally) {
        app.lingvale.ui.art.Art.get(ctx, icon)?.let { b ->
            androidx.compose.foundation.Image(remember(b) { androidx.compose.ui.graphics.painter.BitmapPainter(b, filterQuality = androidx.compose.ui.graphics.FilterQuality.Low) }, label,
                Modifier.size(44.dp).graphicsLayer { translationY = -6f * lift; scaleX = 1f + .15f * lift; scaleY = 1f + .15f * lift; alpha = .6f + .4f * lift },
                colorFilter = if (on) null else grey)
        }
        Text(label, style = if (on) app.lingvale.ui.theme.Ink.h3.copy(fontSize = app.lingvale.ui.theme.Ink.small.fontSize, color = app.lingvale.ui.theme.Ink.red) else app.lingvale.ui.theme.Ink.small)
        Box(Modifier.padding(top = 1.dp).height(2.dp).width(20.dp * lift).background(app.lingvale.ui.theme.Ink.red))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(onClose: () -> Unit, onArrange: (() -> Unit)? = null) {
    val c = LocalContext.current.container
    val theme by c.prefs.theme.collectAsState()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = app.lingvale.ui.theme.Ink.paper, contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0) }) {
        androidx.compose.foundation.layout.Box(Modifier.sheetMax()) {
        Column(Modifier.fillMaxWidth().paper().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
            Text(tr("Настройки", "Settings"), style = app.lingvale.ui.theme.Ink.head)
            app.lingvale.ui.components.PaperSection(tr("Тема", "Theme")) {}
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("Как в системе", "System"), theme == "", { c.prefs.setTheme("") })
                Pill(tr("Светлая", "Light"), theme == "light", { c.prefs.setTheme("light") })
                Pill(tr("Тёмная", "Dark"), theme == "dark", { c.prefs.setTheme("dark") })
            }
            app.lingvale.ui.components.PaperSection(tr("Язык", "Language")) {}
            val lang = currentLanguage()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("Как в системе", "System"), lang == "", { setLanguage("") })
                Pill("Русский", lang == "ru", { setLanguage("ru") })
                Pill("English", lang == "en", { setLanguage("en") })
            }
            app.lingvale.ui.components.PaperSection(tr("Название деревни", "Village name")) {}
            val vName by c.prefs.name.collectAsState()
            var naming by remember { mutableStateOf(false) }
            if (naming) NameDialog { naming = false }
            Pill(app.lingvale.villageName(vName) + "  ✎", false, { naming = true })
            if (onArrange != null) {
                app.lingvale.ui.components.PaperSection(tr("Дома и украшения", "Houses and decorations")) {}
                Pill(tr("Переставить", "Move things around"), false, onArrange)
                Text(tr("Или удерживайте палец на любом доме или украшении в деревне.", "Or hold your finger on any house or decoration in the village."), style = app.lingvale.ui.theme.Ink.small, modifier = Modifier.padding(top = 4.dp))
            }
            app.lingvale.ui.components.PaperSection(tr("Деревня", "The village")) {}
            val showAll by c.prefs.showAll.collectAsState()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("Мои дома", "My houses"), !showAll, { c.prefs.setShowAll(false) })
                Pill(tr("Все дома", "Every house"), showAll, { c.prefs.setShowAll(true) })
            }
            Text(tr("«Все дома» ставят в долину и остальные дома семейства – бледными, пока их не построите. Нажмите на бледный дом, чтобы построить.",
                "«Every house» puts the rest of the family in the valley too, pale until built. Tap a pale house to build it."), style = app.lingvale.ui.theme.Ink.small, modifier = Modifier.padding(top = 4.dp))
            val talk by c.prefs.talk.collectAsState()
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("Жители говорят", "Residents talk"), talk, { c.prefs.setTalk(true) })
                Pill(tr("Без реплик", "No speech"), !talk, { c.prefs.setTalk(false) })
            }
            MovingSection()
            app.lingvale.ui.components.PaperSection(tr("О деревне", "About")) {}
            Text(tr("Lingvale берёт питомцев и дни у самих приложений и никуда их не отправляет: всё остаётся на телефоне. В приложениях она ничего не меняет, кроме одного случая: когда вы сами загружаете файл переезда.",
                "Lingvale takes the pets and days from the apps themselves and sends nothing anywhere: everything stays on the phone. It changes nothing in the apps, with one exception: when you load a moving file yourself."), style = app.lingvale.ui.theme.Ink.body)
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Welcome(onDone: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDone, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = app.lingvale.ui.theme.Ink.paper, contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0) }) {
        androidx.compose.foundation.layout.Box(Modifier.sheetMax()) {
        Column(Modifier.fillMaxWidth().paper().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
            Text(tr("Добро пожаловать в Lingvale", "Welcome to Lingvale"), style = app.lingvale.ui.theme.Ink.head)
            Gap(10.dp)
            listOf(
                tr("Это деревня, где вместе живут питомцы из Puffling, Pumpling, Pennyling и других приложений семейства.",
                    "A village where the pets of Puffling, Pumpling, Pennyling and the rest of the family live together."),
                tr("Дома вы строите сами: выберите, какие приложения поселить в долине. Жители и их дела переедут вместе с домом, вводить ничего не нужно.",
                    "You build the houses yourself: pick which apps settle in the valley. Their residents and days move in with the house; nothing to type in."),
                tr("Каждое дело приносит деревне светлячков, а когда в один день заняты несколько домов – ещё больше. На светлячков в лавке покупают колодцы, фонари и мельницу.",
                    "Everything you do brings the village fireflies, and more when several houses are busy on the same day. The shop sells wells, lamps and a windmill for them."),
                tr("Ночью в окнах тех домов, где на неделе что-то происходило, горит свет. Пустых окон никто не ругает.",
                    "At night the houses that were busy this week have lit windows. Nobody minds dark ones."),
            ).forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text("${i + 1}", style = app.lingvale.ui.theme.Ink.head.copy(color = app.lingvale.ui.theme.Ink.red), modifier = Modifier.padding(end = 10.dp))
                    Text(s, style = app.lingvale.ui.theme.Ink.body)
                }
            }
            Gap(16.dp)
            Btn(tr("Понятно", "Got it"), onDone)
        }
        }
    }
}

/** Gives the village a name of its own (#7); an empty one brings back «Lingvale». */
@Composable
fun NameDialog(onClose: () -> Unit) {
    val c = LocalContext.current.container
    var text by remember { mutableStateOf(c.prefs.name.value) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Как назовём деревню?", "What shall we call the village?"), style = app.lingvale.ui.theme.Ink.head) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(text, { text = it.take(app.lingvale.NAME_MAX) }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Lingvale") }, supportingText = { Text("${text.length}/${app.lingvale.NAME_MAX}") })
                Text(tr("Пустое поле вернёт «Lingvale».", "Leave it empty for «Lingvale»."), style = app.lingvale.ui.theme.Ink.body)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { c.prefs.setName(text); onClose() }) { Text(tr("Готово", "Done")) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text(tr("Отмена", "Cancel")) } },
    )
}
