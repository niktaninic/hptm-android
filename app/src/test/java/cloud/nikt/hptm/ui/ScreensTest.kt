package cloud.nikt.hptm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import cloud.nikt.hptm.Control
import cloud.nikt.hptm.i18n.I18n
import cloud.nikt.hptm.ride.Ride
import cloud.nikt.hptm.ride.Samples
import cloud.nikt.hptm.ride.Position
import cloud.nikt.hptm.ride.Segment
import cloud.nikt.hptm.server.POI
import cloud.nikt.hptm.server.POIList
import cloud.nikt.hptm.server.Place
import cloud.nikt.hptm.server.ProfileInfo
import cloud.nikt.hptm.server.Profiles
import cloud.nikt.hptm.server.RideResult
import cloud.nikt.hptm.server.RideSummary
import cloud.nikt.hptm.server.Recorded
import cloud.nikt.hptm.server.RouteSettings
import cloud.nikt.hptm.server.SavedRoute
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.robolectric.Shadows.shadowOf
import kotlin.math.atan2
import kotlin.math.cos
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * how the app looks without a phone: Robolectric renders the screens on the JVM (no map - MapLibre needs a real GPU),
 * Roborazzi saves screenshots to app/src/test/zrzuty/ (polish) and app/src/test/zrzuty/en/ (english).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xxhdpi", sdk = [35])
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    /** a real Warszawa → Łódź drive computed by the server (src/test/resources), so every screen tells the same story */
    private val trip = Json.parseToJsonElement(javaClass.classLoader!!.getResource("warszawa-lodz.json")!!.readText()).jsonObject
    private val line = trip["line"]!!.jsonArray.map { p -> p.jsonArray.map { it.jsonPrimitive.double } }
    private val speed = trip["speed"]!!.jsonArray.map { p -> p.jsonArray.map { it.jsonPrimitive.double } }
    private val summary = trip["summary"]!!.jsonObject.let { o ->
        fun d(k: String) = o[k]!!.jsonPrimitive.double
        RideSummary(d("length_m"), d("duration_s"), d("vmax_kmh"), d("avg_kmh"), o["stops"]!!.jsonPrimitive.int, "valhalla", d("traffic"), o["overtakes"]!!.jsonPrimitive.int)
    }
    private val warszawa = Place("Warszawa, Plac Defilad", lat = 52.2297, lon = 21.0122)
    private val lodz = Place("Łódź, Piotrkowska", lat = 51.7592, lon = 19.4560)

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        // the phone is set up the way the readme says: location and notifications allowed
        shadowOf(app).grantPermissions(
            android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
        AppModel.init(app)
        I18n.set("pl", save = false) // robolectric runs in en-US
        AppModel.updateMapMode(false)
        // paired with a server that doesn't resolve (.example is reserved), so loads fail fast and nothing leaves the machine
        AppModel.account.server = "https://hptm.example"
        AppModel.account.name = "Pixel 9"
        AppModel.paired = true
        Control.update { it.copy(connected = true) }
        AppModel.profiles = Profiles(mapOf("normal" to ProfileInfo()), emptyList(), mapOf("poi" to true, "traffic" to true))
        AppModel.saved = listOf(SavedRoute("s1", "Warszawa → Łódź", listOf(warszawa, lodz), RouteSettings("normal")))
        AppModel.points[0].text = warszawa.name; AppModel.points[0].place = warszawa
        AppModel.points[1].text = lodz.name; AppModel.points[1].place = lodz
    }

    /** user data, but it'd look odd in polish on the english screenshots */
    private fun recorded() {
        val name = if (I18n.lang == "pl") "dojazd 16.12 08:10" else "commute 16.12 08:10"
        AppModel.recorded = listOf(Recorded("n1", name, RideSummary(lengthM = 12400.0, durationS = 1210.0)))
    }

    /** no server in tests, so loads fail - hide that notice, it's noise in the screenshots */
    private fun shot(path: String) {
        compose.waitForIdle()
        AppModel.message = null
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(path)
    }

    private fun show() = compose.setContent {
        HptmTheme(AppModel.accent) { Surface(color = MaterialTheme.colorScheme.background) { HptmApp() } }
    }

    @Test fun formAndResult() = formAndResult("src/test/zrzuty")
    @Test fun formAndResultEn() { I18n.set("en", save = false); formAndResult("src/test/zrzuty/en") }

    private fun formAndResult(dir: String) {
        AppModel.result = RideResult(id = "r1", name = "Warszawa → Łódź", summary = summary, line = line, speed = speed)
        AppModel.poi["r1"] = POIList(
            listOf(POI("signal", 52.2, 20.9)),
            mapOf("signal" to 14, "stop" to 4, "give_way" to 4, "rail" to 5, "camera" to 5, "crossing" to 5),
        )
        show()
        shot("$dir/jazda-wynik.png")
    }

    @Test fun riding() = riding("src/test/zrzuty")
    @Test fun ridingEn() { I18n.set("en", save = false); riding("src/test/zrzuty/en") }

    /** the same drive, 37% in: samples along the real line, spread over the real duration */
    private fun riding(dir: String) {
        val n = line.size
        val total = summary.durationS
        val heading = DoubleArray(n) { i ->
            val a = line[maxOf(0, i - 1)]; val b = line[minOf(n - 1, maxOf(1, i))]
            (Math.toDegrees(atan2((b[1] - a[1]) * cos(Math.toRadians(a[0])), b[0] - a[0])) + 360) % 360
        }
        val ride = Ride(
            id = "r1", name = "Warszawa → Łódź",
            samples = Samples(
                t = DoubleArray(n) { total * it / (n - 1) }, lat = DoubleArray(n) { line[it][0] }, lon = DoubleArray(n) { line[it][1] },
                v = DoubleArray(n) { summary.avgKmh / 3.6 }, heading = heading, accuracy = DoubleArray(n) { 3.5 }, alt = DoubleArray(n) { 110.0 },
            ),
            segments = listOf(Segment(0.0, "", 70, "national")),
        )
        val i = (n * 0.37).toInt()
        Control.update {
            it.copy(ride = ride, running = true, rate = 2.0, position = Position(line[i][0], line[i][1], 60 / 3.6, heading[i], 3.5, 110.0, total * 0.37, 0.37, 0))
        }
        show()
        shot("$dir/jazda-w-trakcie.png")
        Control.update { Control.State(connected = true) }
    }

    @Test fun routes() = routes("src/test/zrzuty", "TRASY")
    @Test fun routesEn() { I18n.set("en", save = false); routes("src/test/zrzuty/en", "ROUTES") }

    private fun routes(dir: String, tab: String) {
        recorded()
        show()
        compose.onNodeWithText(tab).performClick()
        shot("$dir/trasy.png")
    }

    @Test fun settings() = settings("src/test/zrzuty", "USTAWIENIA")
    @Test fun settingsEn() { I18n.set("en", save = false); settings("src/test/zrzuty/en", "SETTINGS") }

    private fun settings(dir: String, tab: String) {
        AppModel.updateAccent("neon")
        show()
        compose.onNodeWithText(tab).performClick()
        shot("$dir/ustawienia.png")
        AppModel.updateAccent("znak")
    }
}
