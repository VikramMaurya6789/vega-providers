package com.vikrammaurya.redtube

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.Score
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SearchResponseList
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.newSearchResponseList
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.getQualityFromName
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

class RedTubeProvider : MainAPI() {
    override var mainUrl = "https://www.redtube.net"
    override var name = "RedTube"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    private val apiUrl = "https://api.redtube.com/"

    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$mainUrl/"
    )

    override val mainPage = mainPageOf(
        "search=latest" to "Latest",
        "ordering=mostviewed&period=weekly" to "Most Viewed (Weekly)",
        "ordering=mostviewed&period=monthly" to "Most Viewed (Monthly)",
        "ordering=mostviewed&period=alltime" to "Most Viewed (All Time)",
        "ordering=toprated&period=weekly" to "Top Rated (Weekly)",
        "ordering=longest" to "Longest",
    )

    private fun parseQueryFilter(filter: String): Map<String, String> {
        if (filter.isBlank()) return mapOf("search" to "latest")
        val map = linkedMapOf<String, String>()
        for (pair in filter.split("&")) {
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                map[k] = v
            }
        }
        return map.ifEmpty { mapOf("search" to "latest") }
    }

    private suspend fun fetchVideos(params: Map<String, String>, page: Int): List<SearchResponse> {
        val queryParams = linkedMapOf(
            "data" to "redtube.Videos.searchVideos",
            "output" to "json",
            "thumbsize" to "big",
            "page" to page.coerceAtLeast(1).toString()
        )
        queryParams.putAll(params)
        val qs = queryParams.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val text = app.get("$apiUrl?$qs", headers = browserHeaders).text
        val json = JSONObject(text)
        val videos = json.optJSONArray("videos") ?: return emptyList()
        val results = ArrayList<SearchResponse>(videos.length())
        for (i in 0 until videos.length()) {
            val v = videos.optJSONObject(i)?.optJSONObject("video") ?: continue
            val videoId = v.optString("video_id")
            val title = v.optString("title")
            if (videoId.isBlank() || title.isBlank()) continue
            val image = v.optString("default_thumb").ifBlank { v.optString("thumb") }
            results.add(
                newMovieSearchResponse(title, "$mainUrl/$videoId", TvType.NSFW, fix = false) {
                    this.posterUrl = image.ifBlank { null }
                }
            )
        }
        return results
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val list = fetchVideos(parseQueryFilter(request.data), page)
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val results = fetchVideos(mapOf("search" to q), page)
        return newSearchResponseList(results, hasNext = results.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun parseDurationMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 60 + parts[1]
            2 -> parts[0].coerceAtLeast(1)
            else -> null
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val videoId = Regex("""(\d{5,})""").find(url)?.groupValues?.get(1) ?: return null
        val pageUrl = "$mainUrl/$videoId"
        val text = app.get(
            "$apiUrl?data=redtube.Videos.getVideoById&output=json&video_id=$videoId&thumbsize=all",
            headers = browserHeaders
        ).text
        val root = JSONObject(text)
        val video = root.optJSONObject("video") ?: return null
        val title = video.optString("title").ifBlank { "RedTube Video" }

        var bestThumb = ""
        var maxWidth = -1
        val thumbs = video.optJSONArray("thumbs")
        if (thumbs != null) {
            for (i in 0 until thumbs.length()) {
                val t = thumbs.optJSONObject(i) ?: continue
                val src = t.optString("src")
                val w = t.optInt("width", 0)
                if (src.isNotBlank() && w >= maxWidth) {
                    maxWidth = w
                    bestThumb = src
                }
            }
        }
        val image = bestThumb.ifBlank {
            video.optString("default_thumb").ifBlank { video.optString("thumb") }
        }

        val tags = mutableListOf<String>()
        val rawTags = video.optJSONArray("tags")
        if (rawTags != null) {
            for (i in 0 until rawTags.length()) {
                val item = rawTags.opt(i)
                val tagName = when (item) {
                    is String -> item
                    is JSONObject -> item.optString("name").ifBlank { item.optString("tag_name") }
                    else -> ""
                }
                if (tagName.isNotBlank()) tags.add(tagName)
            }
        }

        val ratingVal = video.optString("rating").toDoubleOrNull()
        val parsedScore = when {
            ratingVal == null -> null
            ratingVal <= 5.0 -> Score.from5(ratingVal)
            ratingVal <= 10.0 -> Score.from10(ratingVal)
            else -> Score.from100(ratingVal)
        }

        return newMovieLoadResponse(title, pageUrl, TvType.NSFW, pageUrl) {
            this.posterUrl = image.ifBlank { null }
            this.plot = if (tags.isNotEmpty()) "Tags: ${tags.joinToString(", ")}" else null
            this.tags = tags.ifEmpty { null }
            this.score = parsedScore
            this.duration = parseDurationMinutes(video.optString("duration"))
        }
    }

    private fun originOf(url: String): String = runCatching {
        val u = URI(url)
        if (!u.scheme.isNullOrBlank() && !u.authority.isNullOrBlank()) "${u.scheme}://${u.authority}" else mainUrl
    }.getOrDefault(mainUrl)

    private suspend fun fetchWithRetries(
        url: String,
        headers: Map<String, String> = browserHeaders,
        tries: Int = 3
    ): Pair<String, String>? {
        repeat(tries) {
            val res = runCatching { app.get(url, headers = headers) }.getOrNull()
            if (res != null) {
                val body = runCatching { res.text }.getOrNull()
                if (!body.isNullOrBlank()) return body to originOf(res.url)
            }
        }
        return null
    }

    private fun extractMediaDefinitions(html: String): JSONArray? {
        val m = Regex(""""mediaDefinitions"\s*:\s*(\[[\s\S]*?\])\s*[,}]""").find(html) ?: return null
        return runCatching { JSONArray(m.groupValues[1].replace("\\/", "/")) }.getOrNull()
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val videoId = Regex("""(\d{5,})""").find(data)?.groupValues?.get(1) ?: return false
        val sources = listOf(
            "https://www.redtube.net/$videoId",
            "https://embed.redtube.com/?id=$videoId",
            data,
            "https://www.redtube.com/$videoId"
        ).distinct()

        var defs: JSONArray? = null
        var activeOrigin = mainUrl
        for (src in sources) {
            val srcHeaders = browserHeaders + ("Referer" to "${originOf(src)}/")
            val (html, respOrigin) = fetchWithRetries(src, srcHeaders, tries = 2) ?: continue
            val candidate = extractMediaDefinitions(html)
            if (candidate != null && candidate.length() > 0) {
                defs = candidate
                activeOrigin = respOrigin
                break
            }
        }
        if (defs == null || defs.length() == 0) return false

        val activeHeaders = browserHeaders + ("Referer" to "$activeOrigin/")
        var emitted = false
        for (i in 0 until defs.length()) {
            val def = defs.optJSONObject(i) ?: continue
            val rawVideoUrl = def.optString("videoUrl")
            if (rawVideoUrl.isBlank()) continue
            val format = def.optString("format").lowercase()
            val resolveUrl = if (rawVideoUrl.startsWith("http")) rawVideoUrl else "$activeOrigin$rawVideoUrl"
            val (jsonText, _) = fetchWithRetries(resolveUrl, activeHeaders, tries = 3) ?: continue
            val items = runCatching { JSONArray(jsonText) }.getOrNull() ?: continue
            for (j in 0 until items.length()) {
                val item = items.optJSONObject(j) ?: continue
                val streamUrl = item.optString("videoUrl")
                if (streamUrl.isBlank()) continue
                val qStr = item.opt("quality")?.toString().orEmpty()
                val isHls = format == "hls" || streamUrl.contains(".m3u8", ignoreCase = true)
                callback.invoke(
                    newExtractorLink(
                        source = name,
                        name = if (isHls) "RedTube HLS" else "RedTube MP4",
                        url = streamUrl,
                        type = if (isHls) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                    ) {
                        this.referer = "$activeOrigin/"
                        this.quality = if (qStr.isNotBlank()) getQualityFromName("${qStr}p") else Qualities.Unknown.value
                        this.headers = activeHeaders
                    }
                )
                emitted = true
            }
        }
        return emitted
    }
}
