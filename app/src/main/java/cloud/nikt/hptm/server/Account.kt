package cloud.nikt.hptm.server

import android.content.Context
import cloud.nikt.hptm.BuildConfig
import java.io.File

/** adres serwera, token i id urządzenia po sparowaniu (SharedPreferences, prywatne dla apki). */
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
    /** numer ostatnio wykonanego polecenia z panelu (żeby nie wykonać drugi raz po ponownym połączeniu) */
    var lastCommand: Long
        get() = p.getLong("last_command", 0)
        set(v) = p.edit().putLong("last_command", v).apply()
    /** czy trzymać stałe połączenie z panelem (nasłuch w usłudze) */
    var listen: Boolean
        get() = p.getBoolean("listen", true)
        set(v) = p.edit().putBoolean("listen", v).apply()

    val paired: Boolean get() = token != null && device != null

    fun logout() {
        p.edit().remove("token").remove("device").remove("name").remove("last_command").apply()
    }

    /**
     * wersja z polskimi nazwami trzymała parowanie w „konto” - przenosimy, żeby po aktualizacji
     * nie parować telefonu od nowa (konto urządzenia na serwerze zostaje to samo).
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
        // ostatni przebieg w starym formacie i tak się nie wczyta
        File(ctx.filesDir, "ostatni-przebieg.json").delete()
    }
}
