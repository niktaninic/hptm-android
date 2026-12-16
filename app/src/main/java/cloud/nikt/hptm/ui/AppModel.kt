package cloud.nikt.hptm.ui

import cloud.nikt.hptm.i18n.t
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cloud.nikt.hptm.MockService
import cloud.nikt.hptm.RecordService
import cloud.nikt.hptm.Recordings
import cloud.nikt.hptm.server.Account
import cloud.nikt.hptm.server.Api
import cloud.nikt.hptm.server.POIList
import cloud.nikt.hptm.server.Preset
import cloud.nikt.hptm.server.Recorded
import cloud.nikt.hptm.server.PairingLink
import cloud.nikt.hptm.server.Place
import cloud.nikt.hptm.server.Profiles
import cloud.nikt.hptm.server.RideRequest
import cloud.nikt.hptm.server.RideResult
import cloud.nikt.hptm.server.RouteSettings
import cloud.nikt.hptm.server.STOP_ICONS
import cloud.nikt.hptm.server.SavedRoute
import cloud.nikt.hptm.server.Scheduled
import cloud.nikt.hptm.server.ServerError
import cloud.nikt.hptm.server.SpeedRange
import cloud.nikt.hptm.server.Station
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** one route point in the form: typed text, chosen place, search suggestions. */
class PointField(text: String = "", place: Place? = null) {
    var text by mutableStateOf(text)
    var place by mutableStateOf(place)
    var suggestions by mutableStateOf<List<Place>>(emptyList())
    var searching by mutableStateOf(false)
}

/** profile and road class names to show (server and API use english keys). getters, so a language switch applies. */
val PROFILE_LABELS get() = linkedMapOf("calm" to t("spokojny"), "normal" to t("normalny"), "crazy" to t("wariat"))
val CLASS_LABELS get() = mapOf(
    "city" to t("miasto"), "residential" to t("osiedle"), "local" to t("lokalna"),
    "national" to t("krajowa"), "expressway" to t("ekspresowa"), "motorway" to t("autostrada"),
)

/** screen state (lives as long as the process - nothing disappears on rotation). */
object AppModel {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var account: Account
    lateinit var api: Api
    private lateinit var app: Context

    private fun prefs() = app.getSharedPreferences("screen", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        if (::account.isInitialized) return
        app = ctx.applicationContext
        cloud.nikt.hptm.i18n.I18n.init(app)
        account = Account(app)
        api = Api({ account.server }, { account.token })
        paired = account.paired
        mapMode = prefs().getBoolean("map", true)
        darkMap = prefs().getBoolean("dark", true)
        showTraffic = prefs().getBoolean("traffic", true)
        accent = prefs().getString("accent", null) ?: ACCENTS[0].first
        signs = prefs().getString("signs", null) ?: if (prefs().getBoolean("poi", true)) "all" else "none"
        marker = prefs().getString("marker", null) ?: "arrow"
    }

    /** signs along the route: all · key (lights, speed cameras, rail crossings, STOP) · none */
    var signs by mutableStateOf("all")
        private set
    fun updateSigns(v: String) {
        signs = v
        prefs().edit().putString("signs", v).apply()
    }

    /** position on the map: arrow · dot */
    var marker by mutableStateOf("arrow")
        private set
    fun updateMarker(v: String) {
        marker = v
        prefs().edit().putString("marker", v).apply()
    }

    var greenWave by mutableStateOf(false)

    // --- custom speed profiles (shared with the panel)
    var presets by mutableStateOf<List<Preset>>(emptyList())
    var preset by mutableStateOf<String?>(null)
    fun loadPresets() = scope.launch { runCatching { presets = api.presets() } }
    fun usePreset(p: Preset) {
        profile = p.base; classes = p.classes; preset = p.id; result = null
    }
    fun savePreset(name: String) = safely {
        val p = api.savePreset(Preset(name = name, base = profile, classes = classes))
        presets = api.presets(); preset = p.id
        message = t("zapisane jako „{name}”", "name" to name)
    }
    fun deletePreset(p: Preset) = safely {
        api.deletePreset(p.id); presets = api.presets()
        if (preset == p.id) preset = null
    }

