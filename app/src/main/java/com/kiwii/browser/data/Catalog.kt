package com.kiwii.browser.data

/** Everything KiWii ships with: search engines, extensions, look presets, shortcuts, block lists. */
object Catalog {

    private fun se(
        id: String, name: String, kw: String, url: String, cat: String, suggest: String? = null,
    ) = SearchEngine(id = id, name = name, keyword = kw, url = url, suggestUrl = suggest, category = cat)

    val searchEngines: List<SearchEngine> = listOf(
        se("google", "Google", "g", "https://www.google.com/search?q={q}", "General",
            "https://suggestqueries.google.com/complete/search?client=firefox&q={q}"),
        se("bing", "Bing", "b", "https://www.bing.com/search?q={q}", "General",
            "https://api.bing.com/osjson.aspx?query={q}"),
        se("yahoo", "Yahoo", "y", "https://search.yahoo.com/search?p={q}", "General",
            "https://search.yahoo.com/sugg/gossip/gossip-us-ura/?command={q}&output=fxjson"),
        se("ask", "Ask.com", "ask", "https://www.ask.com/web?q={q}", "General"),
        se("aol", "AOL", "aol", "https://search.aol.com/aol/search?q={q}", "General"),

        se("ddg", "DuckDuckGo", "d", "https://duckduckgo.com/?q={q}", "Privacy",
            "https://duckduckgo.com/ac/?q={q}&type=list"),
        se("brave", "Brave Search", "br", "https://search.brave.com/search?q={q}", "Privacy",
            "https://search.brave.com/api/suggest?q={q}"),
        se("startpage", "Startpage", "sp", "https://www.startpage.com/do/search?q={q}", "Privacy"),
        se("ecosia", "Ecosia", "e", "https://www.ecosia.org/search?q={q}", "Privacy",
            "https://ac.ecosia.org/autocomplete?q={q}&type=list"),
        se("qwant", "Qwant", "qw", "https://www.qwant.com/?q={q}", "Privacy"),
        se("mojeek", "Mojeek", "mj", "https://www.mojeek.com/search?q={q}", "Privacy"),
        se("swisscows", "Swisscows", "sw", "https://swisscows.com/web?query={q}", "Privacy"),
        se("metager", "MetaGer", "mg", "https://metager.org/meta/meta.ger3?eingabe={q}", "Privacy"),
        se("searx", "SearXNG (searx.be)", "sx", "https://searx.be/search?q={q}", "Privacy"),
        se("marginalia", "Marginalia", "mar", "https://search.marginalia.nu/search?query={q}", "Privacy"),
        se("kagi", "Kagi", "k", "https://kagi.com/search?q={q}", "Premium"),

        se("perplexity", "Perplexity", "pp", "https://www.perplexity.ai/search?q={q}", "AI"),
        se("you", "You.com", "you", "https://you.com/search?q={q}", "AI"),
        se("phind", "Phind", "ph", "https://www.phind.com/search?q={q}", "AI"),
        se("chatgpt", "ChatGPT", "gpt", "https://chatgpt.com/?q={q}", "AI"),

        se("youtube", "YouTube", "yt", "https://www.youtube.com/results?search_query={q}", "Media",
            "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q={q}"),
        se("twitch", "Twitch", "tw", "https://www.twitch.tv/search?term={q}", "Media"),
        se("spotify", "Spotify", "sf", "https://open.spotify.com/search/{q}", "Media"),
        se("imdb", "IMDb", "imdb", "https://www.imdb.com/find/?q={q}", "Media"),

        se("wikipedia", "Wikipedia", "w", "https://en.wikipedia.org/w/index.php?search={q}", "Reference",
            "https://en.wikipedia.org/w/api.php?action=opensearch&search={q}"),
        se("wolfram", "Wolfram Alpha", "wa", "https://www.wolframalpha.com/input?i={q}", "Reference"),
        se("archive", "Internet Archive", "ia", "https://archive.org/search?query={q}", "Reference"),
        se("scholar", "Google Scholar", "gs", "https://scholar.google.com/scholar?q={q}", "Reference"),
        se("translate", "Google Translate", "tr", "https://translate.google.com/?sl=auto&text={q}", "Reference"),

        se("github", "GitHub", "gh", "https://github.com/search?q={q}", "Developer"),
        se("stackoverflow", "Stack Overflow", "so", "https://stackoverflow.com/search?q={q}", "Developer"),
        se("mdn", "MDN Web Docs", "mdn", "https://developer.mozilla.org/en-US/search?q={q}", "Developer"),
        se("npm", "npm", "npm", "https://www.npmjs.com/search?q={q}", "Developer"),
        se("pypi", "PyPI", "pypi", "https://pypi.org/search/?q={q}", "Developer"),
        se("playstore", "Google Play", "play", "https://play.google.com/store/search?q={q}", "Developer"),

        se("gimages", "Google Images", "gi", "https://www.google.com/search?tbm=isch&q={q}", "Images & Maps"),
        se("gmaps", "Google Maps", "gm", "https://www.google.com/maps/search/{q}", "Images & Maps"),
        se("osm", "OpenStreetMap", "osm", "https://www.openstreetmap.org/search?query={q}", "Images & Maps"),
        se("unsplash", "Unsplash", "us", "https://unsplash.com/s/photos/{q}", "Images & Maps"),

        se("amazon", "Amazon", "a", "https://www.amazon.com/s?k={q}", "Shopping"),
        se("ebay", "eBay", "eb", "https://www.ebay.com/sch/i.html?_nkw={q}", "Shopping"),
        se("aliexpress", "AliExpress", "ali", "https://www.aliexpress.com/wholesale?SearchText={q}", "Shopping"),

        se("reddit", "Reddit", "r", "https://www.reddit.com/search/?q={q}", "Social"),
        se("x", "X", "x", "https://x.com/search?q={q}", "Social"),

        se("yandex", "Yandex", "ya", "https://yandex.com/search/?text={q}", "Regional"),
        se("baidu", "Baidu", "bd", "https://www.baidu.com/s?wd={q}", "Regional"),
        se("naver", "Naver", "nv", "https://search.naver.com/search.naver?query={q}", "Regional"),
        se("seznam", "Seznam", "sz", "https://search.seznam.cz/?q={q}", "Regional"),
        se("yahoojp", "Yahoo Japan", "yj", "https://search.yahoo.co.jp/search?p={q}", "Regional"),
    )

