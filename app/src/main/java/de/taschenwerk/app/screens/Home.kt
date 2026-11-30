package de.taschenwerk.app.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import de.taschenwerk.app.Nav
import de.taschenwerk.app.Overlay
import de.taschenwerk.app.Tab
import de.taschenwerk.app.alarm.TimerStore
import de.taschenwerk.app.data.Store
import de.taschenwerk.app.data.WeatherRepo
import de.taschenwerk.app.ui.Card
import de.taschenwerk.app.ui.CircleButton
import de.taschenwerk.app.ui.Divider
import de.taschenwerk.app.ui.Ic
import de.taschenwerk.app.ui.LocalPal
import de.taschenwerk.app.ui.RowItem
import de.taschenwerk.app.ui.Segmented
import de.taschenwerk.app.ui.Toggle
import de.taschenwerk.app.ui.TwIcon
import de.taschenwerk.app.ui.num
import de.taschenwerk.app.util.Expr
import de.taschenwerk.app.util.fmt
import kotlin.math.roundToInt

// ------------------------------------------------------------------ Einstellungen der Startseite

/** Welche Kacheln die Startseite zeigt (in dieser Reihenfolge) und wie die Schnellzugriffe belegt sind. */
object HomeCfg {
    val ALL_TILES = listOf("date", "weather", "alarm", "currency", "calc", "notes", "altitude", "breath")
    private val DEFAULT_ON = setOf("date", "weather", "alarm", "currency", "calc", "notes")
    val DEFAULT_QUICK = listOf("timer", "workout", "stopwatch")
    /** Zweite Reihe bei 6 Schnellzugriffen */
    val DEFAULT_QUICK2 = listOf("level", "torch", "compass")

    var tiles by mutableStateOf(ALL_TILES.map { it to (it in DEFAULT_ON) })
    /** Immer 6 Plätze; gezeigt werden [quickCount] (3 oder 6). */
    var quick by mutableStateOf(DEFAULT_QUICK + DEFAULT_QUICK2)
    var quickCount by mutableIntStateOf(3)
    /** Timer, Intervall, Stoppuhr in der Uhr-Kachel zeigen */
    var quickOn by mutableStateOf(true)
    var timerMin by mutableIntStateOf(60)
    private var loaded = false

    fun load(store: Store) {
        if (loaded) return
        loaded = true
        store.getString("homeTiles")?.let { raw ->
            val parsed = raw.split(",").mapNotNull { e ->
                val parts = e.split(":")
                if (parts.size == 2 && parts[0] in ALL_TILES) parts[0] to (parts[1] == "1") else null
            }
            val fresh = setOf("notes", "date")
            // Neue Kachel-Arten, die es beim Speichern noch nicht gab, hinten anhängen (aus)
            var t = parsed + ALL_TILES.filter { id -> id !in fresh && parsed.none { it.first == id } }.map { it to false }
            fun insertAfter(id: String, after: String?) {
                if (t.any { it.first == id }) return
                val at = if (after == null) 0 else t.indexOfFirst { it.first == after }.let { if (it < 0) t.size else it + 1 }
                t = t.toMutableList().apply { add(at, id to true) }
            }
            // Notiz (8.0) unter den Rechner, Datum (9.0) ganz nach oben, Schnellzugriffe (9.0) unter das Wetter
            insertAfter("notes", "calc")
            insertAfter("date", null)
            tiles = t
        }
        // Ab 9.0 drei Schnellzugriffe; ältere Belegungen mit vier Plätzen werden ersetzt
        val six = store.getString("homeQuick6")?.split(",")?.takeIf { it.size == 6 }
        val three = store.getString("homeQuick3")?.split(",")?.takeIf { it.size == 3 }
        quick = (six ?: ((three ?: DEFAULT_QUICK) + DEFAULT_QUICK2)).map { q -> if (q == "timerX") "timer" else q }
        quickCount = if (store.getLong("homeQuickN", 3L) == 6L) 6 else 3
        timerMin = store.getLong("homeTimerMin", 60L).toInt()
        quickOn = store.getBool("homeQuickOn", true)
    }

