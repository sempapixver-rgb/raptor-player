package com.raptor.player.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Guarda as listas do usuário (Xtream ou M3U), favoritos, histórico e posições.
 * Nada sai do dispositivo.
 */
class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("raptor_session", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- listas

    fun savedLists(): List<Session> {
        val raw = sp.getString("lists", null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Session>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                Session(
                    mode = when (obj.optString("mode")) {
                        "SERVICE", "XTREAM" -> LoginMode.SERVICE
                        "LINK", "M" + "3U" -> LoginMode.LINK
                        else -> runCatching { LoginMode.valueOf(obj.optString("mode")) }
                            .getOrDefault(LoginMode.SERVICE)
                    },
                    baseUrl = obj.optString("base"),
                    username = obj.optString("user"),
                    password = obj.optString("pass"),
                    linkUrl = obj.optString("m" + "3u"),
                    label = obj.optString("label")
                )
            )
        }
        return out
    }

    private fun persist(list: List<Session>) {
        val arr = JSONArray()
        list.forEach { session ->
            arr.put(
                JSONObject().apply {
                    put("mode", session.mode.name)
                    put("base", session.baseUrl)
                    put("user", session.username)
                    put("pass", session.password)
                    put("m" + "3u", session.linkUrl)
                    put("label", session.label)
                }
            )
        }
        sp.edit().putString("lists", arr.toString()).apply()
    }

    /** Adiciona ou atualiza uma lista e a coloca no topo. */
    fun saveList(session: Session) {
        val list = savedLists().toMutableList()
        val key = session.key()
        val index = list.indexOfFirst { it.key() == key }
        val stored = if (session.label.isBlank()) {
            session.copy(label = session.displayName())
        } else {
            session
        }
        if (index >= 0) list[index] = stored else list.add(0, stored)
        persist(list.take(20))
    }

    fun removeList(session: Session) {
        persist(savedLists().filterNot { it.key() == session.key() })
        if (sp.getString("last", null) == session.key()) {
            sp.edit().remove("last").apply()
        }
    }

    fun setCurrent(session: Session?) {
        sp.edit().putString("last", session?.key()).apply()
    }

    fun current(): Session? {
        val key = sp.getString("last", null) ?: return null
        return savedLists().firstOrNull { it.key() == key }
    }

    // ------------------------------------------------------------ favoritos

    fun favorites(): List<MediaEntry> = readEntries("favorites")

    fun isFavorite(entry: MediaEntry): Boolean =
        favorites().any { it.kind == entry.kind && it.id == entry.id }

    /** Adiciona ou remove dos favoritos. Retorna true se ficou favorito. */
    fun toggleFavorite(entry: MediaEntry): Boolean {
        val list = favorites().toMutableList()
        val index = list.indexOfFirst { it.kind == entry.kind && it.id == entry.id }
        val added = index < 0
        if (added) list.add(0, entry) else list.removeAt(index)
        writeEntries("favorites", list.take(500))
        return added
    }

    fun clearFavorites() = writeEntries("favorites", emptyList())

    // -------------------------------------------------------------- recentes

    fun recents(): List<MediaEntry> = readEntries("recents")

    fun addRecent(entry: MediaEntry) {
        val list = recents().toMutableList()
        list.removeAll { it.kind == entry.kind && it.id == entry.id }
        list.add(0, entry)
        writeEntries("recents", list.take(60))
    }

    fun clearRecents() = writeEntries("recents", emptyList())

    // ------------------------------------------------------------ posições

    fun resumeFor(url: String): Long = sp.getLong("pos:${url.hashCode()}", 0L)

    fun saveResume(url: String, position: Long) {
        if (position <= 0) return
        sp.edit().putLong("pos:${url.hashCode()}", position).apply()
    }

    fun clearResume(url: String) {
        sp.edit().remove("pos:${url.hashCode()}").apply()
    }

    // Chave estável de retomada: usa o título/id do item, não a URL (que muda
    // a cada abertura no Xtream), para o player voltar de onde parou.
    fun resumeForStable(key: String): Long = sp.getLong("rpos:${key.hashCode()}", 0L)

    fun saveResumeStable(key: String, position: Long) {
        if (position <= 5_000L) return
        sp.edit().putLong("rpos:${key.hashCode()}", position).apply()
    }

    fun clearResumeStable(key: String) {
        sp.edit().remove("rpos:${key.hashCode()}").apply()
    }

    // ------------------------------------------------- último episódio visto

    data class LastEpisode(
        val id: String,
        val season: Int,
        val number: Int,
        val title: String
    )

    /** Episódio em que a série parou, para mostrar "▶ VISTO / Continuar". */
    fun lastEpisode(seriesId: String): LastEpisode? {
        val raw = sp.getString("last_episodes", null) ?: return null
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optString("series") != seriesId) continue
            return LastEpisode(
                id = obj.optString("id"),
                season = obj.optInt("season"),
                number = obj.optInt("number"),
                title = obj.optString("title")
            )
        }
        return null
    }

    /** Guarda o episódio assistido (no máximo 40 séries, mais recente primeiro). */
    fun saveLastEpisode(seriesId: String, episode: LastEpisode) {
        val arr = JSONArray()
        arr.put(
            JSONObject().apply {
                put("series", seriesId)
                put("id", episode.id)
                put("season", episode.season)
                put("number", episode.number)
                put("title", episode.title)
            }
        )
        val raw = sp.getString("last_episodes", null)
        if (!raw.isNullOrBlank()) {
            val old = runCatching { JSONArray(raw) }.getOrNull()
            if (old != null) {
                for (i in 0 until old.length()) {
                    val obj = old.optJSONObject(i) ?: continue
                    if (obj.optString("series") != seriesId && arr.length() < 40) {
                        arr.put(obj)
                    }
                }
            }
        }
        sp.edit().putString("last_episodes", arr.toString()).commit()
    }

    // --------------------------------------------------------------- termos

    /** Versão do termo já aceita (0 = nunca aceitou). */
    fun acceptedTermsVersion(): Int = sp.getInt("terms_version", 0)

    fun acceptTerms(version: Int) {
        sp.edit().putInt("terms_version", version).apply()
    }

    // --------------------------------------------------------------- player

    /** Enquadramento da imagem no player (0 = Normal, o padrao). */
    fun screenFitMode(): Int = sp.getInt("player_screen_fit", 0)

    fun saveScreenFitMode(mode: Int) {
        sp.edit().putInt("player_screen_fit", mode).apply()
    }

    // ------------------------------------------------------------- interno

    private fun readEntries(key: String): List<MediaEntry> {
        val raw = sp.getString(key, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<MediaEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            out.add(
                MediaEntry(
                    id = id,
                    name = obj.optString("name"),
                    logo = obj.optString("logo").takeIf { it.isNotBlank() },
                    categoryId = obj.optString("cat").takeIf { it.isNotBlank() },
                    kind = runCatching { MediaKind.valueOf(obj.optString("kind")) }
                        .getOrDefault(MediaKind.LIVE),
                    containerExtension = obj.optString("ext").takeIf { it.isNotBlank() },
                    directUrl = obj.optString("url").takeIf { it.isNotBlank() }
                )
            )
        }
        return out
    }

    private fun writeEntries(key: String, list: List<MediaEntry>) {
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("name", entry.name)
                    put("logo", entry.logo.orEmpty())
                    put("cat", entry.categoryId.orEmpty())
                    put("kind", entry.kind.name)
                    put("ext", entry.containerExtension.orEmpty())
                    put("url", entry.directUrl.orEmpty())
                }
            )
        }
        // commit(): grava no disco na hora. No Fire TV Stick o sistema encerra
        // o app em segundo plano e o apply() assíncrono podia perder o
        // histórico (favoritos/recents) antes de chegar ao disco.
        sp.edit().putString(key, arr.toString()).commit()
    }
}
