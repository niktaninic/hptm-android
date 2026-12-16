package cloud.nikt.hptm.ride

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** test rides without a server: standing still and a circle - to check that mocking works at all. */
object Demo {
    private const val EARTH_RADIUS = 6_371_000.0

    /** stands still (with a bit of accuracy noise, like a phone lying on a table). */
    fun point(lat: Double, lon: Double, seconds: Int = 3600): Ride {
        val n = seconds + 1
        return Ride(
            id = "demo-point", name = "standing still", loop = true,
            samples = Samples(
                t = DoubleArray(n) { it.toDouble() },
                lat = DoubleArray(n) { lat }, lon = DoubleArray(n) { lon },
                v = DoubleArray(n), heading = DoubleArray(n),
                accuracy = DoubleArray(n) { 4.0 + 2.0 * sin(it / 17.0) }, alt = DoubleArray(n) { 20.0 },
            ),
        )
    }

    /** a circle of radius [radiusM] at a constant [kmh], looping. */
    fun circle(lat: Double, lon: Double, radiusM: Double = 300.0, kmh: Double = 50.0): Ride {
        val v = kmh / 3.6
        val period = 2 * PI * radiusM / v
        val n = period.toInt() + 1
        val t = DoubleArray(n) { it.toDouble() }
        val angle = DoubleArray(n) { 2 * PI * it / period }
        val dLat = radiusM / EARTH_RADIUS * 180 / PI
        val dLon = dLat / cos(lat * PI / 180)
        return Ride(
            id = "demo-circle", name = "circle ${kmh.toInt()} km/h", loop = true,
            samples = Samples(
                t = t,
                lat = DoubleArray(n) { lat + dLat * cos(angle[it]) },
                lon = DoubleArray(n) { lon + dLon * sin(angle[it]) },
                v = DoubleArray(n) { v },
                // driving clockwise: from north to east → heading = angle + 90°
                heading = DoubleArray(n) { ((angle[it] * 180 / PI) + 90) % 360 },
                accuracy = DoubleArray(n) { 3.5 },
                alt = DoubleArray(n) { 20.0 },
            ),
        )
    }
}
