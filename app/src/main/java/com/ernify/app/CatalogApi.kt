package com.ernify.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.CompletableFuture

/** Free public metadata catalogs. They provide discovery data, not movie streams. */
object CatalogApi {
    private val client = OkHttpClient.Builder()
        .callTimeout(18, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun search(query: String, tab: String): List<MediaItemData> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val tasks = mutableListOf<() -> List<MediaItemData>>()
        when (tab) {
            "Фильмы" -> tasks += { cinemetaSearch("movie", encoded) }
            "Сериалы" -> { tasks += { cinemetaSearch("series", encoded) }; tasks += { tvmazeSearch(encoded) } }
            "Аниме" -> tasks += { anilistSearch(query) }
            "Музыка" -> tasks += { deezerSearch(query) }
            "Мультфильмы" -> { tasks += { cinemetaGenreSearch("movie", "Animation", encoded) }; tasks += { cinemetaGenreSearch("series", "Animation", encoded) } }
            "Документальные" -> { tasks += { cinemetaGenreSearch("movie", "Documentary", encoded) }; tasks += { cinemetaGenreSearch("series", "Documentary", encoded) } }
            else -> {
                tasks += { cinemetaSearch("movie", encoded) }
                tasks += { cinemetaSearch("series", encoded) }
                tasks += { tvmazeSearch(encoded) }
                tasks += { anilistSearch(query) }
                tasks += { deezerSearch(query) }
            }
        }
        return runSources(tasks)
    }

    fun trending(tab: String): List<MediaItemData> {
        val tasks = when (tab) {
            "Фильмы" -> listOf<() -> List<MediaItemData>>({ cinemetaTop("movie") })
            "Сериалы" -> listOf<() -> List<MediaItemData>>({ cinemetaTop("series") }, { tvmazeTop() })
            "Аниме" -> listOf<() -> List<MediaItemData>>({ anilistPopular() })
            "Музыка" -> listOf<() -> List<MediaItemData>>({ deezerChart() })
            "Мультфильмы" -> listOf<() -> List<MediaItemData>>({ cinemetaGenre("movie", "Animation") }, { cinemetaGenre("series", "Animation") })
            "Документальные" -> listOf<() -> List<MediaItemData>>({ cinemetaGenre("movie", "Documentary") }, { cinemetaGenre("series", "Documentary") })
            else -> listOf<() -> List<MediaItemData>>({ cinemetaTop("movie") }, { cinemetaTop("series") }, { tvmazeTop() }, { anilistPopular() })
        }
        return runSources(tasks)
    }

    /** Translate metadata descriptions on demand. If the free translation endpoint is unavailable,
     * the caller keeps the original description rather than hiding it. */
    fun translateDescription(description: String, targetLanguage: String): String? {
        if (description.isBlank() || targetLanguage !in setOf("ru", "en")) return null
        val cleaned = description.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim().take(450)
        val sourceLanguage = if (Regex("[А-Яа-яЁё]").containsMatchIn(cleaned)) "ru" else "en"
        if (sourceLanguage == targetLanguage) return cleaned
        val encoded = URLEncoder.encode(cleaned, "UTF-8")
        val url = "https://api.mymemory.translated.net/get?q=$encoded&langpair=$sourceLanguage%7C$targetLanguage"
        return try {
            val json = getJson(url)
            json.optJSONObject("responseData")?.optString("translatedText")?.takeIf { it.isNotBlank() && !it.equals("NO QUERY SPECIFIED", true) }
        } catch (_: Exception) { null }
    }

    private fun cinemetaGenre(type: String, genre: String): List<MediaItemData> {
        val encodedGenre = URLEncoder.encode(genre, "UTF-8")
        val json = getJson("https://v3-cinemeta.strem.io/catalog/$type/top/genre=$encodedGenre.json")
        return parseCinemeta(json.optJSONArray("metas"), if (type == "series") "СЕРИАЛ" else "ФИЛЬМ")
    }

    private fun cinemetaGenreSearch(type: String, genre: String, encodedQuery: String): List<MediaItemData> {
        val encodedGenre = URLEncoder.encode(genre, "UTF-8")
        val json = getJson("https://v3-cinemeta.strem.io/catalog/$type/top/genre=$encodedGenre/search=$encodedQuery.json")
        return parseCinemeta(json.optJSONArray("metas"), if (type == "series") "СЕРИАЛ" else "ФИЛЬМ")
    }

    private fun deezerSearch(query: String): List<MediaItemData> {
        if (query.isBlank()) return deezerChart()
        val encoded = URLEncoder.encode(query, "UTF-8")
        return parseDeezer(getJson("https://api.deezer.com/search?q=$encoded&limit=30").optJSONArray("data"))
    }

    private fun deezerChart(): List<MediaItemData> = parseDeezer(getJson("https://api.deezer.com/chart/0/tracks?limit=30").optJSONObject("tracks")?.optJSONArray("data"))

