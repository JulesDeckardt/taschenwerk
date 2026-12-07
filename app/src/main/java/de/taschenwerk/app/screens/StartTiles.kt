package de.taschenwerk.app.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.taschenwerk.app.Nav
import de.taschenwerk.app.Overlay
import de.taschenwerk.app.Tab
import de.taschenwerk.app.alarm.AlarmScheduler
import de.taschenwerk.app.alarm.TimerStore
import de.taschenwerk.app.data.Alarm
import de.taschenwerk.app.data.Loc
import de.taschenwerk.app.data.Store
import de.taschenwerk.app.data.WeatherRepo
import de.taschenwerk.app.data.sunHours
import de.taschenwerk.app.ui.Card
import de.taschenwerk.app.ui.Ic
import de.taschenwerk.app.ui.LocalPal
import de.taschenwerk.app.ui.Toggle
import de.taschenwerk.app.ui.TwIcon
import de.taschenwerk.app.ui.num
import de.taschenwerk.app.util.fmt
import de.taschenwerk.app.util.two
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.roundToInt

// ------------------------------------------------------------------ Zweite Stadt

/** Zone der zweiten Stadt (Einstellungen → Startseite), Standard Berlin. */
fun secondZone(store: Store): String = store.getString("clock2Zone") ?: "Europe/Berlin"

/** Name der zweiten Stadt, wie in den Einstellungen gewählt (z. B. „Bangkok“). */
fun secondName(store: Store): String = store.getString("clock2Name") ?: shortCity(secondZone(store))

/** Kurzer Städtename für eine Zeitzone („Mexiko-Stadt“ → „Mexiko“). */
fun shortCity(zone: String): String = cityForZone(zone).removeSuffix("-Stadt")

/** Uhrzeit eines Zeitpunkts in der zweiten Stadt. */
fun secondTime(store: Store, t: ZonedDateTime): ZonedDateTime =
    runCatching { t.withZoneSameInstant(ZoneId.of(secondZone(store))) }.getOrDefault(t)

/** z. B. „Berlin 14:30“ für den nächsten Klingeltermin eines Weckers. */
fun alarmSecondText(store: Store, a: Alarm): String {
    val t = secondTime(store, AlarmScheduler.nextTrigger(a))
    return "${secondName(store)} ${two(t.hour)}:${two(t.minute)}"
}

// ------------------------------------------------------------------ Bausteine

/** Kacheln zeigen einen kleinen Pfeil, wenn die untere Leiste keine Bereiche zeigt. */
val showOpenArrows: Boolean get() = NavCfg.mode != NavCfg.TABS

/** Kleiner Pfeil oben rechts in der Kachel-Ecke: „antippen öffnet den ganzen Bereich“. */
@Composable
fun BoxScope.OpenArrow() {
    if (!showOpenArrows) return
    TwIcon(
        Ic.openArrow, tint = LocalPal.current.muted, size = 14.dp,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 6.dp, end = 7.dp)
    )
}

/** Trennlinie über die ganze Kachelbreite (über den Innenabstand hinaus). */
@Composable
fun BleedDivider(side: Dp, vertical: Dp) {
    val p = LocalPal.current
    Box(
        Modifier
            .padding(vertical = vertical)
            .layout { m, c ->
                val extra = side.roundToPx() * 2
                val w = c.maxWidth + extra
                val pl = m.measure(Constraints.fixed(w, 1.dp.roundToPx().coerceAtLeast(1)))
                layout(c.maxWidth, pl.height) { pl.place(-side.roundToPx(), 0) }
            }
            .background(p.line)
    )
}

/**
 * Reihe, in der jeder Knopf so breit ist wie sein Inhalt und der übrige Platz gleichmäßig verteilt wird –
 * so hat jeder Knopf links und rechts gleich viel Luft. Reicht der Platz nicht, wird gleichmäßig gestaucht.
 */
@Composable
fun EqualPadRow(gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { ms, c ->
        val g = gap.roundToPx()
        val n = ms.size
        if (n == 0) return@Layout layout(c.maxWidth, 0) {}
        val natural = ms.map { it.maxIntrinsicWidth(c.maxHeight.coerceAtMost(10_000)) }
        val avail = c.maxWidth - g * (n - 1)
        val sum = natural.sum()
        val widths = if (sum <= avail) {
            val extra = (avail - sum) / n
            natural.mapIndexed { i, w -> w + extra + if (i == n - 1) (avail - sum) - extra * n else 0 }
        } else natural.map { (it.toLong() * avail / sum).toInt() }
        val ps = ms.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(widths[i].coerceAtLeast(0))) }
        val h = ps.maxOf { it.height }
        layout(c.maxWidth, h) {
            var x = 0
            ps.forEach { p -> p.place(x, (h - p.height) / 2); x += p.width + g }
        }
    }
}

