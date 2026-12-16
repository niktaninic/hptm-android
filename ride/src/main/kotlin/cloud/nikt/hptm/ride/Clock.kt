package cloud.nikt.hptm.ride

/**
 * ride time: how many seconds we've "driven", with pause, speed-up (×2, ×5...) and seeking.
 * [now] is a monotonic clock in milliseconds (SystemClock.elapsedRealtime on Android).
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
        require(newRate > 0) { "rate must be positive" }
        baseSim = time()
        baseReal = now()
        rate = newRate
    }

    fun seek(toSecond: Double) {
        baseSim = toSecond.coerceAtLeast(0.0)
        baseReal = now()
    }
}

/** ride + clock: keep asking for [position], [finished] says we've arrived (when not looping). */
class Player(val ride: Ride, val clock: Clock) {
    fun position(): Position = ride.positionAt(clock.time())
    val finished: Boolean get() = !ride.loop && clock.time() >= ride.duration
}
