package app.lowkeycodes.lowkey.social

import android.content.Context
import android.content.res.ColorStateList
import android.widget.ImageButton

data class NavLink(val id: String, val title: String, val url: String, val icon: Int, val filledIcon: Int)

// Tablets have room for every link; phones keep five so each stays easy to tap.
fun maxLinks(c: Context) =
    if (c.resources.configuration.smallestScreenWidthDp >= 600) ALL_LINKS.size else 5
const val HOME_URL = "https://www.facebook.com/"

val ALL_LINKS = listOf(
    NavLink("notifications", "Notifications", "https://www.facebook.com/notifications/", R.drawable.ic_notifications, R.drawable.ic_notifications_filled),
    NavLink("marketplace", "Marketplace", "https://www.facebook.com/marketplace/", R.drawable.ic_marketplace, R.drawable.ic_marketplace_filled),
    NavLink("groups", "Groups", "https://www.facebook.com/groups/", R.drawable.ic_groups, R.drawable.ic_groups_filled),
    NavLink("events", "Events", "https://www.facebook.com/events/", R.drawable.ic_events, R.drawable.ic_events_filled),
    NavLink("friends", "Friends", "https://www.facebook.com/friends/", R.drawable.ic_friends, R.drawable.ic_friends_filled),
    NavLink("watch", "Reels", "https://www.facebook.com/watch/", R.drawable.ic_watch, R.drawable.ic_watch_filled),
    NavLink("pages", "Pages", "https://www.facebook.com/pages/", R.drawable.ic_pages, R.drawable.ic_pages_filled)
)

object NavPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The links shown on the bar, in order, never more than maxLinks. */
    fun load(c: Context): List<NavLink> {
        val saved = prefs(c).getString("links", null) ?: return ALL_LINKS.take(5)
        return saved.split(",").mapNotNull { id -> ALL_LINKS.find { it.id == id } }.take(maxLinks(c))
    }

    fun save(c: Context, links: List<NavLink>) {
        prefs(c).edit().putString("links", links.joinToString(",") { it.id }).apply()
    }
}

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

fun Context.iconButton(icon: Int, label: String, onClick: () -> Unit): ImageButton {
    val attrs = obtainStyledAttributes(intArrayOf(
        android.R.attr.textColorPrimary, android.R.attr.selectableItemBackgroundBorderless))
    val tint: ColorStateList? = attrs.getColorStateList(0)
    val ripple = attrs.getDrawable(1)
    attrs.recycle()
    return ImageButton(this).apply {
        setImageResource(icon)
        imageTintList = tint
        background = ripple
        contentDescription = label
        if (android.os.Build.VERSION.SDK_INT >= 26) tooltipText = label
        minimumWidth = dp(48)
        minimumHeight = dp(52)
        setOnClickListener { onClick() }
    }
}