private fun clockText(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "$h:${two(m.toInt())}:${two(s.toInt())}" else "${two(m.toInt())}:${two(s.toInt())}"
}

/** Laufende Zeit für Timer und Stoppuhr (null = läuft nicht). Liest [tick], damit die Anzeige mitläuft. */
fun liveTime(id: String, tick: Long): String? {
    val nowMs = if (tick >= 0L) System.currentTimeMillis() else 0L
    return when {
        id == "timer" && TimerStore.running -> clockText(TimerStore.endAt - nowMs + 999)
        id == "timer" && TimerStore.paused -> clockText(TimerStore.pausedLeft + 999)
        id == "stopwatch" && (Stopwatch.running || Stopwatch.acc > 0L) -> clockText(Stopwatch.elapsed())
        else -> null
    }
}

/** Tick alle 250 ms, solange Timer oder Stoppuhr laufen. */
@Composable
fun rememberLiveTick(): Long {
    val ctx = LocalContext.current
    remember { TimerStore.load(ctx); Stopwatch.load(Store.get(ctx)); 0 }
    val live = TimerStore.running || TimerStore.paused || Stopwatch.running || Stopwatch.acc > 0L
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(live) {
        while (live) {
            tick = SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    return tick
}

// ------------------------------------------------------------------ Kopf: Datum + Uhrzeiten (+ Wetter)

private object HomeAlt {
    var key = ""
    var value: Double? = null
}

/** Geländehöhe am Wetter-Ort (einmal pro Ort geladen und gemerkt). */
@Composable
fun rememberHomeAltitude(store: Store): Double? {
    val lat = WeatherRepo.homeLat
    val lon = WeatherRepo.homeLon
    val k = "%.3f,%.3f".format(Locale.US, lat, lon)
    var alt by remember(k) {
        mutableStateOf(
            if (HomeAlt.key == k) HomeAlt.value
            else if (store.getString("homeAltKey") == k) store.getDouble("homeAlt", Double.NaN).takeIf { !it.isNaN() }
            else null
        )
    }
    LaunchedEffect(k) {
        if (alt == null || HomeAlt.key != k) {
            WeatherRepo.elevation(lat, lon)?.let {
                alt = it
                HomeAlt.key = k
                HomeAlt.value = it
                store.putString("homeAltKey", k)
                store.putDouble("homeAlt", it)
            }
        }
    }
    return alt
}

/** Datum frei oben (ohne Kachel): „Mo, 9. Nov  KW 46 ⊕ Berlin 01:46“, rechts ⋮ für die Einstellungen. */
@Composable
fun DateHeader(nav: Nav) {
    val ctx = LocalContext.current
    val store = remember { Store.get(ctx) }
    val p = LocalPal.current
    val now by rememberNow(1000)
    val there = secondTime(store, ZonedDateTime.now())
    val wd = now.format(DateTimeFormatter.ofPattern("EE", Locale.GERMAN)).removeSuffix(".")
    val mon = now.format(DateTimeFormatter.ofPattern("MMM", Locale.GERMAN)).removeSuffix(".")
    // KW, Erdsymbol und Uhrzeit der zweiten Stadt als ein Text – so sitzt alles exakt auf derselben Grundlinie
    val info = androidx.compose.ui.text.buildAnnotatedString {
        append("KW ${now.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}  ")
        appendInlineContent("globe", "·")
        // lange Städtenamen kürzen, damit die Uhrzeit nie wegfällt
        val n = secondName(store).let { if (it.length > 10) it.take(9).trimEnd() + "…" else it }
        append("  $n ${two(there.hour)}:${two(there.minute)}")
    }
    val inline = mapOf(
        "globe" to androidx.compose.foundation.text.InlineTextContent(
            androidx.compose.ui.text.Placeholder(13.sp, 13.sp, androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter)
        ) { TwIcon(Ic.globe, tint = p.sub, modifier = Modifier.fillMaxSize()) }
    )
    // Kopfzeile wächst mit der Systemschrift nur bis 115 %, damit die Berlin-Zeit immer daneben passt
    val d0 = androidx.compose.ui.platform.LocalDensity.current
    val capped = androidx.compose.ui.unit.Density(d0.density, d0.fontScale.coerceAtMost(1.15f))
    var infoSize by remember(info.text) { mutableStateOf(13f) }
    var infoReady by remember(info.text) { mutableStateOf(false) }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides capped) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f)) {
            Text(
                "$wd, ${now.dayOfMonth}. $mon", color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline()
            )
            Spacer(Modifier.width(10.dp))
            // schrumpft bei Platzmangel (bis 10 sp), erst danach „…“
            val atMin = infoSize <= 10f
            Text(
                info, color = p.sub, fontSize = infoSize.sp, inlineContent = inline,
                maxLines = 1, softWrap = atMin, overflow = if (atMin) TextOverflow.Ellipsis else TextOverflow.Clip,
                onTextLayout = { r ->
                    if (r.didOverflowWidth && infoSize > 10f) infoSize = (infoSize * 0.92f).coerceAtLeast(10f) else infoReady = true
                },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .alignByBaseline()
                    .drawWithContent { if (infoReady) drawContent() }
            )
        }
        Box(
            Modifier
                .offset(x = 8.dp)
                .size(width = 36.dp, height = 40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { nav.overlay = Overlay.Settings },
            contentAlignment = Alignment.Center
        ) { TwIcon(Ic.more, size = 20.dp, desc = "Einstellungen") }
    }
    }
}

