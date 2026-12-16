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
            Brand(when { !AppModel.paired -> "bez serwera"; state.connected -> "● panel"; else -> "○ panel" })
            Spacer(Modifier.weight(1f))
            if (AppModel.mapMode && AppModel.trafficAvailable) ToolIcon(HIcons.Traffic, AppModel.showTraffic) { AppModel.updateShowTraffic(!AppModel.showTraffic) }
            if (AppModel.mapMode && AppModel.poiAvailable) ToolIcon(HIcons.Signs, AppModel.signs != "none") { AppModel.updateSigns(if (AppModel.signs == "none") "all" else "none") }
            if (AppModel.mapMode) ToolIcon(if (AppModel.darkMap) HIcons.Sun else HIcons.Moon, false) { AppModel.updateDarkMap(!AppModel.darkMap) }
            ToolIcon(HIcons.Map, AppModel.mapMode) { AppModel.updateMapMode(!AppModel.mapMode) }
        }
        Tabs(listOf("Jazda", "Trasy", "Ustawienia"), tab) { tab = it }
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

/** zakładki: wersaliki, aktywna podkreślona akcentem. */
@Composable
private fun Tabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            titles.forEachIndexed { i, t ->
                val on = i == selected
                Column(Modifier.weight(1f).clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Caps(t, Modifier.padding(vertical = 11.dp), color = if (on) Hp.ink else Hp.faint, size = 14.sp)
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

// ---------------------------------------------------------------- jazda

@Composable
private fun DriveScreen() {
    val state by Control.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    LaunchedEffect(AppModel.paired, state.running) { if (AppModel.paired) AppModel.loadScheduled() }
    // znaki przy trasie: policzony wynik albo przebieg, który teraz jedzie
    val poiRide = AppModel.result?.id ?: state.ride?.id?.takeIf { state.running } ?: ""
    LaunchedEffect(poiRide, AppModel.poiAvailable) { if (AppModel.poiAvailable) AppModel.loadPoi(poiRide) }
    val poi = AppModel.poi[poiRide]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppModel.scheduled?.let { sch ->
            val a = MaterialTheme.colorScheme.primary
            Row(Modifier.fillMaxWidth().border(1.dp, a).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(HIcons.Clock, null, Modifier.size(18.dp), tint = a)
                val at = runCatching { Instant.parse(sch.at) }.getOrNull()
                Text("rusza ${at?.let { AppModel.whenText(it) } ?: sch.at}", Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 14.sp)
                TextButton(onClick = { AppModel.cancelSchedule() }) { Text("ANULUJ", style = MaterialTheme.typography.labelLarge) }
            }
        }
        if (state.running) RidePanel()
        if (AppModel.mapMode) {
            val p = state.position
            // linia: z policzonej trasy, a przy jeździe zleconej z panelu - z pobranego przebiegu (co ~20. próbka)
            val ride = state.ride
            val line = remember(AppModel.result, ride) {
                AppModel.result?.line ?: ride?.takeIf { state.running && it.size > 1 }?.let { pp ->
                    val n = pp.size
                    val step = maxOf(1, n / 1500)
                    (0 until n step step).map { listOf(pp.samples.lat[it], pp.samples.lon[it]) } + listOf(listOf(pp.samples.lat[n - 1], pp.samples.lon[n - 1]))
                } ?: emptyList()
            }
            // ślad: przejechana część (próbki do teraz, co ~20 s przebiegu)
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
            Text("sparuj telefon z serwerem (Ustawienia), żeby liczyć trasy.", color = Hp.dim)
            return@Column
        }

        SectionTitle("01", "Trasa") {
            ToolIcon(HIcons.Swap, false) {
                val a = AppModel.points.first(); val b = AppModel.points.last()
                val t = a.text; val m = a.place
                a.text = b.text; a.place = b.place; b.text = t; b.place = m
                AppModel.result = null
            }
        }
        RoadBook()
        HButton("punkt po drodze", { AppModel.points.add(AppModel.points.size - 1, PointField()); AppModel.result = null }, icon = HIcons.Plus)

        SectionTitle(null, "styl jazdy")
        LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadPresets() }
        Segmented(PROFILE_LABELS.toList(), AppModel.profile.takeIf { AppModel.preset == null }, { AppModel.profile = it; AppModel.classes = emptyMap(); AppModel.preset = null; AppModel.result = null }, Modifier.fillMaxWidth())
        if (AppModel.presets.isNotEmpty()) PresetRow()
        SpeedSliders()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Toggle(AppModel.roundTrip, "tam i z powrotem", Modifier.weight(1f)) { AppModel.roundTrip = it; if (it) AppModel.loop = false; AppModel.result = null }
            Toggle(AppModel.loop, "w kółko", Modifier.weight(1f)) { AppModel.loop = it; if (it) AppModel.roundTrip = false; AppModel.result = null }
        }
        Toggle(AppModel.greenWave, "zielona fala (po zielonym kolejne też zielone)") { AppModel.greenWave = it; AppModel.result = null }
        StartTimeRow()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HButton(if (AppModel.busy) "liczę..." else "policz trasę", { AppModel.compute() }, Modifier.weight(1f), primary = true, enabled = !AppModel.busy, trailing = HIcons.Arrow)
            var name by remember { mutableStateOf<String?>(null) }
            HButton(null, { name = AppModel.points.joinToString(" → ") { it.text } }, Modifier.height(50.dp), icon = HIcons.Save, enabled = !AppModel.busy)
            name?.let { n -> SaveDialog(n, onSave = { AppModel.save(it); name = null }, onCancel = { name = null }) }
        }
        AppModel.result?.let { w ->
            val s = w.summary
            Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.primary))
            Text(w.name, style = MaterialTheme.typography.titleMedium, fontSize = 21.sp)
            Sheet(listOf(km(s.lengthM) to "dystans", formatDuration(s.durationS) to "czas", "${s.avgKmh.roundToInt()}" to "średnio", "${s.vmaxKmh.roundToInt()}" to "max"))
            Facts(
                "ruch" to trafficLabel(s.traffic) + if (w.live) " · na żywo" else "",
                "wyprzedzeń" to "${s.overtakes}", "postojów" to "${s.stops}", "źródło" to s.source,
            )
            if (w.speed.size > 1) SpeedChart(w.speed)
            poi?.counts?.takeIf { it.isNotEmpty() }?.let { SignCounts(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("stacje", { AppModel.loadStations() }, icon = HIcons.Fuel, enabled = !AppModel.busy)
                HButton("przerwy co 2 h", { AppModel.addBreaks() }, icon = HIcons.Coffee, enabled = !AppModel.busy)
            }
            AppModel.stations?.takeIf { it.isNotEmpty() }?.let { list ->
                Column(Modifier.fillMaxWidth()) {
                    Rule()
                    list.forEach { st ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("km ${st.km}", Modifier.width(64.dp), fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Text(st.name + if (st.off > 120) " · ${st.off.roundToInt()} m od trasy" else "", Modifier.weight(1f), fontSize = 14.sp)
                            HButton("+10 min", { AppModel.addStation(st) }, enabled = !AppModel.busy)
                        }
                        Rule()
                    }
                }
            }
            val later = AppModel.departureLater()
            HButton(
                when {
                    later != null -> "zaplanuj · ${AppModel.whenText(later)}"
                    state.running -> "jedź tą (zamiast obecnej)"
                    else -> "Jedź"
                },
                { AppModel.drive(ctx) }, Modifier.fillMaxWidth(), primary = true, trailing = HIcons.Arrow,
                enabled = !AppModel.busy && (later != null || MockProvider.isSelectedMockApp(ctx)),
            )
            if (!MockProvider.isSelectedMockApp(ctx)) Text("najpierw wybierz HPTM do pozorowania lokalizacji (Ustawienia)", color = Hp.bad, fontSize = 13.sp)
        }
        if (AppModel.result == null && state.running) poi?.counts?.takeIf { it.isNotEmpty() }?.let { SignCounts(it) }
    }
}

