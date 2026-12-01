package com.ernify.app

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object TmdbApi {
    private const val BASE = "https://api.themoviedb.org/3"
    private const val POSTER = "https://image.tmdb.org/t/p/w342"
    private const val BACKDROP = "https://image.tmdb.org/t/p/w780"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val hasKey: Boolean get() = BuildConfig.TMDB_API_KEY.isNotBlank()

    fun search(query: String, language: String = "ru-RU"): List<MediaItemData> {
        if (!hasKey || query.isBlank()) return emptyList()
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$BASE/search/multi?api_key=${BuildConfig.TMDB_API_KEY}" +
            "&language=$language&include_adult=false&query=$q"
        val body = get(url) ?: return emptyList()
        val arr = JSONObject(body).optJSONArray("results") ?: return emptyList()

        val list = mutableListOf<MediaItemData>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val kind = o.optString("media_type")
            if (kind != "movie" && kind != "tv") continue
            val isMovie = kind == "movie"
            val title = if (isMovie) o.optString("title") else o.optString("name")
            val date = if (isMovie) o.optString("release_date") else o.optString("first_air_date")
            list.add(
                MediaItemData(
                    id = "tmdb:$kind:${o.optInt("id")}",
                    mediaType = if (isMovie) "ФИЛЬМ" else "СЕРИАЛ",
                    title = title,
                    overview = o.optString("overview"),
                    posterPath = imagePath(o, "poster_path", POSTER),
                    backdropPath = imagePath(o, "backdrop_path", BACKDROP),
                    year = date.take(4),
                    rating = o.optDouble("vote_average", 0.0)
                )
            )
        }
        return list
    }

    private fun imagePath(o: JSONObject, field: String, base: String): String? {
        val value = o.optString(field)
        return if (value.isBlank() || value == "null") null else base + value
    }

    private fun get(url: String): String? = try {
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (r.isSuccessful) r.body?.string() else null
        }
    } catch (e: Exception) {
        null
    }
}