/**
 * Text in einer Zeile, der bei Platzmangel automatisch kleiner wird statt abgeschnitten zu werden
 * (z. B. bei großer Systemschrift). Wird erst gezeichnet, wenn er passt.
 */
@Composable
fun FitText(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    min: Float = 8f
) {
    val base = style.fontSize
    var cur by remember(text, base) { mutableStateOf(base) }
    var ready by remember(text, base) { mutableStateOf(false) }
    // Am Minimum angekommen: lieber mit „…“ kürzen als abschneiden
    val atMin = cur.value <= min
    Text(
        text, color = color, style = style.copy(fontSize = cur), maxLines = 1, softWrap = atMin,
        overflow = if (atMin) TextOverflow.Ellipsis else TextOverflow.Clip,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.didOverflowWidth && cur.value > min) cur = (cur.value * 0.92f).coerceAtLeast(min).sp
            else ready = true
        }
    )
}

@Composable
private fun Metric(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, value: String, unit: String, onClick: (() -> Unit)? = null) {
    val p = LocalPal.current
    var m = Modifier
        .fillMaxWidth()
        .heightIn(min = 22.dp)
    if (onClick != null) m = m
        .clip(RoundedCornerShape(6.dp))
        .clickable { onClick() }
    Row(m, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) { TwIcon(icon, size = 15.dp, tint = tint) }
        Spacer(Modifier.width(8.dp))
        FitText(value, p.ink, num(14.sp, FontWeight.SemiBold), min = 9f)
        if (unit.isNotEmpty()) {
            Spacer(Modifier.width(5.dp))
            // Einheit schrumpft bei Platzmangel, statt abgeschnitten zu werden
            FitText(unit, p.sub, androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp), Modifier.weight(1f, fill = false), min = 7f)
        }
    }
}

/** Wetter: links Symbol + Temperatur, darunter klein der Ort; rechts Höhe, Sonne, Taupunkt. Beide Hälften gleich breit. */
@Composable
private fun WeatherBlock(nav: Nav, store: Store, askLocation: () -> Unit, big: Int = 46) {
    val ctx = LocalContext.current
    val p = LocalPal.current
    val w = WeatherRepo.home
    val alt = rememberHomeAltitude(store)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { nav.go(Tab.WETTER) }
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                // Ortszeile genau so breit wie Wolke + Temperatur: oben bündig mit „Höhe“, unten mit „Taupunkt“
                WidthOfFirst(Modifier.fillMaxHeight()) {
                    Row(Modifier.heightIn(min = big.dp), verticalAlignment = Alignment.CenterVertically) {
                        TwIcon(
                            if (w != null) w.look.icon else Ic.cloudSun, size = big.dp,
                            tint = if (w != null) weatherTint(w.look.tint, w.day) else p.fill
                        )
                        Spacer(Modifier.width(8.dp))
                        FitText(
                            if (w != null) "${w.temp.roundToInt()}°" else "–", p.ink,
                            num(big.sp, FontWeight.SemiBold).copy(lineHeight = big.sp), min = 20f
                        )
                    }
                    Row(Modifier.heightIn(min = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        TwIcon(Ic.pin, size = 13.dp, tint = p.sub)
                        Spacer(Modifier.width(4.dp))
                        FitText(
                            when {
                                WeatherRepo.homeName.isNotBlank() -> WeatherRepo.homeName
                                WeatherRepo.loading -> "Wird geladen …"
                                else -> "–"
                            },
                            p.sub, androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp), Modifier.weight(1f, fill = false), min = 7f
                        )
                    }
                }
            }
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(p.line)
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Metric(Ic.mountain, p.sub, if (alt != null) "${fmt(alt, 0)} m" else "–", "") { nav.go(Tab.HOEHE) }
                Metric(Ic.sun, p.accent, if (w != null) "${sunHours(w.sunH)} Std." else "–", "Sonne")
                Metric(Ic.droplet, p.fill, if (w != null && !w.dew.isNaN()) "${w.dew.roundToInt()}°" else "–", "Taupunkt")
            }
        }
        if (!Loc.hasPermission(ctx)) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Standort erlauben", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { askLocation() }
            )
        } else if (w == null && !WeatherRepo.loading && WeatherRepo.error != null) {
            Spacer(Modifier.height(6.dp))
            Text(WeatherRepo.error ?: "", color = p.sub, fontSize = 12.sp)
        }
    }
}