/** punkty trasy jak w karcie drogowej: znacznik A / 1 / B i pole, połączone kreską. */
@Composable
private fun RoadBook() {
    val a = MaterialTheme.colorScheme.primary
    Column {
        AppModel.points.forEachIndexed { i, p ->
            val end = i == 0 || i == AppModel.points.lastIndex
            val label = when (i) { 0 -> "Skąd"; AppModel.points.lastIndex -> "Dokąd"; else -> "Przez" }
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
                    Text("  postój", fontSize = 13.sp, color = Hp.dim)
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
            // kreska do następnego punktu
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
        Text((if (open) "▾ " else "▸ ") + "PRĘDKOŚCI NA DROGACH" + if (AppModel.classes.isNotEmpty()) " (ZMIENIONE)" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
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
        HButton("zapisz jako profil", { name = "mój ${PROFILE_LABELS[AppModel.profile] ?: AppModel.profile}" }, icon = HIcons.Save)
        HButton("przywróć", { AppModel.classes = emptyMap(); AppModel.preset = null; AppModel.result = null })
        name?.let { n -> SaveDialog(n, title = "zapisz profil", onSave = { AppModel.savePreset(it); name = null }, onCancel = { name = null }) }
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
            // przesuwasz i puszczasz → przebieg skacze w to miejsce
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
                    Stat("${(sk * 100).roundToInt()}%", "skok do", Modifier.weight(1f))
                    Stat(formatDuration(sk * ride.duration), "od startu", Modifier.weight(2f))
                } else {
                    Stat("${(p.progress * 100).roundToInt()}%", "trasy", Modifier.weight(1f))
                    Stat(formatDuration(remaining), "zostało", Modifier.weight(1f))
                    Stat(
                        if (state.finished) "na miejscu" else if (state.paused) "pauza" else LocalDateTime.now().plusSeconds(remaining.toLong()).let { String.format(Locale.ROOT, "%02d:%02d", it.hour, it.minute) },
                        "dojazd", Modifier.weight(1f),
                    )
                }
            }
            if (!AppModel.mapMode) Text(String.format(Locale.ROOT, "%.5f, %.5f · kurs %d°", p.lat, p.lon, p.heading.roundToInt()), fontSize = 12.sp, fontFamily = Mono, color = Hp.dim)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HButton(null, { MockService.send(ctx, MockService.ACTION_TOGGLE_PAUSE) }, icon = if (state.paused) HIcons.Play else HIcons.Pause, active = state.paused)
            HButton(null, { MockService.send(ctx, MockService.ACTION_STOP) }, icon = HIcons.Stop)
            Segmented(listOf(1.0, 2.0, 5.0, 10.0).map { it to "×${it.toInt()}" }, state.rate, { MockService.send(ctx, MockService.ACTION_RATE, it) }, Modifier.weight(1f), mono = true)
        }
    }
}

