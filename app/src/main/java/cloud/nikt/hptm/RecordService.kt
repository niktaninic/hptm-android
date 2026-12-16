package cloud.nikt.hptm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cloud.nikt.hptm.ride.Samples
import cloud.nikt.hptm.ui.AppModel
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * nagrywanie prawdziwej jazdy: gps co sekundę, na koniec leci na serwer jako zwykły przebieg
 * i potem można go odtworzyć na dowolnym telefonie. pozorowanie musi być wtedy wyłączone,
 * inaczej nagrałbyś samego siebie.
 */
class RecordService : Service() {
    data class State(val recording: Boolean = false, val points: Int = 0, val meters: Double = 0.0, val startedAt: Long = 0, val kmh: Double = 0.0)

    private val t = ArrayList<Double>()
    private val lat = ArrayList<Double>()
    private val lon = ArrayList<Double>()
    private val v = ArrayList<Double>()
    private val heading = ArrayList<Double>()
    private val acc = ArrayList<Double>()
    private val alt = ArrayList<Double>()
    private var last: Location? = null

    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val callback = object : LocationCallback() {
        override fun onLocationResult(r: LocationResult) { r.locations.forEach(::add) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start()
            ACTION_STOP -> finish(intent.getStringExtra(EXTRA_NAME) ?: "", save = true)
            ACTION_DISCARD -> finish("", save = false)
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission") // zgoda sprawdzana w UI przed startem
    private fun start() {
        if (_state.value.recording) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "nagrywanie jazdy", NotificationManager.IMPORTANCE_LOW))
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        listOf(t, lat, lon, v, heading, acc, alt).forEach { it.clear() }
        last = null
        _state.value = State(recording = true, startedAt = System.currentTimeMillis())
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000).setMinUpdateIntervalMillis(1000).build()
        client.requestLocationUpdates(req, callback, Looper.getMainLooper())
    }

    private fun add(l: Location) {
        val mock = if (android.os.Build.VERSION.SDK_INT >= 31) l.isMock else @Suppress("DEPRECATION") l.isFromMockProvider
        if (mock) return // to nasze własne pozorowanie, nie prawdziwa jazda
        val sec = l.elapsedRealtimeNanos / 1e9
        if (t.isNotEmpty() && sec <= t.last()) return
        val prev = last
        t += sec; lat += l.latitude; lon += l.longitude
        v += if (l.hasSpeed()) l.speed.toDouble() else 0.0
        heading += if (l.hasBearing()) l.bearing.toDouble() else heading.lastOrNull() ?: 0.0
        acc += if (l.hasAccuracy()) l.accuracy.toDouble() else 5.0
        alt += if (l.hasAltitude()) l.altitude else 0.0
        last = l
        val s = _state.value
        _state.value = s.copy(points = t.size, meters = s.meters + (prev?.distanceTo(l)?.toDouble() ?: 0.0), kmh = v.last() * 3.6)
        if (t.size % 5 == 0) getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun finish(name: String, save: Boolean) {
        client.removeLocationUpdates(callback)
        val samples = if (save && t.size >= 10) Samples(
            t.toDoubleArray(), lat.toDoubleArray(), lon.toDoubleArray(), v.toDoubleArray(),
            heading.toDoubleArray(), acc.toDoubleArray(), alt.toDoubleArray(),
        ) else null
        _state.value = State()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        when {
            samples != null -> AppModel.uploadRecording(name, samples)
            save -> AppModel.message = "za krótkie nagranie, nic nie wysłałem"
        }
    }

    override fun onDestroy() {
        client.removeLocationUpdates(callback)
        super.onDestroy()
    }

    private fun notification(): Notification {
        val s = _state.value
        val stop = PendingIntent.getService(this, 11, Intent(this, RecordService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("nagrywam jazdę")
            .setContentText("${(s.meters / 1000 * 10).roundToInt() / 10.0} km · ${s.kmh.roundToInt()} km/h")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(0, "zakończ i wyślij", stop)
            .build()
    }

    companion object {
        private const val CHANNEL = "record"
        private const val NOTIFICATION_ID = 7
        const val ACTION_START = "record_start"
        const val ACTION_STOP = "record_stop"
        const val ACTION_DISCARD = "record_discard"
        const val EXTRA_NAME = "name"

        private val _state = MutableStateFlow(State())
        val state: StateFlow<State> = _state.asStateFlow()

        fun start(ctx: Context) =
            ContextCompat.startForegroundService(ctx, Intent(ctx, RecordService::class.java).setAction(ACTION_START))
        fun stop(ctx: Context, name: String) =
            ctx.startService(Intent(ctx, RecordService::class.java).setAction(ACTION_STOP).putExtra(EXTRA_NAME, name))
        fun discard(ctx: Context) =
            ctx.startService(Intent(ctx, RecordService::class.java).setAction(ACTION_DISCARD))
    }
}