    val defaultShortcuts = listOf(
        Shortcut("Google", "https://www.google.com"),
        Shortcut("YouTube", "https://www.youtube.com"),
        Shortcut("Wikipedia", "https://www.wikipedia.org"),
        Shortcut("GitHub", "https://github.com"),
        Shortcut("Reddit", "https://www.reddit.com"),
        Shortcut("Maps", "https://www.google.com/maps"),
        Shortcut("Gmail", "https://mail.google.com"),
        Shortcut("Translate", "https://translate.google.com"),
    )

    // ------------------------------------------------------------------ extensions

    private fun ext(
        id: String, name: String, desc: String, on: Boolean = true,
        matches: List<String> = listOf("*://*/*"), runAt: String = "document-end",
        js: String = "", css: String = "", action: String = "", actionLabel: String = "",
    ) = Extension(
        id = id, name = name, description = desc, version = "1.0", author = "KiWii", enabled = on,
        builtIn = true, matches = matches, runAt = runAt, js = js, css = css,
        actionJs = action, actionLabel = actionLabel,
    )

    val builtInExtensions: List<Extension> = listOf(
        ext(
            "ad-hider", "Ad Hider",
            "Hides common ad containers on pages (cosmetic filtering, on top of network blocking).",
            runAt = "document-start",
            css = """
                ins.adsbygoogle,.adsbygoogle,[id^="google_ads"],[id*="ad-container"],[id*="AdContainer"],
                .ad-banner,.ad-slot,.advert,.advertisement,[class*="sponsored-"],
                iframe[src*="doubleclick"],iframe[src*="googlesyndication"],iframe[src*="adnxs"]
                { display:none !important; }
            """.trimIndent(),
        ),
        ext(
            "cookie-banners", "Cookie Banner Hider",
            "Hides most cookie / consent pop-ups and unlocks page scrolling.",
            runAt = "document-start",
            css = """
                #onetrust-consent-sdk,#CybotCookiebotDialog,.cc-window,.fc-consent-root,#truste-consent-track,
                [id*="cookie-banner"],[class*="cookie-banner"],[id*="cookie-consent"],[class*="cookie-consent"]
                { display:none !important; }
                html,body { overflow:auto !important; }
            """.trimIndent(),
        ),
        ext(
            "dark-mode", "Dark Mode", "Inverts page colours while keeping images natural.", on = false,
            runAt = "document-start",
            css = """
                html { filter: invert(0.92) hue-rotate(180deg) !important; background:#fff; }
                img,video,picture,canvas,svg image,[style*="background-image"]
                { filter: invert(1) hue-rotate(180deg) !important; }
            """.trimIndent(),
        ),
        ext(
            "night-shift", "Night Shift", "Warm, dim overlay to be gentle on your eyes at night.", on = false,
            runAt = "document-start",
            css = """
                html::after { content:""; position:fixed; inset:0; pointer-events:none; z-index:2147483647;
                  background:rgba(255,140,0,.14); mix-blend-mode:multiply; }
            """.trimIndent(),
        ),
        ext(
            "force-zoom", "Force Zoom", "Lets you pinch-zoom on sites that disable it.", on = false,
            js = """
                var m = document.querySelector('meta[name=viewport]');
                if (!m) { m = document.createElement('meta'); m.name = 'viewport'; document.head.appendChild(m); }
                m.setAttribute('content', 'width=device-width, initial-scale=1, maximum-scale=10, user-scalable=yes');
            """.trimIndent(),
        ),
        ext(
            "free-select", "Free Select & Copy", "Re-enables text selection, copy and long-press on locked pages.", on = false,
            runAt = "document-start",
            css = "* { -webkit-user-select:text !important; user-select:text !important; }",
            js = """
                ['contextmenu','copy','cut','selectstart','dragstart'].forEach(function (t) {
                  document.addEventListener(t, function (e) { e.stopPropagation(); }, true);
                });
            """.trimIndent(),
        ),
        ext(
            "video-ad-skipper", "Video Ad Skipper (experimental)",
            "Clicks 'Skip' and fast-forwards video ads on YouTube.", on = false,
            matches = listOf("*://*.youtube.com/*"),
            js = """
                setInterval(function () {
                  var skip = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern');
                  if (skip) skip.click();
                  var player = document.querySelector('.html5-video-player.ad-showing video');
                  if (player && isFinite(player.duration)) { player.muted = true; player.currentTime = player.duration; }
                }, 500);
            """.trimIndent(),
        ),
        ext(
            "reader-mode", "Reader Mode", "Strips the page down to clean, readable text. Tap it in the menu.",
            actionLabel = "Reader mode",
            action = """
                var old = document.getElementById('kiwii-reader');
                if (old) { old.remove(); document.documentElement.style.overflow = ''; return; }
                var root = document.querySelector('article') || document.querySelector('main') || document.body;
                var best = root, bestLen = 0;
                document.querySelectorAll('article, main, section, div').forEach(function (n) {
                  var len = Array.prototype.reduce.call(n.querySelectorAll(':scope > p'), function (a, p) { return a + p.textContent.length; }, 0);
                  if (len > bestLen) { bestLen = len; best = n; }
                });
                var wrap = document.createElement('div');
                wrap.id = 'kiwii-reader';
                wrap.style.cssText = 'position:fixed;inset:0;z-index:2147483647;overflow:auto;background:#faf8f2;color:#222;';
                var inner = document.createElement('div');
                inner.style.cssText = 'max-width:42rem;margin:0 auto;padding:2rem 1.25rem 6rem;font:1.15rem/1.75 Georgia,serif;';
                var h = document.createElement('h1');
                h.textContent = document.title; h.style.cssText = 'font:700 1.7rem/1.25 system-ui,sans-serif;margin:0 0 1.5rem;';
                inner.appendChild(h);
                best.querySelectorAll('p, h2, h3, h4, li, blockquote, pre, img').forEach(function (n) {
                  var c = n.cloneNode(true);
                  if (c.tagName === 'IMG') c.style.cssText = 'max-width:100%;height:auto;border-radius:12px;';
                  inner.appendChild(c);
                });
                var x = document.createElement('button');
                x.textContent = 'Close reader';
                x.style.cssText = 'position:fixed;right:16px;bottom:16px;padding:12px 18px;border:0;border-radius:24px;background:#33691e;color:#fff;font:600 1rem system-ui;';
                x.onclick = function () { wrap.remove(); document.documentElement.style.overflow = ''; };
                wrap.appendChild(inner); wrap.appendChild(x);
                document.documentElement.style.overflow = 'hidden';
                document.body.appendChild(wrap);
            """.trimIndent(),
        ),
        ext(
            "auto-scroll", "Auto Scroll", "Scrolls the page slowly for you. Tap again to stop.",
            actionLabel = "Auto scroll",
            action = """
                if (window.__kiwiiScroll) { clearInterval(window.__kiwiiScroll); window.__kiwiiScroll = null; kiwii.toast('Auto scroll off'); }
                else { window.__kiwiiScroll = setInterval(function () { window.scrollBy(0, 1); }, 16); kiwii.toast('Auto scroll on'); }
            """.trimIndent(),
        ),
        ext(
            "page-stats", "Reading Time", "Shows word count and estimated reading time.",
            actionLabel = "Reading time",
            action = """
                var w = (document.body.innerText || '').trim().split(/\s+/).length;
                kiwii.toast(w + ' words  -  about ' + Math.max(1, Math.round(w / 230)) + ' min read');
            """.trimIndent(),
        ),
    )

