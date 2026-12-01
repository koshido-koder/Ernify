package com.ernify.app

import android.content.Context
import org.json.JSONArray

object WatchCatalog {
    private var cache: List<MediaItemData>? = null

    fun load(context: Context): List<MediaItemData> {
        cache?.let { return it }
        val text = try {
            context.assets.open("watch_catalog.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "[]"
        }
        val arr = JSONArray(text)
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val url = o.optString("stream_url").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            MediaItemData(
                id = "watch:" + o.optString("id"),
                mediaType = o.optString("type", "ФИЛЬМ").uppercase(),
                title = o.optString("title"),
                overview = o.optString("description"),
                posterPath = o.optString("poster").takeIf { it.startsWith("https://") },
                backdropPath = o.optString("backdrop").takeIf { it.startsWith("https://") },
                year = o.optString("year"),
                rating = o.optDouble("rating", 0.0),
                streamUrl = url
            )
        }
        cache = list
        return list
    }
}
