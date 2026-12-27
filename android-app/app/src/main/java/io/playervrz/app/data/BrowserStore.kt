package io.playervrz.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local storage for browser bookmarks, visited hosts, and per-site AdBlock exceptions.
 * Mirrors the reference BrowserDataActivity data model without any external telemetry.
 */
class BrowserStore(context: Context) {

    private val prefs = context.getSharedPreferences("playervrz_browser", Context.MODE_PRIVATE)

    fun loadBookmarks(): List<BrowserBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return defaultBookmarks()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BrowserBookmark(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", o.optString("url")),
                            url = o.optString("url")
                        )
                    )
                }
            }
        }.getOrDefault(defaultBookmarks())
    }

    fun saveBookmarks(items: List<BrowserBookmark>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("url", it.url))
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
    }

    fun addBookmark(title: String, url: String, isPrivate: Boolean): Boolean {
        if (isPrivate || url.isBlank()) return false
        val list = loadBookmarks().toMutableList()
        if (list.any { it.url == url }) return false
        list.add(0, BrowserBookmark(UUID.randomUUID().toString(), title.ifBlank { url }, url))
        saveBookmarks(list.take(60))
        return true
    }

    fun removeBookmark(url: String) {
        saveBookmarks(loadBookmarks().filterNot { it.url == url })
    }

    fun getAdBlockPausedHosts(): Set<String> =
        prefs.getStringSet(KEY_ADBLOCK_PAUSED, emptySet())?.toSet() ?: emptySet()

    fun setHostAdBlockPaused(host: String, paused: Boolean) {
        val clean = host.lowercase().trim().removePrefix("www.")
        if (clean.isBlank()) return
        val next = getAdBlockPausedHosts().toMutableSet()
        if (paused) next.add(clean) else next.remove(clean)
        prefs.edit().putStringSet(KEY_ADBLOCK_PAUSED, next).apply()
    }

    fun isHostAdBlockPaused(host: String): Boolean {
        val clean = host.lowercase().trim().removePrefix("www.")
        return getAdBlockPausedHosts().contains(clean)
    }

    fun recordVisitedHost(host: String, isPrivate: Boolean) {
        if (isPrivate) return
        val clean = host.lowercase().trim().removePrefix("www.")
        if (clean.isBlank() || clean == "localhost") return
        val next = getVisitedHosts().toMutableSet()
        next.add(clean)
        prefs.edit().putStringSet(KEY_VISITED_HOSTS, next.take(150).toSet()).apply()
    }

    fun getVisitedHosts(): Set<String> =
        prefs.getStringSet(KEY_VISITED_HOSTS, emptySet())?.toSet() ?: emptySet()

    fun removeSiteDataRecord(host: String) {
        val clean = host.lowercase().trim().removePrefix("www.")
        val visited = getVisitedHosts().toMutableSet().apply { remove(clean) }
        val paused = getAdBlockPausedHosts().toMutableSet().apply { remove(clean) }
        prefs.edit()
            .putStringSet(KEY_VISITED_HOSTS, visited)
            .putStringSet(KEY_ADBLOCK_PAUSED, paused)
            .apply()
    }

    fun clearAllSiteRecords() {
        prefs.edit()
            .remove(KEY_VISITED_HOSTS)
            .remove(KEY_ADBLOCK_PAUSED)
            .apply()
    }

    private fun defaultBookmarks(): List<BrowserBookmark> = listOf(
        BrowserBookmark("bm_ddg", "DuckDuckGo", "https://duckduckgo.com"),
        BrowserBookmark("bm_yt", "YouTube", "https://m.youtube.com"),
        BrowserBookmark("bm_vimeo", "Vimeo", "https://vimeo.com")
    )

    companion object {
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_ADBLOCK_PAUSED = "adblock_paused_hosts"
        private const val KEY_VISITED_HOSTS = "visited_hosts"
    }
}
