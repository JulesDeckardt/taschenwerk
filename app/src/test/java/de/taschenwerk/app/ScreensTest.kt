package de.taschenwerk.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.taschenwerk.app.data.Alarm
import de.taschenwerk.app.data.Store
import de.taschenwerk.app.data.WeatherData
import de.taschenwerk.app.data.WeatherRepo
import de.taschenwerk.app.data.hourLook
import de.taschenwerk.app.screens.DateHeader
import de.taschenwerk.app.screens.HomeCfg
import de.taschenwerk.app.screens.MiniDock
import de.taschenwerk.app.screens.NavCfg
import de.taschenwerk.app.screens.TimeTile
import de.taschenwerk.app.screens.WeatherTile
import de.taschenwerk.app.ui.AppTheme
import de.taschenwerk.app.ui.LocalPal
import de.taschenwerk.app.ui.Scheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Bildschirmfotos der Startseiten-Kacheln bei normaler und großer Systemschrift –
 * zum Prüfen, dass nichts abgeschnitten wird.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1400dp-xxhdpi")
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun setup() {
        WeatherRepo.homeName = "Ciudad de México"
        WeatherRepo.home = WeatherData(
            name = "Ciudad de México", temp = 21.0, feels = 21.0, dew = 5.0, humidity = 40.0, wind = 5.0,
            code = 0, day = true, high = 24.0, low = 10.0, sunH = 10.0, pressureMsl = 1015.0,
            look = hourLook(0, 0.0, 0.0, true), hours = emptyList(), days = emptyList(), fetched = System.currentTimeMillis()
        )
    }

    @Composable
    private fun Page(scale: Float, mode: String) {
        val ctx = LocalContext.current
        val store = Store.get(ctx)
        if (store.alarms.isEmpty()) store.upsertAlarm(Alarm(1, 7, 40, 0, true))
        HomeCfg.load(store)
        NavCfg.load(store)
        NavCfg.mode = mode
        val nav = Nav()
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            AppTheme(Scheme.GELB, 1) {
                val p = LocalPal.current
                Column(
                    Modifier
                        .width(360.dp)
                        .background(p.bg)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    de.taschenwerk.app.screens.HeadWeatherTile(nav, store) {}
                    TimeTile(nav, store)
                    de.taschenwerk.app.ui.Card { de.taschenwerk.app.screens.SecondCityPicker(store) }
                }
                if (mode == NavCfg.MINI) Column(Modifier.width(360.dp).background(p.bg)) { MiniDock(nav) }
            }
        }
    }

    private fun shot(name: String, scale: Float, mode: String, place: String? = null) {
        setup()
        if (place != null) WeatherRepo.homeName = place
        // Uhren und Ticker laufen endlos – Zeit nur von Hand weiterdrehen
        rule.mainClock.autoAdvance = false
        rule.setContent { Column { Page(scale, mode) } }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        // Direkt in ein Bitmap zeichnen (ohne auf Bildschirm-Frames zu warten)
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Timer-Tab bei großer Schrift */
    @Test fun timer() {
        setup()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val ctx = LocalContext.current
            val store = Store.get(ctx)
            if (store.presets.isEmpty()) {
                store.presets.add(de.taschenwerk.app.data.TimerPreset("Eier", 420))
                store.presets.add(de.taschenwerk.app.data.TimerPreset("Projekt", 3600))
            }
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp).height(1100.dp).background(p.bg)) {
                        de.taschenwerk.app.screens.TimerPage(Nav())
                    }
                }
            }
        }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "timer-schrift-130.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Startansicht eines Intervalls bei großer Schrift */
    @Test fun intervallStart() {
        setup()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val ctx = LocalContext.current
            val store = Store.get(ctx)
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp).height(900.dp).background(p.bg)) {
                        store.workouts.firstOrNull()?.let { de.taschenwerk.app.screens.WorkoutRunScreen(Nav(), it.id, autoStart = false) }
                    }
                }
            }
        }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "intervall-start-130.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Notiz mit langen Einträgen bei großer Schrift */
    @Test fun notiz() {
        setup()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putBool("notesOpen", true)
        de.taschenwerk.app.screens.Notes.items = listOf(
            de.taschenwerk.app.screens.NoteItem(1, "Milch 25", false),
            de.taschenwerk.app.screens.NoteItem(2, "Beim Markt nach frischen Tomaten, Koriander, Limetten und den guten Avocados fragen, falls die vom letzten Mal wieder da sind 60", false),
            de.taschenwerk.app.screens.NoteItem(3, "Geschenk für Ana besorgen – irgendwas Kleines, vielleicht Blumen oder ein Buch, und eine Karte nicht vergessen", false),
            de.taschenwerk.app.screens.NoteItem(4, "Brot 18,50", true)
        )
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    Column(Modifier.width(360.dp).background(p.bg).padding(16.dp)) {
                        de.taschenwerk.app.screens.NotesTile()
                    }
                }
            }
        }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "notiz-lang-130.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun snap(name: String, scale: Float, content: @Composable () -> Unit) {
        setup()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    Column(Modifier.width(360.dp).background(p.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
                }
            }
        }
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val longExpr = "100+50+50+100+200+365+1200+45+88+19+250+75+310+42+999+12+7"

    /** Großer Rechner mit sehr langer Rechnung */
    @Test fun rechnerLang() {
        de.taschenwerk.app.screens.CalcState.expr = longExpr
        snap("rechner-lang-130", 1.3f) {
            androidx.compose.foundation.layout.Box(Modifier.width(328.dp).height(760.dp)) { de.taschenwerk.app.screens.CalcPage() }
        }
        de.taschenwerk.app.screens.CalcState.expr = ""
    }

    /** Mini-Rechner (zu und offen) mit sehr langer Rechnung */
    @Test fun miniRechnerLang() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putBool("calcOpen", false)
        de.taschenwerk.app.screens.CalcBridge.toCalc = longExpr
        snap("minirechner-lang-130", 1.3f) { de.taschenwerk.app.screens.CalcTile() }
    }

    @Test fun miniRechnerLangOffen() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putBool("calcOpen", true)
        de.taschenwerk.app.screens.CalcBridge.toCalc = longExpr
        snap("minirechner-offen-lang-130", 1.3f) { de.taschenwerk.app.screens.CalcTile() }
        store.putBool("calcOpen", false)
    }

    /** Zwischensumme nach jeder Taste: 50+100 → 150, „+“ → 150 bleibt, 1 → 151, 2 → 162, 0 → 270 */
    @Test fun zwischensumme() {
        val steps = listOf("50+100" to 150.0, "50+100+" to 150.0, "50+100+1" to 151.0, "50+100+12" to 162.0, "50+100+120" to 270.0,
            "50+100×" to 150.0, "50+100+(" to 150.0)
        for ((e, want) in steps) {
            val v = de.taschenwerk.app.util.Expr.tryEval(de.taschenwerk.app.screens.previewSource(e).replace('−', '-'), true)
            org.junit.Assert.assertEquals("Zwischensumme für $e", want, v!!, 1e-9)
        }
        org.junit.Assert.assertEquals("100", de.taschenwerk.app.screens.previewSource("100+"))
    }

    /** Großer Rechner direkt nach „+“: Zwischensumme muss stehen */
    @Test fun rechnerNachPlus() {
        de.taschenwerk.app.screens.CalcState.expr = "50+100+"
        snap("rechner-nach-plus-130", 1.3f) {
            androidx.compose.foundation.layout.Box(Modifier.width(328.dp).height(760.dp)) { de.taschenwerk.app.screens.CalcPage() }
        }
        de.taschenwerk.app.screens.CalcState.expr = ""
    }

    /** Mitten im Tippen (3 Bilder nach der neuen Ziffer): alles muss voll sichtbar sein, nichts halb durchsichtig */
    @Test fun rechnerMittenImTippen() {
        setup()
        de.taschenwerk.app.screens.CalcState.expr = "50+100+1"
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp).height(760.dp).background(p.bg).padding(16.dp)) {
                        de.taschenwerk.app.screens.CalcPage()
                    }
                }
            }
        }
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        rule.runOnUiThread { de.taschenwerk.app.screens.CalcState.expr = "50+100+12"; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "rechner-mitten-im-tippen-130.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
        de.taschenwerk.app.screens.CalcState.expr = ""
    }

    /** Mini-Rechner direkt nach „+“ */
    @Test fun miniRechnerNachPlus() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        Store.get(ctx).putBool("calcOpen", true)
        de.taschenwerk.app.screens.CalcBridge.toCalc = "50+100+"
        snap("minirechner-nach-plus-130", 1.3f) { de.taschenwerk.app.screens.CalcTile() }
        Store.get(ctx).putBool("calcOpen", false)
    }

    /** Ganze Startseite untereinander (für Entwürfe): Kopf, Wecker, Währung, Rechner, Notiz */
    @Test fun startseiteVoll() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putBool("calcOpen", false)
        store.putBool("notesOpen", false)
        de.taschenwerk.app.screens.Notes.items = listOf(
            de.taschenwerk.app.screens.NoteItem(1, "Milch 25", false),
            de.taschenwerk.app.screens.NoteItem(2, "Tortillas 30", false),
            de.taschenwerk.app.screens.NoteItem(3, "Brot 18,50", true)
        )
        snap("startseite-voll-100", 1.0f) {
            val nav = Nav()
            if (store.alarms.isEmpty()) store.upsertAlarm(Alarm(1, 7, 40, 0, true))
            HomeCfg.load(store)
            de.taschenwerk.app.screens.HeadWeatherTile(nav, store) {}
            TimeTile(nav, store)
            de.taschenwerk.app.screens.CurrencyCard(store, endPad = 16.dp)
            de.taschenwerk.app.screens.CalcTile()
            de.taschenwerk.app.screens.NotesTile()
        }
    }

    /** OnePlus 9 (412 dp breit): echte Kacheln + untere Bereichs-Leiste, für Entwürfe */
    @Test
    @Config(sdk = [34], qualifiers = "w412dp-h2000dp-xxhdpi")
    fun startseiteOp9() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putBool("calcOpen", false)
        store.putBool("notesOpen", false)
        de.taschenwerk.app.screens.Notes.items = listOf(
            de.taschenwerk.app.screens.NoteItem(1, "Milch 25", false),
            de.taschenwerk.app.screens.NoteItem(2, "Tortillas 30", false),
            de.taschenwerk.app.screens.NoteItem(3, "Brot 18,50", true)
        )
        setup()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            AppTheme(Scheme.GELB, 1) {
                val p = LocalPal.current
                val nav = Nav()
                if (store.alarms.isEmpty()) store.upsertAlarm(Alarm(1, 7, 40, 0, true))
                HomeCfg.load(store)
                NavCfg.load(store)
                Column(Modifier.width(412.dp).background(p.bg)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        de.taschenwerk.app.screens.HeadWeatherTile(nav, store) {}
                        TimeTile(nav, store)
                        de.taschenwerk.app.screens.CurrencyCard(store, endPad = 16.dp)
                        de.taschenwerk.app.screens.CalcTile()
                        de.taschenwerk.app.screens.NotesTile()
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(40.dp))
                    de.taschenwerk.app.NavBar(Tab.START) {}
                }
            }
        }
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "startseite-op9.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Echte Startseite auf dem OnePlus 9 des Nutzers, wie es eingestellt ist (Bildschirmfoto 21.12.):
     * vergrößerte Anzeige = 360 × 800 dp, minus Statusleiste (34) und 3-Tasten-Navigation (45), mit Bereichs-Leiste.
     */
    private fun op9(name: String, scale: Float, navH: Int = 45) {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val store = Store.get(app)
        store.putBool("askedLoc", true)
        store.putBool("notesOpen", false)
        de.taschenwerk.app.screens.Notes.items = listOf(
            de.taschenwerk.app.screens.NoteItem(1, "Milch 25", false),
            de.taschenwerk.app.screens.NoteItem(2, "Tortillas 30", false),
            de.taschenwerk.app.screens.NoteItem(3, "Brot 18,50", true)
        )
        if (store.alarms.isEmpty()) store.upsertAlarm(Alarm(1, 7, 40, 0, true))
        HomeCfg.load(store)
        NavCfg.load(store)
        NavCfg.mode = NavCfg.TABS
        de.taschenwerk.app.screens.CalcBridge.toCalc = "50+100+12"
        setup()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                AppTheme(Scheme.GELB, 1) {
                    val p = LocalPal.current
                    Column(Modifier.width(360.dp).height((800 - 34 - navH).dp).background(p.bg)) {
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { de.taschenwerk.app.screens.StartScreen(Nav()) }
                        de.taschenwerk.app.NavBar(Tab.START) {}
                    }
                }
            }
        }
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            bmp = b
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(dir, "$name.txt").writeText("Tastenhöhe ${store.getLong("calcKeyDp", -1)} dp\n")
        NavCfg.mode = NavCfg.MINI
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi") fun op9Normal() = op9("op9-schrift-100", 1.0f)
    @Test @Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi") fun op9Gross() = op9("op9-schrift-130", 1.3f)
    @Test @Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi") fun op9Gesten() = op9("op9-gesten-100", 1.0f, navH = 24)

    /** Weltzeit-Tab in Handy-Höhe: Hinweis darf nicht unter dem + liegen */
    @Test @Config(sdk = [34], qualifiers = "w360dp-h2000dp-xxhdpi") fun weltzeit() {
        snap("weltzeit-100", 1.0f) {
            androidx.compose.foundation.layout.Box(Modifier.width(328.dp).height(640.dp)) { de.taschenwerk.app.screens.WorldPage() }
        }
    }

    /** Sechs Schnellzugriffe in zwei Reihen */
    @Test fun sechsKnoepfe() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        HomeCfg.load(store)
        HomeCfg.quickCount = 6
        shot("start-6-knoepfe-150", 1.5f, NavCfg.MINI)
        HomeCfg.quickCount = 3
    }

    @Test fun normal() = shot("start-schrift-100", 1.0f, NavCfg.MINI)
    @Test fun gross() = shot("start-schrift-130", 1.3f, NavCfg.MINI)
    @Test fun sehrGross() = shot("start-schrift-150", 1.5f, NavCfg.MINI)

    /** Lange Namen: Ort, zweite Stadt und alle Mini-Knöpfe */
    @Test fun langeNamen() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = Store.get(ctx)
        store.putString("clock2Zone", "America/Argentina/Buenos_Aires")
        store.putString("clock2Name", "Buenos Aires")
        NavCfg.load(store)
        NavCfg.mini = listOf("level", "torch", "compass", "alarmNew", "world", "currency")
        shot("start-lange-namen-130", 1.3f, NavCfg.MINI, "San Cristóbal de las Casas")
        store.putString("clock2Zone", "Europe/Berlin")
        store.putString("clock2Name", "Berlin")
        NavCfg.mini = NavCfg.DEFAULT_MINI
    }
}
