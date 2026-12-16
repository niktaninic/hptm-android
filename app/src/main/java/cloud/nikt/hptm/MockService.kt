package cloud.nikt.hptm

import cloud.nikt.hptm.i18n.t
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cloud.nikt.hptm.ride.Clock
import cloud.nikt.hptm.ride.Player
import cloud.nikt.hptm.ride.Ride
import cloud.nikt.hptm.server.Account
import cloud.nikt.hptm.server.Api
import cloud.nikt.hptm.server.Command
import cloud.nikt.hptm.server.DeviceState
import cloud.nikt.hptm.server.Listener
import cloud.nikt.hptm.server.ReportedPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * one foreground service for everything:
 *  - mocking: every [TICK_MS] computes the position from the ride and feeds it as the phone's location,
 *  - listening: a permanent connection to the server (realtime) - panel commands (drive, pause, rate, stop),
 *  - reporting: every few seconds sends the server its position and state (live view in the panel).
 * type "specialUse": it doesn't read location itself, and thanks to that "drive" from the panel works in the background too.
 *
 * states sent to the panel: waiting, driving, paused, arrived, stopped, error (new device: new).
 */
class MockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var listener: Job? = null
    private var reporter: Job? = null
    private var mock: MockProvider? = null
    private var player: Player? = null
    private lateinit var account: Account
    private lateinit var api: Api

    override fun onCreate() {
        super.onCreate()
        account = Account(this)
        api = Api({ account.server }, { account.token })
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        when (intent?.action) {
            ACTION_DRIVE -> {
                val p = pending
                pending = null
                if (p != null) start(p.ride, p.fromS, p.rate)
            }
            ACTION_TOGGLE_PAUSE -> player?.clock?.let { if (it.paused) resume() else pause() }
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_RATE -> setRate(intent.getDoubleExtra(EXTRA_RATE, 1.0))
            ACTION_SEEK -> seek(intent.getDoubleExtra(EXTRA_SECONDS, 0.0))
            ACTION_STOP -> stopRide()
            ACTION_SHUTDOWN -> { shutdown(); return START_NOT_STICKY }
            ACTION_LISTEN, null -> {}
        }
        startListener()
        if (player == null && listener == null) { shutdown(); return START_NOT_STICKY }
        return START_STICKY
    }

    // --- driving

    private fun start(ride: Ride, fromS: Double, rate: Double?) {
        loop?.cancel()
        mock?.disable()
        val m = MockProvider(this)
        try {
            m.enable()
        } catch (e: SecurityException) {
            Control.update { it.copy(running = false, error = t("wybierz HPTM w Opcjach programisty jako aplikację do pozorowania lokalizacji")) }
            reportNow("error")
            return
        }
        mock = m
        saveLast(ride)
        val r = rate?.takeIf { it > 0 } ?: Control.state.value.rate
        val clock = Clock { SystemClock.elapsedRealtime() }.apply { setRate(r); seek(fromS); start() }
        val pl = Player(ride, clock)
        player = pl
        Control.update { it.copy(ride = ride, running = true, paused = false, rate = r, error = null, finished = false) }

        loop = scope.launch {
            var tick = 0
            var arrivalReported = false
            while (isActive) {
                val p = pl.position()
                try {
                    m.push(p)
                } catch (e: SecurityException) {
                    Control.update { it.copy(error = t("pozorowanie wyłączone w Opcjach programisty")) }
                    stopRide()
                    break
                }
                val finished = pl.finished
                Control.update { it.copy(position = p, finished = finished) }
                if (tick++ % 5 == 0) refreshNotification()
                if (finished && !arrivalReported) { arrivalReported = true; reportNow("arrived") }
                delay(TICK_MS)
            }
        }
        startReporter()
    }

    private fun pause() {
        val c = player?.clock ?: return
        c.pause()
        Control.update { it.copy(paused = true) }
        refreshNotification(); reportNow()
    }

    private fun resume() {
        val c = player?.clock ?: return
        c.start()
        Control.update { it.copy(paused = false) }
        refreshNotification(); reportNow()
    }

    /** seeking within the ride (the slider on the drive screen). */
    private fun seek(s: Double) {
        val pl = player ?: return
        pl.clock.seek(s.coerceIn(0.0, pl.ride.duration))
        Control.update { it.copy(position = pl.position(), finished = pl.finished) }
        refreshNotification(); reportNow()
    }

    private fun setRate(r: Double) {
        if (r <= 0) return
        player?.clock?.setRate(r)
        Control.update { it.copy(rate = r) }
        reportNow()
    }

    private fun stopRide() {
        loop?.cancel(); loop = null
        mock?.disable(); mock = null
        player = null
        Control.update { it.copy(running = false, paused = false, position = null, finished = false) }
        reportNow("stopped")
        if (listener == null) shutdown() else refreshNotification()
    }

    private fun shutdown() {
        loop?.cancel(); loop = null
        listener?.cancel(); listener = null
        reporter?.cancel(); reporter = null
        mock?.disable(); mock = null
        player = null
        Control.update { it.copy(running = false, paused = false, position = null, connected = false) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // --- listening for panel commands

    private fun startListener() {
        if (listener != null || !account.paired || !account.listen) return
        val id = account.device ?: return
        listener = Listener(
            api, { account.server }, { account.token }, id,
            onCommand = { c -> scope.launch { execute(c) } },
            onConnection = { ok ->
                Control.update { it.copy(connected = ok) }
                if (ok) scope.launch {
                    // a command issued while we were away
                    try { api.command(id)?.let { execute(it) } } catch (_: Exception) {}
                    reportNow()
                }
            },
        ).start(scope)
        startReporter()
    }

    @Synchronized private fun isNew(c: Command): Boolean {
        if (c.seq <= account.lastCommand) return false
        account.lastCommand = c.seq
        return true
    }

    private suspend fun execute(c: Command) {
        if (!isNew(c)) return
        // an old command (e.g. an hour old) - don't start a drive out of nowhere
        if (c.action == "drive" && System.currentTimeMillis() - c.seq > 10 * 60_000) return
        when (c.action) {
            "drive" -> try {
                val ride = api.ride(c.ride)
                scope.launch(Dispatchers.Main) { start(ride, c.fromS, c.rate.takeIf { it > 0 }) }
            } catch (e: Exception) {
                Control.update { it.copy(error = t("nie udało się pobrać przebiegu: {error}", "error" to e.message)) }
                reportNow("error")
            }
            "pause" -> scope.launch(Dispatchers.Main) { pause() }
            "resume" -> scope.launch(Dispatchers.Main) { resume() }
            "rate" -> scope.launch(Dispatchers.Main) { setRate(c.rate) }
            "stop" -> scope.launch(Dispatchers.Main) { stopRide() }
        }
    }

    // --- state report to the panel

    private fun startReporter() {
        if (reporter != null || !account.paired) return
        reporter = scope.launch {
            while (isActive) {
                reportNow()
                delay(if (player != null) 5_000 else 60_000)
            }
        }
    }

    private fun reportNow(forced: String? = null) {
        if (!account.paired) return
        val s = Control.state.value
        val p = s.position
        val state = forced ?: when {
            !s.running -> "waiting"
            s.finished -> "arrived"
            s.paused -> "paused"
            else -> "driving"
        }
        val ds = DeviceState(
            state = state,
            ride = if (s.running) s.ride?.id.orEmpty() else "",
            position = p?.let { ReportedPosition(it.lat, it.lon, it.v, it.heading, it.progress, s.rate) },
        )
        scope.launch { try { api.reportState(ds) } catch (_: Exception) {} }
    }

    // --- notification

    override fun onDestroy() {
        loop?.cancel()
        mock?.disable()
        scope.cancel()
        Control.update { it.copy(running = false, paused = false, position = null, connected = false) }
        super.onDestroy()
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, t("Pozorowanie"), NotificationManager.IMPORTANCE_LOW))
        nm.deleteNotificationChannel("pozorowanie") // channel from an old version
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    private fun refreshNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun notification(): Notification {
        val s = Control.state.value
        val p = s.position
        val text = when {
            !s.running -> if (s.connected) t("czekam na polecenia z panelu") else t("łączę z serwerem...")
            p == null -> "Start…"
            s.finished -> t("na miejscu")
            else -> "${p.kmh.roundToInt()} km/h · ${(p.progress * 100).roundToInt()}%" + if (s.paused) " · " + t("pauza") else ""
        }
        fun action(a: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, MockService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(if (s.running) s.ride?.name ?: "HPTM" else "HPTM")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        if (s.running) {
            b.addAction(0, if (s.paused) t("Jedź") else t("Pauza"), action(ACTION_TOGGLE_PAUSE, 1))
            b.addAction(0, t("Stop"), action(ACTION_STOP, 2))
        } else {
            b.addAction(0, t("Wyłącz"), action(ACTION_SHUTDOWN, 3))
        }
        return b.build()
    }

    private fun saveLast(r: Ride) {
        scope.launch(Dispatchers.IO) { try { lastRideFile(this@MockService).writeText(r.toJson()) } catch (_: Exception) {} }
    }

    private class PendingRide(val ride: Ride, val fromS: Double, val rate: Double?)

    companion object {
        const val TICK_MS = 1000L
        private const val CHANNEL = "mock"
        private const val NOTIFICATION_ID = 1
        const val ACTION_DRIVE = "drive"
        const val ACTION_TOGGLE_PAUSE = "toggle_pause"
        const val ACTION_PAUSE = "pause"
        const val ACTION_RESUME = "resume"
        const val ACTION_RATE = "rate"
        const val ACTION_STOP = "stop"
        const val ACTION_SHUTDOWN = "shutdown"
        const val ACTION_LISTEN = "listen"
        const val EXTRA_RATE = "rate"
        const val ACTION_SEEK = "seek"
        const val EXTRA_SECONDS = "seconds"

        /** ride to start (too big for an Intent, and we're in one process anyway) */
        @Volatile private var pending: PendingRide? = null

        fun lastRideFile(ctx: Context) = File(ctx.filesDir, "last-ride.json")

        fun drive(ctx: Context, ride: Ride, fromS: Double = 0.0, rate: Double? = null) {
            pending = PendingRide(ride, fromS, rate)
            Control.update { it.copy(ride = ride) }
            ContextCompat.startForegroundService(ctx, Intent(ctx, MockService::class.java).setAction(ACTION_DRIVE))
        }

        fun listen(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, MockService::class.java).setAction(ACTION_LISTEN))
        }

        fun seek(ctx: Context, seconds: Double) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, MockService::class.java).setAction(ACTION_SEEK).putExtra(EXTRA_SECONDS, seconds))
        }

        fun send(ctx: Context, action: String, rate: Double? = null) {
            val i = Intent(ctx, MockService::class.java).setAction(action)
            if (rate != null) i.putExtra(EXTRA_RATE, rate)
            ContextCompat.startForegroundService(ctx, i)
        }
    }
}