/** Erstes Kind bestimmt die Breite, das zweite bekommt genau diese Breite; erstes oben, zweites unten. */
@Composable
private fun WidthOfFirst(modifier: Modifier, content: @Composable () -> Unit) {
    val policy = remember {
        object : androidx.compose.ui.layout.MeasurePolicy {
            override fun androidx.compose.ui.layout.MeasureScope.measure(
                measurables: List<androidx.compose.ui.layout.Measurable>, constraints: Constraints
            ): androidx.compose.ui.layout.MeasureResult {
                val first = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
                val second = measurables[1].measure(Constraints.fixedWidth(first.width))
                val h = maxOf(constraints.minHeight, first.height + second.height)
                return layout(first.width, h) { first.place(0, 0); second.place(0, h - second.height) }
            }

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int
            ) = measurables.sumOf { it.minIntrinsicHeight(width) }

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int
            ) = measurables.sumOf { it.maxIntrinsicHeight(width) }

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int
            ) = measurables[0].minIntrinsicWidth(height)

            override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int
            ) = measurables[0].maxIntrinsicWidth(height)
        }
    }
    Layout(content, modifier, policy)
}

/**
 * Kopf-Kachel (14.0, Entwurf „F“): links „So 6. Dezember“ (Wochentag gelb) und darunter „KW 49 ⊕ Berlin 02:27“,
 * rechts Wetter-Symbol + Temperatur und darunter der Ort (rechtsbündig unter dem „°“), ⋮ ganz rechts;
 * Trennlinie; darunter Höhe · Sonne · Taupunkt in einer Reihe.
 */
