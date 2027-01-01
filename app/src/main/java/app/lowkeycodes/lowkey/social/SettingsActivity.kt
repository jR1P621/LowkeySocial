package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import kotlin.math.roundToInt

class SettingsActivity : Activity() {
    private val COLUMNS = 3
    private val GITHUB_URL = "https://github.com/jR1P621/LowkeySocial"
    private lateinit var shown: MutableList<NavLink>
    private lateinit var visibleList: LinearLayout
    private lateinit var availableList: LinearLayout
    private lateinit var visibleHeading: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shown = NavPrefs.load(this).toMutableList()
        visibleList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        availableList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        visibleHeading = text("", 16f)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(text("Menu Bar", 20f))
            addView(visibleHeading)
            addView(visibleList)
            addView(text("Available links (tap to add)", 16f))
            addView(availableList)
            addView(text("Home page", 20f))
            FeedFilter.values().forEach { filter ->
                addView(Switch(this@SettingsActivity).apply {
                    text = filter.title
                    textSize = 16f
                    minHeight = dp(48)
                    isChecked = FeedPrefs.isOn(context, filter)
                    setOnCheckedChangeListener { _, on -> FeedPrefs.set(context, filter, on) }
                })
            }
        }
        addAbout(page)
        addDeveloperInfo(page)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(iconButton(R.drawable.ic_back, "Back") { finish() })
            addView(text("Settings", 20f).apply { setPadding(dp(8), 0, 0, 0) })
        }
        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(header)
            addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        render()
    }

    private fun addAbout(page: LinearLayout) {
        page.addView(ImageView(this).apply { setImageResource(R.mipmap.ic_launcher) },
            LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(24)
            })
        page.addView(text(getString(R.string.app_name), 20f).apply { gravity = Gravity.CENTER })
        page.addView(text(getString(R.string.tagline), 14f).apply { gravity = Gravity.CENTER })
    }

    private fun addDeveloperInfo(page: LinearLayout) {
        page.addView(text("Developer", 20f))
        page.addView(linkRow("GitHub", R.drawable.ic_github, GITHUB_URL))
        page.addView(linkRow("Buy Me a Coffee", R.drawable.ic_buymeacoffee, "https://buymeacoffee.com/lowkeycodes"))
        page.addView(linkRow("GPL v3", R.drawable.ic_license, "https://www.gnu.org/licenses/gpl-3.0.html"))
        page.addView(actionRow("Open source licenses", R.drawable.ic_notices) { showLicenses() })
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        page.addView(text("Version $version", 14f))
    }

    // Shows every notice in assets/licenses.
    private fun showLicenses() {
        val notices = assets.list("licenses").orEmpty().sorted().joinToString("\n\n") { file ->
            val body = assets.open("licenses/$file").bufferedReader().use { it.readText() }
            file.removeSuffix(".txt") + "\n\n" + body
        }
        AlertDialog.Builder(this)
            .setTitle("Open source licenses")
            .setMessage(notices)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun linkRow(title: String, icon: Int, url: String) = actionRow(title, icon) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }

    private fun actionRow(title: String, icon: Int, action: () -> Unit) = text(title, 16f).apply {
        gravity = Gravity.CENTER_VERTICAL
        minHeight = dp(48)
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        setBackgroundResource(ripple.resourceId)
        // The icon takes the same color as the text.
        setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
        compoundDrawablePadding = dp(12)
        compoundDrawableTintList = textColors
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        setPadding(0, dp(8), 0, dp(8))
    }

    // A plain image: it takes no touches, so taps go to the row or tile around it.
    private fun linkIcon(link: NavLink) = ImageView(this).apply {
        val color = TypedValue()
        theme.resolveAttribute(android.R.attr.textColorPrimary, color, true)
        setImageResource(link.icon)
        imageTintList = getColorStateList(color.resourceId)
        scaleType = ImageView.ScaleType.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    }

    private fun row(link: NavLink) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        addView(linkIcon(link))
        addView(text(link.title, 16f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun control(symbol: String, label: String) = TextView(this).apply {
        text = symbol
        textSize = 22f
        gravity = Gravity.CENTER
        contentDescription = label
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(56))
    }

    private fun render() {
        visibleHeading.text = "Visible links (${shown.size} of $MAX_LINKS)"
        visibleList.removeAllViews()
        shown.forEach { link ->
            val row = row(link)
            val handle = control("\u2261", "Drag to reorder ${link.title}")
            enableDrag(handle, row, link)
            val remove = control("\u2715", "Remove ${link.title}")
            remove.setOnClickListener {
                shown.remove(link)
                update()
            }
            row.addView(handle)
            row.addView(remove)
            visibleList.addView(row)
        }
        availableList.removeAllViews()
        ALL_LINKS.filter { it !in shown }.chunked(COLUMNS).forEach { links ->
            val line = LinearLayout(this)
            links.forEach { line.addView(tile(it), tileParams()) }
            // Blank cells keep tiles in a short last row the same width.
            repeat(COLUMNS - links.size) { line.addView(View(this), tileParams()) }
            availableList.addView(line)
        }
    }

    private fun tileParams() =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
            setMargins(dp(4), dp(4), dp(4), dp(4))
        }

    private fun tile(link: NavLink) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        minimumHeight = dp(96)
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), 0x66888888)
        }
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        foreground = getDrawable(ripple.resourceId)
        addView(linkIcon(link))
        addView(text(link.title, 14f).apply { gravity = Gravity.CENTER })
        setOnClickListener {
            if (shown.size < MAX_LINKS) {
                shown.add(link)
                update()
            } else {
                Toast.makeText(this@SettingsActivity, "Remove a link first (limit $MAX_LINKS)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun enableDrag(handle: View, row: View, link: NavLink) {
        var startY = 0f
        handle.setOnTouchListener { _, event ->
            val from = shown.indexOf(link)
            if (from < 0 || row.height == 0) return@setOnTouchListener false
            val offset = event.rawY - startY
            val to = (from + (offset / row.height).roundToInt()).coerceIn(0, shown.lastIndex)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    // Stop the page from scrolling while dragging.
                    handle.parent.requestDisallowInterceptTouchEvent(true)
                    row.elevation = dp(4).toFloat()
                }
                MotionEvent.ACTION_MOVE -> {
                    row.translationY = offset
                    // Slide the other rows out of the way.
                    for (i in 0 until visibleList.childCount) {
                        if (i == from) continue
                        visibleList.getChildAt(i).translationY = when (i) {
                            in (from + 1)..to -> -row.height.toFloat()
                            in to until from -> row.height.toFloat()
                            else -> 0f
                        }
                    }
                }
                MotionEvent.ACTION_UP -> finishDrag { shown.add(to, shown.removeAt(from)) }
                MotionEvent.ACTION_CANCEL -> finishDrag {}
            }
            true
        }
    }

    // Rows must not be removed while their touch event is still being dispatched,
    // so reset them now and rebuild on the next pass of the message queue.
    private fun finishDrag(reorder: () -> Unit) {
        for (i in 0 until visibleList.childCount) {
            visibleList.getChildAt(i).apply {
                translationY = 0f
                elevation = 0f
            }
        }
        visibleList.post {
            reorder()
            update()
        }
    }

    private fun update() {
        NavPrefs.save(this, shown)
        render()
    }
}
