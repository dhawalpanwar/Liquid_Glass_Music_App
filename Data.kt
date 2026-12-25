package com.dhawal.liquidmusic

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Track(val id: String, val title: String, val artist: String, val art: String)
data class Playlist(val name: String, val tracks: List<Track>)

/** Online music source. To use another service, change only this object. */
object Api {
    private const val BASE = "https://api.audius.co/v1"
    private const val APP = "app_name=LiquidMusic"

    fun streamUrl(id: String) = "$BASE/tracks/$id/stream?$APP"

    suspend fun trending() = fetch("$BASE/tracks/trending?$APP")
    suspend fun search(q: String) = fetch("$BASE/tracks/search?query=${Uri.encode(q)}&$APP")

    private suspend fun fetch(url: String): List<Track> = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        try {
            check(c.responseCode == 200) { "Server error ${c.responseCode}" }
            val data = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("data")
            (0 until data.length()).map { data.getJSONObject(it) }.map {
                Track(
                    id = it.getString("id"),
                    title = it.optString("title"),
                    artist = it.optJSONObject("user")?.optString("name").orEmpty(),
                    art = it.optJSONObject("artwork")?.optString("480x480").orEmpty()
                )
            }
        } finally {
            c.disconnect()
        }
    }
}

/** Favourites and playlists, saved on the phone. */
class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    private fun Track.json() = JSONObject().put("id", id).put("title", title).put("artist", artist).put("art", art)
    private fun tracks(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
        .map { Track(it.getString("id"), it.getString("title"), it.getString("artist"), it.getString("art")) }
    private fun array(list: List<Track>) = JSONArray(list.map { it.json() })

    fun favourites(): List<Track> = tracks(JSONArray(prefs.getString("fav", "[]")))
    fun saveFavourites(list: List<Track>) = prefs.edit().putString("fav", array(list).toString()).apply()

    fun playlists(): List<Playlist> {
        val a = JSONArray(prefs.getString("lists", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
            .map { Playlist(it.getString("name"), tracks(it.getJSONArray("tracks"))) }
    }

    fun savePlaylists(list: List<Playlist>) = prefs.edit().putString(
        "lists",
        JSONArray(list.map { JSONObject().put("name", it.name).put("tracks", array(it.tracks)) }).toString()
    ).apply()
}