    fun save(store: Store) {
        store.putString("homeTiles", tiles.joinToString(",") { "${it.first}:${if (it.second) 1 else 0}" })
        store.putString("homeQuick6", quick.joinToString(","))
        store.putString("homeQuick3", quick.take(3).joinToString(","))
        store.putLong("homeQuickN", quickCount.toLong())
        store.putBool("homeQuickOn", quickOn)
        store.putLong("homeTimerMin", timerMin.toLong())
    }

    fun tileName(id: String) = when (id) {
        "date" -> "Datum (oben)"
        "weather" -> "Wetter & Höhe"
        "alarm" -> "Zeit & Wecker"
        "currency" -> "Währung"
        "altitude" -> "Höhe"
        "breath" -> "Breath"
        "notes" -> "Notiz"
        else -> "Rechner"
    }

    fun tileIcon(id: String): ImageVector = when (id) {
        "date" -> Ic.clock
        "weather" -> Ic.cloud
        "alarm" -> Ic.alarm
        "currency" -> Ic.money
        "altitude" -> Ic.mountain
        "breath" -> Ic.breath
        "notes" -> Ic.edit
        else -> Ic.calc
    }
}

/** Welche Tabs der unteren Leiste ausgeblendet sind (Start bleibt immer). */
object NavCfg {
    const val TABS = "tabs"
    const val MINI = "mini"
    const val OFF = "off"
    val DEFAULT_MINI = listOf("breath", "altitude", "conv", "percent", "workout")

    var hidden by mutableStateOf<Set<String>>(emptySet())
    /** Was unten steht: Bereiche (Tabs), Mini-Knöpfe oder nichts */
    var mode by mutableStateOf(TABS)
    var mini by mutableStateOf(DEFAULT_MINI)
    private var loaded = false

    fun load(store: Store) {
        if (loaded) return
        loaded = true
        hidden = store.getString("navHidden")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        mode = store.getString("navMode")?.takeIf { it in setOf(TABS, MINI, OFF) } ?: TABS
        mini = store.getString("navMini")?.let { r -> r.split(",").filter { it.isNotBlank() } } ?: DEFAULT_MINI
    }

    fun set(store: Store, t: de.taschenwerk.app.Tab, visible: Boolean) {
        if (t == de.taschenwerk.app.Tab.START) return
        hidden = if (visible) hidden - t.name else hidden + t.name
        store.putString("navHidden", hidden.joinToString(","))
    }

    fun setMode(store: Store, m: String) {
        mode = m
        store.putString("navMode", m)
    }

    fun setMini(store: Store, list: List<String>) {
        mini = list
        store.putString("navMini", list.joinToString(","))
    }
}

/** Taschenlampe über die Kamera-LED (braucht keine Berechtigung). */
object Torch {
    var on by mutableStateOf(false)

