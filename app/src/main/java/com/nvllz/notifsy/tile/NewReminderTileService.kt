package com.nvllz.notifsy.tile

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService
import com.nvllz.notifsy.quick.quickAddIntent

class NewReminderTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = quickAddIntent(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
