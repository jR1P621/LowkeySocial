package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.*
import android.window.OnBackInvokedDispatcher
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var root: FrameLayout
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var fullView: View? = null
    private var fullCallback: WebChromeClient.CustomViewCallback? = null

    private lateinit var column: LinearLayout

    private lateinit var linkStrip: LinearLayout
    private lateinit var homeButton: ImageButton
    private val linkButtons = mutableListOf<Pair<NavLink, ImageButton>>()

    // Best-guess selectors: Facebook can change its markup at any time.
    private val hideNavScript = """
        (function () {
          if (window.__navHidden) { window.__apply(); return; }
          window.__navHidden = true;
          function has(item, selector, words) {
            return Array.prototype.some.call(item.querySelectorAll(selector), function (el) {
              return words.indexOf(el.textContent.trim()) !== -1;
            });
          }
          // Which kind of unwanted content a feed item is, or null for a normal post.
          function kind(item) {
            if (item.querySelector('[data-testid^="sponsored"]') ||
                has(item, 'span.f5', ['Ad', 'Sponsored'])) return 'ads';
            if (has(item, 'span', ['People You May Know'])) return 'people';
            if (has(item, 'h2', ['Reels'])) return 'reels';
            if (has(item, 'span.f1', ['Friend Requests'])) return 'requests';
            // Only the post's own header counts; a shared post's Join/Follow sits in a later block.
            // The header is the first block taller than the 1px tracking spacers.
            var header = Array.prototype.find.call(item.children, function (child) {
              return Number(child.getAttribute('data-actual-height')) > 1;
            });
            if (header && header.querySelector('[role="button"][aria-label="Join"]')) return 'suggested';
            if (header && has(header, '[role="button"]', ['Follow'])) return 'suggested';
            if (header && has(header, '[role="button"]', ['Add friend'])) return 'suggested';
            return null;
          }
          function filterFeed() {
            var home = location.pathname === '/' || location.pathname === '/home.php';
            document.querySelectorAll('[data-tracking-duration-id]').forEach(function (item) {
              if (home && window.__hide[kind(item)]) {
                item.style.setProperty('display', 'none', 'important');
                item.setAttribute('data-wrapper-hidden', '');
              } else if (item.hasAttribute('data-wrapper-hidden')) {
                item.style.removeProperty('display');
                item.removeAttribute('data-wrapper-hidden');
              }
            });
          }
          function hide() {
            filterFeed();
            // "Open app" banner: hide the button plus its two wrappers (shadow and spacing).
            document.querySelectorAll('[role="button"]').forEach(function (button) {
              if (button.textContent.trim() !== 'Open app') return;
              var el = button;
              for (var i = 0; i < 2 && el.parentElement &&
                   el.parentElement.textContent.trim() === 'Open app'; i++) {
                el = el.parentElement;
              }
              el.style.setProperty('display', 'none', 'important');
            });
            document.querySelectorAll('[role="banner"], [role="tablist"]').forEach(function (el) {
              // Keep the Groups menu ("Your groups", "Posts", ...).
              if (location.pathname.indexOf('/groups') === 0 && /your groups/i.test(el.textContent)) {
                el.style.removeProperty('display');
                return;
              }
              var r = el.getBoundingClientRect();
              // Only bars at the very top, so in-page tabs lower down survive.
              if (el.getAttribute('role') === 'banner' || (r.height > 0 && r.top < 110)) {
                el.style.setProperty('display', 'none', 'important');
              }
            });
          }
          window.__apply = hide;
          hide();
          new MutationObserver(hide).observe(document.documentElement, {childList: true, subtree: true});
        })();
    """

    private val internalDomains = listOf("facebook.com", "messenger.com", "fbcdn.net")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        root = FrameLayout(this).apply {
            fitsSystemWindows = true
        }
        linkStrip = LinearLayout(this)
        val scroller = HorizontalScrollView(this).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
            addView(linkStrip)
        }
        val bar = LinearLayout(this).apply {
            homeButton = iconButton(R.drawable.ic_home, "Home") { web.loadUrl(HOME_URL) }
            addView(homeButton)
            addView(divider())
            addView(scroller, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(divider())
            addView(iconButton(R.drawable.ic_settings, "App settings") {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            })
        }
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar)
            addView(web, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        root.addView(column)
        setContentView(root)

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        CookieManager.getInstance().setAcceptCookie(true)

        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                injectScript(v)
            }

            override fun doUpdateVisitedHistory(v: WebView, url: String, isReload: Boolean) {
                highlight(url)
                injectScript(v)
            }

            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                val host = url.host.orEmpty()
                val internal = url.scheme == "https" &&
                    internalDomains.any { host == it || host.endsWith(".$it") }
                if (internal) return false
                // Only hand safe schemes to other apps; ignore intent://, fb:// etc.
                if (url.scheme in listOf("http", "https", "mailto", "tel")) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, url))
                    } catch (_: ActivityNotFoundException) {}
                }
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            // Photo and video uploads
            override fun onShowFileChooser(
                v: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                val intent = params.createIntent().putExtra(
                    Intent.EXTRA_ALLOW_MULTIPLE,
                    params.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                )
                return try {
                    startActivityForResult(intent, 1)
                    true
                } catch (_: ActivityNotFoundException) {
                    fileCallback = null
                    false
                }
            }

            // Fullscreen video
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                fullView = view
                fullCallback = callback
                root.addView(view)
                column.visibility = View.GONE
            }

            override fun onHideCustomView() {
                fullView?.let { root.removeView(it) }
                fullView = null
                column.visibility = View.VISIBLE
                fullCallback?.onCustomViewHidden()
                fullCallback = null
            }
        }

        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) {
                if (!handleBack()) finish()
            }
        }

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(HOME_URL)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 1) return
        val clip = data?.clipData
        val uris = if (resultCode == RESULT_OK && clip != null) {
            Array(clip.itemCount) { clip.getItemAt(it).uri }
        } else {
            WebChromeClient.FileChooserParams.parseResult(resultCode, data)
        }
        fileCallback?.onReceiveValue(uris)
        fileCallback = null
    }

    // Android 12 and older. Newer versions use the callback registered in onCreate.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!handleBack()) super.onBackPressed()
    }

    private fun handleBack(): Boolean {
        when {
            fullView != null -> web.webChromeClient?.onHideCustomView()
            web.canGoBack() -> web.goBack()
            else -> return false
        }
        return true
    }

    private fun injectScript(view: WebView) {
        view.evaluateJavascript("window.__hide = " + FeedPrefs.json(this) + ";" + hideNavScript, null)
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(0x66888888)
        layoutParams = LinearLayout.LayoutParams(dp(1), dp(32)).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    // Rebuilt on every resume so changes made in Settings show up.
    override fun onResume() {
        super.onResume()
        injectScript(web)
        linkStrip.removeAllViews()
        linkButtons.clear()
        NavPrefs.load(this).forEach { link ->
            val button = iconButton(link.icon, link.title) { web.loadUrl(link.url) }
            linkButtons.add(link to button)
            linkStrip.addView(
                button,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        highlight(web.url)
    }

    // Filled, blue icon for the current page, as Facebook does.
    private fun highlight(url: String?) {
        val path = url?.let { Uri.parse(it).path }.orEmpty().trimEnd('/')
        mark(homeButton, path == "" || path == "/home.php", R.drawable.ic_home, R.drawable.ic_home_filled)
        linkButtons.forEach { (link, button) ->
            val base = Uri.parse(link.url).path.orEmpty().trimEnd('/')
            mark(button, path == base || path.startsWith("$base/"), link.icon, link.filledIcon)
        }
    }

    private fun mark(button: ImageButton, current: Boolean, icon: Int, filled: Int) {
        button.setImageResource(if (current) filled else icon)
        button.isSelected = current
        // The normal tint is remembered in the tag so it can be restored.
        if (button.tag == null) button.tag = button.imageTintList
        button.imageTintList = if (current) ColorStateList.valueOf(0xFF0866FF.toInt())
            else button.tag as ColorStateList?
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }
}