    // ------------------------------------------------------------------ look presets

    val presets: List<Pair<String, Customization>> = listOf(
        "Kiwi" to Customization(),
        "Midnight" to Customization(themeMode = "dark", seed = 0xFF7C4DFF, paletteStyle = "vibrant", chromeStyle = "docked", radiusBar = 24),
        "AMOLED" to Customization(themeMode = "amoled", seed = 0xFF00E5FF, paletteStyle = "vibrant", chromeStyle = "flat", radiusUrlBar = 16),
        "Sunset" to Customization(themeMode = "light", seed = 0xFFFF7043, paletteStyle = "vibrant", radiusUrlBar = 40, radiusBar = 40),
        "Sakura" to Customization(themeMode = "light", seed = 0xFFEC407A, paletteStyle = "muted", radiusTile = 32, radiusCard = 28),
        "Ocean" to Customization(themeMode = "system", seed = 0xFF0288D1, addressBarPosition = "top", actionBarPosition = "bottom"),
        "Retro" to Customization(
            themeMode = "dark", seed = 0xFF76FF03, paletteStyle = "vibrant", fontFamily = "mono", cornerStyle = "cut",
            radiusUrlBar = 12, radiusBar = 14, radiusTab = 8, radiusTile = 12, radiusCard = 12, radiusButton = 10, borderWidth = 1.5f, elevation = 0,
        ),
        "Bubble" to Customization(
            themeMode = "light", seed = 0xFF26C6DA, paletteStyle = "vibrant", radiusUrlBar = 50, radiusBar = 50, radiusTab = 50,
            radiusTile = 40, radiusCard = 36, spacing = 1.2f, addressBarHeight = 60, actionBarHeight = 64, chromeMarginH = 14, webCorner = 24, webMargin = 6,
        ),
        "Minimal" to Customization(
            themeMode = "light", seed = 0xFF607D8B, paletteStyle = "mono", chromeStyle = "flat", showActionBar = false,
            showTabStrip = false, radiusUrlBar = 10, elevation = 0, addressBarStyle = "outlined", borderWidth = 1f,
        ),
    )

