package cloud.nikt.hptm.ride

/** jedna chwila przejazdu - to, co trafia do pozorowanej lokalizacji. */
data class Position(
    val lat: Double,
    val lon: Double,
    /** m/s */
    val v: Double,
    /** stopnie 0-360 */
    val heading: Double,
    /** metry */
    val accuracy: Double,
    val alt: Double,
    /** sekunda przebiegu (w obrębie jednego okrążenia) */
    val t: Double,
    /** 0..1 - ile przebiegu za nami */
    val progress: Double,
    /** indeks odcinka z [Ride.segments] albo -1 */
    val segment: Int,
) {
    val kmh: Double get() = v * 3.6
}

/** pozycja w danej sekundzie przebiegu: interpolacja liniowa między sąsiednimi próbkami. */
fun Ride.positionAt(time: Double): Position {
    val p = samples
    val t0 = p.t.first()
    val n = size
    var t = time + t0
    if (loop && duration > 0) {
        t = t0 + ((time % duration) + duration) % duration
    }
    t = t.coerceIn(t0, p.t.last())

    // ostatnia próbka z czasem <= t
    var lo = 0
    var hi = n - 1
    while (lo < hi) {
        val mid = (lo + hi + 1) ushr 1
        if (p.t[mid] <= t) lo = mid else hi = mid - 1
    }
    val i = lo
    val j = minOf(i + 1, n - 1)
    val f = if (j == i) 0.0 else (t - p.t[i]) / (p.t[j] - p.t[i])
    fun lerp(a: DoubleArray) = a[i] + (a[j] - a[i]) * f

    return Position(
        lat = lerp(p.lat),
        lon = lerp(p.lon),
        v = lerp(p.v),
        heading = angleLerp(p.heading[i], p.heading[j], f),
        accuracy = lerp(p.accuracy),
        alt = lerp(p.alt),
        t = t - t0,
        progress = if (duration > 0) (t - t0) / duration else 1.0,
        segment = segmentAt(t - t0),
    )
}

fun Ride.segmentAt(t: Double): Int {
    var result = -1
    for ((k, s) in segments.withIndex()) if (s.fromT <= t) result = k else break
    return result
}

/** interpolacja kąta najkrótszą drogą (350° → 10° przez 0°, a nie przez 180°). */
internal fun angleLerp(a: Double, b: Double, f: Double): Double {
    var d = (b - a) % 360.0
    if (d > 180) d -= 360 else if (d < -180) d += 360
    return ((a + d * f) % 360.0 + 360.0) % 360.0
}