/** ograniczenie prędkości jak znak B-33: biała tarcza, czerwony obwód. */
@Composable
private fun LimitSign(kmh: Int) {
    Box(
        Modifier.padding(vertical = 3.dp).size(34.dp).background(Color.White, CircleShape).border(BorderStroke(4.dp, Color(0xFFD9251D)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("$kmh", color = Color.Black, fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

/** start: teraz albo o godzinie (wybrana godzina, która już minęła = jutro). */
@Composable
private fun StartTimeRow() {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Caps("Start", Modifier.width(48.dp), color = Hp.dim, size = 13.sp)
        HButton("teraz", { AppModel.startAt = null; AppModel.result = null }, active = AppModel.startAt == null)
        val at = AppModel.startAt
        HButton(
            at?.let { AppModel.whenText(it.atZone(java.time.ZoneId.systemDefault()).toInstant()) } ?: "o godzinie...",
            {
                val now = LocalDateTime.now()
                val init = at ?: now.plusMinutes(30)
                android.app.TimePickerDialog(ctx, { _, h, m ->
                    var t = now.withHour(h).withMinute(m).withSecond(0).withNano(0)
                    if (t.isBefore(now)) t = t.plusDays(1)
                    AppModel.startAt = t
                    AppModel.result = null
                }, init.hour, init.minute, true).show()
            },
            icon = HIcons.Clock, active = at != null,
        )
    }
}

@Composable
private fun SaveDialog(initial: String, title: String = "zapisz trasę", allowBlank: Boolean = false, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var n by remember { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Hp.panel,
        shape = RoundedCornerShape(3.dp),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { TextField(value = n, onValueChange = { n = it }, singleLine = true, label = { Text("Nazwa") }) },
        confirmButton = { TextButton(enabled = allowBlank || n.isNotBlank(), onClick = { onSave(n.trim()) }) { Text("ZAPISZ", style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("ANULUJ", style = MaterialTheme.typography.labelLarge, color = Hp.dim) } },
    )
}

// ---------------------------------------------------------------- trasy

@Composable
private fun RoutesScreen(toDrive: () -> Unit) {
    LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadSaved() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!AppModel.paired) { Text("zapisane trasy są na serwerze - najpierw sparuj telefon.", color = Hp.dim); return@Column }
        RecordCard()
        LaunchedEffect(AppModel.paired) { if (AppModel.paired) AppModel.loadRecorded() }
        if (AppModel.recorded.isNotEmpty()) {
            SectionTitle("02", "Nagrane")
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
        SectionTitle(if (AppModel.recorded.isNotEmpty()) "03" else "02", "zapisane (wspólne z panelem)") {
            TextButton(onClick = { AppModel.loadSaved() }) { Text("ODŚWIEŻ", style = MaterialTheme.typography.labelMedium) }
        }
        if (AppModel.saved.isEmpty()) Text("brak - zapisz trasę na zakładce Jazda.", color = Hp.dim)
        AppModel.saved.forEach { t ->
            var confirmDelete by remember(t.id) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().clickable { AppModel.load(t); toDrive() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.titleMedium)
                    val u = t.settings
                    Text(
                        "${t.points.size} pkt · ${PROFILE_LABELS[u.profile] ?: u.profile}" + (if (u.roundTrip) " · z powrotem" else "") + (if (u.loop) " · w kółko" else ""),
                        fontSize = 12.sp, fontFamily = Mono, color = Hp.dim,
                    )
                }
                if (confirmDelete) TextButton(onClick = { AppModel.delete(t) }) { Text("NA PEWNO?", style = MaterialTheme.typography.labelMedium, color = Hp.bad) }
                else ToolIcon(HIcons.Trash, false) { confirmDelete = true }
            }
            Rule()
        }
    }
}

// ---------------------------------------------------------------- ustawienia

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
        SectionTitle("01", "Telefon")
        CheckRow("HPTM wybrany do pozorowania lokalizacji", isMockApp)
        if (!isMockApp) {
            Text("opcje programisty → „Wybierz aplikację do pozorowania lokalizacji” → HPTM", fontSize = 13.sp, color = Hp.dim)
            HButton("otwórz opcje programisty", {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        }
        CheckRow("zgoda na lokalizację (Mapy Google, Bump i inne apki z Google Play)", hasLocation)
        if (!hasLocation) HButton("Pozwól", {
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }, primary = true)
        CheckRow("powiadomienia (pasek jazdy)", hasNotifications)
        if (!hasNotifications && Build.VERSION.SDK_INT >= 33) HButton("Pozwól", { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, primary = true)

        SectionTitle("02", "Wygląd")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps("Akcent", Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((name, c) in ACCENTS) Box(
                    Modifier.size(30.dp).background(c.first, CircleShape)
                        .border(2.dp, if (AppModel.accent == name) Hp.ink else Color.Transparent, CircleShape)
                        .clickable { AppModel.updateAccent(name) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps("Mapa", Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf(true to "ciemna", false to "jasna"), AppModel.darkMap, { AppModel.updateDarkMap(it) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps("Widok", Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf(true to "z mapą", false to "prosty"), AppModel.mapMode, { AppModel.updateMapMode(it) }, Modifier.weight(1f))
        }
        if (AppModel.trafficAvailable) Toggle(AppModel.showTraffic, "natężenie ruchu na mapie") { AppModel.updateShowTraffic(it) }
        if (AppModel.poiAvailable) Row(verticalAlignment = Alignment.CenterVertically) {
            Caps("Znaki", Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf("all" to "wszystkie", "key" to "ważne", "none" to "żadne"), AppModel.signs, { AppModel.updateSigns(it) }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps("Pozycja", Modifier.width(90.dp), color = Hp.dim, size = 13.sp)
            Segmented(listOf("arrow" to "strzałka", "dot" to "kropka"), AppModel.marker, { AppModel.updateMarker(it) }, Modifier.weight(1f))
        }

        SectionTitle("03", "Serwer")
        if (AppModel.paired) {
            Text("sparowano jako „${AppModel.account.name ?: ""}”", fontSize = 14.sp)
            Text(AppModel.account.server, fontFamily = Mono, fontSize = 12.sp, color = Hp.dim)
            CheckRow("połączenie z panelem", state.connected)
            var listen by remember { mutableStateOf(AppModel.account.listen) }
            Toggle(listen, "czekaj na polecenia z panelu (też w tle)") {
                listen = it
                AppModel.account.listen = it
                if (it) MockService.listen(ctx) else if (!state.running) MockService.send(ctx, MockService.ACTION_SHUTDOWN)
            }
            var confirm by remember { mutableStateOf(false) }
            HButton(if (confirm) "na pewno rozłączyć?" else "rozłącz z serwerem", { if (confirm) AppModel.logout() else confirm = true }, active = confirm)
        } else {
            Text("W panelu: urządzenia → Dodaj → zeskanuj kod QR zwykłym aparatem. albo wpisz kod niżej.", fontSize = 13.sp, color = Hp.dim)
            var server by rememberSaveable { mutableStateOf(AppModel.account.server) }
            var code by rememberSaveable { mutableStateOf("") }
            var name by rememberSaveable { mutableStateOf(Build.MODEL) }
            TextField(server, { server = it }, label = { Text("Serwer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextField(code, { code = it.uppercase() }, label = { Text("kod z panelu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextField(name, { name = it }, label = { Text("nazwa telefonu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            HButton("Sparuj", { AppModel.pair(server, code, name, "${Build.MANUFACTURER} ${Build.MODEL}") }, Modifier.fillMaxWidth(), primary = true, enabled = code.length >= 6 && !AppModel.busy, trailing = HIcons.Arrow)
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
                Text(if (del == p.id) "wywalić?" else p.name, fontSize = 14.sp, color = if (del == p.id) Hp.bad else if (on) MaterialTheme.colorScheme.primary else Hp.ink)
                Spacer(Modifier.width(6.dp))
                Icon(HIcons.X, null, Modifier.size(14.dp).clickable { del = if (del == p.id) null else p.id }, tint = Hp.dim)
            }
        }
    }
}

/** nagrywanie prawdziwej jazdy - gps leci do serwera jako przebieg do odtworzenia */
@Composable
private fun RecordCard() {
    val ctx = LocalContext.current
    val rec by RecordService.state.collectAsStateWithLifecycle()
    val running by Control.state.collectAsStateWithLifecycle()
    val a = MaterialTheme.colorScheme.primary
    val hasLocation = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    SectionTitle("01", "nagraj jazdę")
    if (AppModel.pendingRecordings > 0 || AppModel.rejectedRecordings > 0) {
        Row(Modifier.fillMaxWidth().border(1.dp, Hp.hold).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildString {
                    if (AppModel.pendingRecordings > 0) append("${AppModel.pendingRecordings} nagr. czeka na wysłanie (leżą na telefonie, nic nie zginie)")
                    if (AppModel.rejectedRecordings > 0) append((if (isNotEmpty()) " · " else "") + "${AppModel.rejectedRecordings} odrzucone przez serwer")
                },
                Modifier.weight(1f).padding(vertical = 8.dp), fontSize = 13.sp,
            )
            if (AppModel.pendingRecordings > 0) TextButton(onClick = { AppModel.flushRecordings() }) { Text("WYŚLIJ", style = MaterialTheme.typography.labelLarge) }
        }
    }
    if (!rec.recording) {
        Text("jedziesz naprawdę, apka zapisuje gps co sekundę, potem odtworzysz to na dowolnym telefonie. pozorowanie musi być wtedy wyłączone.", fontSize = 13.sp, color = Hp.dim)
        HButton(
            "zacznij nagrywać", { RecordService.start(ctx) }, Modifier.fillMaxWidth(), primary = true,
            enabled = hasLocation && !running.running && AppModel.paired, trailing = HIcons.Arrow,
        )
        if (!hasLocation) Text("najpierw daj zgodę na lokalizację (Ustawienia)", fontSize = 12.sp, color = Hp.bad)
        if (running.running) Text("najpierw zatrzymaj pozorowaną jazdę", fontSize = 12.sp, color = Hp.bad)
    } else {
        Column(Modifier.fillMaxWidth().border(1.dp, a).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Hp.bad, CircleShape))
                Caps("  nagrywam", color = Hp.bad, size = 13.sp)
            }
            Row {
                Stat(String.format(Locale.ROOT, "%.1f km", rec.meters / 1000), "przejechane", Modifier.weight(1f))
                Stat("${rec.kmh.roundToInt()}", "km/h", Modifier.weight(1f))
                Stat(formatDuration((System.currentTimeMillis() - rec.startedAt) / 1000.0), "czas", Modifier.weight(1f))
            }
            var name by remember { mutableStateOf<String?>(null) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("zakończ i wyślij", { name = "" }, Modifier.weight(1f), primary = true)
                HButton("wyrzuć", { RecordService.discard(ctx) })
            }
            name?.let { n -> SaveDialog(n, title = "nazwa nagrania (puste = data)", allowBlank = true, onSave = { RecordService.stop(ctx, it); name = null }, onCancel = { name = null }) }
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
