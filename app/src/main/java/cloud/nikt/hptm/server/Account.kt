package cloud.nikt.hptm.server

import android.content.Context
import cloud.nikt.hptm.BuildConfig
import java.io.File

/** server url, token and device id after pairing (SharedPreferences, private to the app). */
class Account(ctx: Context) {
    private val p = ctx.getSharedPreferences("account", Context.MODE_PRIVATE)

    init {
        migrateLegacy(ctx)
    }

    var server: String
        get() = p.getString("server", null) ?: BuildConfig.SERVER_URL
        set(v) = p.edit().putString("server", v).apply()
    var token: String?
        get() = p.getString("token", null)
        set(v) = p.edit().putString("token", v).apply()
    var device: String?
        get() = p.getString("device", null)
        set(v) = p.edit().putString("device", v).apply()
    var name: String?
        get() = p.getString("name", null)
        set(v) = p.edit().putString("name", v).apply()
    /** number of the last executed panel command (so it doesn't run twice after a reconnect) */
    var lastCommand: Long
        get() = p.getLong("last_command", 0)
        set(v) = p.edit().putLong("last_command", v).apply()
    /** whether to keep a permanent connection to the panel (listening in the service) */
    var listen: Boolean
        get() = p.getBoolean("listen", true)
        set(v) = p.edit().putBoolean("listen", v).apply()

    val paired: Boolean get() = token != null && device != null

    fun logout() {
        p.edit().remove("token").remove("device").remove("name").remove("last_command").apply()
    }

    /**
     * the version with polish names kept pairing in "konto" - move it over, so an update doesn't
     * mean pairing the phone again (the device account on the server stays the same).
     */
    private fun migrateLegacy(ctx: Context) {
        val old = ctx.getSharedPreferences("konto", Context.MODE_PRIVATE)
        if (old.all.isEmpty()) return
        p.edit().apply {
            old.getString("serwer", null)?.let { putString("server", it) }
            old.getString("token", null)?.let { putString("token", it) }
            old.getString("urzadzenie", null)?.let { putString("device", it) }
            old.getString("nazwa", null)?.let { putString("name", it) }
            putBoolean("listen", old.getBoolean("nasluch", true))
        }.apply()
        old.edit().clear().apply()
        // the last ride in the old format won't load anyway
        File(ctx.filesDir, "ostatni-przebieg.json").delete()
    }
}
