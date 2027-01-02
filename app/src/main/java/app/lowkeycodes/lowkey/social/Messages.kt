package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

private const val MESSAGE_TAG = "lowkey-message"

// Used in place of Toast, which always shows the default icon, not the chosen one.
fun Activity.showMessage(message: String) {
    val content = findViewById<ViewGroup>(android.R.id.content)
    content.findViewWithTag<ViewGroup>(MESSAGE_TAG)?.let { content.removeView(it) }
    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    val bubble = LinearLayout(this).apply {
        tag = MESSAGE_TAG
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(10), dp(20), dp(10))
        elevation = dp(6).toFloat()
        background = GradientDrawable().apply {
            setColor(0xF2323232.toInt())
            cornerRadius = dp(28).toFloat()
        }
        addView(ImageView(context).apply { setImageResource(AppIcon.current(context).icon) },
            LinearLayout.LayoutParams(dp(28), dp(28)))
        addView(TextView(context).apply {
            text = message
            textSize = 14f
            typeface = Typeface.createFromAsset(assets, "fonts/Nunito_600SemiBold.ttf")
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(dp(12), 0, 0, 0)
            accessibilityLiveRegion = TextView.ACCESSIBILITY_LIVE_REGION_POLITE
        })
    }
    content.addView(bubble, FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    ).apply {
        val navigationBar = content.rootWindowInsets?.systemWindowInsetBottom ?: 0
        setMargins(dp(24), 0, dp(24), navigationBar + dp(48))
    })
    bubble.postDelayed({ content.removeView(bubble) }, 2000)
}
