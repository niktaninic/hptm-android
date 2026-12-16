package cloud.nikt.hptm.ride

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * a ready ride computed by the server: samples every ~1 s (time from start, position, speed...).
 * the phone computes nothing - it only interpolates between samples and feeds the result as the mock location.
 * columns instead of a list of objects: an hour of driving is ~3600 samples, and this way the JSON is several times smaller.
 */
@Serializable
data class Ride(
    val version: Int = 1,
    val id: String = "",
    val name: String = "",
    /** starts over after reaching the end (the server then computes a closed loop or there-and-back) */
    val loop: Boolean = false,
    val samples: Samples,
    /** route segments to show on screen (road name, limit) - optional */
    val segments: List<Segment> = emptyList(),
) {
    init {
        val n = samples.t.size
        require(n >= 1) { "ride without samples" }
        require(listOf(samples.lat, samples.lon, samples.v, samples.heading, samples.accuracy, samples.alt).all { it.size == n }) {
            "sample columns have different lengths"
        }
        for (i in 1 until n) require(samples.t[i] > samples.t[i - 1]) { "sample time must increase (sample $i)" }
    }

    val size: Int get() = samples.t.size
    /** ride duration in seconds (first to last sample) */
    val duration: Double get() = samples.t.last() - samples.t.first()

    companion object {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        fun fromJson(text: String): Ride = json.decodeFromString(serializer(), text)
    }

    fun toJson(): String = json.encodeToString(serializer(), this)
}

@Serializable
class Samples(
    /** seconds from start, increasing */
    val t: DoubleArray,
    val lat: DoubleArray,
    val lon: DoubleArray,
    /** speed m/s */
    val v: DoubleArray,
    /** heading in degrees 0-360 (0 = north) */
    val heading: DoubleArray,
    /** horizontal accuracy in metres (faked, like a real GPS) */
    val accuracy: DoubleArray,
    /** altitude above sea level in metres */
    val alt: DoubleArray,
)

@Serializable
data class Segment(
    /** from which second of the ride */
    @SerialName("from") val fromT: Double,
    val road: String = "",
    /** speed limit in km/h (if known) */
    val limit: Int? = null,
    /** road class: city, national, expressway, motorway... */
    @SerialName("class") val roadClass: String = "",
)
