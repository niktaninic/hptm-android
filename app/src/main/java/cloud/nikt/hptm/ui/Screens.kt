package cloud.nikt.hptm.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cloud.nikt.hptm.Control
import cloud.nikt.hptm.MockProvider
import cloud.nikt.hptm.MockService
import cloud.nikt.hptm.RecordService
import cloud.nikt.hptm.i18n.I18n
import cloud.nikt.hptm.i18n.t
import cloud.nikt.hptm.server.POI_LABELS
import cloud.nikt.hptm.server.SpeedRange
import cloud.nikt.hptm.server.trafficLabel
import java.time.Instant
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HptmApp() {
    var tab by rememberSaveable { mutableIntStateOf(if (AppModel.paired) 0 else 2) }
    val state by Control.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Hp.bg).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Brand(when { !AppModel.paired -> t("bez serwera"); state.connected -> "● panel"; else -> "○ panel" })
            Spacer(Modifier.weight(1f))
            if (AppModel.mapMode && AppModel.trafficAvailable) ToolIcon(HIcons.Traffic, AppModel.showTraffic) { AppModel.updateShowTraffic(!AppModel.showTraffic) }
            if (AppModel.mapMode && AppModel.poiAvailable) ToolIcon(HIcons.Signs, AppModel.signs != "none") { AppModel.updateSigns(if (AppModel.signs == "none") "all" else "none") }
            if (AppModel.mapMode) ToolIcon(if (AppModel.darkMap) HIcons.Sun else HIcons.Moon, false) { AppModel.updateDarkMap(!AppModel.darkMap) }
            ToolIcon(HIcons.Map, AppModel.mapMode) { AppModel.updateMapMode(!AppModel.mapMode) }
        }
        Tabs(listOf(t("Jazda"), t("Trasy"), t("Ustawienia")), tab) { tab = it }
        if (AppModel.busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = MaterialTheme.colorScheme.primary, trackColor = Hp.line)
        else Spacer(Modifier.height(2.dp))
        AppModel.message?.let { Notice(it) { AppModel.message = null } }
        state.error?.let { Notice(it, error = true) {} }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> DriveScreen()
                1 -> RoutesScreen { tab = 0 }
                else -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(21.dp), tint = if (active) MaterialTheme.colorScheme.primary else Hp.dim)
    }
}

/** tabs: caps, the active one underlined with the accent. */
@Composable
private fun Tabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            titles.forEachIndexed { i, title ->
                val on = i == selected
                Column(Modifier.weight(1f).clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Caps(title, Modifier.padding(vertical = 11.dp), color = if (on) Hp.ink else Hp.faint, size = 14.sp)
                    Box(Modifier.fillMaxWidth(0.6f).height(2.dp).background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent))
                }
            }
        }
        Rule()
    }
}

@Composable
private fun Notice(text: String, error: Boolean = false, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).background(Hp.raise).clickable(onClick = onClose),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).height(44.dp).background(if (error) Hp.bad else MaterialTheme.colorScheme.primary))
        Text(text, Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 14.sp, color = if (error) Hp.bad else Hp.ink)
        if (!error) Icon(HIcons.X, null, Modifier.padding(end = 10.dp).size(16.dp), tint = Hp.dim)
    }
}

// ---------------------------------------------------------------- drive

