package cloud.nikt.hptm.ride

/**
 * czas przebiegu: ile sekund „przejechaliśmy”, z pauzą, przyspieszeniem (×2, ×5...) i przewijaniem.
 * [now] to monotoniczny zegar w milisekundach (na Androidzie SystemClock.elapsedRealtime).
 */
class Clock(private val now: () -> Long) {
    var rate: Double = 1.0
        private set
    var paused: Boolean = true
        private set
    private var baseSim = 0.0
    private var baseReal = 0L

    fun time(): Double = if (paused) baseSim else baseSim + (now() - baseReal) / 1000.0 * rate

    fun start() {
        if (!paused) return
        baseReal = now()
        paused = false
    }

    fun pause() {
        if (paused) return
        baseSim = time()
        paused = true
    }

    fun setRate(newRate: Double) {
        require(newRate > 0) { "tempo musi być dodatnie" }
        baseSim = time()
        baseReal = now()
        rate = newRate
    }

    fun seek(toSecond: Double) {
        baseSim = toSecond.coerceAtLeast(0.0)
        baseReal = now()
    }
}

/** przebieg + zegar: co chwilę pytasz o [position], a [finished] mówi, że dojechaliśmy (bez pętli). */
class Player(val ride: Ride, val clock: Clock) {
    fun position(): Position = ride.positionAt(clock.time())
    val finished: Boolean get() = !ride.loop && clock.time() >= ride.duration
}