    fun toggle(ctx: Context) {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val id = runCatching {
            cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        if (id == null) {
            android.widget.Toast.makeText(ctx, "Keine Taschenlampe gefunden", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { cm.setTorchMode(id, !on); on = !on }
            .onFailure { android.widget.Toast.makeText(ctx, "Taschenlampe ist gerade belegt", android.widget.Toast.LENGTH_SHORT).show() }
    }
}

/** Ein möglicher Schnellzugriff. */
class QuickDef(val id: String, val label: String, val icon: ImageVector?, val badge: String? = null)

fun quickDef(id: String): QuickDef = when {
    id == "timerX" -> QuickDef(id, "${HomeCfg.timerMin} Min.", null, "${HomeCfg.timerMin}")
    id == "timer" -> QuickDef(id, "Timer", Ic.hourglass)
    id == "stopwatch" -> QuickDef(id, "Stoppuhr", Ic.stopwatch)
    id == "workout" -> QuickDef(id, "Intervall", Ic.pulse)
    id == "calc" -> QuickDef(id, "Rechner", Ic.calc)
    id == "percent" -> QuickDef(id, "Prozent", Ic.percent)
    id == "conv" -> QuickDef(id, "Umrechner", Ic.swapH)
    id == "currency" -> QuickDef(id, "Währung", Ic.money)
    id == "breath" -> QuickDef(id, "Breath", Ic.breath)
    id == "altitude" -> QuickDef(id, "Nullpunkt", Ic.mountain)
    id == "weather" -> QuickDef(id, "Wetter", Ic.cloud)
    id == "torch" -> QuickDef(id, "Lampe", Ic.torch)
    id == "alarmNew" -> QuickDef(id, "Wecker +", Ic.alarmPlus)
    id == "world" -> QuickDef(id, "Weltzeit", Ic.globe)
    id == "compass" -> QuickDef(id, "Kompass", Ic.compass)
    id == "level" -> QuickDef(id, "Wasserwaage", Ic.level)
    id.startsWith("conv:") -> {
        val c = CATEGORIES.getOrNull(id.removePrefix("conv:").toIntOrNull() ?: -1)
        QuickDef(id, c?.name ?: "Umrechner", c?.icon ?: Ic.swapH)
    }
    else -> QuickDef(id, "–", Ic.plus)
}

val QUICK_BASE = listOf(
    "timer", "workout", "stopwatch", "breath", "altitude", "conv", "percent", "calc", "currency", "weather",
    "torch", "alarmNew", "world", "compass", "level"
)

/** Name in der Auswahlliste. */
fun pickerName(id: String): String = when (id) {
    "workout" -> "Intervall / Workout"
    "altitude" -> "Höhe · Nullpunkt"
    "torch" -> "Taschenlampe"
    "alarmNew" -> "Neuer Wecker"
    else -> quickDef(id).label
}

/** Kurzer Name auf den Mini-Knöpfen unten. */
fun dockLabel(id: String): String = when (id) {
    "workout" -> "Workout"
    else -> quickDef(id).label
}

/** Schnellzugriff ausführen. */
fun runQuick(id: String, nav: Nav, ctx: Context, store: Store) {
    fun openConv(cat: Int) {
        if (ConvState.cat != cat) {
            ConvState.cat = cat
            ConvState.from = 0
            ConvState.to = 1
        }
        nav.go(Tab.RECHNER, 2)
    }
    when {
        id == "timerX" -> {
            TimerStore.start(ctx, HomeCfg.timerMin * 60_000L, "${HomeCfg.timerMin} Minuten")
            nav.go(Tab.UHR, 2)
        }
        id == "timer" -> nav.go(Tab.UHR, 2)
        id == "stopwatch" -> nav.go(Tab.UHR, 1)
        id == "workout" -> {
            val main = store.workouts.firstOrNull { it.id == "mein" }
                ?: store.workouts.firstOrNull { !it.id.startsWith("apnea") }
                ?: store.workouts.firstOrNull()
            // erst die Startansicht zeigen – los geht es mit ▶
            if (main != null) nav.overlay = Overlay.RunWorkout(main.id, autoStart = false) else nav.go(Tab.UHR, 2)
        }
        id == "calc" -> nav.go(Tab.RECHNER, 0)
        id == "percent" -> nav.go(Tab.RECHNER, 1)
        id == "conv" -> nav.go(Tab.RECHNER, 2)
        id == "currency" -> openConv(0)
        id == "breath" -> nav.go(Tab.BREATH)
        id == "altitude" -> nav.go(Tab.HOEHE)
        id == "weather" -> nav.go(Tab.WETTER)
        id == "torch" -> Torch.toggle(ctx)
        id == "alarmNew" -> nav.overlay = Overlay.EditAlarm(null)
        id == "world" -> nav.go(Tab.UHR, 3)
        id == "compass" -> nav.overlay = Overlay.Compass
        id == "level" -> nav.overlay = Overlay.Level
        id.startsWith("conv:") -> openConv(id.removePrefix("conv:").toIntOrNull() ?: 1)
    }
}

// ------------------------------------------------------------------ Kacheln

/** Höhe kompakt: Barometer (mit Luftdruck vom Wetter) oder Geländehöhe am Standort. */
@Composable
fun AltitudeTile(nav: Nav, minHeight: androidx.compose.ui.unit.Dp) {
    val ctx = LocalContext.current
    val store = remember { Store.get(ctx) }
    val p = LocalPal.current
    var pressure by remember { mutableStateOf<Float?>(null) }
    var terrain by remember { mutableStateOf<Double?>(null) }
    var base by remember { mutableStateOf(store.getDouble("altBase", Double.NaN)) }
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = e.values[0]
                val old = pressure
                pressure = if (old == null) v else old * 0.85f + v * 0.15f
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
    LaunchedEffect(Unit) {
        terrain = runCatching { WeatherRepo.elevation(WeatherRepo.homeLat, WeatherRepo.homeLon) }.getOrNull()
    }
    val msl = WeatherRepo.home?.pressureMsl?.takeIf { !it.isNaN() }
    val baroAlt = pressure?.let { SensorManager.getAltitude((msl ?: 1013.25).toFloat(), it).toDouble() }
    val main = terrain ?: baroAlt
    val diff = if (!base.isNaN() && baroAlt != null) baroAlt - base else null

    Card(
        modifier = Modifier.heightIn(min = minHeight),
        padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        onClick = { nav.go(Tab.HOEHE) }
    ) {
        Row(Modifier.heightIn(min = minHeight - 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(p.fill.copy(alpha = if (p.dark) 0.25f else 0.45f)),
                contentAlignment = Alignment.Center
            ) { TwIcon(Ic.mountain, size = 21.dp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Höhe", color = p.sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (main != null) "${fmt(main, 0)} m" else "–",
                    style = num(30.sp, FontWeight.SemiBold).copy(lineHeight = 34.sp), color = p.ink, maxLines = 1
                )
                Text(
                    when {
                        diff != null -> "${if (diff >= 0) "+" else ""}${diff.roundToInt()} m seit Nullpunkt"
                        pressure != null -> "${pressure!!.roundToInt()} hPa Luftdruck"
                        else -> "Geländehöhe am Standort"
                    },
                    color = p.sub, fontSize = 13.sp, maxLines = 1
                )
            }
            if (baroAlt != null) {
                Text(
                    "Nullpunkt", color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(p.track)
                        .clickable {
                            base = baroAlt
                            store.putDouble("altBase", baroAlt)
                            store.putString(
                                "altBaseTime",
                                java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/** Brücke von der Rechner-Kachel zur Währungskachel. */
object CalcBridge {
    var push by mutableStateOf<String?>(null)
    /** Summe aus der Notiz für die Rechner-Kachel. */
    var toCalc by mutableStateOf<String?>(null)
}

// ------------------------------------------------------------------ Einstellungen → Startseite

@Composable
fun HomeSettingsPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { Store.get(ctx) }
    val p = LocalPal.current
    remember { HomeCfg.load(store); NavCfg.load(store); 0 }
    BackHandler { onBack() }
    var slot by remember { mutableIntStateOf(-1) }
    var addMini by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SubHeader("Startseite", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingLabel("Kacheln · halten und ziehen zum Sortieren")
            Card(padding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) { TileList(store) }

            SettingLabel("Zeit-Kachel")
            Card(padding = PaddingValues(12.dp)) {
                RowItem("Schnellzugriffe zeigen", trailing = {
                    Toggle(HomeCfg.quickOn) { HomeCfg.quickOn = it; HomeCfg.save(store) }
                })
                Text("in der Wecker-Kachel – 3 Knöpfe oder 6 in zwei Reihen", color = p.sub, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                if (HomeCfg.quickOn) {
                    Segmented(listOf("3 Knöpfe", "6 Knöpfe"), if (HomeCfg.quickCount == 6) 1 else 0, { HomeCfg.quickCount = if (it == 1) 6 else 3; HomeCfg.save(store) })
                    Spacer(Modifier.height(10.dp))
                    HomeCfg.quick.take(HomeCfg.quickCount).chunked(3).forEachIndexed { r, row ->
                        if (r > 0) Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEachIndexed { j, id ->
                                val i = r * 3 + j
                                val d = quickDef(id)
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(p.track.copy(alpha = 0.55f))
                                        .clickable { slot = i }
                                        .padding(vertical = 9.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    QuickBadge(d, 30.dp)
                                    Spacer(Modifier.height(5.dp))
                                    FitText(d.label, p.ink, androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), min = 8f)
                                }
                            }
                        }
                    }
                }
                if (HomeCfg.quickOn) Text("Antippen zum Ändern", color = p.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }

            SettingLabel("Zweite Stadt")
            Card(padding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)) { SecondCityPicker(store) }
            Text(
                "Steht klein neben dem Datum und unter jedem Wecker.",
                color = p.sub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
            )

            SettingLabel("Untere Leiste")
            Card(padding = PaddingValues(12.dp)) {
                val modes = listOf(NavCfg.TABS, NavCfg.MINI, NavCfg.OFF)
                Segmented(listOf("Bereiche", "Mini-Knöpfe", "Aus"), modes.indexOf(NavCfg.mode).coerceAtLeast(0), { NavCfg.setMode(store, modes[it]) })
                Spacer(Modifier.height(6.dp))
                when (NavCfg.mode) {
                    NavCfg.TABS -> de.taschenwerk.app.Tab.entries.forEachIndexed { i, t ->
                        if (i > 0) Divider()
                        RowItem(t.label, trailing = {
                            if (t == de.taschenwerk.app.Tab.START) Text("immer", color = p.muted, fontSize = 13.sp)
                            else Toggle(t.name !in NavCfg.hidden) { on -> NavCfg.set(store, t, on) }
                        })
                    }
                    NavCfg.MINI -> {
                        MiniList(store)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { addMini = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TwIcon(Ic.plus, tint = p.accent, size = 18.dp)
                            Text("Knopf hinzufügen", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                    else -> Text(
                        "Unten steht nichts. Alle Bereiche öffnest du über ihre Kachel (kleiner Pfeil ↗), zurück mit ← oder der Zurück-Geste.",
                        color = p.sub, fontSize = 13.sp, modifier = Modifier.padding(4.dp)
                    )
                }
            }
            Text(
                when (NavCfg.mode) {
                    NavCfg.TABS -> "Ausgeblendete Bereiche erreichst du weiter über ihre Kachel auf der Startseite."
                    NavCfg.MINI -> "Halten und ziehen zum Sortieren. Mehr als vier Knöpfe: unten seitlich wischen."
                    else -> ""
                },
                color = p.sub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (addMini) AddMiniDialog(store) { addMini = false }

    if (slot >= 0) {
        AlertDialog(
            onDismissRequest = { slot = -1 },
            containerColor = p.card,
            title = { Text("Schnellzugriff ${slot + 1}", color = p.ink) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    fun pick(id: String) {
                        HomeCfg.quick = HomeCfg.quick.toMutableList().also { it[slot] = id }
                        HomeCfg.save(store)
                        slot = -1
                    }
                    QUICK_BASE.forEach { id ->
                        val d = quickDef(id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { pick(id) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickBadge(d, 30.dp)
                            Text(
                                pickerName(id), color = p.ink, fontSize = 15.sp,
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .weight(1f)
                            )
                            if (HomeCfg.quick.getOrNull(slot) == id) TwIcon(Ic.check, tint = p.ink, size = 18.dp)
                        }
                    }
                    Text("Umrechner direkt öffnen", color = p.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CATEGORIES.forEachIndexed { i, c ->
                            if (i == 0) return@forEachIndexed
                            val id = "conv:$i"
                            val sel = HomeCfg.quick.getOrNull(slot) == id
                            Text(
                                c.name, color = if (sel) p.onFill else p.ink, fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (sel) p.fill else p.track)
                                    .clickable { pick(id) }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton({ slot = -1 }) { Text("Schließen", color = p.sub) } }
        )
    }
}

/** Auswahl eines Knopfs für die untere Leiste. */
@Composable
private fun AddMiniDialog(store: Store, onClose: () -> Unit) {
    val p = LocalPal.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = p.card,
        title = { Text("Knopf hinzufügen", color = p.ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                QUICK_BASE.forEach { id ->
                    val d = quickDef(id)
                    val have = id in NavCfg.mini
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                NavCfg.setMini(store, if (have) NavCfg.mini - id else NavCfg.mini + id)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickBadge(d, 30.dp)
                        Text(pickerName(id), color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp).weight(1f))
                        if (have) TwIcon(Ic.check, tint = p.ink, size = 18.dp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Fertig", color = p.sub) } }
    )
}

/** Mini-Knöpfe der unteren Leiste: halten und ziehen zum Sortieren, Mülleimer zum Entfernen. */
@Composable
private fun MiniList(store: Store) {
    val p = LocalPal.current
    val rowH = 44.dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragOff by remember { mutableFloatStateOf(0f) }
    Column {
        NavCfg.mini.forEach { id ->
            val dragging = dragId == id
            val d = quickDef(id)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(rowH)
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragging) dragOff else 0f
                        shadowElevation = if (dragging) 8f else 0f
                    }
                    .background(if (dragging) p.card else androidx.compose.ui.graphics.Color.Transparent)
                    .pointerInput(id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = id; dragOff = 0f },
                            onDrag = { change, dd ->
                                change.consume()
                                dragOff += dd.y
                                val list = NavCfg.mini
                                val from = list.indexOf(id)
                                val to = (from + (dragOff / rowPx).roundToInt()).coerceIn(0, list.lastIndex)
                                if (to != from && from >= 0) {
                                    NavCfg.mini = list.toMutableList().apply { add(to, removeAt(from)) }
                                    dragOff -= (to - from) * rowPx
                                }
                            },
                            onDragEnd = { dragId = null; dragOff = 0f; NavCfg.setMini(store, NavCfg.mini) },
                            onDragCancel = { dragId = null; dragOff = 0f; NavCfg.setMini(store, NavCfg.mini) }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                TwIcon(Ic.grip, tint = p.muted, size = 18.dp)
                Spacer(Modifier.width(10.dp))
                if (d.icon != null) TwIcon(d.icon, tint = p.sub, size = 18.dp)
                Text(dockLabel(id), color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp).weight(1f))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { NavCfg.setMini(store, NavCfg.mini - id) },
                    contentAlignment = Alignment.Center
                ) { TwIcon(Ic.trash, tint = p.muted, size = 18.dp, desc = "Entfernen") }
            }
        }
        if (NavCfg.mini.isEmpty()) Text("Noch keine Knöpfe", color = p.sub, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
    }
}

/** Liste der Kacheln: Schalter an/aus, Reihenfolge durch langes Drücken und Ziehen. */
@Composable
private fun TileList(store: Store) {
    val p = LocalPal.current
    val rowH = 50.dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragOff by remember { mutableFloatStateOf(0f) }
    Column {
        HomeCfg.tiles.forEachIndexed { i, (id, on) ->
            val dragging = dragId == id
            Column(
                Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragging) dragOff else 0f
                        shadowElevation = if (dragging) 8f else 0f
                    }
                    .background(if (dragging) p.card else androidx.compose.ui.graphics.Color.Transparent)
                    .pointerInput(id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragId = id; dragOff = 0f },
                            onDrag = { change, d ->
                                change.consume()
                                dragOff += d.y
                                val list = HomeCfg.tiles
                                val from = list.indexOfFirst { it.first == id }
                                val to = (from + (dragOff / rowPx).roundToInt()).coerceIn(0, list.lastIndex)
                                if (to != from) {
                                    HomeCfg.tiles = list.toMutableList().apply { add(to, removeAt(from)) }
                                    dragOff -= (to - from) * rowPx
                                }
                            },
                            onDragEnd = { dragId = null; dragOff = 0f; HomeCfg.save(store) },
                            onDragCancel = { dragId = null; dragOff = 0f; HomeCfg.save(store) }
                        )
                    }
            ) {
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().height(rowH - 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    TwIcon(Ic.grip, tint = p.muted, size = 18.dp)
                    Spacer(Modifier.width(10.dp))
                    TwIcon(HomeCfg.tileIcon(id), tint = p.sub, size = 19.dp)
                    Text(HomeCfg.tileName(id), color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp).weight(1f))
                    Toggle(on) { v ->
                        HomeCfg.tiles = HomeCfg.tiles.map { if (it.first == id) id to v else it }
                        HomeCfg.save(store)
                    }
                }
            }
        }
    }
}

@Composable
fun QuickBadge(d: QuickDef, size: androidx.compose.ui.unit.Dp) {
    val p = LocalPal.current
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(p.fill.copy(alpha = if (p.dark) 0.25f else 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        if (d.icon != null) TwIcon(d.icon, size = size * 0.56f)
        else Text(d.badge ?: "", style = num(if (size > 32.dp) 14.sp else 12.sp, FontWeight.Bold), color = p.ink)
    }
}

@Composable
private fun SettingLabel(s: String) {
    Text(
        s, color = LocalPal.current.sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp)
    )
}
