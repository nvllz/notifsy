package com.nvllz.notifsy.ui.announcement

import androidx.fragment.app.FragmentActivity

data class Announcement(
    val id: Int, // use release versionCode
    val title: String,
    val body: String,
    val bodyIsHtml: Boolean = true,
    val badge: String = "",
    val showIf: () -> Boolean = { true },
    val actionLabel: String? = null,
    val onAction: ((FragmentActivity) -> Unit)? = null,
    val swipeDismiss: Boolean = true,
)

object AnnouncementContent {

    val current: Announcement? = null /** Announcement(
        id = 0,
        title = "",
        badge = "",
        body = """
            ...
        """.trimIndent(),
    ) **/
}
