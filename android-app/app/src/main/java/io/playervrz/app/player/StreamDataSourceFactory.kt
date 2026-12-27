package io.playervrz.app.player

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebSettings
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import java.util.Locale

/**
 * Shared HTTP/local DataSource builder for both VrPlayerActivity and RegularPlayerActivity.
 * - Uses the device's real Android WebView User-Agent so Cloudflare/CDN tokens match the browser session.
 * - Deduplicates cookies across media URL, referer, origins, and root domain.
 * - Supports retry modes for Origin, root-only Referer, no Referer, no Cookies, default UA, and HLS fallback.
 */
object StreamDataSourceFactory {

    const val DEFAULT_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var cachedDeviceUa: String? = null

    fun resolveDefaultUserAgent(context: Context): String {
        cachedDeviceUa?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            WebSettings.getDefaultUserAgent(context)
        }.getOrNull()?.takeIf { it.isNotBlank() }?.also {
            cachedDeviceUa = it
        } ?: DEFAULT_MOBILE_UA
    }

    private val skippedHeaders = setOf(
        "host", "content-length", "connection", "accept-encoding", "range", "if-range", "transfer-encoding"
    )

    @OptIn(UnstableApi::class)
    fun buildMediaSource(
        context: Context,
        mediaUri: String,
        referer: String? = null,
        userAgent: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        stripOriginReferer: Boolean = false,
        originOnlyReferer: Boolean = false,
        includeOrigin: Boolean = false,
        stripCookies: Boolean = false,
        useDefaultUa: Boolean = false,
        forceHls: Boolean = false
    ): MediaSource {
        val parsed = Uri.parse(mediaUri)
        val deviceUa = resolveDefaultUserAgent(context)
        val ua = if (useDefaultUa) {
            deviceUa
        } else {
            userAgent?.takeIf { it.isNotBlank() }
                ?: extraHeaders.entries.firstOrNull { it.key.equals("user-agent", ignoreCase = true) }?.value
                    ?.takeIf { it.isNotBlank() }
                ?: deviceUa
        }

        val requestProps = linkedMapOf<String, String>()
        for ((k, v) in extraHeaders) {
            if (k.isBlank() || v.isBlank()) continue
            val low = k.lowercase(Locale.US)
            if (low in skippedHeaders) continue
            if (low == "user-agent" || low == "cookie") continue
            if (stripOriginReferer && (low == "referer" || low == "origin" || low.startsWith("sec-fetch-"))) continue
            if (originOnlyReferer && (low == "referer" || low == "origin" || low.startsWith("sec-fetch-"))) continue
            requestProps[k] = v
        }

        val baseReferer = referer?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: extraHeaders.entries.firstOrNull { it.key.equals("referer", ignoreCase = true) }?.value
                ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: defaultRefererFor(mediaUri)

        if (originOnlyReferer) {
            baseReferer?.let { originFromUrl(it) }?.let { root ->
                requestProps["Referer"] = "$root/"
            }
        } else if (!stripOriginReferer && !baseReferer.isNullOrBlank()) {
            requestProps["Referer"] = baseReferer
            if (includeOrigin && requestProps.keys.none { it.equals("origin", ignoreCase = true) }) {
                originFromUrl(baseReferer)?.let { requestProps["Origin"] = it }
            }
        }

        if (requestProps.keys.none { it.equals("accept", ignoreCase = true) }) {
            requestProps["Accept"] = "*/*"
        }
        if (requestProps.keys.none { it.equals("accept-language", ignoreCase = true) }) {
            requestProps["Accept-Language"] = "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7"
        }
        if (!stripOriginReferer && !originOnlyReferer && !baseReferer.isNullOrBlank()) {
            val mediaHost = parsed.host?.lowercase(Locale.US).orEmpty()
            val refHost = Uri.parse(baseReferer).host?.lowercase(Locale.US).orEmpty()
            if (mediaHost.isNotBlank() && refHost.isNotBlank()) {
                val fetchSite = when {
                    mediaHost == refHost -> "same-origin"
                    sameRootDomain(mediaHost, refHost) -> "same-site"
                    else -> "cross-site"
                }
                if (requestProps.keys.none { it.equals("sec-fetch-dest", ignoreCase = true) }) {
                    requestProps["Sec-Fetch-Dest"] = "video"
                }
                if (requestProps.keys.none { it.equals("sec-fetch-mode", ignoreCase = true) }) {
                    requestProps["Sec-Fetch-Mode"] = if (includeOrigin) "cors" else "no-cors"
                }
                if (requestProps.keys.none { it.equals("sec-fetch-site", ignoreCase = true) }) {
                    requestProps["Sec-Fetch-Site"] = fetchSite
                }
            }
        }

        if (!stripCookies) {
            val mergedCookie = collectMergedCookies(mediaUri, baseReferer, extraHeaders)
            if (mergedCookie.isNotBlank()) {
                requestProps["Cookie"] = mergedCookie
            }
        }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setAllowCrossProtocolRedirects(true)
            .setKeepPostFor302Redirects(false)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
            .setDefaultRequestProperties(requestProps)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        val itemBuilder = MediaItem.Builder().setUri(parsed)
        val mime = if (forceHls) MimeTypes.APPLICATION_M3U8 else inferManifestMimeOnly(mediaUri)
        if (mime != null) itemBuilder.setMimeType(mime)

        if (forceHls) {
            return HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(itemBuilder.build())
        }

        val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        return DefaultMediaSourceFactory(dataSourceFactory, extractors).createMediaSource(itemBuilder.build())
    }

    private fun collectMergedCookies(
        mediaUri: String,
        baseReferer: String?,
        extraHeaders: Map<String, String>
    ): String {
        val cookieMap = linkedMapOf<String, String>()
        fun absorb(raw: String?) {
            if (raw.isNullOrBlank()) return
            for (part in raw.split(';')) {
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq > 0) {
                    val name = trimmed.substring(0, eq).trim()
                    val value = trimmed.substring(eq + 1).trim()
                    if (name.isNotBlank()) cookieMap[name] = value
                }
            }
        }
        absorb(extraHeaders.entries.firstOrNull { it.key.equals("cookie", ignoreCase = true) }?.value)
        runCatching {
            val cm = CookieManager.getInstance()
            val lookupUrls = linkedSetOf<String>()
            lookupUrls.add(mediaUri)
            originFromUrl(mediaUri)?.let {
                lookupUrls.add(it)
                rootDomainOrigin(it)?.let(lookupUrls::add)
            }
            if (!baseReferer.isNullOrBlank()) {
                lookupUrls.add(baseReferer)
                originFromUrl(baseReferer)?.let {
                    lookupUrls.add(it)
                    rootDomainOrigin(it)?.let(lookupUrls::add)
                }
            }
            for (u in lookupUrls) {
                absorb(cm.getCookie(u))
            }
        }
        return cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun rootDomainOrigin(originUrl: String): String? = runCatching {
        val u = Uri.parse(originUrl)
        val scheme = u.scheme ?: return@runCatching null
        val host = u.host ?: return@runCatching null
        val parts = host.split('.')
        if (parts.size <= 2) null else "$scheme://${parts.takeLast(2).joinToString(".")}"
    }.getOrNull()

    private fun sameRootDomain(a: String, b: String): Boolean {
        val partsA = a.split('.').takeLast(2)
        val partsB = b.split('.').takeLast(2)
        return partsA.size == 2 && partsA == partsB
    }

    fun buildHeadersBundleMap(
        referer: String?,
        userAgent: String?,
        capturedHeaders: Map<String, String> = emptyMap()
    ): HashMap<String, String> {
        val out = HashMap<String, String>()
        for ((k, v) in capturedHeaders) {
            if (k.isBlank() || v.isBlank()) continue
            val low = k.lowercase(Locale.US)
            if (low in skippedHeaders) continue
            out[k] = v
        }
        if (!referer.isNullOrBlank() && out.keys.none { it.equals("referer", ignoreCase = true) }) {
            out["Referer"] = referer
        }
        if (!userAgent.isNullOrBlank() && out.keys.none { it.equals("user-agent", ignoreCase = true) }) {
            out["User-Agent"] = userAgent
        }
        return out
    }

    private fun originFromUrl(url: String): String? = runCatching {
        val u = Uri.parse(url)
        val scheme = u.scheme ?: return@runCatching null
        val host = u.host ?: return@runCatching null
        val port = u.port
        if (port > 0 && port != 80 && port != 443) "$scheme://$host:$port" else "$scheme://$host"
    }.getOrNull()

    private fun defaultRefererFor(mediaUri: String): String? {
        val low = mediaUri.lowercase(Locale.US)
        return when {
            low.contains("googlevideo.com") || low.contains("googleusercontent.com") -> "https://www.blogger.com/"
            else -> originFromUrl(mediaUri)?.let { "$it/" }
        }
    }

    /** Only hint streaming manifests; let DefaultExtractorsFactory auto-sniff progressive formats safely! */
    private fun inferManifestMimeOnly(url: String): String? {
        val low = url.lowercase(Locale.US)
        val path = low.substringBefore('?').substringBefore('#')
        return when {
            path.endsWith(".m3u8") || low.contains(".m3u8?") -> MimeTypes.APPLICATION_M3U8
            path.endsWith(".mpd") || low.contains(".mpd?") -> MimeTypes.APPLICATION_MPD
            else -> null
        }
    }
}
