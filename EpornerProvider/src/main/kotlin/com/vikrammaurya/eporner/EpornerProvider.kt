package com.vikrammaurya.eporner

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
import com.lagradost.cloudstream3.utils.getQualityFromName
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject
import java.net.URLEncoder

class EpornerProvider : MainAPI() {
    override var mainUrl = "https://www.eporner.com"
    override var name = "Eporner"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    override var sequentialMainPage = true
    override var sequentialMainPageDelay = 150L

    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$mainUrl/"
    )

    override val mainPage = mainPageOf(
        "latest" to "Latest",
        "top-weekly" to "Top Weekly",
        "top-monthly" to "Top Monthly",
        "most-popular" to "Most Popular",
        "top-rated" to "Top Rated",
        "longest" to "Longest",
    )

    private suspend fun fetchVideos(query: String, order: String, page: Int): List<SearchResponse> {
        val qs = listOf(
            "query" to query,
            "per_page" to "30",
            "page" to page.coerceAtLeast(1).toString(),
            "thumbsize" to "big",
            "order" to order.ifBlank { "latest" },
            "gay" to "0",
            "lq" to "1",
            "format" to "json"
        ).joinToString("&") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8")}"
        }
        val text = app.get("$mainUrl/api/v2/video/search/?$qs", headers = browserHeaders).text
        val json = JSONObject(text)
        val videos = json.optJSONArray("videos") ?: return emptyList()
        val results = ArrayList<SearchResponse>(videos.length())
        for (i in 0 until videos.length()) {
            val v = videos.optJSONObject(i) ?: continue
            val id = v.optString("id")
            val title = v.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            val rawUrl = v.optString("url")
            val link = when {
                rawUrl.startsWith("http") -> rawUrl
                rawUrl.isNotBlank() -> "$mainUrl$rawUrl"
                else -> "$mainUrl/video-$id/"
            }
            val thumb = v.optJSONObject("default_thumb")?.optString("src")
                ?.ifBlank { null }
                ?: v.optJSONArray("thumbs")?.optJSONObject(0)?.optString("src")
                ?: ""
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
                    this.posterUrl = thumb.ifBlank { null }
                }
            )
        }
        return results
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val filter = request.data
        val list = if (filter.startsWith("query:")) {
            fetchVideos(filter.removePrefix("query:"), "latest", page)
        } else {
            fetchVideos("", filter.ifBlank { "latest" }, page)
        }
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val list = fetchVideos(q, "latest", page)
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun extractVideoId(link: String): String {
        val m = Regex("""video-([A-Za-z0-9]{8,})|/embed/([A-Za-z0-9]{8,})""").find(link) ?: return ""
        return m.groupValues[1].ifBlank { m.groupValues[2] }
    }

    override suspend fun load(url: String): LoadResponse? {
        val id = extractVideoId(url)
        if (id.isBlank()) return null
        val text = app.get(
            "$mainUrl/api/v2/video/id/?id=${URLEncoder.encode(id, "UTF-8")}&thumbsize=big&format=json&fields=categories,pornstars,quality",
            headers = browserHeaders
        ).text
        val video = JSONObject(text)
        if (video.optString("id").isBlank()) return null
        val title = video.optString("title").ifBlank { "Eporner Video" }
        val rawUrl = video.optString("url")
        val pageUrl = when {
            rawUrl.startsWith("http") -> rawUrl
            rawUrl.isNotBlank() -> "$mainUrl$rawUrl"
            else -> "$mainUrl/video-$id/"
        }
        val image = video.optJSONObject("default_thumb")?.optString("src")
            ?.ifBlank { null }
            ?: video.optJSONArray("thumbs")?.optJSONObject(0)?.optString("src")
        val tags = video.optString("keywords")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(20)
        val rate = video.optString("rate").toDoubleOrNull()
        val parsedScore = when {
            rate == null -> null
            rate <= 5.0 -> Score.from5(rate)
            rate <= 10.0 -> Score.from10(rate)
            else -> Score.from100(rate)
        }
        val lengthSec = video.optInt("length_sec", 0)
        val durationMin = if (lengthSec > 0) (lengthSec / 60).coerceAtLeast(1) else null

        return newMovieLoadResponse(title, pageUrl, TvType.NSFW, pageUrl) {
            this.posterUrl = image
            this.plot = if (tags.isNotEmpty()) "Keywords: ${tags.joinToString(", ")}" else null
            this.tags = tags.ifEmpty { null }
            this.score = parsedScore
            this.duration = durationMin
        }
    }

    private data class StreamCandidate(
        val server: String,
        val url: String,
        val qualityInt: Int,
        val isAv1: Boolean
    )

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val id = extractVideoId(data)
        val pageUrl = if (data.startsWith("http")) data else "$mainUrl/video-$id/"
        val pageRes = app.get(pageUrl, headers = browserHeaders)
        val html = pageRes.text
        val cookies = pageRes.cookies
        val regex = Regex("""/dload/[A-Za-z0-9]+/(\d+)/([A-Za-z0-9._-]+\.mp4)""")

        val seen = HashSet<String>()
        val candidates = mutableListOf<StreamCandidate>()
        for (m in regex.findAll(html)) {
            val resLabel = m.groupValues[1]
            val file = m.groupValues[2]
            val isAv1 = file.endsWith("-av1.mp4", ignoreCase = true)
            val key = "$resLabel-${if (isAv1) "av1" else "h264"}"
            if (!seen.add(key)) continue
            candidates.add(
                StreamCandidate(
                    server = if (isAv1) "Eporner AV1" else "Eporner MP4",
                    url = "$mainUrl${m.value}",
                    qualityInt = resLabel.toIntOrNull() ?: 0,
                    isAv1 = isAv1
                )
            )
        }
        if (candidates.isEmpty()) return false

        candidates.sortWith(compareBy<StreamCandidate> { it.isAv1 }.thenByDescending { it.qualityInt })
        val dloadHeaders = browserHeaders + ("Referer" to pageUrl)
        for (c in candidates) {
            val directUrl = runCatching {
                val r = app.get(c.url, headers = dloadHeaders, cookies = cookies, allowRedirects = false)
                try {
                    r.headers["location"] ?: r.headers["Location"] ?: ""
                } finally {
                    r.okhttpResponse.close()
                }
            }.getOrDefault("")
            val finalUrl = if (directUrl.startsWith("http")) directUrl else c.url
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = c.server,
                    url = finalUrl,
                    type = ExtractorLinkType.VIDEO
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = getQualityFromName("${c.qualityInt}p")
                    this.headers = browserHeaders
                }
            )
        }
        return true
    }
}