@Composable
fun HeadWeatherTile(nav: Nav, store: Store, askLocation: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPal.current
    val now by rememberNow(1000)
    val there = secondTime(store, ZonedDateTime.now())
    val wd = now.format(DateTimeFormatter.ofPattern("EE", Locale.GERMAN)).removeSuffix(".")
    val mon = now.format(DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN))
    val w = WeatherRepo.home
    val alt = rememberHomeAltitude(store)
    val d0 = androidx.compose.ui.platform.LocalDensity.current
    Card(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 12.dp)) {
        // Kopf wächst mit der Systemschrift nur bis 115 %, damit alles in einer Zeile bleibt
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d0.density, d0.fontScale.coerceAtMost(1.15f))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Zeile 1: Datum links, Symbol + Temperatur rechts
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var headSize by remember(wd, mon) { mutableStateOf(22f) }
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = p.accent)); append(wd); pop()
                                append(" ${now.dayOfMonth}. $mon")
                            },
                            color = p.ink, fontSize = headSize.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f),
                            // lange Monate (September) schrumpfen statt abgeschnitten zu werden
                            onTextLayout = { r -> if (r.didOverflowWidth && headSize > 14f) headSize *= 0.95f }
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { nav.go(Tab.WETTER) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TwIcon(
                                if (w != null) w.look.icon else Ic.cloudSun, size = 30.dp,
                                tint = if (w != null) weatherTint(w.look.tint, w.day) else p.fill
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (w != null) "${w.temp.roundToInt()}°" else "–", color = p.ink,
                                style = num(30.sp, FontWeight.SemiBold).copy(lineHeight = 30.sp), maxLines = 1, softWrap = false
                            )
                        }
                    }
                    // Zeile 2: KW + zweite Stadt links, Ort rechts (bündig unter dem „°“)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically) {
                            Text("KW ${now.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}", color = p.sub, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            Spacer(Modifier.width(5.dp))
                            TwIcon(Ic.globe, tint = p.muted, size = 12.dp)
                            Spacer(Modifier.width(5.dp))
                            FitText(
                                "${secondName(store)} ${two(there.hour)}:${two(there.minute)}", p.sub,
                                androidx.compose.ui.text.TextStyle(fontSize = 12.sp), Modifier.weight(1f, fill = false), min = 8f
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .weight(1f, fill = false)
                                .clickable { nav.go(Tab.WETTER) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TwIcon(Ic.pin, size = 11.dp, tint = p.sub)
                            Spacer(Modifier.width(3.dp))
                            FitText(
                                when {
                                    WeatherRepo.homeName.isNotBlank() -> WeatherRepo.homeName
                                    WeatherRepo.loading -> "Wird geladen …"
                                    else -> "–"
                                },
                                p.sub, androidx.compose.ui.text.TextStyle(fontSize = 11.5.sp), Modifier.weight(1f, fill = false), min = 8f
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .size(width = 32.dp, height = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { nav.overlay = Overlay.Settings },
                    contentAlignment = Alignment.Center
                ) { TwIcon(Ic.more, size = 20.dp, desc = "Einstellungen") }
            }
            BleedDivider(16.dp, 11.dp)
            // Höhe · Sonne · Taupunkt nebeneinander
            Row(
                Modifier
                    .padding(end = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { nav.go(Tab.WETTER) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineMetric(Ic.mountain, p.sub, if (alt != null) "${fmt(alt, 0)} m" else "–", "", Modifier.weight(1f, fill = false)) { nav.go(Tab.HOEHE) }
                Spacer(Modifier.width(8.dp))
                InlineMetric(Ic.sun, p.accent, if (w != null) "${sunHours(w.sunH)} Std." else "–", "Sonne", Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                InlineMetric(Ic.droplet, p.fill, if (w != null && !w.dew.isNaN()) "${w.dew.roundToInt()}°" else "–", "Taupunkt", Modifier.weight(1f, fill = false))
            }
        }
        if (!Loc.hasPermission(ctx)) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Standort erlauben", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { askLocation() }
            )
        } else if (w == null && !WeatherRepo.loading && WeatherRepo.error != null) {
            Spacer(Modifier.height(6.dp))
            Text(WeatherRepo.error ?: "", color = p.sub, fontSize = 12.sp)
        }
    }
}

/** Ein Wert der Kopf-Kachel in einer Reihe: Symbol, Wert fett, Einheit grau – schrumpft statt abgeschnitten zu werden. */
@Composable
private fun InlineMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color,
    value: String, unit: String, modifier: Modifier, onClick: (() -> Unit)? = null
) {
    val p = LocalPal.current
    var m = modifier.heightIn(min = 22.dp)
    if (onClick != null) m = m.clip(RoundedCornerShape(6.dp)).clickable { onClick() }
    Row(m, verticalAlignment = Alignment.CenterVertically) {
        TwIcon(icon, size = 14.dp, tint = tint)
        Spacer(Modifier.width(5.dp))
        FitText(value, p.ink, num(13.sp, FontWeight.SemiBold), min = 8f)
        if (unit.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            FitText(unit, p.sub, androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp), Modifier.weight(1f, fill = false), min = 7f)
        }
    }
}

/** Wetter-Kachel: Symbol + Temperatur + Ort links, Höhe/Sonne/Taupunkt rechts. */
@Composable
fun WeatherTile(nav: Nav, store: Store, askLocation: () -> Unit) {
    Box {
        Card(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
            WeatherBlock(nav, store, askLocation)
        }
        OpenArrow()
    }
}

// ------------------------------------------------------------------ Uhr-Kachel: Wecker + Schnellzugriffe

@Composable
private fun RowScope.HeadCell(t: String, w: Float) {
    Box(Modifier.weight(w).padding(end = 6.dp), contentAlignment = Alignment.CenterStart) {
        FitText(t, LocalPal.current.sub, androidx.compose.ui.text.TextStyle(fontSize = 11.sp), min = 8f)
    }
}

@Composable
private fun RowScope.TimeCell(t: String, c: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(end = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        FitText(t, c, num(21.sp, FontWeight.SemiBold), min = 12f)
    }
}

