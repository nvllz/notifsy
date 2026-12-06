package com.nvllz.notifsy.util

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

object SystemZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock =
        if (zone == getZone()) this else Clock.system(zone)

    override fun instant(): Instant = Instant.now()
}
