package cloud.nikt.hptm.server

import cloud.nikt.hptm.i18n.t
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true; coerceInputValues = true }

@Serializable
data class Place(
    val name: String = "",
    val description: String = "",
    val lat: Double,
    val lon: Double,
    /** postój w tym punkcie (sekundy) i rodzaj: fuel, break, stop */
    @SerialName("stop_s") val stopS: Double = 0.0,
    val kind: String = "",
)

/** stacja paliw przy trasie (km - gdzie na trasie, off - metry od linii). */
@Serializable
data class Station(val name: String = "", val brand: String = "", val lat: Double, val lon: Double, val km: Double = 0.0, val off: Double = 0.0)

/** znak przy trasie z OSM: signal · stop · give_way · crossing · rail · camera. */
@Serializable
data class POI(val kind: String, val lat: Double, val lon: Double, val km: Double = 0.0, val maxspeed: String = "")

@Serializable
data class POIList(val poi: List<POI> = emptyList(), val counts: Map<String, Int> = emptyMap())

val POI_LABELS get() = linkedMapOf(
    "signal" to t("sygnalizacja"), "stop" to "STOP", "give_way" to t("ustąp"), "rail" to t("przejazd kolejowy"),
    "camera" to t("fotoradar"), "crossing" to t("przejście"),
)

/** zaplanowany start (serwer sam wyśle „jedź” o godzinie [at]). */
@Serializable
data class Scheduled(val ride: String = "", val at: String = "", val rate: Double = 0.0)

@Serializable
data class SpeedRange(val from: Double, val to: Double)

@Serializable
data class RideRequest(
    val points: List<Place>,
    val name: String? = null,
    val profile: String = "normal",
    val classes: Map<String, SpeedRange>? = null,
    val loop: Boolean = false,
    @SerialName("round_trip") val roundTrip: Boolean = false,
    val source: String? = null,
    /** RFC 3339; null = teraz (od tego zależy tłok na drogach) */
    val departure: String? = null,
    /** zielona fala: po zielonym kolejne światła prawie zawsze też zielone */
    @SerialName("green_wave") val greenWave: Boolean = false,
)

/** własny profil prędkości (wspólny z panelem) */
@Serializable
data class Preset(val id: String = "", val name: String, val base: String, val classes: Map<String, SpeedRange> = emptyMap())

/** nagrana jazda na serwerze */
@Serializable
data class Recorded(val id: String, val name: String = "", val summary: RideSummary = RideSummary())

@Serializable
data class RideSummary(
    @SerialName("length_m") val lengthM: Double = 0.0,
    @SerialName("duration_s") val durationS: Double = 0.0,
    @SerialName("vmax_kmh") val vmaxKmh: Double = 0.0,
    @SerialName("avg_kmh") val avgKmh: Double = 0.0,
    val stops: Int = 0,
    val source: String = "",
    /** średni tłok 0 (pusto) ... 1 (korki) */
    val traffic: Double = 0.0,
    val overtakes: Int = 0,
)

@Serializable
data class RideResult(
    val id: String,
    val name: String = "",
    val summary: RideSummary = RideSummary(),
    /** [[lat, lon], ...] uproszczona linia do mapy */
    val line: List<List<Double>> = emptyList(),
    val departure: String = "",
    /** prawdziwy ruch z TomTom */
    val live: Boolean = false,
    /** wykres: [km, km/h, limit] */
    val speed: List<List<Double>> = emptyList(),
)

@Serializable
data class ProfileInfo(val name: String = "", val classes: Map<String, SpeedRange> = emptyMap())

@Serializable
data class Profiles(
    val profiles: Map<String, ProfileInfo> = emptyMap(),
    val classes: List<String> = emptyList(),
    val features: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class RouteSettings(
    val profile: String = "normal",
    val classes: Map<String, SpeedRange>? = null,
    val loop: Boolean = false,
    @SerialName("round_trip") val roundTrip: Boolean = false,
)

@Serializable
data class SavedRoute(
    val id: String = "",
    val name: String,
    val points: List<Place>,
    val settings: RouteSettings = RouteSettings(),
)

/** polecenie z panelu (pole „command” w rekordzie urządzenia). */
@Serializable
data class Command(
    val seq: Long = 0,
    val action: String = "",
    val ride: String = "",
    val rate: Double = 0.0,
    @SerialName("from_s") val fromS: Double = 0.0,
)

@Serializable
data class ReportedPosition(val lat: Double, val lon: Double, val v: Double, val heading: Double, val progress: Double, val rate: Double)

@Serializable
data class DeviceState(val state: String, val ride: String = "", val position: ReportedPosition? = null)

/** link z kodu QR: hptm://pair?s=<serwer>&c=<kod> */
data class PairingLink(val server: String, val code: String) {
    companion object {
        fun parse(link: String): PairingLink? {
            val u = try { java.net.URI(link.trim()) } catch (_: Exception) { return null }
            if (u.scheme != "hptm" || u.host != "pair") return null
            val q = (u.rawQuery ?: return null).split("&").associate {
                val (k, v) = (it.split("=", limit = 2) + "").take(2)
                k to java.net.URLDecoder.decode(v, "UTF-8")
            }
            val s = q["s"]?.trimEnd('/') ?: return null
            val c = q["c"] ?: return null
            if (!s.startsWith("https://") && !s.startsWith("http://")) return null
            return PairingLink(s, c)
        }
    }
}

/** how busy, in words (same as the panel). */
fun trafficLabel(l: Double) = t(when {
    l < 0.2 -> "pusto"; l < 0.4 -> "zwyczajnie"; l < 0.6 -> "tłoczno"; l < 0.8 -> "duży ruch"; else -> "korki"
})

val STOP_ICONS = mapOf("fuel" to "⛽", "break" to "☕", "stop" to "⏸")
