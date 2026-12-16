package cloud.nikt.hptm

import cloud.nikt.hptm.i18n.t
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import cloud.nikt.hptm.ride.Ride

/**
 * kafelek w szybkich ustawieniach: w trakcie jazdy pauza/wznów, a gdy nic nie jedzie - start ostatniego przebiegu.
 */
class QuickTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val s = Control.state.value
        if (s.running) {
            MockService.send(this, MockService.ACTION_TOGGLE_PAUSE)
        } else {
            val file = MockService.lastRideFile(this)
            val r = try { Ride.fromJson(file.readText()) } catch (_: Exception) { null } ?: return
            MockService.drive(this, r)
        }
        // stan zmieni się za chwilę
        qsTile?.let { it.state = if (s.running && !s.paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE; it.updateTile() }
    }

    private fun refresh() {
        val t = qsTile ?: return
        val s = Control.state.value
        t.state = when {
            s.running && !s.paused -> Tile.STATE_ACTIVE
            MockService.lastRideFile(this).exists() || s.running -> Tile.STATE_INACTIVE
            else -> Tile.STATE_UNAVAILABLE
        }
        t.label = "HPTM"
        t.subtitle = when {
            s.running && s.paused -> t("pauza")
            s.running -> s.position?.let { "${it.kmh.toInt()} km/h" } ?: t("jedzie")
            else -> t("ostatnia trasa")
        }
        t.updateTile()
    }
}