@Composable
private fun RowScope.CityCell(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String) {
    val p = LocalPal.current
    Row(
        Modifier
            .weight(1.1f)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TwIcon(icon, size = 14.dp, tint = p.sub)
        Spacer(Modifier.width(6.dp))
        FitText(name, p.sub, androidx.compose.ui.text.TextStyle(fontSize = 13.sp), Modifier.weight(1f, fill = false), min = 9f)
    }
}

/**
 * Wecker-Kachel: klein „Wecker · Mexiko“, groß die Weckzeit, klein darunter dieselbe Zeit in der zweiten Stadt;
 * rechts der Schalter, darunter die Schnellzugriffe. „Klingelt in …“ steht nur beim Wecker stellen.
 */
@Composable
fun TimeTile(nav: Nav, store: Store) {
    val ctx = LocalContext.current
    val p = LocalPal.current
    // Startwecker (unter Uhr → Wecker wählbar), sonst automatisch der nächste
    val homeId = store.getLong("homeAlarm", -1L).toInt()
    val next = store.alarms.firstOrNull { it.id == homeId }
        ?: store.alarms.filter { it.enabled }.minByOrNull { AlarmScheduler.nextTrigger(it).toEpochSecond() }
        ?: store.alarms.firstOrNull()
    val on = next?.enabled == true
    Box {
        // Kompakt (14.0): Weckzeit links, daneben klein „Wecker · Ort“ und die zweite Stadt, Schalter rechts
        Card(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { nav.overlay = Overlay.EditAlarm(next?.id) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (next == null) {
                        Text("Noch kein Wecker – tippen zum Anlegen", color = p.ink, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        Text(
                            "${two(next.hour)}:${two(next.minute)}", color = if (on) p.ink else p.muted,
                            style = num(34.sp, FontWeight.SemiBold).copy(lineHeight = 38.sp), maxLines = 1, softWrap = false
                        )
                        Spacer(Modifier.width(12.dp))
                        val there = secondTime(store, AlarmScheduler.nextTrigger(next))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TwIcon(Ic.alarm, size = 13.dp, tint = p.sub)
                                Spacer(Modifier.width(5.dp))
                                FitText("Wecker · ${shortCity(ZoneId.systemDefault().id)}", p.sub, androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp), Modifier.weight(1f, fill = false), min = 8f)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TwIcon(Ic.globe, size = 13.dp, tint = p.sub)
                                Spacer(Modifier.width(5.dp))
                                FitText(secondName(store), p.sub, androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp), Modifier.weight(1f, fill = false), min = 8f)
                                Spacer(Modifier.width(5.dp))
                                FitText("${two(there.hour)}:${two(there.minute)}", if (on) p.sub else p.muted, num(13.sp, FontWeight.SemiBold), min = 8f)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.padding(end = if (showOpenArrows) 8.dp else 0.dp)) {
                    if (next != null) Toggle(next.enabled) { v ->
                        val na = next.copy(enabled = v)
                        store.upsertAlarm(na)
                        AlarmScheduler.schedule(ctx, na)
                    } else Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.track)
                            .clickable { nav.overlay = Overlay.EditAlarm(null) },
                        contentAlignment = Alignment.Center
                    ) { TwIcon(Ic.plus, size = 18.dp, desc = "Wecker anlegen") }
                }
            }
            if (HomeCfg.quickOn && HomeCfg.quick.isNotEmpty()) {
                BleedDivider(16.dp, 11.dp)
                QuickRow(nav, store)
            }
        }
        OpenArrow()
    }
}

// ------------------------------------------------------------------ Zweite Stadt wählen (Einstellungen)

data class CityHit(val name: String, val zone: String)

/** Alle Städte: deutsche Namen aus der Städteliste, dazu alle Zeitzonen-Städte. */
val ALL_CITY_HITS: List<CityHit> by lazy {
    val de = CITIES.map { CityHit(it.first, it.second) }
    val known = de.map { it.name.lowercase() }.toMutableSet()
    val extra = ZoneId.getAvailableZoneIds()
        .filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
        .mapNotNull { z ->
            val n = z.substringAfterLast('/').replace('_', ' ')
            if (known.add(n.lowercase())) CityHit(n, z) else null
        }
    de + extra
}

/** Land einer Zeitzone auf Deutsch, z. B. „Thailand“. */
fun zoneCountry(zone: String): String =
    runCatching { android.icu.util.TimeZone.getRegion(zone) }.getOrNull()
        ?.takeIf { it.length == 2 && it != "001" }
        ?.let { Locale("", it).getDisplayCountry(Locale.GERMAN) }
        ?: zone.substringBefore('/')