@Composable
private fun DriveScreen() {
    val state by Control.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LaunchedEffect(AppModel.paired, state.running) { if (AppModel.paired) AppModel.loadScheduled() }
    // signs along the route: the computed result or the ride that's driving now
    val poiRide = AppModel.result?.id ?: state.ride?.id?.takeIf { state.running } ?: ""
    LaunchedEffect(poiRide, AppModel.poiAvailable) { if (AppModel.poiAvailable) AppModel.loadPoi(poiRide) }
    val poi = AppModel.poi[poiRide]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppModel.scheduled?.let { sch ->
            val a = MaterialTheme.colorScheme.primary
            Row(Modifier.fillMaxWidth().border(1.dp, a).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(HIcons.Clock, null, Modifier.size(18.dp), tint = a)
                val at = runCatching { Instant.parse(sch.at) }.getOrNull()
                Text(t("rusza {when}", "when" to (at?.let { AppModel.whenText(it) } ?: sch.at)), Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 14.sp)
                TextButton(onClick = { AppModel.cancelSchedule() }) { Text(t("ANULUJ"), style = MaterialTheme.typography.labelLarge) }
            }
        }
        if (state.running) RidePanel()
        if (AppModel.mapMode) {
            val p = state.position
            // line: from the computed route, or for a ride sent from the panel - from the downloaded ride (every ~20th sample)
            val ride = state.ride
            val line = remember(AppModel.result, ride) {
                AppModel.result?.line ?: ride?.takeIf { state.running && it.size > 1 }?.let { pp ->
                    val n = pp.size
                    val step = maxOf(1, n / 1500)
                    (0 until n step step).map { listOf(pp.samples.lat[it], pp.samples.lon[it]) } + listOf(listOf(pp.samples.lat[n - 1], pp.samples.lon[n - 1]))
                } ?: emptyList()
            }
            // trail: the driven part (samples up to now, every ~20 s of the ride)
            val doneKey = ((p?.t ?: 0.0) / 20).toInt()
            val done = remember(ride, doneKey, state.running) {
                val r = ride ?: return@remember emptyList()
                if (!state.running || p == null || r.size < 2) return@remember emptyList()
                val upTo = r.samples.t.indexOfFirst { it > p.t }.let { if (it < 0) r.size else it }
                val step = maxOf(1, upTo / 1500)
                (0 until upTo step step).map { listOf(r.samples.lat[it], r.samples.lon[it]) } + listOf(listOf(p.lat, p.lon))
            }
            Box(Modifier.fillMaxWidth().border(1.dp, Hp.line)) {
                RideMap(
                    line = line,
                    done = done,
                    traffic = AppModel.trafficAvailable && AppModel.showTraffic,
                    poi = poi?.poi.orEmpty().filter { AppModel.signs == "all" || (AppModel.signs == "key" && it.kind in KEY_SIGNS) },
                    marker = AppModel.marker,
                    accent = accentColor(AppModel.accent).toArgb(),
                    position = p?.let { it.lat to it.lon },
                    heading = p?.heading?.toFloat() ?: 0f,
                    modifier = Modifier.fillMaxWidth().height(if (state.running) 320.dp else 240.dp),
                )
            }
        }
        if (!AppModel.paired) {
            Text(t("sparuj telefon z serwerem (Ustawienia), żeby liczyć trasy."), color = Hp.dim)
            return@Column
        }

        SectionTitle("01", t("Trasa")) {
            ToolIcon(HIcons.Swap, false) {
                val a = AppModel.points.first(); val b = AppModel.points.last()
                val txt = a.text; val m = a.place
                a.text = b.text; a.place = b.place; b.text = txt; b.place = m
                AppModel.result = null
            }
        }
        RoadBook()
        HButton(t("punkt po drodze"), { AppModel.points.add(AppModel.points.size - 1, PointField()); AppModel.result = null }, icon = HIcons.Plus)

        SectionTitle(null, t("styl jazdy"))
        LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadPresets() }
        Segmented(PROFILE_LABELS.toList(), AppModel.profile.takeIf { AppModel.preset == null }, { AppModel.profile = it; AppModel.classes = emptyMap(); AppModel.preset = null; AppModel.result = null }, Modifier.fillMaxWidth())
        if (AppModel.presets.isNotEmpty()) PresetRow()
        SpeedSliders()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Toggle(AppModel.roundTrip, t("tam i z powrotem"), Modifier.weight(1f)) { AppModel.roundTrip = it; if (it) AppModel.loop = false; AppModel.result = null }
            Toggle(AppModel.loop, t("w kółko"), Modifier.weight(1f)) { AppModel.loop = it; if (it) AppModel.roundTrip = false; AppModel.result = null }
        }
        Toggle(AppModel.greenWave, t("zielona fala (po zielonym kolejne też zielone)")) { AppModel.greenWave = it; AppModel.result = null }
        StartTimeRow()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HButton(if (AppModel.busy) t("liczę...") else t("policz trasę"), { AppModel.compute() }, Modifier.weight(1f), primary = true, enabled = !AppModel.busy, trailing = HIcons.Arrow)
            var name by remember { mutableStateOf<String?>(null) }
            HButton(null, { name = AppModel.points.joinToString(" → ") { it.text } }, Modifier.height(50.dp), icon = HIcons.Save, enabled = !AppModel.busy)
            name?.let { n -> SaveDialog(n, onSave = { AppModel.save(it); name = null }, onCancel = { name = null }) }
        }
        AppModel.result?.let { w ->
            val s = w.summary
            Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.primary))
            Text(w.name, style = MaterialTheme.typography.titleMedium, fontSize = 21.sp)
            Sheet(listOf(km(s.lengthM) to t("dystans"), formatDuration(s.durationS) to t("czas"), "${s.avgKmh.roundToInt()}" to t("średnio"), "${s.vmaxKmh.roundToInt()}" to t("max")))
            Facts(
                t("ruch") to trafficLabel(s.traffic) + if (w.live) " · " + t("na żywo") else "",
                t("wyprzedzeń") to "${s.overtakes}", t("postojów") to "${s.stops}", t("źródło") to s.source,
            )
            if (w.speed.size > 1) SpeedChart(w.speed)
            poi?.counts?.takeIf { it.isNotEmpty() }?.let { SignCounts(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton(t("stacje"), { AppModel.loadStations() }, icon = HIcons.Fuel, enabled = !AppModel.busy)
                HButton(t("przerwy co 2 h"), { AppModel.addBreaks() }, icon = HIcons.Coffee, enabled = !AppModel.busy)
            }
            AppModel.stations?.takeIf { it.isNotEmpty() }?.let { list ->
                Column(Modifier.fillMaxWidth()) {
                    Rule()
                    list.forEach { st ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("km ${st.km}", Modifier.width(64.dp), fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Text(st.name + if (st.off > 120) " · " + t("{m} m od trasy", "m" to st.off.roundToInt()) else "", Modifier.weight(1f), fontSize = 14.sp)
                            HButton("+10 min", { AppModel.addStation(st) }, enabled = !AppModel.busy)
                        }
                        Rule()
                    }
                }
            }
            val later = AppModel.departureLater()
            HButton(
                when {
                    later != null -> t("zaplanuj") + " · ${AppModel.whenText(later)}"
                    state.running -> t("jedź tą (zamiast obecnej)")
                    else -> t("Jedź")
                },
                { AppModel.drive(ctx) }, Modifier.fillMaxWidth(), primary = true, trailing = HIcons.Arrow,
                enabled = !AppModel.busy && (later != null || MockProvider.isSelectedMockApp(ctx)),
            )
            if (!MockProvider.isSelectedMockApp(ctx)) Text(t("najpierw wybierz HPTM do pozorowania lokalizacji (Ustawienia)"), color = Hp.bad, fontSize = 13.sp)
        }
        if (AppModel.result == null && state.running) poi?.counts?.takeIf { it.isNotEmpty() }?.let { SignCounts(it) }
    }
}

