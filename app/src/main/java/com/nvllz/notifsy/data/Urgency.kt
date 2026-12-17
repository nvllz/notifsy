package com.nvllz.notifsy.data

data class Urgency(
    val intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val maxRealerts: Int = DEFAULT_MAX_REALERTS,
    val soundMode: ScheduledAlert = ScheduledAlert.SILENT,
) {
    init {
        require(intervalMinutes in MIN_INTERVAL_MINUTES..MAX_INTERVAL_MINUTES) {
            "intervalMinutes must be in $MIN_INTERVAL_MINUTES..$MAX_INTERVAL_MINUTES"
        }
        require(maxRealerts in MIN_MAX_REALERTS..MAX_MAX_REALERTS) {
            "maxRealerts must be in $MIN_MAX_REALERTS..$MAX_MAX_REALERTS"
        }
    }

    companion object {
        const val MIN_INTERVAL_MINUTES = 5
        const val MAX_INTERVAL_MINUTES = 1440
        const val MIN_MAX_REALERTS = 1
        const val MAX_MAX_REALERTS = 10
        const val DEFAULT_INTERVAL_MINUTES = 5
        const val DEFAULT_MAX_REALERTS = 3
    }
}

data class RealertPreset(
    val intervalMinutes: Int = Urgency.DEFAULT_INTERVAL_MINUTES,
    val maxRealerts: Int = Urgency.DEFAULT_MAX_REALERTS,
    val soundMode: ScheduledAlert? = null,
) {
    init {
        require(intervalMinutes in Urgency.MIN_INTERVAL_MINUTES..Urgency.MAX_INTERVAL_MINUTES) {
            "intervalMinutes must be in ${Urgency.MIN_INTERVAL_MINUTES}..${Urgency.MAX_INTERVAL_MINUTES}"
        }
        require(maxRealerts in Urgency.MIN_MAX_REALERTS..Urgency.MAX_MAX_REALERTS) {
            "maxRealerts must be in ${Urgency.MIN_MAX_REALERTS}..${Urgency.MAX_MAX_REALERTS}"
        }
    }
}
