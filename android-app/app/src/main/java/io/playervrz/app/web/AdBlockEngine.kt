package io.playervrz.app.web

import android.net.Uri
import android.webkit.WebResourceResponse
import io.playervrz.app.data.AdBlockLevel
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * Clean, self-contained ad, tracker, popunder, invisible-overlay & redirect blocker
 * plus HTML5 video stream detector for both WebPlayerActivity and VrBrowserActivity.
 */
object AdBlockEngine {

    private val adHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
        "googletagmanager.com", "google-analytics.com", "adservice.google.com", "pagead2.googlesyndication.com",
        "popads.net", "popcash.net", "popunder.net", "popmyads.com", "propellerads.com", "adsterra.com",
        "onclickads.net", "onclickmax.com", "exoclick.com", "exosrv.com", "realsrv.com", "syndication.realsrv.com",
        "juicyads.com", "trafficjunky.net", "trafficjunky.com", "trafficfactory.biz", "ero-advertising.com",
        "adnxs.com", "advertising.com", "taboola.com", "outbrain.com", "revcontent.com", "mgid.com",
        "criteo.com", "criteo.net", "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com",
        "smartadserver.com", "amazon-adsystem.com", "moatads.com", "scorecardresearch.com", "quantserve.com",
        "hotjar.com", "clarity.ms", "facebook.net", "connect.facebook.net", "ads-twitter.com",
        "adcolony.com", "unityads.unity3d.com", "applovin.com", "vungle.com", "chartboost.com",
        "hilltopads.com", "hilltopads.net", "clickadu.com", "admaven.com", "monetag.com", "alwingulla.com",
        "acscdn.com", "doodstream.com", "highperformanceformat.com", "effectivegatecpm.com", "profitableratecpm.com",
        "tsyndicate.com", "a-ads.com", "mellowads.com", "bidvertiser.com", "zedo.com", "chitika.com",
        "infolinks.com", "statcounter.com", "mc.yandex.ru", "an.yandex.ru", "yandexadexchange.net",
        "pushwoosh.com", "onesignal.com", "izooto.com", "pushcrew.com", "gravitec.net", "notix.io",
        "shorte.st", "adf.ly", "ouo.io", "linkvertise.com"
    )

    private val adPathHints = listOf(
        "/popunder", "/popads", "/popup.js", "/adserver", "/pagead/", "/ads.js", "/adsbygoogle",
        "/prebid", "/vast.xml", "/vpaid", "/ima3.js", "/banner_ad", "/banner/", "/doubleclick",
        "/clicktrack", "/ad_frame", "/adiframe", "/sponsor_ad", "/sticky-ad", "/interstitial"
    )

    private val streamExtensions = listOf(".m3u8", ".mpd", ".mp4", ".webm", ".mkv", ".mov", ".ts")

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return runCatching {
            (Uri.parse(url).host ?: "").lowercase(Locale.US).removePrefix("www.")
        }.getOrDefault("")
    }

    fun isSameSite(a: String?, b: String?): Boolean {
        val ha = extractHost(a)
        val hb = extractHost(b)
        if (ha.isBlank() || hb.isBlank()) return false
        return ha == hb || ha.endsWith(".$hb") || hb.endsWith(".$ha") || baseDomain(ha) == baseDomain(hb)
    }

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
    }

    fun isLikelyAdUrl(url: String?, pageUrl: String? = null, level: AdBlockLevel = AdBlockLevel.STRICT): Boolean {
        if (url.isNullOrBlank() || level == AdBlockLevel.OFF) return false
        val low = url.lowercase(Locale.US)
        if (low.startsWith("javascript:") || low.startsWith("data:") || low.startsWith("about:")) return false

        val host = extractHost(low)
        if (host.isNotBlank() && adHosts.any { host == it || host.endsWith(".$it") }) {
            return true
        }
        if (adPathHints.any { low.contains(it) }) {
            return true
        }
        if (level == AdBlockLevel.AGGRESSIVE && pageUrl != null && host.isNotBlank() && !isSameSite(url, pageUrl)) {
            val isScriptOrTrack = low.contains(".js") && (low.contains("ad") || low.contains("pop") || low.contains("track") || low.contains("pixel") || low.contains("beacon"))
            if (isScriptOrTrack) return true
        }
        return false
    }

    fun isLikelyStreamUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val low = url.lowercase(Locale.US).substringBefore('?').substringBefore('#')
        if (isLikelyAdUrl(url, level = AdBlockLevel.BALANCED)) return false
        return streamExtensions.any { low.endsWith(it) } ||
            url.contains("mime=video", ignoreCase = true) ||
            url.contains(".m3u8?", ignoreCase = true) ||
            url.contains(".mpd?", ignoreCase = true)
    }

    fun streamKind(url: String): String {
        val low = url.lowercase(Locale.US)
        return when {
            low.contains(".m3u8") -> "HLS"
            low.contains(".mpd") -> "DASH"
            low.contains(".webm") -> "WebM"
            low.contains(".mkv") -> "MKV"
            low.contains(".mov") -> "MOV"
            else -> "MP4"
        }
    }

    /**
     * Builds injected JS that:
     * 1) Kills invisible full-screen clickjacking overlays & transparent popunder traps.
     * 2) Overrides window.open() so popups ask the user cleanly via JS bridge instead of hijacking!
     * 3) Hides ad containers & sticky banners according to AdBlockLevel.
     * 4) Detects HTML5 <video>/<source> elements for instant "Assistir em VR".
     * 5) Applies smart Darken Pages CSS when enabled.
     */
    fun buildInjectedScript(
        level: AdBlockLevel,
        sitePaused: Boolean,
        darkenPages: Boolean,
        findStreams: Boolean
    ): String {
        val activeLevel = if (sitePaused) AdBlockLevel.OFF else level
        val blockCssOn = activeLevel == AdBlockLevel.BALANCED || activeLevel == AdBlockLevel.STRICT || activeLevel == AdBlockLevel.AGGRESSIVE
        val strictOn = activeLevel == AdBlockLevel.STRICT || activeLevel == AdBlockLevel.AGGRESSIVE
        val darkJs = if (darkenPages) "1" else "0"
        val findJs = if (findStreams) "1" else "0"
        val blockJs = if (activeLevel != AdBlockLevel.OFF) "1" else "0"
        val cssJs = if (blockCssOn) "1" else "0"
        val strictJs = if (strictOn) "1" else "0"

        return """
(function() {
  if (window.__vrzInit) return;
  window.__vrzInit = true;

  var bridge = window.PlayerVrzBridge;
  var blockOn = $blockJs === 1;
  var cssOn = $cssJs === 1;
  var strictOn = $strictJs === 1;
  var darkOn = $darkJs === 1;
  var findOn = $findJs === 1;

  // 1. Intercept window.open so popups & hidden redirects ALWAYS ask or get blocked
  if (blockOn) {
    var origOpen = window.open;
    window.open = function(url, name, specs) {
      try {
        var target = url ? String(url) : '';
        if (bridge && bridge.onPopupRequest) {
          bridge.onPopupRequest(target);
        }
      } catch(e) {}
      return null;
    };
  }

  // 2. Inject cosmetic ad-slot & smart Darken CSS
  var styleText = '';
  if (cssOn) {
    styleText += 'ins.adsbygoogle, [id^="google_ads"], [class*="ad-banner"], [class*="ad-container"], [id*="popunder"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"], iframe[src*="exoclick"], iframe[src*="juicyads"], iframe[src*="adsterra"], .adsbox, .ad-slot { display: none !important; visibility: hidden !important; pointer-events: none !important; } ';
  }
  if (strictOn) {
    styleText += '[class*="sticky-ad"], [class*="floating-ad"], [id*="sticky-ad"], .banner-fixed, .interstitial-overlay, .overlay-ad { display: none !important; pointer-events: none !important; } ';
  }
  if (darkOn) {
    styleText += 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; } ';
  }
  if (styleText && document.head) {
    var st = document.createElement('style');
    st.id = '__vrz_style';
    st.textContent = styleText;
    document.head.appendChild(st);
  }

  // 3. Invisible clickjacking overlay & fake transparent layer killer!
  function killInvisibleOverlays() {
    if (!strictOn) return;
    var vw = window.innerWidth || document.documentElement.clientWidth || 360;
    var vh = window.innerHeight || document.documentElement.clientHeight || 640;
    var area = vw * vh;
    var nodes = document.querySelectorAll('div, a, section, aside, span, iframe');
    var killed = 0;
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!el || el.tagName === 'BODY' || el.tagName === 'HTML') continue;
      if (el.querySelector && el.querySelector('video')) continue;
      var cs = window.getComputedStyle(el);
      if (!cs) continue;
      var pos = cs.position;
      if (pos !== 'fixed' && pos !== 'absolute') continue;
      var zi = parseInt(cs.zIndex, 10) || 0;
      if (zi < 100) continue;
      var r = el.getBoundingClientRect();
      if (r.width * r.height < area * 0.35) continue;
      var op = parseFloat(cs.opacity);
      var bg = cs.backgroundColor || '';
      var isTransparent = (op <= 0.08) || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)';
      var textLen = (el.innerText || '').trim().length;
      if (isTransparent && textLen < 20) {
        el.style.setProperty('display', 'none', 'important');
        el.style.setProperty('pointer-events', 'none', 'important');
        killed++;
      }
    }
    if (killed > 0 && bridge && bridge.onOverlayKilled) {
      bridge.onOverlayKilled(killed);
    }
  }

  // 4. Intercept target="_blank" links so user gets asked cleanly
  if (blockOn) {
    document.addEventListener('click', function(ev) {
      var a = ev.target && ev.target.closest ? ev.target.closest('a') : null;
      if (!a) return;
      var href = a.href || '';
      var blank = (a.getAttribute('target') || '').toLowerCase() === '_blank';
      if (blank && href && (href.indexOf('http://') === 0 || href.indexOf('https://') === 0)) {
        if (bridge && bridge.onPopupRequest) {
          ev.preventDefault();
          ev.stopPropagation();
          bridge.onPopupRequest(href);
        }
      }
    }, true);
  }

  // 5. HTML5 video & stream URL detector
  var seenStreams = {};
  function reportStream(url, label) {
    if (!url || seenStreams[url]) return;
    if (url.indexOf('blob:') === 0) return;
    if (url.indexOf('http://') !== 0 && url.indexOf('https://') !== 0) return;
    seenStreams[url] = true;
    if (bridge && bridge.onVideoFound) {
      bridge.onVideoFound(url, label || document.title || 'Vídeo');
    }
  }

  function scanVideos() {
    if (!findOn) return;
    var vids = document.querySelectorAll('video');
    for (var i = 0; i < vids.length; i++) {
      var v = vids[i];
      if (v.currentSrc) reportStream(v.currentSrc, document.title);
      if (v.src) reportStream(v.src, document.title);
      var srcs = v.querySelectorAll('source');
      for (var j = 0; j < srcs.length; j++) {
        if (srcs[j].src) reportStream(srcs[j].src, document.title);
      }
    }
    var og = document.querySelector('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]');
    if (og && og.content) reportStream(og.content, document.title);
  }

  killInvisibleOverlays();
  scanVideos();

  var obs = new MutationObserver(function() {
    killInvisibleOverlays();
    scanVideos();
  });
  if (document.documentElement) {
    obs.observe(document.documentElement, { childList: true, subtree: true });
  }
  setTimeout(function() { killInvisibleOverlays(); scanVideos(); }, 1200);
  setTimeout(function() { killInvisibleOverlays(); scanVideos(); }, 3200);
})();
""".trimIndent()
    }
}
