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
            else -> {
                tasks += { cinemetaSearch("movie", encoded) }
                tasks += { cinemetaSearch("series", encoded) }
                tasks += { tvmazeSearch(encoded) }
                tasks += { anilistSearch(query) }
            }
        }
        return runSources(tasks)
    }

    fun trending(tab: String): List<MediaItemData> {
        val tasks = when (tab) {
            "Фильмы" -> listOf<() -> List<MediaItemData>>({ cinemetaTop("movie") })
            "Сериалы" -> listOf<() -> List<MediaItemData>>({ cinemetaTop("series") }, { tvmazeTop() })
            "Аниме" -> listOf<() -> List<MediaItemData>>({ anilistPopular() })
            else -> listOf<() -> List<MediaItemData>>({ cinemetaTop("movie") }, { cinemetaTop("series") }, { tvmazeTop() }, { anilistPopular() })
        }
        return runSources(tasks)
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
