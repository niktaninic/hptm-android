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
import cloud.nikt.hptm.ride.Demo
import cloud.nikt.hptm.ride.Position
import cloud.nikt.hptm.ride.Segment
import cloud.nikt.hptm.server.POI
import cloud.nikt.hptm.server.POIList
import cloud.nikt.hptm.server.Place
import cloud.nikt.hptm.server.ProfileInfo
import cloud.nikt.hptm.server.Profiles
import cloud.nikt.hptm.server.RideResult
import cloud.nikt.hptm.server.RideSummary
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

    @Before fun setUp() {
        AppModel.init(ApplicationProvider.getApplicationContext())
        I18n.set("pl", save = false) // robolectric runs in en-US
        AppModel.updateMapMode(false)
        AppModel.paired = true
        AppModel.profiles = Profiles(mapOf("normal" to ProfileInfo()), emptyList(), mapOf("poi" to true, "traffic" to true))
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
        AppModel.points[0].text = "Warszawa, Marszałkowska"; AppModel.points[0].place = Place("Warszawa", lat = 52.2297, lon = 21.0122)
        AppModel.points[1].text = "Łódź, Piotrkowska"; AppModel.points[1].place = Place("Łódź", lat = 51.7592, lon = 19.4560)
        AppModel.result = RideResult(
            id = "r1", name = "Warszawa → Łódź",
            summary = RideSummary(lengthM = 34200.0, durationS = 2460.0, vmaxKmh = 118.0, avgKmh = 50.0, stops = 6, source = "valhalla"),
            speed = (0..200).map { i -> val km = i * 0.17; val lim = if (km < 6) 50.0 else 90.0; listOf(km, lim * (0.8 + 0.2 * kotlin.math.sin(i / 6.0)), lim) },
        )
        AppModel.poi["r1"] = POIList(
            listOf(POI("signal", 54.1, 18.7)),
            mapOf("signal" to 32, "crossing" to 40, "give_way" to 21, "stop" to 5, "rail" to 1, "camera" to 2),
        )
        show()
        shot("$dir/jazda-wynik.png")
    }

    @Test fun riding() = riding("src/test/zrzuty")
    @Test fun ridingEn() { I18n.set("en", save = false); riding("src/test/zrzuty/en") }

    private fun riding(dir: String) {
        val ride = Demo.circle(52.2297, 21.0122).copy(id = "r2", name = "Warszawa → Kraków", segments = listOf(Segment(0.0, "DK91", 90, "primary")))
        Control.update {
            it.copy(ride = ride, running = true, rate = 2.0, position = Position(52.23, 21.01, 25.0, 160.0, 3.0, 20.0, ride.duration * 0.37, 0.37, 0))
        }
        show()
        shot("$dir/jazda-w-trakcie.png")
        Control.update { Control.State() }
    }

    @Test fun routes() = routes("src/test/zrzuty", "TRASY")
    @Test fun routesEn() { I18n.set("en", save = false); routes("src/test/zrzuty/en", "ROUTES") }

    private fun routes(dir: String, tab: String) {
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