/** Zeitabstand zur eigenen Zeitzone, z. B. „+13 Std.“, „+11½ Std.“, „gleich“. */
fun zoneDiff(zone: String): String {
    val now = java.time.Instant.now()
    val here = ZoneId.systemDefault().rules.getOffset(now).totalSeconds
    val there = runCatching { ZoneId.of(zone).rules.getOffset(now).totalSeconds }.getOrDefault(here)
    val d = there - here
    if (d == 0) return "gleich"
    val sign = if (d > 0) "+" else "−"
    val a = kotlin.math.abs(d)
    val h = a / 3600
    val m = (a % 3600) / 60
    val frac = when (m) { 0 -> ""; 30 -> "½"; 45 -> "¾"; 15 -> "¼"; else -> ":${two(m)}" }
    return "$sign$h$frac Std."
}

@Composable
fun SecondCityPicker(store: Store) {
    val p = LocalPal.current
    var zone by remember { mutableStateOf(secondZone(store)) }
    var name by remember { mutableStateOf(secondName(store)) }
    var q by remember { mutableStateOf("") }
    fun recent(): List<CityHit> = (store.getString("clock2Recent") ?: "Berlin;Europe/Berlin")
        .split("|").mapNotNull { e -> e.split(";").takeIf { it.size == 2 }?.let { CityHit(it[0], it[1]) } }
    var rec by remember { mutableStateOf(recent()) }
    fun choose(h: CityHit) {
        zone = h.zone
        name = h.name
        store.putString("clock2Zone", h.zone)
        store.putString("clock2Name", h.name)
        val list = (listOf(h) + rec).distinctBy { it.name + it.zone }.take(5)
        store.putString("clock2Recent", list.joinToString("|") { "${it.name};${it.zone}" })
        rec = list
        q = ""
    }

    @Composable
    fun hitRow(h: CityHit) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { choose(h) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(h.name, color = p.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(zoneCountry(h.zone), color = p.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(zoneDiff(h.zone), color = p.sub, fontSize = 13.sp, maxLines = 1)
            if (h.zone == zone && h.name == name) {
                Spacer(Modifier.width(10.dp))
                TwIcon(Ic.check, tint = p.ink, size = 18.dp)
            }
        }
    }

    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(p.bg)
            .border(if (q.isNotEmpty()) 2.dp else 1.dp, if (q.isNotEmpty()) p.accent else p.line, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TwIcon(Ic.globe, tint = p.sub, size = 17.dp)
        Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = q, onValueChange = { q = it.replace("\n", "") }, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = p.ink, fontSize = 15.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(p.ink),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (q.isEmpty()) Text("Stadt suchen", color = p.muted, fontSize = 15.sp, maxLines = 1)
                    inner()
                }
            }
        )
    }
    if (q.trim().length >= 2) {
        val t = q.trim().lowercase()
        val hits = ALL_CITY_HITS.filter { it.name.lowercase().contains(t) }
            .sortedBy { if (it.name.lowercase().startsWith(t)) 0 else 1 }
            .take(8)
        Text("Treffer", color = p.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        if (hits.isEmpty()) Text("Keine Stadt gefunden", color = p.sub, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
        hits.forEachIndexed { i, h -> if (i > 0) de.taschenwerk.app.ui.Divider(); hitRow(h) }
    }
    Text("Zuletzt", color = p.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
    val shown = (listOf(CityHit(name, zone)) + rec).distinctBy { it.name + it.zone }
    shown.forEachIndexed { i, h -> if (i > 0) de.taschenwerk.app.ui.Divider(); hitRow(h) }
}

@Composable
fun QuickRow(nav: Nav, store: Store) {
    val ctx = LocalContext.current
    val tick = rememberLiveTick()
    val ids = HomeCfg.quick.take(HomeCfg.quickCount)
    if (ids.size <= 3) {
        EqualPadRow(8.dp) {
            ids.forEach { id -> QuickPill(quickDef(id), liveTime(id, tick), on = id == "torch" && Torch.on) { runQuick(id, nav, ctx, store) } }
        }
    } else {
        // 6 Knöpfe in zwei Reihen: Spalten bündig übereinander, Schrift wächst nur bis 115 %, damit alles hineinpasst
        val d0 = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d0.density, d0.fontScale.coerceAtMost(1.15f))
        ) {
            // gemeinsame Schriftgröße: alle sechs Beschriftungen schrumpfen zusammen, bis jede passt
            val shared = remember(ids) { mutableStateOf(13f) }
            QuickGrid(8.dp) {
                ids.forEach { id ->
                    QuickPill(quickDef(id), liveTime(id, tick), on = id == "torch" && Torch.on, pad = 9.dp, shared = shared) { runQuick(id, nav, ctx, store) }
                }
            }
        }
    }
}