    // --- recorded drives
    var recorded by mutableStateOf<List<Recorded>>(emptyList())
    fun loadRecorded() = scope.launch { runCatching { recorded = api.recorded() } }
    /** recordings waiting to upload (files in Recordings) and ones rejected by the server */
    var pendingRecordings by mutableStateOf(0)
    var rejectedRecordings by mutableStateOf(0)
    private var flushJob: kotlinx.coroutines.Job? = null

    /**
     * uploads everything waiting on disk. no network / server down → keeps trying every 30 s, 1, 2, 4… max 15 min,
     * while anything is left. the server says "no" (4xx) → the file stays as rejected, we stop pestering.
     */
    fun flushRecordings() {
        Recordings.init(app)
        refreshPending()
        if (flushJob?.isActive == true || !paired) return
        flushJob = scope.launch {
            var wait = 30_000L
            while (Recordings.pending().isNotEmpty()) {
                var failed = false
                for (id in Recordings.pending()) {
                    try {
                        val samples = kotlinx.coroutines.withContext(Dispatchers.IO) { Recordings.samples(id) }
                        api.uploadRecording(id, Recordings.name(id), samples)
                        Recordings.done(id)
                        message = t("nagranie poszło na serwer - jest w Trasy → nagrane")
                    } catch (e: ServerError) {
                        if (e.code in 400..499 && e.code != 401 && e.code != 408 && e.code != 429) {
                            Recordings.reject(id)
                            message = t("serwer odrzucił nagranie: {error}", "error" to e.message)
                        } else failed = true
                    } catch (_: Exception) {
                        failed = true // no network etc.
                    }
                    refreshPending()
                }
                if (!failed) break
                kotlinx.coroutines.delay(wait)
                wait = (wait * 2).coerceAtMost(15 * 60_000L)
            }
            runCatching { recorded = api.recorded() }
            refreshPending()
        }
    }

    private fun refreshPending() {
        pendingRecordings = Recordings.pending().size
        rejectedRecordings = Recordings.rejected()
    }

    fun playRecorded(ctx: Context, r: Recorded) = safely { MockService.drive(ctx, api.ride(r.id)) }

    /** accent colour (same as the panel) */
    var accent by mutableStateOf(ACCENTS[0].first)
        private set
    fun updateAccent(name: String) {
        accent = name
        prefs().edit().putString("accent", name).apply()
    }

    val poiAvailable get() = profiles?.features?.get("poi") == true

    /** signs along rides (by id), fetched once */
    val poi = mutableStateMapOf<String, POIList>()
    fun loadPoi(ride: String) {
        if (ride.isEmpty() || poi.containsKey(ride) || !paired) return
        poi[ride] = POIList()
        scope.launch { runCatching { api.poi(ride) }.onSuccess { poi[ride] = it }.onFailure { poi.remove(ride) } }
    }

    /** traffic layer on the map (TomTom via the server) */
    var showTraffic by mutableStateOf(true)
        private set
    fun updateShowTraffic(on: Boolean) {
        showTraffic = on
        prefs().edit().putBoolean("traffic", on).apply()
    }
    val trafficAvailable get() = profiles?.features?.get("traffic") == true

    var paired by mutableStateOf(false)
    var mapMode by mutableStateOf(true)
        private set
    fun updateMapMode(on: Boolean) {
        mapMode = on
        prefs().edit().putBoolean("map", on).apply()
    }

