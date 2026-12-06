package com.nvllz.notifsy.data

import com.nvllz.notifsy.R

enum class ScheduledAlert(val iconRes: Int) {
    RING_VIBRATE(R.drawable.ic_sound_ring),
    VIBRATE_ONLY(R.drawable.ic_sound_vibrate),
    SILENT(R.drawable.ic_sound_silent),
}
