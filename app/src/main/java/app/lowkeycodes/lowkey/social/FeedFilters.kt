package app.lowkeycodes.lowkey.social

import android.content.Context
import org.json.JSONObject

/** Content that can be hidden from the home feed. The ids match the script in MainActivity. */
enum class FeedFilter(val id: String, val title: String) {
    STORIES("stories", "Hide Stories"),
    SUGGESTED("suggested", "Hide Suggested Posts"),
    REELS("reels", "Hide Reels"),
    ADS("ads", "Hide Ads")
}

object FeedPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun isOn(c: Context, f: FeedFilter) = prefs(c).getBoolean("hide_" + f.id, true)

    fun set(c: Context, f: FeedFilter, on: Boolean) =
        prefs(c).edit().putBoolean("hide_" + f.id, on).apply()

    fun json(c: Context) = JSONObject().also { o ->
        FeedFilter.values().forEach { o.put(it.id, isOn(c, it)) }
        // Always hidden, with no setting.
        o.put("people", true)
        o.put("requests", true)
    }.toString()
}