    private fun parseDeezer(array: JSONArray?): List<MediaItemData> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val track = array.optJSONObject(i) ?: return@mapNotNull null
            val title = track.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artist = track.optJSONObject("artist")?.optString("name").orEmpty()
            val album = track.optJSONObject("album")
            val cover = album?.optString("cover_xl")?.takeIf { it.startsWith("http") }
                ?: album?.optString("cover_big")?.takeIf { it.startsWith("http") }
            val preview = track.optString("preview").takeIf { it.startsWith("https://") }
            MediaItemData(
                id = "deezer:${track.optLong("id")}", mediaType = "ПЕСНЯ", title = title,
                overview = "${artist}. ${album?.optString("title").orEmpty()}".trim().trim('.'),
                posterPath = cover, backdropPath = cover, year = track.optString("release_date").take(4), rating = 0.0,
                streamUrl = preview, subtitle = artist
            )
        }
    }

    private fun runSources(tasks: List<() -> List<MediaItemData>>): List<MediaItemData> {
        val futures = tasks.map { task -> CompletableFuture.supplyAsync { try { task() } catch (_: Exception) { emptyList() } } }
        val collected = futures.flatMap { future -> try { future.get() } catch (_: Exception) { emptyList() } }
        return collected.distinctBy { it.id }.sortedByDescending { it.rating }.take(60)
    }

    private fun cinemetaSearch(type: String, encoded: String): List<MediaItemData> {
        val json = getJson("https://v3-cinemeta.strem.io/catalog/$type/top/search=$encoded.json")
        return parseCinemeta(json.optJSONArray("metas"), if (type == "series") "СЕРИАЛ" else "ФИЛЬМ")
    }

    private fun cinemetaTop(type: String): List<MediaItemData> {
        val json = getJson("https://v3-cinemeta.strem.io/catalog/$type/top.json")
        return parseCinemeta(json.optJSONArray("metas"), if (type == "series") "СЕРИАЛ" else "ФИЛЬМ")
    }

    private fun parseCinemeta(array: JSONArray?, type: String): List<MediaItemData> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val imdb = o.optString("imdb_id", o.optString("id"))
            val year = o.optString("releaseInfo", o.optString("year")).take(4)
            MediaItemData("cinemeta:$imdb", type, name, o.optString("description"), o.optString("poster").takeIf { it.startsWith("http") }, o.optString("background").takeIf { it.startsWith("http") }, year, o.optString("imdbRating").toDoubleOrNull() ?: 0.0)
        }
    }

    private fun tvmazeSearch(encoded: String): List<MediaItemData> {
        val array = getArray("https://api.tvmaze.com/search/shows?q=$encoded")
        return (0 until array.length()).mapNotNull { i ->
            val show = array.optJSONObject(i)?.optJSONObject("show") ?: return@mapNotNull null
            parseTvmaze(show)
        }
    }

    private fun tvmazeTop(): List<MediaItemData> {
        val array = getArray("https://api.tvmaze.com/shows?page=0")
        return (0 until array.length()).mapNotNull { i -> parseTvmaze(array.optJSONObject(i) ?: return@mapNotNull null) }.take(40)
    }

    private fun parseTvmaze(o: JSONObject): MediaItemData? {
        val name = o.optString("name").takeIf { it.isNotBlank() } ?: return null
        val image = o.optJSONObject("image")
        val date = o.optString("premiered")
        val summary = o.optString("summary").replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
        return MediaItemData("tvmaze:${o.optInt("id")}", "СЕРИАЛ", name, summary, image?.optString("medium")?.takeIf { it.startsWith("http") }, image?.optString("original")?.takeIf { it.startsWith("http") }, date.take(4), o.optJSONObject("rating")?.optDouble("average", 0.0) ?: 0.0)
    }

    private fun anilistSearch(query: String): List<MediaItemData> = anilist(query, false)
    private fun anilistPopular(): List<MediaItemData> = anilist("", true)

    private fun anilist(query: String, popular: Boolean): List<MediaItemData> {
        val gql = if (popular) """query { Page(perPage: 30) { media(type: ANIME, sort: POPULARITY_DESC) { id title { romaji english native } description(asHtml: false) coverImage { large } bannerImage averageScore startDate { year } format } } }"""
        else """query(${'$'}search: String!) { Page(perPage: 30) { media(search: ${'$'}search, type: ANIME, sort: SEARCH_MATCH) { id title { romaji english native } description(asHtml: false) coverImage { large } bannerImage averageScore startDate { year } format } } }"""
        val payload = JSONObject().put("query", gql)
        if (!popular) payload.put("variables", JSONObject().put("search", query))
        val body = payload.toString().toRequestBody(jsonType)
        val request = Request.Builder().url("https://graphql.anilist.co").post(body).header("Accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("AniList HTTP ${response.code}")
            val media = JSONObject(response.body?.string() ?: "{}").optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return emptyList()
            return (0 until media.length()).mapNotNull { i ->
                val o = media.optJSONObject(i) ?: return@mapNotNull null
                val title = o.optJSONObject("title")
                val name = title?.optString("english")?.takeIf { it.isNotBlank() } ?: title?.optString("romaji")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val cover = o.optJSONObject("coverImage")?.optString("large")?.takeIf { it.startsWith("http") }
                val year = o.optJSONObject("startDate")?.optInt("year", 0)?.takeIf { it > 0 }?.toString() ?: ""
                val description = o.optString("description").replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
                MediaItemData("anilist:${o.optInt("id")}", "АНИМЕ", name, description, cover, o.optString("bannerImage").takeIf { it.startsWith("http") } ?: cover, year, o.optInt("averageScore", 0) / 10.0)
            }
        }
    }

    private fun getJson(url: String): JSONObject = request(url).let { JSONObject(it) }
    private fun getArray(url: String): JSONArray = request(url).let { JSONArray(it) }
    private fun request(url: String): String {
        val request = Request.Builder().url(url).header("Accept", "application/json").header("User-Agent", "Ernify-Android/0.2").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Catalog HTTP ${response.code}")
            return response.body?.string() ?: "{}"
        }
    }
}
