package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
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
    private val regular by lazy { font("400Regular") }
    private val semiBold by lazy { font("600SemiBold") }
    private val heavy by lazy { font("800ExtraBold") }
    private val GITHUB_URL = "https://github.com/jR1P621/LowkeySocial"
    private lateinit var shown: MutableList<NavLink>
    private lateinit var visibleList: LinearLayout
    private lateinit var availableList: LinearLayout
    private lateinit var visibleHeading: TextView

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        DisplayPrefs.override(this, base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DisplayPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        shown = NavPrefs.load(this).toMutableList()
        visibleList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        availableList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        visibleHeading = label("")
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(32))
        }
        card(page, "Menu").apply {
            addView(visibleHeading)
            addView(visibleList)
            addView(label("Available Links (Tap to Add)").apply { setPadding(0, dp(20), 0, dp(8)) })
            addView(availableList)
        }
        card(page, "Feed").apply {
            FeedFilter.values().forEach { filter ->
                addView(Switch(this@SettingsActivity).apply {
                    text = filter.title
                    textSize = 17f
                    typeface = semiBold
                    setTextColor(getColor(R.color.settings_text))
                    thumbTintList = switchColors(getColor(R.color.settings_accent), 0xFF9AA3AF.toInt())
                    trackTintList = switchColors(getColor(R.color.settings_accent), 0xFF9AA3AF.toInt())
                    minHeight = dp(56)
                    isChecked = FeedPrefs.isOn(context, filter)
                    setOnCheckedChangeListener { _, on -> FeedPrefs.set(context, filter, on) }
                })
            }
        }
        card(page, "Display").let {
            addDisplayOptions(it)
            addIconOption(it)
        }
        addDeveloperInfo(card(page, "About"))
        addAbout(page)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(iconButton(R.drawable.ic_back, "Back") { finish() })
            addView(text("Settings", 24f).apply {
                typeface = heavy
                setPadding(dp(8), 0, 0, 0)
            })
        }
        val scroll = ScrollView(this).apply {
            id = R.id.settings_scroll
            addView(page)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(DisplayPrefs.color(this@SettingsActivity, R.color.settings_background))
            addView(header)
            addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        render()
    }

    // A segmented switch: one icon and name per mode, with the current one filled in.
    private fun addDisplayOptions(card: LinearLayout) {
        val current = DisplayPrefs.load(this)
        val track = LinearLayout(this).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(DisplayPrefs.color(this@SettingsActivity, R.color.settings_tile))
                cornerRadius = dp(12).toFloat()
                outline(this)
            }
        }
        DisplayMode.values().forEach { mode ->
            val selected = mode == current
            val color = getColor(if (selected) R.color.settings_card else R.color.settings_text_secondary)
            track.addView(text(mode.title, 13f).apply {
                typeface = semiBold
                gravity = Gravity.CENTER
                minHeight = dp(64)
                setTextColor(color)
                setCompoundDrawablesWithIntrinsicBounds(0, mode.icon, 0, 0)
                compoundDrawableTintList = ColorStateList.valueOf(color)
                isSelected = selected
                contentDescription = mode.title + if (selected) ", selected" else ""
                if (selected) background = GradientDrawable().apply {
                    setColor(getColor(R.color.settings_accent))
                    cornerRadius = dp(10).toFloat()
                }
                setOnClickListener {
                    if (mode != DisplayPrefs.load(context)) {
                        DisplayPrefs.save(context, mode)
                        recreate()
                    }
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        card.addView(track)
    }

    // The "Icon" row: shows the current choice and opens the picker.
    private fun addIconOption(card: LinearLayout) {
        val current = AppIcon.current(this)
        card.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(0, dp(8), 0, 0)
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
            setBackgroundResource(ripple.resourceId)
            contentDescription = "Icon, ${current.title}"
            addView(text("Icon", 17f).apply { typeface = semiBold },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(label(current.title).apply { setPadding(0, 0, dp(12), 0) })
            addView(ImageView(context).apply { setImageResource(current.icon) },
                LinearLayout.LayoutParams(dp(44), dp(44)))
            setOnClickListener { showIconPicker() }
        })
    }

    private fun showIconPicker() {
        val current = AppIcon.current(this)
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Icon")
            .setView(ScrollView(this).apply { addView(grid) })
            .setNegativeButton("Cancel", null)
            .create()
        AppIcon.values().toList().chunked(COLUMNS).forEach { icons ->
            val line = LinearLayout(this)
            icons.forEach { choice ->
                line.addView(iconChoice(choice, choice == current) {
                    dialog.dismiss()
                    if (choice != current) {
                        AppIcon.select(this, choice)
                        AppIcon.applySplash(this)
                        recreate()
                    }
                }, tileParams())
            }
            grid.addView(line)
        }
        dialog.show()
    }

    private fun iconChoice(choice: AppIcon, chosen: Boolean, action: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(4), dp(8), dp(4), dp(4))
        if (chosen) background = GradientDrawable().apply {
            setStroke(dp(2), getColor(R.color.settings_accent))
            cornerRadius = dp(12).toFloat()
        }
        isSelected = chosen
        contentDescription = choice.title + if (chosen) ", selected" else ""
        addView(ImageView(context).apply { setImageResource(choice.icon) },
            LinearLayout.LayoutParams(dp(60), dp(60)))
        addView(text(choice.title, 12f).apply {
            gravity = Gravity.CENTER
            typeface = semiBold
        })
        setOnClickListener { action() }
    }

    private fun addAbout(page: LinearLayout) {
        page.addView(ImageView(this).apply { setImageResource(AppIcon.current(this@SettingsActivity).icon) },
            LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(24)
            })
        page.addView(text(getString(R.string.app_name), 22f).apply {
            gravity = Gravity.CENTER
            typeface = heavy
        })
        page.addView(text(getString(R.string.tagline), 15f).apply {
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.settings_accent))
        })
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        page.addView(label("Version $version").apply { gravity = Gravity.CENTER })
    }

    private fun addDeveloperInfo(page: LinearLayout) {
        page.addView(linkRow("GitHub", R.drawable.ic_github, GITHUB_URL))
        page.addView(linkRow("Buy Me a Coffee", R.drawable.ic_buymeacoffee, "https://buymeacoffee.com/lowkeycodes"))
        page.addView(linkRow("GPL v3", R.drawable.ic_license, "https://www.gnu.org/licenses/gpl-3.0.html"))
        page.addView(actionRow("Open Source Licenses", R.drawable.ic_notices) { showLicenses() })
    }

    // Shows every notice in assets/licenses.
    private fun showLicenses() {
        val notices = assets.list("licenses").orEmpty().sorted().joinToString("\n\n") { file ->
            val body = assets.open("licenses/$file").bufferedReader().use { it.readText() }
            file.removeSuffix(".txt") + "\n\n" + body
        }
        AlertDialog.Builder(this)
            .setTitle("Open Source Licenses")
            .setMessage(notices)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun linkRow(title: String, icon: Int, url: String) = actionRow(title, icon) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            showMessage("No browser found")
        }
    }

    private fun actionRow(title: String, icon: Int, action: () -> Unit) = text(title, 17f).apply {
        typeface = semiBold
        gravity = Gravity.CENTER_VERTICAL
        minHeight = dp(52)
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        setBackgroundResource(ripple.resourceId)
        // The icon takes the same color as the text.
        setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
        compoundDrawablePadding = dp(16)
        compoundDrawableTintList = ColorStateList.valueOf(getColor(R.color.settings_accent))
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float) = TextView(this).apply {
        text = value
        textSize = size
        typeface = regular
        setTextColor(getColor(R.color.settings_text))
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun font(weight: String) = Typeface.createFromAsset(assets, "fonts/Nunito_$weight.ttf")

    // Secondary text, still dark enough to read comfortably.
    private fun label(value: String) = text(value, 15f).apply {
        typeface = semiBold
        setTextColor(getColor(R.color.settings_text_secondary))
    }

    private fun card(page: LinearLayout, title: String): LinearLayout {
        page.addView(text(title, 20f).apply {
            typeface = heavy
            setTextColor(getColor(R.color.settings_accent))
            setPadding(dp(4), dp(20), 0, dp(8))
        })
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(DisplayPrefs.color(this@SettingsActivity, R.color.settings_card))
                cornerRadius = dp(16).toFloat()
                outline(this)
            }
            page.addView(this)
        }
    }

    private fun outline(shape: GradientDrawable) {
        if (DisplayPrefs.load(this) == DisplayMode.AMOLED) shape.setStroke(dp(1), 0xFF2A2A2A.toInt())
    }

    private fun switchColors(on: Int, off: Int) = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(on, off)
    )

    // A plain image: it takes no touches, so taps go to the row or tile around it.
    private fun linkIcon(link: NavLink) = ImageView(this).apply {
        setImageResource(link.icon)
        imageTintList = ColorStateList.valueOf(getColor(R.color.settings_accent))
        scaleType = ImageView.ScaleType.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    }

    private fun row(link: NavLink) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        // Solid, so a dragged row covers the ones it passes.
        setBackgroundColor(DisplayPrefs.color(this@SettingsActivity, R.color.settings_card))
        addView(linkIcon(link))
        addView(text(link.title, 17f).apply {
            typeface = semiBold
            setPadding(dp(8), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun control(symbol: String, label: String) = TextView(this).apply {
        text = symbol
        textSize = 22f
        setTextColor(getColor(R.color.settings_text_secondary))
        gravity = Gravity.CENTER
        contentDescription = label
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(56))
    }

    private fun render() {
        visibleHeading.text = "Visible Links (${shown.size} of ${maxLinks(this)})"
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
            row.addView(handle, 0)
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
                outline(this)
            setColor(DisplayPrefs.color(this@SettingsActivity, R.color.settings_tile))
        }
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        foreground = getDrawable(ripple.resourceId)
        addView(linkIcon(link))
        addView(text(link.title, 14f).apply {
            gravity = Gravity.CENTER
            typeface = semiBold
        })
        setOnClickListener {
            if (shown.size < maxLinks(this@SettingsActivity)) {
                shown.add(link)
                update()
            } else {
                this@SettingsActivity.showMessage("Remove a link first (limit ${maxLinks(this@SettingsActivity)})")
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
