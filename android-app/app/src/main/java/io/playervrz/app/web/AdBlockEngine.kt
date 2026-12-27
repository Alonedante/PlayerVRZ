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
        "imasdk.googleapis.com", "popads.net", "popcash.net", "popunder.net", "popunder.ru", "popundertotal.com",
        "popmyads.com", "propellerads.com", "adsterra.com", "clickunder.net", "onclickads.net", "onclickmax.com",
        "exoclick.com", "exosrv.com", "realsrv.com", "syndication.realsrv.com", "juicyads.com", "trafficjunky.net",
        "trafficjunky.com", "trafficfactory.biz", "ero-advertising.com", "adnxs.com", "advertising.com",
        "taboola.com", "outbrain.com", "revcontent.com", "mgid.com", "criteo.com", "criteo.net", "pubmatic.com",
        "rubiconproject.com", "openx.net", "casalemedia.com", "smartadserver.com", "amazon-adsystem.com",
        "moatads.com", "scorecardresearch.com", "quantserve.com", "hotjar.com", "clarity.ms", "facebook.net",
        "connect.facebook.net", "ads-twitter.com", "adcolony.com", "unityads.unity3d.com", "applovin.com",
        "vungle.com", "chartboost.com", "hilltopads.com", "hilltopads.net", "clickadu.com", "admaven.com",
        "monetag.com", "alwingulla.com", "acscdn.com", "highperformanceformat.com",
        "effectivegatecpm.com", "profitableratecpm.com", "tsyndicate.com", "a-ads.com", "mellowads.com",
        "bidvertiser.com", "zedo.com", "chitika.com", "infolinks.com", "statcounter.com", "mc.yandex.ru",
        "an.yandex.ru", "yandexadexchange.net", "pushwoosh.com", "onesignal.com", "izooto.com", "pushcrew.com",
        "gravitec.net", "notix.io", "reklamstore.com", "adskeeper.com", "bidswitch.net", "smartclip.net",
        "spotxchange.com", "teads.tv", "video.unrulymedia.com", "aniview.com", "springserve.com", "lkqd.net",
        "connatix.com", "jwpltx.com", "shorte.st", "adf.ly", "ouo.io", "linkvertise.com", "shrinkme.io",
        "shrinkearn.com", "exe.io", "fc.lc", "clk.sh", "bc.vc", "za.gl", "cuty.io", "gplinks.co",
        "droplink.co", "tnlink.in"
    )

    private val adPathHints = listOf(
        "/popunder", "/clickunder", "/popads", "/popup.js", "/pop.js", "/adserver", "/pagead/", "/ads.js",
        "/adsbygoogle", "/prebid", "/vast.xml", "/vast/", "/vpaid", "/ima3.js", "/banner_ad", "/banner/",
        "/doubleclick", "/clicktrack", "/ad_frame", "/adiframe", "/sponsor_ad", "/sponsor/", "/sticky-ad",
        "/interstitial", "/preroll", "/pre-roll", "/midroll", "/bumper", "/promo_ad", "/ad_promo", "/advert",
        "/advideo", "/ad_video", "/ad-video", "/adbreak", "/ad-break", "/redirect?ad="
    )

    private val preRollStreamRegex = Regex(
        "(^|[/\\-_?&=.])(preroll|pre-roll|midroll|bumper|vast|vpaid|advideo|ad_video|ad-video|adbreak|advert|sponsor|doubleclick|googlesyndication|imasdk|exoclick|popads|popunder|adsterra|juicyads|trafficjunky|propellerads|clickadu)([/\\-_?&=.|$])",
        RegexOption.IGNORE_CASE
    )

    private val streamExtensions = listOf(".m3u8", ".mpd", ".mp4", ".webm", ".mkv", ".mov")

    private val nonVideoPathRegex = Regex(
        "(/thumb|/thumbs|/preview|/poster|/sprite|/storyboard|mime=audio|mime%3daudio|\\.jpg|\\.jpeg|\\.png|\\.webp|\\.gif|\\.css|\\.js|\\.woff|\\.svg|\\.ts($|\\?))",
        RegexOption.IGNORE_CASE
    )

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
        if ((low.contains("?pb=") && low.contains("&pbc=")) || (low.contains("pbi=") && low.contains("pbu="))) {
            return true
        }
        if ((low.contains("/css/a/") || low.contains("/js/a/")) && pageUrl != null && host.isNotBlank() && !isSameSite(url, pageUrl)) {
            return true
        }
        if (level == AdBlockLevel.AGGRESSIVE && pageUrl != null && host.isNotBlank() && !isSameSite(url, pageUrl)) {
            val isScriptOrTrack = low.contains(".js") && (low.contains("ad") || low.contains("pop") || low.contains("track") || low.contains("pixel") || low.contains("beacon"))
            if (isScriptOrTrack) return true
        }
        return false
    }

    private val dedicatedVrHostHints = listOf(
        "astalavr", "deovr", "sexlikereal", "vrsmash", "vrbangers", "badoinkvr",
        "wankzvr", "czechvr", "realitylovers", "virtualrealporn", "naughtyamerica",
        "vrporn", "vrhush", "vrconk", "vrallure", "vr3000", "immersiveweb",
        "aframe.io", "pannellum.org", "marzipano.net", "webxr"
    )

    /**
     * Returns true when a URL belongs to a VR-first platform with its own built-in
     * WebGL/WebVR/WebXR/SBS player (e.g. AstalaVR, DeoVR, A-Frame, etc.) so the app
     * can automatically give that player direct full-screen priority with zero conflicts.
     */
    fun isDedicatedVrSite(url: String?): Boolean {
        val host = extractHost(url)
        if (host.isBlank()) return false
        return dedicatedVrHostHints.any { host.contains(it) }
    }

    fun isPreRollOrAdStream(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return preRollStreamRegex.containsMatchIn(url) || isLikelyAdUrl(url, level = AdBlockLevel.STRICT)
    }

    fun isLikelyStreamUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val low = url.lowercase(Locale.US)
        val path = low.substringBefore('?').substringBefore('#')
        if (low.startsWith("blob:") || low.startsWith("data:") || low.startsWith("javascript:")) return false
        if (isPreRollOrAdStream(url)) return false
        if (nonVideoPathRegex.containsMatchIn(low)) return false
        return streamExtensions.any { path.endsWith(it) } ||
            low.contains("mime=video") ||
            low.contains("mime%3dvideo") ||
            low.contains(".m3u8?") ||
            low.contains(".mpd?")
    }

    fun streamKind(url: String): String {
        val low = url.lowercase(Locale.US)
        return when {
            low.contains(".m3u8") -> "HLS"
            low.contains(".mpd") -> "DASH"
            low.contains(".webm") || low.contains("mime=video/webm") || low.contains("mime=video%2fwebm") -> "WebM"
            low.contains(".mkv") -> "MKV"
            low.contains(".mov") -> "MOV"
            else -> "MP4"
        }
    }

    /**
     * Builds injected JS that:
     * 1) Kills invisible full-screen clickjacking overlays & transparent popunder traps.
     * 2) Overrides window.open() and synthetic hidden HTMLAnchorElement.click() popunders.
     * 3) Hides ad slots, DuckDuckGo/YouTube promo banners, and "open in app" sticky bars.
     * 4) Detects HTML5 <video>/<source> elements (filtering out pre-roll ads) for "Assistir em VR".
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
  if (window.__vrzInit) {
    if (window.__vrzScan) window.__vrzScan();
    return;
  }
  window.__vrzInit = true;

  var bridge = window.PlayerVrzBridge;
  var blockOn = $blockJs === 1;
  var cssOn = $cssJs === 1;
  var strictOn = $strictJs === 1;
  var darkOn = $darkJs === 1;
  var findOn = $findJs === 1;

  function isCrossHost(href) {
    try {
      var u = new URL(href, window.location.href);
      var a = (u.hostname || '').toLowerCase().replace(/^www\./, '');
      var b = (window.location.hostname || '').toLowerCase().replace(/^www\./, '');
      if (!a || !b) return false;
      return a !== b && !a.endsWith('.' + b) && !b.endsWith('.' + a);
    } catch(e) {
      return false;
    }
  }

  function looksLikeAdUrl(href) {
    var l = (href || '').toLowerCase();
    return /preroll|pre-roll|midroll|bumper|vast|vpaid|popunder|clickunder|popads|adsterra|exoclick|juicyads|trafficjunky|doubleclick|googlesyndication|imasdk|propellerads|clickadu|advert/.test(l);
  }

  // 1. Intercept window.open & synthetic <a>.click() popunders
  if (blockOn) {
    window.open = function(url, name, specs) {
      try {
        var target = url ? String(url) : '';
        if (bridge && bridge.onPopupRequest) {
          bridge.onPopupRequest(target);
        }
      } catch(e) {}
      return null;
    };

    if (window.HTMLAnchorElement && HTMLAnchorElement.prototype && HTMLAnchorElement.prototype.click) {
      var origAnchorClick = HTMLAnchorElement.prototype.click;
      HTMLAnchorElement.prototype.click = function() {
        try {
          var href = this.href || this.getAttribute('href') || '';
          var blank = (this.getAttribute('target') || '').toLowerCase() === '_blank';
          var detached = !this.isConnected;
          var r = this.getBoundingClientRect ? this.getBoundingClientRect() : { width: 1, height: 1 };
          var tiny = detached || (r.width <= 2 && r.height <= 2);
          var isHttp = href.indexOf('http://') === 0 || href.indexOf('https://') === 0;
          if (isHttp && (looksLikeAdUrl(href) || (blank && (tiny || isCrossHost(href))) || (strictOn && tiny && isCrossHost(href)))) {
            if (bridge && bridge.onPopupRequest) {
              bridge.onPopupRequest(href);
            }
            return;
          }
        } catch(e) {}
        return origAnchorClick.apply(this, arguments);
      };
    }
  }

  // 2. Inject cosmetic ad-slot, promo-banner & smart Darken CSS
  var styleText = '';
  if (cssOn) {
    styleText += 'ins.adsbygoogle, [id^="google_ads"], [class*="ad-banner"], [class*="ad-container"], [id*="popunder"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"], iframe[src*="exoclick"], iframe[src*="juicyads"], iframe[src*="adsterra"], iframe[src*="propellerads"], .adsbox, .ad-slot, ytd-ad-slot-renderer, ytm-promoted-sparkles-web-renderer, ytm-companion-ad-renderer, .ytp-ad-overlay-container, .ytp-ad-module { display: none !important; visibility: hidden !important; pointer-events: none !important; } ';
  }
  if (strictOn) {
    styleText += '[class*="sticky-ad"], [class*="floating-ad"], [id*="sticky-ad"], .banner-fixed, .interstitial-overlay, .overlay-ad, ytm-mealbar-promo-renderer, ytd-popup-container, ytd-enforcement-message-view-model, [data-testid*="promo"], .ddg-extension-hide, [class*="serp-promo"], [class*="ddg-promo"], [class*="app-promo"], [id*="promo-banner"], [class*="smart-banner"], [id*="smartbanner"], .open-in-app-banner, [class*="download-app-banner"] { display: none !important; visibility: hidden !important; pointer-events: none !important; } ';
  }
  if (darkOn) {
    styleText += 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; } ';
  }
  if (styleText && (document.head || document.documentElement)) {
    var oldSt = document.getElementById('__vrz_style');
    if (oldSt && oldSt.parentNode) oldSt.parentNode.removeChild(oldSt);
    var st = document.createElement('style');
    st.id = '__vrz_style';
    st.textContent = styleText;
    (document.head || document.documentElement).appendChild(st);
  }

  // 3. Hide DuckDuckGo / generic browser-download promo strips safely
  function hidePromoBanners() {
    if (!strictOn) return;
    var candidates = document.querySelectorAll('section, aside, div, a');
    for (var i = 0; i < candidates.length; i++) {
      var el = candidates[i];
      if (!el || el.dataset.__vrzChecked === '1') continue;
      if (el.querySelector && el.querySelector('video, input[type="search"], form')) continue;
      var txt = (el.innerText || '').trim();
      if (txt.length === 0 || txt.length > 140) continue;
      var low = txt.toLowerCase();
      var isBrowserPromo =
        low.indexOf('experimenta o navegador duckduckgo') !== -1 ||
        low.indexOf('try the duckduckgo browser') !== -1 ||
        low.indexOf('baixe o navegador duckduckgo') !== -1 ||
        low.indexOf('abrir no app do youtube') !== -1 ||
        low.indexOf('open in the youtube app') !== -1;
      if (isBrowserPromo) {
        var r = el.getBoundingClientRect();
        if (r.height > 20 && r.height < 180) {
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('pointer-events', 'none', 'important');
        }
      }
      el.dataset.__vrzChecked = '1';
    }
  }

  // 4. Invisible clickjacking overlay & fake transparent layer killer (NEVER touches video/canvas player layers!)
  var playerHintRe = /player|video|vjs|jw-|plyr|hls|dash|media|controls|poster|play-btn|big-play|vr-canvas|eporner|embed|pannellum|aframe/i;
  function isInsidePlayerWidget(el) {
    var cur = el;
    for (var depth = 0; cur && depth < 5; depth++) {
      if (cur.tagName === 'VIDEO' || cur.tagName === 'CANVAS') return true;
      var idCls = ((cur.id || '') + ' ' + (typeof cur.className === 'string' ? cur.className : '')).toLowerCase();
      if (idCls && playerHintRe.test(idCls)) return true;
      if (cur.querySelector && (cur.querySelector('video') || cur.querySelector('canvas'))) return true;
      cur = cur.parentElement;
    }
    return false;
  }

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
      if (isInsidePlayerWidget(el)) continue;
      var cs = window.getComputedStyle(el);
      if (!cs) continue;
      var pos = cs.position;
      if (pos !== 'fixed') continue;
      var zi = parseInt(cs.zIndex, 10) || 0;
      if (zi < 500) continue;
      var r = el.getBoundingClientRect();
      if (r.width * r.height < area * 0.65) continue;
      var op = parseFloat(cs.opacity);
      var bg = cs.backgroundColor || '';
      var isTransparent = (op <= 0.05) || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)';
      var textLen = (el.innerText || '').trim().length;
      if (isTransparent && textLen < 12) {
        el.style.setProperty('display', 'none', 'important');
        el.style.setProperty('pointer-events', 'none', 'important');
        killed++;
      }
    }
    if (killed > 0 && bridge && bridge.onOverlayKilled) {
      bridge.onOverlayKilled(killed);
    }
  }

  // 5. Intercept target="_blank" & ad links so user gets asked cleanly
  if (blockOn) {
    document.addEventListener('click', function(ev) {
      var a = ev.target && ev.target.closest ? ev.target.closest('a') : null;
      if (!a) return;
      var href = a.href || '';
      var blank = (a.getAttribute('target') || '').toLowerCase() === '_blank';
      var isHttp = href.indexOf('http://') === 0 || href.indexOf('https://') === 0;
      if (isHttp && (blank || looksLikeAdUrl(href))) {
        if (bridge && bridge.onPopupRequest) {
          ev.preventDefault();
          ev.stopPropagation();
          bridge.onPopupRequest(href);
        }
      }
    }, true);
  }

  // 6. HTML5 video & stream URL detector + disguised HLS (#EXTM3U / MPD, e.g. h.jpg) sniffer
  var seenStreams = {};
  function reportStream(url, label, kindHint) {
    if (!url || seenStreams[url]) return;
    if (url.indexOf('blob:') === 0) return;
    if (url.indexOf('http://') !== 0 && url.indexOf('https://') !== 0) return;
    if (looksLikeAdUrl(url)) return;
    seenStreams[url] = true;
    var finalLabel = label || document.title || 'Vídeo';
    if (kindHint) {
      finalLabel = finalLabel + ' [' + kindHint + ']';
    }
    if (bridge && bridge.onVideoFound) {
      bridge.onVideoFound(url, finalLabel);
    }
  }

  if (findOn) {
    function inspectManifestText(url, ctype, text) {
      if (!url || looksLikeAdUrl(url)) return;
      var ct = (ctype || '').toLowerCase();
      var head = (text || '').slice(0, 128).trim();
      if (ct.indexOf('mpegurl') !== -1 || head.indexOf('#EXTM3U') === 0) {
        reportStream(url, document.title, 'HLS');
      } else if (ct.indexOf('dash+xml') !== -1 || head.indexOf('<MPD') !== -1) {
        reportStream(url, document.title, 'DASH');
      } else if (ct.indexOf('video/') === 0 && ct.indexOf('video/mp2t') === -1) {
        reportStream(url, document.title, 'MP4');
      }
    }

    if (window.fetch) {
      var origFetch = window.fetch;
      window.fetch = function() {
        var reqArg = arguments[0];
        var reqUrl = (typeof reqArg === 'string') ? reqArg : (reqArg && reqArg.url ? reqArg.url : '');
        return origFetch.apply(this, arguments).then(function(resp) {
          try {
            var url = resp.url || reqUrl || '';
            var ct = (resp.headers && resp.headers.get) ? (resp.headers.get('content-type') || '') : '';
            var cl = (resp.headers && resp.headers.get) ? (parseInt(resp.headers.get('content-length') || '0', 10) || 0) : 0;
            if (cl > 0 && cl > 524288) return resp;
            if (ct.toLowerCase().indexOf('mpegurl') !== -1 || ct.toLowerCase().indexOf('dash+xml') !== -1) {
              inspectManifestText(url, ct, '');
            } else if (ct.toLowerCase().indexOf('video/') === 0) {
              inspectManifestText(url, ct, '');
            } else if (url && (url.indexOf('.jpg') !== -1 || url.indexOf('.jpeg') !== -1 || url.indexOf('.png') !== -1 || url.indexOf('.webp') !== -1 || url.indexOf('.txt') !== -1 || url.indexOf('playlist') !== -1 || url.indexOf('master') !== -1 || url.indexOf('manifest') !== -1)) {
              resp.clone().text().then(function(t) {
                var head = (t || '').slice(0, 160).trim();
                if (head.indexOf('#EXTM3U') === 0 || head.indexOf('<MPD') !== -1) {
                  inspectManifestText(url, ct, head);
                }
              }).catch(function() {});
            }
          } catch(e) {}
          return resp;
        });
      };
    }

    if (window.XMLHttpRequest && XMLHttpRequest.prototype) {
      var origOpen = XMLHttpRequest.prototype.open;
      XMLHttpRequest.prototype.open = function(method, url) {
        this.__vrzUrl = url ? String(url) : '';
        return origOpen.apply(this, arguments);
      };
      var origSend = XMLHttpRequest.prototype.send;
      XMLHttpRequest.prototype.send = function() {
        var xhr = this;
        try {
          xhr.addEventListener('load', function() {
            try {
              var u = xhr.responseURL || xhr.__vrzUrl || '';
              var ct = xhr.getResponseHeader ? (xhr.getResponseHeader('content-type') || '') : '';
              var body = (xhr.responseType === '' || xhr.responseType === 'text') ? (xhr.responseText || '') : '';
              inspectManifestText(u, ct, body);
            } catch(e) {}
          });
        } catch(e) {}
        return origSend.apply(this, arguments);
      };
    }
  }

  function resolveStreamUrl(raw) {
    try {
      if (!raw) return '';
      var abs = new URL(String(raw), window.location.href).href;
      return (abs.indexOf('http://') === 0 || abs.indexOf('https://') === 0) ? abs : '';
    } catch (e) {
      return '';
    }
  }

  function scanVideos() {
    if (!findOn) return;
    var vids = document.querySelectorAll('video');
    for (var i = 0; i < vids.length; i++) {
      var v = vids[i];
      if (!v.__vrzHooked) {
        v.__vrzHooked = true;
        var recheck = function() {
          try {
            if (this.currentSrc) reportStream(resolveStreamUrl(this.currentSrc), document.title, '');
            if (this.src) reportStream(resolveStreamUrl(this.src), document.title, '');
          } catch (e) {}
        };
        try { v.addEventListener('play', recheck, { passive: true }); } catch (e) {}
        try { v.addEventListener('loadedmetadata', recheck, { passive: true }); } catch (e) {}
      }
      if (v.currentSrc) reportStream(resolveStreamUrl(v.currentSrc), document.title, '');
      if (v.src) reportStream(resolveStreamUrl(v.src), document.title, '');
      var srcs = v.querySelectorAll('source');
      for (var j = 0; j < srcs.length; j++) {
        if (srcs[j].src) reportStream(resolveStreamUrl(srcs[j].src), document.title, '');
        var rawAttr = srcs[j].getAttribute && srcs[j].getAttribute('src');
        if (rawAttr) reportStream(resolveStreamUrl(rawAttr), document.title, '');
      }
    }
    var og = document.querySelector('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]');
    if (og && og.content) reportStream(resolveStreamUrl(og.content), document.title, '');
    if (/(astalavr|deovr)/i.test(window.location.hostname || '')) {
      var scripts = document.querySelectorAll('script:not([src])');
      var re = /https?:\/\/[^"'\s<>]+?\.(?:mp4|m3u8)(?:\?[^"'\s<>]*)?/gi;
      for (var k = 0; k < scripts.length; k++) {
        var rawTxt = scripts[k].textContent || '';
        if (rawTxt.length < 20 || rawTxt.length > 180000) continue;
        var txt = rawTxt
          .replace(/\\\//g, '/')
          .replace(/\\u0026/gi, '&')
          .replace(/\\x26/gi, '&')
          .replace(/&amp;/gi, '&');
        var m;
        var count = 0;
        re.lastIndex = 0;
        while ((m = re.exec(txt)) !== null && count < 12) {
          var clean = m[0].replace(/[,;)\]]+$/, '');
          if (!/preview|thumb|trailer|sample|poster|sprite/i.test(clean)) {
            var hint = clean.indexOf('.m3u8') !== -1 ? 'HLS_FALLBACK' : 'MP4_FALLBACK';
            reportStream(resolveStreamUrl(clean), document.title, hint);
            count++;
          }
        }
      }
    }
  }

  // 7. Notify VR Browser when user focuses a text/search input so 3D floating keyboard opens automatically
  if (bridge && bridge.onInputFocus) {
    var lastFocusEl = null;
    var lastFocusTs = 0;
    function getEditableTarget(node) {
      if (!node || node.nodeType !== 1) return null;
      var el = node;
      while (el && el.nodeType === 1) {
        var tag = (el.tagName || '').toUpperCase();
        if (tag === 'TEXTAREA') return el;
        if (tag === 'INPUT') {
          var t = (el.getAttribute('type') || 'text').toLowerCase();
          var blocked = (t === 'button' || t === 'submit' || t === 'reset' || t === 'checkbox' || t === 'radio' || t === 'hidden' || t === 'range' || t === 'color' || t === 'file' || t === 'image');
          if (!blocked && !el.readOnly && !el.disabled) return el;
          return null;
        }
        if (el.isContentEditable || el.getAttribute('contenteditable') === 'true') return el;
        el = el.parentElement;
      }
      return null;
    }
    function notifyEditable(ev) {
      try {
        var el = getEditableTarget(ev && ev.target);
        if (!el) return;
        var now = Date.now();
        if (el === lastFocusEl && (now - lastFocusTs) < 220) return;
        lastFocusEl = el;
        lastFocusTs = now;
        window.__vrzActiveInput = el;
        var val = (typeof el.value === 'string') ? el.value : (el.innerText || '');
        bridge.onInputFocus(String(val || ''));
      } catch(e) {}
    }
    document.addEventListener('focusin', notifyEditable, true);
    document.addEventListener('click', notifyEditable, true);
  }

  // 8. Detect dedicated VR sites & site-native VR players (AstalaVR, DeoVR, Video.js VR, A-Frame, Delight VR, Pannellum, Krpano, Cardboard, WebXR)
  var siteVrReported = false;
  var dedicatedVrHostRe = /astalavr|deovr|sexlikereal|vrsmash|vrbangers|badoinkvr|wankzvr|czechvr|realitylovers|virtualrealporn|vrporn|vrhush|vrconk|vrallure|vr3000|aframe\.io|pannellum|marzipano/i;
  function hasEmbeddedVrPlayerWidget() {
    try {
      if (dedicatedVrHostRe.test(window.location.hostname || '')) return true;
      if (document.querySelector('a-scene, dl8-video, .vjs-vr, .vr-player, .deovr-player, .pannellum-container, .psv-container, [data-vr-mode], [data-player="vr"], [class*="astalavr" i], a[href^="deovr://"], a[href^="vrplayer://"], canvas[class*="vr" i]')) {
        return true;
      }
      var scripts = document.querySelectorAll('script[src]');
      for (var i = 0; i < scripts.length; i++) {
        var s = (scripts[i].getAttribute('src') || '').toLowerCase();
        if (/videojs-vr|aframe|delight-vr|dl8-video|pannellum|krpano|marzipano|deovr|astalavr/.test(s)) {
          return true;
        }
      }
    } catch (e) {}
    return false;
  }

  function findSiteVrButton() {
    var selectors = '.ytp-vr-button, [data-vr], [data-action*="vr" i], [aria-label*="enter vr" i], [aria-label*="modo vr" i], [aria-label*="cardboard" i], [aria-label*="vr mode" i], [title*="enter vr" i], [title*="modo vr" i], [title*="cardboard" i], [title*="360" i], [class*="vr-button" i], [class*="vr-mode" i], [class*="vr-toggle" i], [class*="cardboard" i], [class*="stereoscopic" i], [class*="sbs-mode" i], [class*="headset" i], button, a';
    var nodes = document.querySelectorAll(selectors);
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!el || !el.getBoundingClientRect) continue;
      var tag = (el.tagName || '').toUpperCase();
      if (tag === 'A' && el.getAttribute('href') && /^https?:\/\//i.test(el.getAttribute('href'))) {
        if (isCrossHost(el.getAttribute('href'))) continue;
      }
      var r = el.getBoundingClientRect();
      if (r.width < 12 || r.height < 12) continue;
      var clsStr = (typeof el.className === 'string') ? el.className : '';
      var meta = ((el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '') + ' ' + clsStr + ' ' + (el.innerText || '')).trim();
      if (meta.length > 80) continue;
      if (/\b(enter\s*vr|vr\s*mode|modo\s*vr|cardboard|webxr|assistir\s*em\s*vr|360\s*vr|vr\s*player|player\s*vr|deovr|stereoscopic)\b/i.test(meta)) {
        return el;
      }
    }
    return null;
  }

  function scanSiteVr() {
    if (siteVrReported || !(bridge && bridge.onSiteVrDetected)) return;
    try {
      var btn = findSiteVrButton();
      if (btn) {
        siteVrReported = true;
        var label = ((btn.getAttribute('aria-label') || btn.getAttribute('title') || btn.innerText || 'Modo VR do site') + '').trim().slice(0, 40);
        bridge.onSiteVrDetected(label);
        return;
      }
      if (hasEmbeddedVrPlayerWidget()) {
        siteVrReported = true;
        bridge.onSiteVrDetected('Player VR nativo do site');
      }
    } catch(e) {}
  }

  window.__vrzActivateSiteVr = function() {
    try {
      var btn = findSiteVrButton();
      if (btn && btn.click) {
        btn.click();
        return 'CLICKED';
      }
      if (hasEmbeddedVrPlayerWidget()) {
        return 'NATIVE_WIDGET';
      }
    } catch(e) {}
    return 'NONE';
  };

  function findBestVideo() {
    var vids = document.querySelectorAll('video');
    var best = null;
    var bestScore = -1;
    for (var i = 0; i < vids.length; i++) {
      var v = vids[i];
      if (!v) continue;
      var r = v.getBoundingClientRect ? v.getBoundingClientRect() : { width: 0, height: 0 };
      var area = Math.max(0, r.width * r.height);
      var score = area;
      if (!v.paused && !v.ended) score += 10000000;
      if (v.readyState >= 2) score += 2000000;
      if (v.currentSrc || v.src || v.querySelector('source')) score += 1000000;
      if (v.muted && v.loop && r.width < 320) score -= 5000000;
      if (score > bestScore) {
        bestScore = score;
        best = v;
      }
    }
    return best;
  }

  window.__vrzExpandSiteVideo = function(expand) {
    try {
      var v = findBestVideo();
      if (!expand) {
        if (window.__vrzPrevStyle !== undefined && window.__vrzExpandedEl) {
          window.__vrzExpandedEl.setAttribute('style', window.__vrzPrevStyle);
        }
        window.__vrzExpandedEl = null;
        window.__vrzPrevStyle = undefined;
        return 'RESTORED';
      }
      if (!v) return 'NO_VIDEO';
      window.__vrzExpandedEl = v;
      window.__vrzPrevStyle = v.getAttribute('style') || '';
      v.setAttribute('style', 'position:fixed !important;inset:0 !important;width:100vw !important;height:100vh !important;max-width:none !important;max-height:none !important;z-index:2147483647 !important;background:#000 !important;object-fit:contain !important;margin:0 !important;padding:0 !important;');
      try { v.controls = true; } catch (e) {}
      if (v.play) v.play().catch(function() {});
      return 'EXPANDED';
    } catch(e) { return 'ERR'; }
  };

  function runAll() {
    var nativeVr = hasEmbeddedVrPlayerWidget();
    if (!nativeVr) {
      hidePromoBanners();
      killInvisibleOverlays();
    }
    scanVideos();
    scanSiteVr();
  }
  window.__vrzScan = runAll;

  runAll();

  var timer = null;
  var obs = new MutationObserver(function() {
    if (timer) return;
    timer = setTimeout(function() {
      timer = null;
      runAll();
    }, 250);
  });
  if (document.documentElement) {
    obs.observe(document.documentElement, { childList: true, subtree: true });
  }
  setTimeout(runAll, 900);
  setTimeout(runAll, 2400);
})();
""".trimIndent()
    }
}
