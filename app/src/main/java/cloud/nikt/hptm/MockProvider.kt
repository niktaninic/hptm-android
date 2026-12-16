package cloud.nikt.hptm

import android.app.AppOpsManager
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import cloud.nikt.hptm.ride.Position

/**
 * feeding a fake location through LocationManager test providers (GPS, network, fused).
 * only works when HPTM is picked as the mock location app in Developer options -
 * otherwise the system throws SecurityException.
 */
class MockProvider(private val ctx: Context) {
    private val lm = ctx.getSystemService(LocationManager::class.java)
    private val added = mutableListOf<String>()

    /** Fused from Google Play - Google Maps, Bump and most apps take their location from it. */
    private val google: FusedLocationProviderClient? = try {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) == ConnectionResult.SUCCESS)
            LocationServices.getFusedLocationProviderClient(ctx) else null
    } catch (_: Throwable) { null }
    private var googleEnabled = false

    /** providers we fake. "fused" can't be added on every phone - then we skip it. */
    private val providers = buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
    }

    fun enable() {
        // Google Play mock mode: from now on fused only reports our positions (no real GPS/Wi-Fi)
        google?.let { g ->
            try {
                g.setMockMode(true)
                    .addOnSuccessListener { googleEnabled = true }
                    .addOnFailureListener { Log.w("HPTM", "setMockMode: ${it.message}") }
            } catch (e: SecurityException) {
                Log.w("HPTM", "setMockMode: ${e.message}")
            }
        }
        for (d in providers) {
            try {
                try { lm.removeTestProvider(d) } catch (_: IllegalArgumentException) {}
                addProvider(d)
                lm.setTestProviderEnabled(d, true)
                added += d
            } catch (e: IllegalArgumentException) {
                // e.g. fused reserved by the system - tough luck, GPS and network are enough for most apps
                if (d == LocationManager.GPS_PROVIDER) throw e
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun addProvider(d: String) {
        val gps = d == LocationManager.GPS_PROVIDER
        if (Build.VERSION.SDK_INT >= 31) {
            lm.addTestProvider(
                d,
                ProviderProperties.Builder()
                    .setHasNetworkRequirement(!gps)
                    .setHasSatelliteRequirement(gps)
                    .setHasAltitudeSupport(true)
                    .setHasSpeedSupport(true)
                    .setHasBearingSupport(true)
                    .setPowerUsage(if (gps) ProviderProperties.POWER_USAGE_HIGH else ProviderProperties.POWER_USAGE_LOW)
                    .setAccuracy(ProviderProperties.ACCURACY_FINE)
                    .build(),
            )
        } else {
            lm.addTestProvider(
                d, !gps, gps, false, false, true, true, true,
                if (gps) Criteria.POWER_HIGH else Criteria.POWER_LOW, Criteria.ACCURACY_FINE,
            )
        }
    }

    fun push(p: Position) {
        val now = System.currentTimeMillis()
        val nanos = SystemClock.elapsedRealtimeNanos()
        for (d in added) {
            val l = Location(d).apply {
                latitude = p.lat
                longitude = p.lon
                altitude = p.alt
                speed = p.v.toFloat()
                bearing = p.heading.toFloat()
                // network is less accurate than GPS
                accuracy = (if (d == LocationManager.NETWORK_PROVIDER) p.accuracy * 4 else p.accuracy).toFloat()
                verticalAccuracyMeters = (p.accuracy * 1.5).toFloat()
                speedAccuracyMetersPerSecond = 0.5f
                bearingAccuracyDegrees = if (p.v > 1) 5f else 90f
                time = now
                elapsedRealtimeNanos = nanos
                if (Build.VERSION.SDK_INT >= 33) elapsedRealtimeUncertaintyNanos = 1_000_000.0
            }
            lm.setTestProviderLocation(d, l)
        }
        google?.let { g ->
            val l = Location("fused").apply {
                latitude = p.lat; longitude = p.lon; altitude = p.alt
                speed = p.v.toFloat(); bearing = p.heading.toFloat(); accuracy = p.accuracy.toFloat()
                verticalAccuracyMeters = (p.accuracy * 1.5).toFloat()
                speedAccuracyMetersPerSecond = 0.5f
                bearingAccuracyDegrees = if (p.v > 1) 5f else 90f
                time = now; elapsedRealtimeNanos = nanos
            }
            try { g.setMockLocation(l).addOnFailureListener { Log.w("HPTM", "setMockLocation: ${it.message}") } } catch (_: SecurityException) {}
        }
    }

    fun disable() {
        google?.let { g -> try { g.setMockMode(false) } catch (_: Exception) {} }
        googleEnabled = false
        for (d in added) {
            try { lm.setTestProviderEnabled(d, false) } catch (_: Exception) {}
            try { lm.removeTestProvider(d) } catch (_: Exception) {}
        }
        added.clear()
    }

    companion object {
        /** whether HPTM is picked as the mock location app. */
        fun isSelectedMockApp(ctx: Context): Boolean {
            val ops = ctx.getSystemService(AppOpsManager::class.java)
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), ctx.packageName)
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), ctx.packageName)
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