    val seedSwatches: List<Long> = listOf(
        0xFF7CB342, 0xFF43A047, 0xFF00897B, 0xFF0288D1, 0xFF3949AB, 0xFF7C4DFF, 0xFFAB47BC, 0xFFEC407A,
        0xFFE53935, 0xFFFF7043, 0xFFFFA000, 0xFFFDD835, 0xFF8D6E63, 0xFF607D8B, 0xFF26C6DA, 0xFF76FF03,
    )

    // ------------------------------------------------------------------ network blocking

    val adHosts: Set<String> = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "adnxs.com", "taboola.com", "outbrain.com", "criteo.com", "criteo.net", "pubmatic.com",
        "rubiconproject.com", "openx.net", "casalemedia.com", "amazon-adsystem.com", "moatads.com",
        "adsrvr.org", "advertising.com", "smartadserver.com", "2mdn.net", "popads.net", "propellerads.com",
        "mgid.com", "revcontent.com", "zedo.com", "exoclick.com", "juicyads.com", "adform.net",
        "yieldmo.com", "teads.tv", "bidswitch.net", "adcolony.com", "applovin.com", "unityads.unity3d.com",
        "ads.yahoo.com", "adsafeprotected.com", "serving-sys.com", "contextweb.com", "lijit.com",
        "sharethrough.com", "indexww.com", "triplelift.com", "media.net", "adroll.com", "inmobi.com",
    )

    val trackerHosts: Set<String> = setOf(
        "google-analytics.com", "googletagmanager.com", "googletagservices.com", "scorecardresearch.com",
        "hotjar.com", "mixpanel.com", "segment.io", "segment.com", "quantserve.com", "connect.facebook.net",
        "fullstory.com", "mouseflow.com", "crazyegg.com", "chartbeat.com", "optimizely.com", "amplitude.com",
        "heap.io", "heapanalytics.com", "clarity.ms", "bat.bing.com", "bugsnag.com", "branch.io",
        "krxd.net", "bluekai.com", "demdex.net", "everesttech.net", "omtrdc.net", "pingdom.net",
    )
}
