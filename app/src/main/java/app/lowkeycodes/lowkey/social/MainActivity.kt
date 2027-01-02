package app.lowkeycodes.lowkey.social

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.webkit.*
import android.window.OnBackInvokedDispatcher
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayOutputStream
import org.json.JSONObject
import kotlin.math.abs

private const val HOME = "home"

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
    private var badge: TextView? = null
    private var unread = ""

    // The section being viewed: "home" or a NavLink id. Facebook is a single page app, so the
    // address often can't say; this follows what the person did instead.
    private var area = HOME
    // The section each history entry belongs to, so going back restores the highlight.
    private val areaAt = mutableMapOf<Int, String>()
    private var lastIndex = 0
    // History entry where the current section starts. Back never goes earlier than this.
    private var floor = 0
    private var floorPending = false
    private var loadStarted = false
    // True after back refreshed Home, until the person scrolls or goes somewhere else.
    private var justRefreshed = false

    private val facebookOrigins =
        setOf("https://facebook.com", "https://*.facebook.com", "https://*.messenger.com")
    private var startScript: ScriptHandler? = null
    private var pushesCount = false
    private lateinit var displayMode: DisplayMode

    // Replaces Facebook's splash logo with the app icon. "display" is left alone so Facebook
    // can still remove the splash when the page is ready.
    private fun splashScript() = """
        (function () {
          if (window !== window.top || document.getElementById('lowkey-splash')) return;
          var style = document.createElement('style');
          style.id = 'lowkey-splash';
          style.textContent =
            '#logoSplashScreen,#splash-screen{position:fixed!important;inset:0!important;background:#fff!important;color:#1c1e21;font-family:sans-serif;text-align:center}' +
            '#splash-screen{z-index:2147483647}#splash-screen>*{display:none!important}' +
            '#logoSplashScreen .FBLogo,#logoSplashScreen .splashScreenAttribution{visibility:hidden!important}' +
            '#logoSplashScreen::before,#splash-screen::before{content:"";position:absolute;top:50%;left:50%;width:96px;height:96px;transform:translate(-50%,-50%);background:url(' + JSON.stringify(APP_ICON) + ') center/contain no-repeat}' +
            '@media (prefers-color-scheme:dark){#logoSplashScreen,#splash-screen{background:SPLASH_DARK!important;color:#e4e6eb}}';
          document.documentElement.appendChild(style);
        })();
    """.replace("APP_ICON", JSONObject.quote(splashIconDataUrl()))
        .replace("SPLASH_DARK", if (displayMode == DisplayMode.AMOLED) "#000" else "#18191a")

    // The chosen icon as an image the page can show. Redrawn only when the choice changes.
    private var splashIcon: Pair<AppIcon, String>? = null

    private fun splashIconDataUrl(): String {
        val choice = AppIcon.current(this)
        splashIcon?.let { if (it.first == choice) return it.second }
        val icon = getDrawable(choice.icon)!!
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, bitmap.width, bitmap.height)
        icon.draw(Canvas(bitmap))
        val output = ByteArrayOutputStream()
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        bitmap.recycle()
        val url = "data:image/png;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        splashIcon = choice to url
        return url
    }

    private fun pageScript() =
        "window.__hide = " + FeedPrefs.json(this) + ";" + hideNavScript + desktopScript + splashScript() +
            (if (displayMode == DisplayMode.AMOLED) amoledScript else "")

    // Newer WebViews can run scripts before the page draws. Re-registered when settings change.
    private fun registerStartScript() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        startScript?.remove()
        startScript = WebViewCompat.addDocumentStartJavaScript(
            web, "if (window === window.top) {" + pageScript() + "}", facebookOrigins)
    }

    // Lets the page tell us when the unread count changes, instead of asking every few seconds.
    private fun watchUnreadCount() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(web, "lowkeyBridge", facebookOrigins) {
                _, message, _, isMainFrame, _ ->
            val count = message.data
            if (isMainFrame && count != null && count.startsWith("tab:")) {
                tabChanged(count.removePrefix("tab:"))
            } else if (isMainFrame && count != null && count.matches(Regex("\\d{1,9}\\+?"))) {
                unread = count
                showBadge()
            }
        }
        val read = countScript.trim().removeSuffix(";")
        WebViewCompat.addDocumentStartJavaScript(web, """
            (function () {
              if (window !== window.top) return;
              var last = null;
              var lastTab = null;
              function send() {
                // Report only a change of Facebook's selected tab: the first value seen on a
                // page may just be a default.
                var selected = document.querySelector('[role="tab"][aria-selected="true"][aria-label]');
                if (selected) {
                  var tab = selected.getAttribute('aria-label').split(',')[0];
                  if (lastTab !== null && tab !== lastTab) lowkeyBridge.postMessage('tab:' + tab);
                  lastTab = tab;
                }
                var count = COUNT;
                if (count !== null && count !== last) {
                  last = count;
                  lowkeyBridge.postMessage(count);
                }
              }
              new MutationObserver(send).observe(document,
                {childList: true, subtree: true, attributes: true, attributeFilter: ['aria-label', 'aria-selected']});
              send();
            })();
        """.replace("COUNT", read), facebookOrigins)
        pushesCount = true
    }

    // Reads the unread count from Facebook's (possibly hidden) Notifications tab, or from a
    // "(3) Facebook" style page title. Returns null when neither tells us anything.
    // Best guess at the markup: Facebook can change it at any time.
    private val countScript = """
        (function () {
          // The label looks like "Notifications, 11 new, 5 of 6". Only the "new" number is
          // the unread count; "5 of 6" is the tab's position.
          var tab = document.querySelector('[role="tab"][aria-label^="Notifications"]');
          if (tab) {
            var found = tab.getAttribute('aria-label').match(/([\d,]+\+?) new/i);
            return found ? found[1].replace(/,/g, '') : '0';
          }
          var title = document.title.match(/^\((\d+\+?)\)/);
          return title ? title[1] : null;
        })();
    """

    private val pollCount = object : Runnable {
        override fun run() {
            web.evaluateJavascript(countScript) { result ->
                // "null" means unknown, so keep showing the last count.
                if (result != null && result != "null") {
                    unread = result.trim('"')
                    showBadge()
                }
            }
            web.postDelayed(this, 3000)
        }
    }

    private fun showBadge() {
        badge?.apply {
            // Keep the badge small for large counts.
            text = if ((unread.removeSuffix("+").toIntOrNull() ?: 0) > 99) "99+" else unread
            visibility = if (unread == "" || unread == "0") View.GONE else View.VISIBLE
        }
    }

    // Wraps a button so a small red count can sit on its top corner.
    private fun withBadge(button: ImageButton): View {
        val label = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = dp(16)
            setPadding(dp(4), 0, dp(4), 0)
            background = GradientDrawable().apply {
                setColor(0xFFE41E3F.toInt())
                cornerRadius = dp(8).toFloat()
            }
            // Buttons are raised above plain views on some themes.
            elevation = dp(4).toFloat()
        }
        badge = label
        showBadge()
        return FrameLayout(this).apply {
            addView(button, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            addView(label, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(16), Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = dp(6)
                // Nudge right of center, onto the corner of the icon.
                leftMargin = dp(22)
            })
        }
    }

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
          // Marketplace shows two tiles per row, placed with fixed heights and negative margins.
          // Removing one tile would break that, so a lone ad is only made invisible. A row
          // that is all ads is removed, along with the wrapper that only holds that row.
          function filterMarket() {
            var on = location.pathname.indexOf('/marketplace') === 0 && window.__hide.ads;
            var rows = [];
            document.querySelectorAll('[data-tracking-duration-id]').forEach(function (item) {
              if (on && kind(item) === 'ads') {
                item.style.setProperty('visibility', 'hidden', 'important');
                item.setAttribute('data-lk-ad', '');
                if (rows.indexOf(item.parentElement) === -1) rows.push(item.parentElement);
              } else if (item.hasAttribute('data-lk-ad')) {
                item.style.removeProperty('visibility');
                item.removeAttribute('data-lk-ad');
              }
            });
            var remove = [];
            rows.forEach(function (row) {
              if (!Array.prototype.every.call(row.children, function (child) {
                return child.hasAttribute('data-lk-ad');
              })) return;
              remove.push(row);
              var el = row;
              while (el.parentElement && el.parentElement.children.length === 1 &&
                     el.parentElement.getAttribute('data-actual-height') -
                     el.getAttribute('data-actual-height') <= 16) {
                el = el.parentElement;
                remove.push(el);
              }
            });
            document.querySelectorAll('[data-lk-adrow]').forEach(function (el) {
              if (remove.indexOf(el) !== -1) return;
              el.style.removeProperty('display');
              el.removeAttribute('data-lk-adrow');
            });
            remove.forEach(function (el) {
              el.style.setProperty('display', 'none', 'important');
              el.setAttribute('data-lk-adrow', '');
            });
          }
          // Unwanted blocks outside the home feed, each found by its own label. Everything is
          // worked out again on each pass, so a block that stops matching comes back.
          function filterExtras() {
            var gone = [], unseen = [];
            if (window.__hide.suggested) {
              document.querySelectorAll('[data-tracking-duration-id] span.f1').forEach(function (label) {
                if (/^Suggested post from a .*group$/.test(label.textContent.trim())) {
                  gone.push(label.closest('[data-tracking-duration-id]'));
                }
              });
            }
            // "Suggested for you" ads under a Marketplace listing.
            if (window.__hide.ads) {
              document.querySelectorAll('[aria-label="Ads"]').forEach(function (label) {
                var card = label.parentElement;
                if (card.querySelector('[data-tracking-duration-id]')) gone.push(card);
              });
            }
            // Promotions for Facebook's other apps.
            document.querySelectorAll('[role="button"][aria-label="Get Forum"]').forEach(function (button) {
              var card = button.parentElement;
              if (card.querySelector('[aria-label="Dismiss"]')) gone.push(card);
            });
            document.querySelectorAll('[role="button"] span.f2').forEach(function (label) {
              if (label.textContent.trim() !== 'Open in Forum') return;
              var button = label.closest('[role="button"]');
              var bar = button.parentElement && button.parentElement.parentElement;
              gone.push(bar && Number(bar.getAttribute('data-actual-height')) <= 80 ? bar : button);
            });
            // This one overlaps the Reels video, so hiding it in place leaves the layout alone.
            document.querySelectorAll('[role="button"][aria-label="Open app"]').forEach(function (button) {
              unseen.push(button);
            });
            // The Stories tray at the top of the home feed. Start at its "Create story" card and
            // climb to the outermost wrapper that is only as tall as the tray.
            var home = location.pathname === '/' || location.pathname === '/home.php';
            if (home && window.__hide.stories) {
              var create = document.querySelector('[role="button"][aria-label="Create story"]');
              var tray = create && create.closest('[data-is-h-scrollable="true"]');
              if (tray) {
                while (tray.parentElement && tray.parentElement.getAttribute('data-actual-height') -
                       tray.getAttribute('data-actual-height') <= 4 &&
                       tray.parentElement.hasAttribute('data-actual-height')) {
                  tray = tray.parentElement;
                }
                gone.push(tray);
              }
            }
            sync('data-lk-gone', gone, 'display', 'none');
            sync('data-lk-unseen', unseen, 'visibility', 'hidden');
          }
          function sync(mark, elements, property, value) {
            document.querySelectorAll('[' + mark + ']').forEach(function (el) {
              if (elements.indexOf(el) !== -1) return;
              el.style.removeProperty(property);
              el.removeAttribute(mark);
            });
            elements.forEach(function (el) {
              el.style.setProperty(property, value, 'important');
              el.setAttribute(mark, '');
            });
          }
          function hide() {
            filterFeed();
            filterMarket();
            filterExtras();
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
          new MutationObserver(hide).observe(document, {childList: true, subtree: true});
        })();
    """

    // Turns Facebook's dark gray surfaces black. It goes by computed color because class
    // names change often. Lighter grays (buttons, inputs), colors and overlays are kept.
    private val amoledScript = """
        (function () {
          if (window !== window.top || window.__amoled) return;
          window.__amoled = true;
          // One mark for the element itself and one for each pseudo-element.
          var MARKS = [['data-lk-black', null], ['data-lk-before', '::before'], ['data-lk-after', '::after']];
          var style = document.createElement('style');
          style.textContent =
            // Facebook's own color variables, for the pages that use them.
            ':root,.__fb-dark-mode{--card-background:#000!important;--surface-background:#000!important;' +
            '--web-wash:#000!important;--nav-bar-background:#000!important;--popover-background:#000!important}' +
            'html,body,[data-lk-black],[data-lk-before]::before,[data-lk-after]::after' +
            '{background-color:#000!important}';
          document.documentElement.appendChild(style);
          function dark(color) {
            var c = color.match(/[\d.]+/g);
            if (!c || (c.length > 3 && Number(c[3]) < 0.9)) return false;
            var max = Math.max(+c[0], +c[1], +c[2]), min = Math.min(+c[0], +c[1], +c[2]);
            return max > 0 && max <= 44 && max - min <= 12;
          }
          function paint(el) {
            MARKS.forEach(function (m) {
              if (!el.hasAttribute(m[0]) && dark(getComputedStyle(el, m[1]).backgroundColor)) {
                el.setAttribute(m[0], '');
              }
            });
          }
          // The element's classes or style changed, so judge it again.
          function repaint(el) {
            MARKS.forEach(function (m) { el.removeAttribute(m[0]); });
            paint(el);
          }
          function tree(node) {
            if (node.nodeType !== 1) return;
            paint(node);
            node.querySelectorAll('*').forEach(paint);
          }
          // Facebook can add style rules after the content, without touching the elements,
          // so look over the whole page again shortly after it changes or scrolls.
          var pending = false;
          function later() {
            if (pending) return;
            pending = true;
            setTimeout(function () { pending = false; tree(document.documentElement); }, 500);
          }
          new MutationObserver(function (changes) {
            changes.forEach(function (change) {
              if (change.type === 'attributes') repaint(change.target);
              else change.addedNodes.forEach(tree);
            });
            later();
          }).observe(document,
            {childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'style']});
          document.addEventListener('load', later, true);
          document.addEventListener('scroll', later, true);
          tree(document.documentElement);
          later();
        })();
    """

    private val internalDomains = listOf("facebook.com", "messenger.com", "fbcdn.net")

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        DisplayPrefs.override(this, base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        displayMode = DisplayPrefs.load(this)
        DisplayPrefs.applyTheme(this)
        super.onCreate(savedInstanceState)
        AppIcon.applySplash(this)
        web = WebView(this)
        web.setBackgroundColor(DisplayPrefs.color(this, R.color.page_background))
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
            homeButton = iconButton(R.drawable.ic_home, "Home") { open(HOME, HOME_URL) }
            // Keep Home and Settings clear of the screen edges and dividers.
            val space = dp(if (resources.configuration.smallestScreenWidthDp >= 600) 32 else 14)
            fun spaced() = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(space, 0, space, 0) }
            addView(homeButton, spaced())
            addView(divider())
            addView(scroller, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(divider())
            addView(iconButton(R.drawable.ic_settings, "App settings") {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }, spaced())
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

        watchUnreadCount()

        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView, url: String, favicon: Bitmap?) {
                loadStarted = true
            }

            // Fallback for WebViews that can't run scripts at document start.
            override fun onPageCommitVisible(v: WebView, url: String) {
                injectScript(v)
            }

            override fun onPageFinished(v: WebView, url: String) {
                injectScript(v)
            }

            override fun doUpdateVisitedHistory(v: WebView, url: String, isReload: Boolean) {
                if (!isReload) track(v.copyBackForwardList().currentIndex, url)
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
                handleBack()
            }
        }

        // Scrolling cancels "press back again to exit". Facebook scrolls inside the page,
        // so watch the finger rather than the web view's scroll position.
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        web.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                downX = event.x
                downY = event.y
            } else if (event.actionMasked == MotionEvent.ACTION_MOVE &&
                (abs(event.x - downX) > slop || abs(event.y - downY) > slop)) {
                justRefreshed = false
            }
            false
        }

        registerStartScript()
        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            open(HOME, HOME_URL)
        } else {
            area = savedInstanceState.getString("area") ?: HOME
            lastIndex = web.copyBackForwardList().currentIndex
            floor = savedInstanceState.getInt("floor")
            savedInstanceState.getStringArray("areaAt")?.forEach {
                areaAt[it.substringBefore(':').toInt()] = it.substringAfter(':')
            }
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
        handleBack()
    }

    // Facebook scrolls inside its own containers, so the page has to be asked. Scrolls any
    // large scrolled area to the top and answers true if there was one.
    private val scrollTopScript = """
        (function () {
          var moved = false;
          var areas = [document.scrollingElement].concat(
              Array.from(document.querySelectorAll('div')));
          areas.forEach(function (el) {
            if (el && el.scrollTop > 1 && el.clientHeight > window.innerHeight / 2 &&
                el.getClientRects().length) {
              el.scrollTo({top: 0, behavior: 'smooth'});
              moved = true;
            }
          });
          return moved;
        })();
    """

    private fun handleBack() {
        when {
            fullView != null -> web.webChromeClient?.onHideCustomView()
            // Home was just refreshed and nothing has happened since.
            area == HOME && justRefreshed -> finish()
            else -> web.evaluateJavascript(scrollTopScript) { moved ->
                if (moved != "true") goBackOrHome()
            }
        }
    }

    // Called once the page is already at the top.
    private fun goBackOrHome() {
        when {
            !floorPending && web.canGoBack() &&
                web.copyBackForwardList().currentIndex > floor -> {
                justRefreshed = false
                web.goBack()
            }
            area != HOME -> open(HOME, HOME_URL)
            else -> {
                open(HOME, HOME_URL)
                justRefreshed = true
                showMessage("Tap back again to exit")
            }
        }
    }

    // Loads a section from the menu bar.
    private fun open(section: String, url: String) {
        area = section
        justRefreshed = false
        floorPending = true
        loadStarted = false
        areaAt.clear()
        highlight()
        web.loadUrl(url)
    }

    // Called for each history change, including the ones Facebook makes without loading a page.
    private fun track(index: Int, url: String) {
        // The first entry added once the new page starts loading is where its section begins.
        if (floorPending && loadStarted) {
            floor = index
            floorPending = false
        } else if (!floorPending) {
            if (index < lastIndex) {
                area = areaAt[index] ?: area
            } else {
                // Only a section's own front page counts as switching to it, so opening
                // a group's post from Home stays on Home.
                area = sectionFor(url) ?: area
                if (index > lastIndex) {
                    areaAt.keys.removeAll { it > index }
                    justRefreshed = false
                }
            }
        }
        areaAt[index] = area
        lastIndex = index
        highlight()
    }

    private fun sectionFor(url: String): String? {
        val path = Uri.parse(url).path.orEmpty().trimEnd('/')
        if (path == "/home.php") return HOME
        return ALL_LINKS.firstOrNull { path == Uri.parse(it.url).path.orEmpty().trimEnd('/') }?.id
    }

    // Facebook switched its own (hidden) tab bar to another section.
    private fun tabChanged(label: String) {
        area = when (label) {
            "Home feed" -> HOME
            "Friends" -> "friends"
            "Video", "Watch", "Reels" -> "watch"
            "Marketplace" -> "marketplace"
            "Notifications" -> "notifications"
            "Groups" -> "groups"
            "Events" -> "events"
            "Pages" -> "pages"
            else -> return
        }
        areaAt[lastIndex] = area
        highlight()
    }

    private fun injectScript(view: WebView) {
        view.evaluateJavascript(pageScript(), null)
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
        // The display setting changed: rebuild with the new colors and reload the page.
        if (DisplayPrefs.load(this) != displayMode) {
            recreate()
            return
        }
        registerStartScript()
        injectScript(web)
        linkStrip.removeAllViews()
        linkButtons.clear()
        badge = null
        NavPrefs.load(this).forEach { link ->
            val button = iconButton(link.icon, link.title) { open(link.id, link.url) }
            linkButtons.add(link to button)
            linkStrip.addView(
                if (link.id == "notifications") withBadge(button) else button,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        highlight()
        web.removeCallbacks(pollCount)
        if (!pushesCount) web.post(pollCount)
    }

    // Filled, blue icon for the current page, as Facebook does.
    private fun highlight() {
        mark(homeButton, area == HOME, R.drawable.ic_home, R.drawable.ic_home_filled)
        linkButtons.forEach { (link, button) ->
            mark(button, area == link.id, link.icon, link.filledIcon)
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
        outState.putString("area", area)
        outState.putInt("floor", floor)
        outState.putStringArray("areaAt", areaAt.map { "${it.key}:${it.value}" }.toTypedArray())
    }

    override fun onPause() {
        super.onPause()
        justRefreshed = false
        web.removeCallbacks(pollCount)
        CookieManager.getInstance().flush()
    }
}
