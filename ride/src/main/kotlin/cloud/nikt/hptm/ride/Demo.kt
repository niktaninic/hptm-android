package cloud.nikt.hptm.ride

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** przebiegi testowe bez serwera: stanie w punkcie i kółko - do sprawdzenia, czy pozorowanie w ogóle działa. */
object Demo {
    private const val EARTH_RADIUS = 6_371_000.0

    /** stoi w miejscu (z lekkim szumem dokładności, jak telefon leżący na stole). */
    fun point(lat: Double, lon: Double, seconds: Int = 3600): Ride {
        val n = seconds + 1
        return Ride(
            id = "demo-point", name = "stoję w punkcie", loop = true,
            samples = Samples(
                t = DoubleArray(n) { it.toDouble() },
                lat = DoubleArray(n) { lat }, lon = DoubleArray(n) { lon },
                v = DoubleArray(n), heading = DoubleArray(n),
                accuracy = DoubleArray(n) { 4.0 + 2.0 * sin(it / 17.0) }, alt = DoubleArray(n) { 20.0 },
            ),
        )
    }

    /** kółko o promieniu [radiusM] ze stałą prędkością [kmh], w pętli. */
    fun circle(lat: Double, lon: Double, radiusM: Double = 300.0, kmh: Double = 50.0): Ride {
        val v = kmh / 3.6
        val period = 2 * PI * radiusM / v
        val n = period.toInt() + 1
        val t = DoubleArray(n) { it.toDouble() }
        val angle = DoubleArray(n) { 2 * PI * it / period }
        val dLat = radiusM / EARTH_RADIUS * 180 / PI
        val dLon = dLat / cos(lat * PI / 180)
        return Ride(
            id = "demo-circle", name = "kółko ${kmh.toInt()} km/h", loop = true,
            samples = Samples(
                t = t,
                lat = DoubleArray(n) { lat + dLat * cos(angle[it]) },
                lon = DoubleArray(n) { lon + dLon * sin(angle[it]) },
                v = DoubleArray(n) { v },
                // jazda zgodnie z ruchem wskazówek zegara: z północy na wschód → kurs = kąt + 90°
                heading = DoubleArray(n) { ((angle[it] * 180 / PI) + 90) % 360 },
                accuracy = DoubleArray(n) { 3.5 },
                alt = DoubleArray(n) { 20.0 },
            ),
        )
    }
}