    var darkMap by mutableStateOf(true)
        private set
    fun updateDarkMap(on: Boolean) {
        darkMap = on
        prefs().edit().putBoolean("dark", on).apply()
    }

    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)

    // --- route form
    val points = mutableStateListOf(PointField(), PointField())
    var profile by mutableStateOf("normal")
    var classes by mutableStateOf<Map<String, SpeedRange>>(emptyMap()) // overridden with the sliders
    var loop by mutableStateOf(false)
    var roundTrip by mutableStateOf(false)
    var profiles by mutableStateOf<Profiles?>(null)
    var result by mutableStateOf<RideResult?>(null)
    var saved by mutableStateOf<List<SavedRoute>>(emptyList())
    /** start at a time (null = now) - traffic depends on it */
    var startAt by mutableStateOf<LocalDateTime?>(null)
    /** this phone's scheduled start (from the server) */
    var scheduled by mutableStateOf<Scheduled?>(null)
    /** fuel stations along the computed route */
    var stations by mutableStateOf<List<Station>?>(null)

    private fun safely(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { block() } catch (e: Exception) { message = e.message ?: e.toString() } finally { busy = false }
        }
    }

    fun pair(link: String, name: String, model: String) {
        val l = PairingLink.parse(link) ?: run { message = t("to nie jest link parowania (hptm://pair?...)"); return }
        pair(l.server, l.code, name, model)
    }

    fun pair(server: String, code: String, name: String, model: String) = safely {
        account.server = server.trimEnd('/')
        val (token, id) = api.pair(code.trim(), name, model)
        account.token = token
        account.device = id
        account.name = name
        paired = true
        message = t("sparowano z {server}", "server" to account.server)
        if (account.listen) MockService.listen(app)
        loadProfiles()
    }

    fun logout() {
        account.logout()
        paired = false
        MockService.send(app, MockService.ACTION_SHUTDOWN)
    }

    fun onLaunch() {
        Recordings.init(app)
        Recordings.recoverInterrupted(RecordService.state.value.recording)
        if (!account.paired) return
        flushRecordings()
        if (account.listen) MockService.listen(app)
        safely {
            try { account.token = api.refreshToken() } catch (e: ServerError) {
                if (e.code == 401) { logout(); message = t("urządzenie usunięte w panelu - sparuj jeszcze raz"); return@safely }
            }
            loadProfiles()
            loadScheduled()
        }
    }

    suspend fun loadScheduled() {
        val d = account.device ?: return
        scheduled = try { api.scheduled(d) } catch (_: Exception) { scheduled }
    }

    fun cancelSchedule() = safely {
        api.cancelSchedule(account.device ?: return@safely)
        scheduled = null
        message = t("zaplanowany start anulowany")
    }

    private suspend fun loadProfiles() {
        if (profiles == null) profiles = api.profiles()
    }

    fun search(p: PointField) {
        val q = p.text.trim()
        if (q.isEmpty()) return
        scope.launch {
            p.searching = true
            try {
                p.suggestions = api.search(q)
                if (p.suggestions.isEmpty()) message = t("nic nie znalazłem dla „{q}”", "q" to q)
            } catch (e: Exception) { message = e.message } finally { p.searching = false }
        }
    }

    fun choose(p: PointField, place: Place) {
        p.place = place
        p.text = place.name
        p.suggestions = emptyList()
        result = null
    }

    private fun request(): RideRequest? {
        val pl = points.mapNotNull { it.place }
        if (pl.size != points.size || pl.size < 2) { message = t("wybierz miejsce dla każdego punktu (lupa → z listy)"); return null }
        val departure = startAt?.atZone(ZoneId.systemDefault())?.toInstant()?.toString()
        return RideRequest(points = pl, profile = profile, classes = classes.ifEmpty { null }, loop = loop, roundTrip = roundTrip, departure = departure, greenWave = greenWave)
    }

    fun compute() {
        val r = request() ?: return
        stations = null
        safely { result = api.compute(r) }
    }

    /** route start more than a minute from now - then "Drive" schedules the start on the server. */
    fun departureLater(): Instant? {
        val d = result?.departure?.takeIf { it.isNotEmpty() } ?: return null
        val at = try { Instant.parse(d) } catch (_: Exception) { return null }
        return at.takeIf { it.isAfter(Instant.now().plusSeconds(60)) }
    }

    fun drive(ctx: Context) {
        val r = result ?: return
        val later = departureLater()
        safely {
            if (later != null) {
                val dev = account.device ?: return@safely
                api.schedule(dev, Scheduled(ride = r.id, at = later.toString()))
                loadScheduled()
                message = t("ruszy {when} - serwer sam da znać", "when" to whenText(later))
            } else MockService.drive(ctx, api.ride(r.id))
        }
    }

    // --- stops, stations, breaks

    /** set a stop (minutes) at a via point. */
    fun setStop(p: PointField, minutes: Int) {
        val pl = p.place ?: return
        p.place = pl.copy(stopS = minutes.coerceIn(0, 720) * 60.0, kind = pl.kind.ifEmpty { "stop" })
        result = null
    }

    fun loadStations() = safely { stations() }

    private suspend fun stations(): List<Station> {
        val r = result ?: return emptyList()
        val st = stations ?: api.stations(r.id)
        stations = st
        if (st.isEmpty()) message = t("brak stacji przy tej trasie")
        return st
    }

    /** new via point in its place along the computed route. */
    private fun insertVia(place: Place) {
        val line = result?.line.orEmpty()
        val vias = points.subList(1, points.size - 1).filter { it.place != null }.toMutableList()
        vias.add(PointField(place.name, place))
        if (line.size >= 2) vias.sortBy { along(line, it.place!!) }
        val first = points.first(); val last = points.last()
        points.clear()
        points.add(first); points.addAll(vias); points.add(last)
    }

    fun addStation(st: Station, minutes: Int = 10, kind: String = "fuel") {
        insertVia(Place("${STOP_ICONS[kind]} ${st.name}", "km ${st.km}", st.lat, st.lon, minutes * 60.0, kind))
        recompute()
    }

    /** breaks every ~2 h of driving at the stations nearest those spots (15 min). */
    fun addBreaks() = safely {
        val r = result ?: return@safely
        val st = stations()
        val d = r.summary.durationS
        val l = r.summary.lengthM
        val taken = points.subList(1, points.size - 1).mapNotNull { p -> p.place?.takeIf { it.stopS > 0 }?.let { along(r.line, it) / 1000 } }
        var added = 0
        var t = 7200.0
        while (t < d - 1800) {
            val target = t / d * l / 1000
            if (taken.none { abs(it - target) < 25 }) {
                st.filter { abs(it.km - target) < 30 }.minByOrNull { abs(it.km - target) }?.let { s ->
                    insertVia(Place("☕ ${s.name}", "km ${s.km}", s.lat, s.lon, 900.0, "break"))
                    added++
                }
            }
            t += 7200
        }
        if (added == 0) { message = t(if (d < 9000) "trasa krótsza niż ~2,5 h - przerwa niepotrzebna" else "nie znalazłem stacji w miejscach przerw"); return@safely }
        request()?.let { result = api.compute(it) }
    }

    private fun recompute() {
        val r = request() ?: return
        safely { result = api.compute(r) }
    }

    fun loadSaved() = safely { saved = api.routes() }

    fun save(name: String) {
        val r = request() ?: return
        safely {
            api.saveRoute(SavedRoute(name = name, points = r.points, settings = RouteSettings(profile, r.classes, loop, roundTrip)))
            message = t("zapisano „{name}”", "name" to name)
            saved = api.routes()
        }
    }

    fun delete(r: SavedRoute) = safely { api.deleteRoute(r.id); saved = api.routes() }

    fun whenText(i: Instant): String {
        val t = i.atZone(ZoneId.systemDefault())
        val days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), t.toLocalDate())
        val day = when (days) { 0L -> t("dziś"); 1L -> t("jutro"); else -> String.format(java.util.Locale.ROOT, "%d.%02d", t.dayOfMonth, t.monthValue) }
        return String.format(java.util.Locale.ROOT, "%s %d:%02d", day, t.hour, t.minute)
    }

    fun load(r: SavedRoute) {
        points.clear()
        r.points.forEach { points.add(PointField(it.name, it)) }
        profile = r.settings.profile
        classes = r.settings.classes ?: emptyMap()
        loop = r.settings.loop
        roundTrip = r.settings.roundTrip
        result = null
    }
}

/** how many metres from the start along the line [[lat, lon], ...] a point lies (projection onto the nearest segment). */
fun along(line: List<List<Double>>, p: Place): Double {
    var cum = 0.0
    var best = 0.0
    var bestD = Double.MAX_VALUE
    for (i in 0 until line.size - 1) {
        val a = line[i]; val b = line[i + 1]
        val kx = cos(Math.toRadians(a[0]))
        val bx = (b[1] - a[1]) * kx; val by = b[0] - a[0]
        val px = (p.lon - a[1]) * kx; val py = p.lat - a[0]
        val l2 = bx * bx + by * by
        val f = if (l2 > 0) ((px * bx + py * by) / l2).coerceIn(0.0, 1.0) else 0.0
        val d = hypot(px - f * bx, py - f * by)
        val segM = hypot(bx, by) * 111_195.0
        if (d < bestD) { bestD = d; best = cum + segM * f }
        cum += segM
    }
    return best
}
