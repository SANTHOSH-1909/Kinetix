package com.example.kinetix

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: turn Kinetix on/off from the notification shade. */
class ServiceTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val p = Prefs(this)
        p.serviceEnabled = !p.serviceEnabled
        try {
            if (p.serviceEnabled) ShakeService.start(this) else ShakeService.stop(this)
        } catch (e: Exception) {
            p.serviceEnabled = false
            ActionRunner.toast(this, "Open Kinetix once to start the service")
        }
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        t.state = if (Prefs(this).serviceEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}
