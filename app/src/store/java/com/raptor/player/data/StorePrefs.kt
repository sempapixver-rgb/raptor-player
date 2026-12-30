package com.raptor.player.data

import android.content.Context
import org.json.JSONArray

/** Local preferences for the store edition. Nothing is sent out. */
class StorePrefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("raptor_session", Context.MODE_PRIVATE)

    fun acceptedTermsVersion(): Int = sp.getInt("terms_version", 0)

    fun acceptTerms(version: Int) {
        sp.edit().putInt("terms_version", version).apply()
    }

    fun resumeFor(url: String): Long = sp.getLong("pos:${url.hashCode()}", 0L)

    fun saveResume(url: String, position: Long) {
        sp.edit().putLong("pos:${url.hashCode()}", position).apply()
    }

    // ------------------------------------------------------------ favorites

    /** Stable ids of favorited sample videos. */
    fun favorites(): Set<String> {
        val raw = sp.getString("store_favorites", null) ?: return emptySet()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptySet()
        val out = HashSet<String>(arr.length())
        for (i in 0 until arr.length()) {
            val id = arr.optString(i)
            if (id.isNotBlank()) out.add(id)
        }
        return out
    }

    fun isFavorite(id: String): Boolean = id in favorites()

    /** Returns true when the item was added, false when removed. */
    fun toggleFavorite(id: String): Boolean {
        val set = favorites().toMutableSet()
        val added = set.add(id)
        if (!added) set.remove(id)
        val arr = JSONArray()
        set.sorted().forEach { arr.put(it) }
        sp.edit().putString("store_favorites", arr.toString()).apply()
        return added
    }

    // --------------------------------------------------- last watched video

    /** Id of the last opened sample video, for "VISTO / Continuar". */
    fun lastEpisode(): String? = sp.getString("store_last_episode", null)?.takeIf { it.isNotBlank() }

    fun saveLastEpisode(id: String) {
        sp.edit().putString("store_last_episode", id).apply()
    }
}
