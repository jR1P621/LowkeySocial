package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.content.Context
import android.content.res.Configuration

enum class DisplayMode(val title: String, val icon: Int) {
    SYSTEM("System", R.drawable.ic_mode_system),
    LIGHT("Light", R.drawable.ic_mode_light),
    DARK("Dark", R.drawable.ic_mode_dark),
    AMOLED("AMOLED", R.drawable.ic_mode_amoled)
}

object DisplayPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(c: Context) = DisplayMode.values()
        .firstOrNull { it.name == prefs(c).getString("display_mode", null) } ?: DisplayMode.SYSTEM

    fun save(c: Context, mode: DisplayMode) =
        prefs(c).edit().putString("display_mode", mode.name).apply()

    // Call from attachBaseContext, before any resources are read. This also sets the
    // theme's light/dark flag, which WebView uses for prefers-color-scheme.
    fun override(activity: Activity, base: Context) {
        val night = when (load(base)) {
            DisplayMode.SYSTEM -> return
            DisplayMode.LIGHT -> Configuration.UI_MODE_NIGHT_NO
            DisplayMode.DARK, DisplayMode.AMOLED -> Configuration.UI_MODE_NIGHT_YES
        }
        activity.applyOverrideConfiguration(Configuration().apply {
            fontScale = 0f // keep the system font size
            uiMode = night
        })
    }

    // Call before super.onCreate.
    fun applyTheme(activity: Activity) {
        if (load(activity) == DisplayMode.AMOLED) activity.setTheme(R.style.AppTheme_Amoled)
    }

    /** A color resource, swapped for black where AMOLED needs it. */
    fun color(c: Context, id: Int): Int {
        val black = load(c) == DisplayMode.AMOLED && (id == R.color.page_background ||
            id == R.color.settings_background || id == R.color.settings_card ||
            id == R.color.settings_tile)
        return if (black) 0xFF000000.toInt() else c.getColor(id)
    }
}
