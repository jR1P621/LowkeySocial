package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

// Each icon is an <activity-alias> in the manifest. Exactly one is enabled at a time.
enum class AppIcon(val title: String, private val alias: String, val icon: Int, private val splash: Int) {
    MIDNIGHT("Midnight", "IconMidnight", R.mipmap.ic_launcher, R.style.Splash_Midnight),
    PAPER("Paper", "IconPaper", R.mipmap.ic_launcher_paper, R.style.Splash_Paper),
    HAIRLINE("Hairline", "IconHairline", R.mipmap.ic_launcher_hairline, R.style.Splash_Hairline),
    SAGE_FOG("Sage Fog", "IconSageFog", R.mipmap.ic_launcher_sage_fog, R.style.Splash_SageFog),
    JUST_A_DOT("Just a Dot", "IconJustADot", R.mipmap.ic_launcher_just_a_dot, R.style.Splash_JustADot),
    DUSK_EMBER("Dusk Ember", "IconDuskEmber", R.mipmap.ic_launcher_dusk_ember, R.style.Splash_DuskEmber),
    SYNTHWAVE("Synthwave", "IconSynthwave", R.mipmap.ic_launcher_synthwave, R.style.Splash_Synthwave),
    POP_ART("Pop Art", "IconPopArt", R.mipmap.ic_launcher_pop_art, R.style.Splash_PopArt),
    AURORA("Aurora", "IconAurora", R.mipmap.ic_launcher_aurora, R.style.Splash_Aurora),
    WOODBLOCK_WAVES("Woodblock Waves", "IconWoodblockWaves", R.mipmap.ic_launcher_woodblock_waves, R.style.Splash_WoodblockWaves),
    EIGHT_BIT("8-Bit", "IconEightBit", R.mipmap.ic_launcher_eight_bit, R.style.Splash_EightBit),
    TROPICAL_RIOT("Tropical Riot", "IconTropicalRiot", R.mipmap.ic_launcher_tropical_riot, R.style.Splash_TropicalRiot);

    private fun component(c: Context) =
        ComponentName(c.packageName, "${AppIcon::class.java.name.substringBeforeLast('.')}.$alias")

    companion object {
        fun current(c: Context) = values().firstOrNull {
            c.packageManager.getComponentEnabledSetting(it.component(c)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: MIDNIGHT

        // Android draws its own splash before the app runs, so it has to be told ahead of time.
        // Only Android 13 and later allow this.
        fun applySplash(a: Activity) {
            if (Build.VERSION.SDK_INT >= 33) a.splashScreen.setSplashScreenTheme(current(a).splash)
        }

        fun select(c: Context, choice: AppIcon) {
            // Enable the new one first, so there is always a launcher entry.
            (listOf(choice) + values().filter { it != choice }).forEach {
                c.packageManager.setComponentEnabledSetting(
                    it.component(c),
                    if (it == choice) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
