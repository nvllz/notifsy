package com.nvllz.notifsy.data

import com.nvllz.notifsy.R

object ReminderIcons {
    const val DEFAULT = "notifications"

    data class Option(val key: String, val icon: Int)

    val options = listOf(
        Option(DEFAULT, R.drawable.ic_badge_bell),
        Option("calendar", R.drawable.ic_badge_calendar),
        Option("clock", R.drawable.ic_badge_clock),
        Option("repeat", R.drawable.ic_badge_repeat),
        Option("snooze", R.drawable.ic_badge_hourglass),
        Option("check", R.drawable.ic_badge_check),
        Option("tasklist", R.drawable.ic_badge_tasklist),
        Option("note", R.drawable.ic_badge_note),
        Option("home", R.drawable.ic_badge_home),
        Option("school", R.drawable.ic_badge_school),
        Option("mail", R.drawable.ic_badge_mail),
        Option("phone", R.drawable.ic_badge_phone),
        Option("map", R.drawable.ic_badge_map),
        Option("shopping_cart", R.drawable.ic_badge_shopping_cart),
        Option("tool", R.drawable.ic_badge_tool),
        Option("pill", R.drawable.ic_badge_pill),
        Option("droplet", R.drawable.ic_badge_droplet),
        Option("flame", R.drawable.ic_badge_flame),
        Option("barbell", R.drawable.ic_badge_barbell),
        Option("heart", R.drawable.ic_badge_heart),
        Option("star", R.drawable.ic_badge_star),
        Option("gift", R.drawable.ic_badge_gift),
        Option("birthday", R.drawable.ic_badge_birthday),
        Option("confetti", R.drawable.ic_badge_bulb),
        Option("temporary", R.drawable.ic_badge_calendar_star),
        Option("info", R.drawable.ic_badge_info),
        Option("exclamation", R.drawable.ic_badge_exclamation),
        Option("theme", R.drawable.ic_badge_alert_triangle),
        Option("question", R.drawable.ic_badge_question),
        Option("battery", R.drawable.ic_battery),
    )

    fun iconOf(key: String?): Int =
        options.firstOrNull { it.key == key }?.icon ?: R.drawable.ic_badge_bell
}
