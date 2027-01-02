package app.lowkeycodes.lowkey.social

// Tablets get Facebook's desktop layout, which shares almost no markup with the phone one.
// Best-guess selectors: Facebook can change its markup at any time.
val desktopScript = """
    (function () {
      if (window !== window.top) return;
      if (window.__desktop) { window.__desktop(); return; }
      var MARK = 'data-lk-desk';
      // The floating "New message" button.
      var style = document.createElement('style');
      style.textContent = '[data-visualcompletion="ignore"] [role="button"][aria-label="New message"]' +
        '{display:none!important}';
      document.documentElement.appendChild(style);

      function all(selector, root) { return Array.from((root || document).querySelectorAll(selector)); }
      function text(el) { return el.textContent.trim(); }
      // The whole feed item around an element, or null. Never a wrapper holding several posts.
      function unit(el) {
        var found = el.closest('[data-virtualized]') || el.closest('[aria-posinset]');
        if (!found || found.querySelector('[role="main"], [role="feed"]') ||
            all('[aria-posinset]', found).length > 1) return null;
        return found;
      }
      // An ad has a call-to-action button, or an "about ads" link (which may only appear once
      // touched), or says Sponsored, drawn through an SVG or label reference.
      function sponsored(post) {
        if (post.querySelector('[data-ad-rendering-role^="cta"], a[href*="/ads/about"], ' +
            '[aria-label="Sponsored"]')) return true;
        var ids = all('use', post).map(function (use) {
          return (use.getAttribute('xlink:href') || use.getAttribute('href') || '').slice(1);
        });
        all('[aria-labelledby]', post).forEach(function (el) {
          ids = ids.concat(el.getAttribute('aria-labelledby').split(' '));
        });
        return ids.some(function (id) {
          var source = id && document.getElementById(id);
          return !!source && text(source) === 'Sponsored';
        });
      }
      // Only the first header counts, so a shared post's own Join/Follow is ignored.
      function suggested(post) {
        var name = post.querySelector('[data-ad-rendering-role="profile_name"]');
        return !!name && all('[role="button"]', name).some(function (b) {
          return ['Join', 'Follow', 'Add friend'].indexOf(text(b)) !== -1;
        });
      }
      function find() {
        var hide = window.__hide, gone = [];
        var path = location.pathname;
        var home = path === '/' || path === '/home.php';
        function add(el) { if (el) gone.push(el); }
        function block(selector) { all(selector).forEach(function (el) { add(unit(el) || el); }); }
        if (home) {
          all('[role="navigation"][aria-label="Shortcuts"], [role="complementary"]').forEach(add);
          block('[role="region"][aria-label="People you may know"]');
          if (hide.stories) {
            block('[role="region"][aria-label="Stories"], [role="region"][aria-label="stories in feed"]');
          }
          if (hide.reels) block('[role="grid"][aria-label="Reels"]');
          all('[data-ad-rendering-role="profile_name"]').forEach(function (name) {
            var post = unit(name);
            if (post && ((hide.ads && sponsored(post)) || (hide.suggested && suggested(post)))) add(post);
          });
        }
        if (hide.suggested) {
          all('[data-virtualized] span, [aria-posinset] span').forEach(function (label) {
            if (!label.firstElementChild && /^Suggested post from a .*group$/.test(text(label))) {
              add(unit(label));
            }
          });
        }
        // An ad beside a Marketplace listing: its heading links to "about ads".
        if (hide.ads && path.indexOf('/marketplace') === 0) {
          all('h2 a[href*="/ads/about"]').forEach(function (link) {
            var el = link.parentElement;
            while (el && el !== document.body) {
              if (el.querySelector('a[aria-label="Advertiser link"]')) { add(el); return; }
              el = el.parentElement;
            }
          });
        }
        return gone;
      }
      function apply() {
        var gone = find();
        all('[' + MARK + ']').forEach(function (el) {
          // Facebook empties off-screen items. Keep those hidden, or they come back as gaps.
          if (gone.indexOf(el) !== -1 || el.getAttribute('data-virtualized') === 'true') return;
          el.style.removeProperty('display');
          el.removeAttribute(MARK);
        });
        gone.forEach(function (el) {
          el.style.setProperty('display', 'none', 'important');
          el.setAttribute(MARK, '');
        });
      }
      window.__desktop = apply;
      // The desktop page changes constantly, so do at most one pass per moment.
      var pending = false;
      new MutationObserver(function () {
        if (pending) return;
        pending = true;
        setTimeout(function () { pending = false; apply(); }, 100);
      }).observe(document, {childList: true, subtree: true, attributes: true,
          attributeFilter: ['href']});
      apply();
    })();
"""
