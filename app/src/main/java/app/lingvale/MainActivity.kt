package app.lingvale

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import app.lingvale.domain.Lang
import app.lingvale.ui.Root
import app.lingvale.ui.Start
import app.lingvale.ui.theme.ValeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEMO && BuildConfig.DEMO_LANG.isNotEmpty() && AppCompatDelegate.getApplicationLocales().toLanguageTags() != BuildConfig.DEMO_LANG) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(BuildConfig.DEMO_LANG)); return }
        Lang.ru = resources.configuration.locales[0].language == "ru"
        if (BuildConfig.DEMO) {
            Start.tab = intent.getIntExtra("tab", 0); Start.open = intent.getStringExtra("open")
            // demo only: ask the launcher to pin the chronicle widget, to check it on a real home screen
            if (intent.getBooleanExtra("pinWidget", false)) android.appwidget.AppWidgetManager.getInstance(this)
                .requestPinAppWidget(android.content.ComponentName(this, app.lingvale.widget.ChronicleWidget::class.java), null, null)
            if (BuildConfig.SHOTS) container.prefs.welcomed = true
        }
        // from the chronicle widget (#23): straight to the gazette
        if (intent.getBooleanExtra(app.lingvale.widget.ChronicleWidget.GAZETTE, false)) { Start.tab = 2; Start.daysTab = 3 }
        debugMove(intent)
        setContent {
            val theme by container.prefs.theme.collectAsState()
            val sys = isSystemInDarkTheme()
            val dark = when (theme) { "dark" -> true; "light" -> false; else -> sys }
            LaunchedEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t), navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t))
            }
            ValeTheme(dark) { Root() }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent); debugMove(intent)
        if (intent.getBooleanExtra(app.lingvale.widget.ChronicleWidget.GAZETTE, false)) { Start.tab = 2; Start.daysTab = 3; recreate() }
    }

    /**
     * Debug builds: `adb shell am start -n app.lingvale.dev/app.lingvale.MainActivity --es move save` writes the moving
     * file to files/moving.zip, `--es move load` loads it with every line ticked, `--es move pick` only opens it for the
     * settings to show; the outcome goes to logcat (tag lingvale).
     */
    private fun debugMove(intent: android.content.Intent) {
        if (!BuildConfig.DEBUG || BuildConfig.DEMO) return
        val what = intent.getStringExtra("move") ?: return
        val m = container.mover
        val uri = android.net.Uri.fromFile(java.io.File(filesDir, "moving.zip"))
        container.scope.launch {
            val busy = setOf(app.lingvale.data.Stage.SAVING, app.lingvale.data.Stage.LOADING)
            m.reset()
            if (what == "save") m.save(uri) else {
                m.pick(uri)
                if (m.state.first { it.stage != app.lingvale.data.Stage.IDLE }.stage == app.lingvale.data.Stage.PICKED && what == "load") m.load()
            }
            val end = m.state.first { it.stage !in busy && it.stage != app.lingvale.data.Stage.IDLE && (what == "pick" || it.stage != app.lingvale.data.Stage.PICKED) }
            android.util.Log.i("lingvale", "move $what: ${end.stage} ${end.error} " + end.lines.joinToString { "${it.id}=${it.mark}" })
        }
    }

    /** The apps may have changed while we were away: ask them again every time the village comes to the front. */
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            container.village.refresh()
            // The demo (for screenshots) puts up every house it can, in the family's order, so the valley isn't empty.
            if (BuildConfig.DEMO && container.prefs.built.value.isEmpty()) {
                container.prefs.askedToBuild = true
                container.village.houses.value.filter { it.live }.forEach { container.prefs.build(it.home.id) }
            }
        }
    }
}

/** Switches the app language: "" follows the phone, "ru" or "en" pins it. The activity restarts in the new language. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
fun currentLanguage(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