/** Zwei Reihen à 3: jede Spalte so breit wie ihr breitester Knopf, Restplatz gleichmäßig verteilt. */
@Composable
private fun QuickGrid(gap: Dp, content: @Composable () -> Unit) {
    Layout(content) { ms, c ->
        val g = gap.roundToPx()
        val cols = 3
        val rows = (ms.size + cols - 1) / cols
        val natural = IntArray(cols)
        ms.forEachIndexed { i, m -> natural[i % cols] = maxOf(natural[i % cols], m.maxIntrinsicWidth(10_000)) }
        val avail = c.maxWidth - g * (cols - 1)
        val sum = natural.sum()
        val widths = if (sum <= avail) {
            val extra = (avail - sum) / cols
            IntArray(cols) { i -> natural[i] + extra + if (i == cols - 1) (avail - sum) - extra * cols else 0 }
        } else IntArray(cols) { i -> (natural[i].toLong() * avail / sum).toInt() }
        val ps = ms.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(widths[i % cols].coerceAtLeast(0))) }
        val rowH = IntArray(rows) { r -> ps.drop(r * cols).take(cols).maxOf { it.height } }
        val h = rowH.sum() + g * (rows - 1)
        layout(c.maxWidth, h) {
            var y = 0
            for (r in 0 until rows) {
                var x = 0
                for (j in 0 until cols) {
                    val p = ps.getOrNull(r * cols + j) ?: break
                    p.place(x, y + (rowH[r] - p.height) / 2); x += widths[j] + g
                }
                y += rowH[r] + g
            }
        }
    }
}

@Composable
private fun QuickPill(
    q: QuickDef, time: String?, on: Boolean, pad: Dp = 12.dp,
    shared: androidx.compose.runtime.MutableState<Float>? = null, onClick: () -> Unit
) {
    val p = LocalPal.current
    val strong = time != null || on
    Row(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (strong) p.fill else p.fill.copy(alpha = if (p.dark) 0.22f else 0.42f))
            .clickable { onClick() }
            .padding(horizontal = pad),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = if (strong) p.onFill else p.ink
        if (q.icon != null) TwIcon(q.icon, size = 17.dp, tint = tint)
        else Text(q.badge ?: "", style = num(13.sp, FontWeight.Bold), color = tint)
        Spacer(Modifier.width(5.dp))
        // schrumpft bei Platzmangel, statt abgeschnitten zu werden
        if (shared != null && time == null) {
            val atMin = shared.value <= 7f
            Text(
                q.label, color = tint, style = androidx.compose.ui.text.TextStyle(fontSize = shared.value.sp, fontWeight = FontWeight.Bold), maxLines = 1,
                softWrap = atMin, overflow = if (atMin) TextOverflow.Ellipsis else TextOverflow.Clip,
                modifier = Modifier.weight(1f, fill = false),
                onTextLayout = { r -> if (r.didOverflowWidth && shared.value > 7f) shared.value = (shared.value * 0.94f).coerceAtLeast(7f) }
            )
        } else FitText(
            time ?: q.label, tint,
            if (time != null) num(14.5.sp, FontWeight.Bold) else androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            Modifier.weight(1f, fill = false), min = 7f
        )
    }
}

// ------------------------------------------------------------------ Mini-Knöpfe statt der unteren Leiste

@Composable
fun MiniDock(nav: Nav) {
    val ctx = LocalContext.current
    val store = remember { Store.get(ctx) }
    val p = LocalPal.current
    val tick = rememberLiveTick()
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.nav)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(p.line)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NavCfg.mini.forEach { id ->
                val d = quickDef(id)
                val time = liveTime(id, tick)
                val strong = time != null || (id == "torch" && Torch.on)
                Column(
                    Modifier
                        .size(width = 76.dp, height = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (strong) p.fill else p.fill.copy(alpha = if (p.dark) 0.22f else 0.42f))
                        .clickable { runQuick(id, nav, ctx, store) }
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val tint = if (strong) p.onFill else p.ink
                    if (d.icon != null) TwIcon(d.icon, size = 18.dp, tint = tint)
                    Spacer(Modifier.height(3.dp))
                    FitText(
                        time ?: dockLabel(id), tint,
                        androidx.compose.ui.text.TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold), min = 7f
                    )
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}