/** route points like a roadbook: an A / 1 / B mark and a field, joined with a line. */
@Composable
private fun RoadBook() {
    val a = MaterialTheme.colorScheme.primary
    Column {
        AppModel.points.forEachIndexed { i, p ->
            val end = i == 0 || i == AppModel.points.lastIndex
            val label = t(when (i) { 0 -> "Skąd"; AppModel.points.lastIndex -> "Dokąd"; else -> "Przez" })
            Row(verticalAlignment = Alignment.CenterVertically) {
                val set = p.place != null
                Box(
                    Modifier.size(26.dp)
                        .background(if (end && set) a else Hp.panel, if (end) RoundedCornerShape(3.dp) else CircleShape)
                        .border(1.5.dp, if (set) a else Hp.line2, if (end) RoundedCornerShape(3.dp) else CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        when (i) { 0 -> "A"; AppModel.points.lastIndex -> "B"; else -> "$i" },
                        fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        color = if (end && set) MaterialTheme.colorScheme.onPrimary else if (set) a else Hp.dim,
                    )
                }
                Spacer(Modifier.width(10.dp))
                TextField(
                    value = p.text,
                    onValueChange = { p.text = it; p.place = null },
                    placeholder = { Text(label, color = Hp.faint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = a, unfocusedIndicatorColor = if (set) Hp.go.copy(alpha = 0.4f) else Hp.line2, cursorColor = a,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { AppModel.search(p) }),
                    trailingIcon = {
                        Box(Modifier.size(40.dp).clickable { AppModel.search(p) }, contentAlignment = Alignment.Center) {
                            if (p.searching) Text("…", color = Hp.dim)
                            else Icon(if (p.place != null) HIcons.Check else HIcons.Search, null, Modifier.size(19.dp), tint = if (p.place != null) Hp.go else Hp.dim)
                        }
                    },
                )
                if (!end) ToolIcon(HIcons.X, false) { AppModel.points.removeAt(i); AppModel.result = null }
            }
            val pl = p.place
            if (!end && pl != null) {
                val min = (pl.stopS / 60).roundToInt()
                Row(Modifier.padding(start = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (pl.kind) { "fuel" -> HIcons.Fuel; "break" -> HIcons.Coffee; else -> HIcons.Pause }, null, Modifier.size(16.dp), tint = a)
                    Text("  " + t("postój"), fontSize = 13.sp, color = Hp.dim)
                    Text("  $min min", Modifier.weight(1f), fontFamily = Mono, fontSize = 13.sp)
                    TextButton(enabled = min > 0, onClick = { AppModel.setStop(p, (min - 5).coerceAtLeast(0)) }) { Text("−5", fontFamily = Mono) }
                    TextButton(onClick = { AppModel.setStop(p, min + 5) }) { Text("+5", fontFamily = Mono) }
                }
            }
            p.suggestions.forEach { m ->
                Column(Modifier.fillMaxWidth().clickable { AppModel.choose(p, m) }.padding(start = 36.dp, top = 6.dp, bottom = 6.dp)) {
                    Text(m.name, fontSize = 14.sp)
                    if (m.description.isNotEmpty()) Text(m.description, fontSize = 12.sp, color = Hp.dim, maxLines = 2)
                }
            }
            // line to the next point
            if (i < AppModel.points.lastIndex) Box(Modifier.padding(start = 12.dp).width(2.dp).height(8.dp).background(Hp.line2))
        }
    }
}

@Composable
private fun Toggle(checked: Boolean, label: String, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary, checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                uncheckedTrackColor = Hp.bg, uncheckedBorderColor = Hp.line2, uncheckedThumbColor = Hp.dim,
            ),
        )
        Text("  $label", fontSize = 14.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(vararg items: Pair<String, String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((k, v) in items) Row {
            Text("$k ", fontSize = 13.sp, color = Hp.dim)
            Text(v, fontSize = 13.sp, fontFamily = Mono)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignCounts(counts: Map<String, Int>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (k in POI_LABELS.keys) {
            val n = counts[k] ?: continue
            if (n == 0) continue
            Row(Modifier.border(1.dp, Hp.line).padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(Signs.bitmap(k).asImageBitmap(), POI_LABELS[k], Modifier.size(20.dp))
                Text(" $n", fontFamily = Mono, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SpeedSliders() {
    var open by rememberSaveable { mutableStateOf(false) }
    val profs = AppModel.profiles ?: return
    val base = profs.profiles[AppModel.profile]?.classes ?: return
    TextButton(onClick = { open = !open }) {
        Text((if (open) "▾ " else "▸ ") + t("PRĘDKOŚCI NA DROGACH") + if (AppModel.classes.isNotEmpty()) " (" + t("ZMIENIONE") + ")" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    if (!open) return
    for (k in profs.classes) {
        val z = AppModel.classes[k] ?: base[k] ?: continue
        Row {
            Text(CLASS_LABELS[k] ?: k, Modifier.weight(1f), fontSize = 14.sp)
            Text("${z.from.roundToInt()}-${z.to.roundToInt()} km/h", fontFamily = Mono, fontSize = 13.sp, color = Hp.dim)
        }
        RangeSlider(
            value = z.from.toFloat()..z.to.toFloat(),
            onValueChange = { r ->
                AppModel.classes = AppModel.classes + (k to SpeedRange(r.start.roundToInt().toDouble().coerceAtLeast(5.0), r.endInclusive.roundToInt().toDouble()))
                AppModel.result = null
            },
            valueRange = 5f..300f,
        )
    }
    if (AppModel.classes.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        var name by remember { mutableStateOf<String?>(null) }
        HButton(t("zapisz jako profil"), { name = t("mój {profile}", "profile" to (PROFILE_LABELS[AppModel.profile] ?: AppModel.profile)) }, icon = HIcons.Save)
        HButton(t("przywróć"), { AppModel.classes = emptyMap(); AppModel.preset = null; AppModel.result = null })
        name?.let { n -> SaveDialog(n, title = t("zapisz profil"), onSave = { AppModel.savePreset(it); name = null }, onCancel = { name = null }) }
    }
}

@Composable
private fun RidePanel() {
    val state by Control.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val p = state.position
    val ride = state.ride
    val a = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().background(Hp.panel).border(1.dp, Hp.line).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Caps(ride?.name ?: "", color = Hp.dim, size = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${p?.kmh?.roundToInt() ?: 0}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = if (AppModel.mapMode) 52.sp else 80.sp, letterSpacing = (-2).sp)
            Caps(" km/h", Modifier.padding(bottom = 10.dp), color = Hp.dim, size = 14.sp)
            Spacer(Modifier.weight(1f))
            val seg = p?.segment?.takeIf { it >= 0 }?.let { ride?.segments?.getOrNull(it) }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("×${state.rate.roundToInt()}", fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = a)
                seg?.limit?.let { LimitSign(it) }
                seg?.let { Text(listOf(it.road, CLASS_LABELS[it.roadClass] ?: it.roadClass).filter { s -> s.isNotEmpty() }.joinToString(" · "), fontSize = 12.sp, color = Hp.dim, maxLines = 1) }
            }
        }
        if (p != null && ride != null) {
            // drag and release → the ride jumps there
            var seek by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = seek ?: p.progress.toFloat(),
                onValueChange = { seek = it },
                onValueChangeFinished = { seek?.let { MockService.seek(ctx, it * ride.duration) }; seek = null },
                modifier = Modifier.fillMaxWidth(),
            )
            val remaining = (ride.duration - p.t) / state.rate
            Row {
                val sk = seek
                if (sk != null) {
                    Stat("${(sk * 100).roundToInt()}%", t("skok do"), Modifier.weight(1f))
                    Stat(formatDuration(sk * ride.duration), t("od startu"), Modifier.weight(2f))
                } else {
                    Stat("${(p.progress * 100).roundToInt()}%", t("trasy"), Modifier.weight(1f))
                    Stat(formatDuration(remaining), t("zostało"), Modifier.weight(1f))
                    Stat(
                        if (state.finished) t("na miejscu") else if (state.paused) t("pauza") else LocalDateTime.now().plusSeconds(remaining.toLong()).let { String.format(Locale.ROOT, "%02d:%02d", it.hour, it.minute) },
                        t("dojazd"), Modifier.weight(1f),
                    )
                }
            }
            if (!AppModel.mapMode) Text(String.format(Locale.ROOT, "%.5f, %.5f · %s %d°", p.lat, p.lon, t("kurs"), p.heading.roundToInt()), fontSize = 12.sp, fontFamily = Mono, color = Hp.dim)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HButton(null, { MockService.send(ctx, MockService.ACTION_TOGGLE_PAUSE) }, icon = if (state.paused) HIcons.Play else HIcons.Pause, active = state.paused)
            HButton(null, { MockService.send(ctx, MockService.ACTION_STOP) }, icon = HIcons.Stop)
            Segmented(listOf(1.0, 2.0, 5.0, 10.0).map { it to "×${it.toInt()}" }, state.rate, { MockService.send(ctx, MockService.ACTION_RATE, it) }, Modifier.weight(1f), mono = true)
        }
    }
}

/** speed limit like the real sign: white disc, red ring. */
@Composable
private fun LimitSign(kmh: Int) {
    Box(
        Modifier.padding(vertical = 3.dp).size(34.dp).background(Color.White, CircleShape).border(BorderStroke(4.dp, Color(0xFFD9251D)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("$kmh", color = Color.Black, fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

/** start: now or at a time (a time that already passed = tomorrow). */
@Composable
private fun StartTimeRow() {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Caps(t("Start"), Modifier.width(48.dp), color = Hp.dim, size = 13.sp)
        HButton(t("teraz"), { AppModel.startAt = null; AppModel.result = null }, active = AppModel.startAt == null)
        val at = AppModel.startAt
        HButton(
            at?.let { AppModel.whenText(it.atZone(java.time.ZoneId.systemDefault()).toInstant()) } ?: t("o godzinie..."),
            {
                val now = LocalDateTime.now()
                val init = at ?: now.plusMinutes(30)
                android.app.TimePickerDialog(ctx, { _, h, m ->
                    var at2 = now.withHour(h).withMinute(m).withSecond(0).withNano(0)
                    if (at2.isBefore(now)) at2 = at2.plusDays(1)
                    AppModel.startAt = at2
                    AppModel.result = null
                }, init.hour, init.minute, true).show()
            },
            icon = HIcons.Clock, active = at != null,
        )
    }
}

@Composable
private fun SaveDialog(initial: String, title: String = t("zapisz trasę"), allowBlank: Boolean = false, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var n by remember { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Hp.panel,
        shape = RoundedCornerShape(3.dp),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { TextField(value = n, onValueChange = { n = it }, singleLine = true, label = { Text(t("Nazwa")) }) },
        confirmButton = { TextButton(enabled = allowBlank || n.isNotBlank(), onClick = { onSave(n.trim()) }) { Text(t("ZAPISZ"), style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(t("ANULUJ"), style = MaterialTheme.typography.labelLarge, color = Hp.dim) } },
    )
}

// ---------------------------------------------------------------- routes

@Composable
private fun RoutesScreen(toDrive: () -> Unit) {
    LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadSaved() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!AppModel.paired) { Text(t("zapisane trasy są na serwerze - najpierw sparuj telefon."), color = Hp.dim); return@Column }
        RecordCard()
        LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadRecorded() }
        if (AppModel.recorded.isNotEmpty()) {
            SectionTitle("02", t("Nagrane"))
            val ctx = LocalContext.current
            AppModel.recorded.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium)
                        Text("${km(r.summary.lengthM)} · ${formatDuration(r.summary.durationS)}", fontSize = 12.sp, fontFamily = Mono, color = Hp.dim)
                    }
                    HButton(null, { AppModel.playRecorded(ctx, r) }, icon = HIcons.Play, enabled = MockProvider.isSelectedMockApp(ctx))
                }
                Rule()
            }
        }
        SectionTitle(if (AppModel.recorded.isNotEmpty()) "03" else "02", t("zapisane (wspólne z panelem)")) {
            TextButton(onClick = { AppModel.loadSaved() }) { Text(t("ODŚWIEŻ"), style = MaterialTheme.typography.labelMedium) }
        }
        if (AppModel.saved.isEmpty()) Text(t("brak - zapisz trasę na zakładce Jazda."), color = Hp.dim)
        AppModel.saved.forEach { r ->
            var confirmDelete by remember(r.id) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().clickable { AppModel.load(r); toDrive() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                    val u = r.settings
                    Text(
                        "${r.points.size} " + t("pkt") + " · ${PROFILE_LABELS[u.profile] ?: u.profile}" + (if (u.roundTrip) " · " + t("z powrotem") else "") + (if (u.loop) " · " + t("w kółko") else ""),
                        fontSize = 12.sp, fontFamily = Mono, color = Hp.dim,
                    )
                }
                if (confirmDelete) TextButton(onClick = { AppModel.delete(r) }) { Text(t("NA PEWNO?"), style = MaterialTheme.typography.labelMedium, color = Hp.bad) }
                else ToolIcon(HIcons.Trash, false) { confirmDelete = true }
            }
            Rule()
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
private fun SettingsScreen() {
    val ctx = LocalContext.current
    val state by Control.state.collectAsStateWithLifecycle()
    var resumes by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { resumes++ } }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumes++ }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { resumes++ }
    val hasLocation = remember(resumes) {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val isMockApp = remember(resumes) { MockProvider.isSelectedMockApp(ctx) }
    val hasNotifications = remember(resumes) {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("01", t("Telefon"))
        CheckRow(t("HPTM wybrany do pozorowania lokalizacji"), isMockApp)
        if (!isMockApp) {
            Text(t("opcje programisty → „Wybierz aplikację do pozorowania lokalizacji” → HPTM"), fontSize = 13.sp, color = Hp.dim)
            HButton(t("otwórz opcje programisty"), {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        }
        CheckRow(t("zgoda na lokalizację (Mapy Google, Bump i inne apki z Google Play)"), hasLocation)
        if (!hasLocation) HButton(t("Pozwól"), {
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }, primary = true)
        CheckRow(t("powiadomienia (pasek jazdy)"), hasNotifications)
        if (!hasNotifications && Build.VERSION.SDK_INT >= 33) HButton(t("Pozwól"), { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, primary = true)

        SectionTitle("02", t("Wygląd"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Język"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf("auto" to t("jak telefon"), "pl" to "polski", "en" to "english"), I18n.choice, { I18n.set(it) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Akcent"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((name, c) in ACCENTS) Box(
                    Modifier.size(30.dp).background(c.first, CircleShape)
                        .border(2.dp, if (AppModel.accent == name) Hp.ink else Color.Transparent, CircleShape)
                        .clickable { AppModel.updateAccent(name) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Mapa"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf(true to t("ciemna"), false to t("jasna")), AppModel.darkMap, { AppModel.updateDarkMap(it) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Widok"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf(true to t("z mapą"), false to t("prosty")), AppModel.mapMode, { AppModel.updateMapMode(it) }, Modifier.weight(1f))
        }
        if (AppModel.trafficAvailable) Toggle(AppModel.showTraffic, t("natężenie ruchu na mapie")) { AppModel.updateShowTraffic(it) }
        if (AppModel.poiAvailable) Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Znaki"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf("all" to t("wszystkie"), "key" to t("ważne"), "none" to t("żadne")), AppModel.signs, { AppModel.updateSigns(it) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(t("Pozycja"), Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf("arrow" to t("strzałka"), "dot" to t("kropka")), AppModel.marker, { AppModel.updateMarker(it) }, Modifier.weight(1f))
        }

        SectionTitle("03", t("Serwer"))
        if (AppModel.paired) {
            Text(t("sparowano jako „{name}”", "name" to (AppModel.account.name ?: "")), fontSize = 14.sp)
            Text(AppModel.account.server, fontFamily = Mono, fontSize = 12.sp, color = Hp.dim)
            CheckRow(t("połączenie z panelem"), state.connected)
            var listen by remember { mutableStateOf(AppModel.account.listen) }
            Toggle(listen, t("czekaj na polecenia z panelu (też w tle)")) {
                listen = it
                AppModel.account.listen = it
                if (it) MockService.listen(ctx) else if (!state.running) MockService.send(ctx, MockService.ACTION_SHUTDOWN)
            }
            var confirm by remember { mutableStateOf(false) }
            HButton(if (confirm) t("na pewno rozłączyć?") else t("rozłącz z serwerem"), { if (confirm) AppModel.logout() else confirm = true }, active = confirm)
        } else {
            Text(t("W panelu: urządzenia → Dodaj → zeskanuj kod QR zwykłym aparatem. albo wpisz kod niżej."), fontSize = 13.sp, color = Hp.dim)
            var server by rememberSaveable { mutableStateOf(AppModel.account.server) }
            var code by rememberSaveable { mutableStateOf("") }
            var name by rememberSaveable { mutableStateOf(Build.MODEL) }
            TextField(server, { server = it }, label = { Text(t("Serwer")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextField(code, { code = it.uppercase() }, label = { Text(t("kod z panelu")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextField(name, { name = it }, label = { Text(t("nazwa telefonu")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            HButton(t("Sparuj"), { AppModel.pair(server, code, name, "${Build.MANUFACTURER} ${Build.MODEL}") }, Modifier.fillMaxWidth(), primary = true, enabled = code.length >= 6 && !AppModel.busy, trailing = HIcons.Arrow)
        }
    }
}

private val KEY_SIGNS = setOf("signal", "camera", "rail", "stop")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetRow() {
    var del by remember { mutableStateOf<String?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (p in AppModel.presets) {
            val on = AppModel.preset == p.id
            Row(
                Modifier.border(1.dp, if (on) MaterialTheme.colorScheme.primary else Hp.line2, RoundedCornerShape(3.dp))
                    .clickable { if (del == p.id) AppModel.deletePreset(p) else AppModel.usePreset(p) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (del == p.id) t("wywalić?") else p.name, fontSize = 14.sp, color = if (del == p.id) Hp.bad else if (on) MaterialTheme.colorScheme.primary else Hp.ink)
                Spacer(Modifier.width(6.dp))
                Icon(HIcons.X, null, Modifier.size(14.dp).clickable { del = if (del == p.id) null else p.id }, tint = Hp.dim)
            }
        }
    }
}

/** recording a real drive - gps goes to the server as a ride you can play back */
@Composable
private fun RecordCard() {
    val ctx = LocalContext.current
    val rec by RecordService.state.collectAsStateWithLifecycle()
    val running by Control.state.collectAsStateWithLifecycle()
    val a = MaterialTheme.colorScheme.primary
    val hasLocation = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    SectionTitle("01", t("nagraj jazdę"))
    if (AppModel.pendingRecordings > 0 || AppModel.rejectedRecordings > 0) {
        Row(Modifier.fillMaxWidth().border(1.dp, Hp.hold).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildString {
                    if (AppModel.pendingRecordings > 0) append(t("{n} nagr. czeka na wysłanie (leżą na telefonie, nic nie zginie)", "n" to AppModel.pendingRecordings))
                    if (AppModel.rejectedRecordings > 0) append((if (isNotEmpty()) " · " else "") + t("{n} odrzucone przez serwer", "n" to AppModel.rejectedRecordings))
                },
                Modifier.weight(1f).padding(vertical = 8.dp), fontSize = 13.sp,
            )
            if (AppModel.pendingRecordings > 0) TextButton(onClick = { AppModel.flushRecordings() }) { Text(t("WYŚLIJ"), style = MaterialTheme.typography.labelLarge) }
        }
    }
    if (!rec.recording) {
        Text(t("jedziesz naprawdę, apka zapisuje gps co sekundę, potem odtworzysz to na dowolnym telefonie. pozorowanie musi być wtedy wyłączone."), fontSize = 13.sp, color = Hp.dim)
        HButton(
            t("zacznij nagrywać"), { RecordService.start(ctx) }, Modifier.fillMaxWidth(), primary = true,
            enabled = hasLocation && !running.running && AppModel.paired, trailing = HIcons.Arrow,
        )
        if (!hasLocation) Text(t("najpierw daj zgodę na lokalizację (Ustawienia)"), fontSize = 12.sp, color = Hp.bad)
        if (running.running) Text(t("najpierw zatrzymaj pozorowaną jazdę"), fontSize = 12.sp, color = Hp.bad)
    } else {
        Column(Modifier.fillMaxWidth().border(1.dp, a).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Hp.bad, CircleShape))
                Caps("  " + t("nagrywam"), color = Hp.bad, size = 13.sp)
            }
            Row {
                Stat(String.format(Locale.ROOT, "%.1f km", rec.meters / 1000), t("przejechane"), Modifier.weight(1f))
                Stat("${rec.kmh.roundToInt()}", "km/h", Modifier.weight(1f))
                Stat(formatDuration((System.currentTimeMillis() - rec.startedAt) / 1000.0), t("czas"), Modifier.weight(1f))
            }
            var name by remember { mutableStateOf<String?>(null) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton(t("zakończ i wyślij"), { name = "" }, Modifier.weight(1f), primary = true)
                HButton(t("wyrzuć"), { RecordService.discard(ctx) })
            }
            name?.let { n -> SaveDialog(n, title = t("nazwa nagrania (puste = data)"), allowBlank = true, onSave = { RecordService.stop(ctx, it); name = null }, onCancel = { name = null }) }
        }
    }
}

@Composable
private fun CheckRow(text: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(if (ok) HIcons.Check else HIcons.X, null, Modifier.size(18.dp), tint = if (ok) Hp.go else Hp.bad)
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 14.sp)
    }
}

private fun km(m: Double) = if (m >= 10_000) "${(m / 1000).roundToInt()} km" else String.format(Locale.ROOT, "%.1f km", m / 1000)

private fun formatDuration(s: Double): String {
    val m = (s / 60).roundToInt()
    return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
}
