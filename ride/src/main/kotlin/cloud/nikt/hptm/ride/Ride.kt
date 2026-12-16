package cloud.nikt.hptm.ride

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * gotowy przebieg jazdy policzony przez serwer: próbki co ~1 s (czas od startu, pozycja, prędkość...).
 * telefon nic nie liczy - tylko interpoluje między próbkami i podaje wynik jako pozorowaną lokalizację.
 * kolumny zamiast listy obiektów: godzina jazdy to ~3600 próbek, a tak JSON jest kilka razy mniejszy.
 */
@Serializable
data class Ride(
    val version: Int = 1,
    val id: String = "",
    val name: String = "",
    /** po dojechaniu do końca zaczyna od początku (serwer liczy wtedy trasę zamkniętą albo tam i z powrotem) */
    val loop: Boolean = false,
    val samples: Samples,
    /** odcinki trasy do pokazania na ekranie (nazwa drogi, limit) - opcjonalne */
    val segments: List<Segment> = emptyList(),
) {
    init {
        val n = samples.t.size
        require(n >= 1) { "przebieg bez próbek" }
        require(listOf(samples.lat, samples.lon, samples.v, samples.heading, samples.accuracy, samples.alt).all { it.size == n }) {
            "kolumny próbek mają różne długości"
        }
        for (i in 1 until n) require(samples.t[i] > samples.t[i - 1]) { "czas próbek musi rosnąć (próbka $i)" }
    }

    val size: Int get() = samples.t.size
    /** czas trwania przejazdu w sekundach (od pierwszej do ostatniej próbki) */
    val duration: Double get() = samples.t.last() - samples.t.first()

    companion object {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        fun fromJson(text: String): Ride = json.decodeFromString(serializer(), text)
    }

    fun toJson(): String = json.encodeToString(serializer(), this)
}

@Serializable
class Samples(
    /** sekundy od startu, rosnąco */
    val t: DoubleArray,
    val lat: DoubleArray,
    val lon: DoubleArray,
    /** prędkość m/s */
    val v: DoubleArray,
    /** kurs w stopniach 0-360 (0 = północ) */
    val heading: DoubleArray,
    /** dokładność pozioma w metrach (udawana, jak w prawdziwym GPS) */
    val accuracy: DoubleArray,
    /** wysokość n.p.m. w metrach */
    val alt: DoubleArray,
)

@Serializable
data class Segment(
    /** od której sekundy przebiegu */
    @SerialName("from") val fromT: Double,
    val road: String = "",
    /** ograniczenie prędkości w km/h (jeśli znane) */
    val limit: Int? = null,
    /** klasa drogi: city, national, expressway, motorway... */
    @SerialName("class") val roadClass: String = "",
)
