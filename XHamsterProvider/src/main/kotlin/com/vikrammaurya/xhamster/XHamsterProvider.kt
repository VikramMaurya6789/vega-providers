package com.vikrammaurya.xhamster

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchQuality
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

class XHamsterProvider : MainAPI() {
    override var mainUrl = "https://xhamster.com"
    override var name = "xHamster"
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
        "home" to "Home",
        "search:4k" to "4K / UHD Videos",
        "search:new" to "Newest",
        "search:trending" to "Trending",
        "search:best/weekly" to "Best Weekly",
        "search:best/monthly" to "Best Monthly",
    )

    private fun parseInitials(html: String): JSONObject? {
        val m = Regex("""<script id=["']initials-script["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            .find(html) ?: return null
        val raw = m.groupValues[1].trim()
            .replace(Regex("""^window\.initials\s*=\s*"""), "")
            .replace(Regex(""";\s*$"""), "")
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun collectThumbs(node: Any?, out: MutableList<JSONObject>) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectThumbs(node.opt(i), out)
                }
            }
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = node.opt(key)
                    if (key == "videoThumbProps" && value is JSONArray) {
                        for (i in 0 until value.length()) {
                            value.optJSONObject(i)?.let { out.add(it) }
                        }
                    } else {
                        collectThumbs(value, out)
                    }
                }
            }
        }
    }

    private suspend fun fetchList(url: String): List<SearchResponse> {
        var html = app.get(url, headers = browserHeaders).text
        if (html.length < 50_000) {
            html = app.get(url, headers = browserHeaders).text
        }
        val data = parseInitials(html) ?: return emptyList()
        val items = mutableListOf<JSONObject>()
        collectThumbs(data, items)

        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        for (item in items) {
            val rawPageUrl = item.optString("pageURL")
            if (rawPageUrl.isBlank()) continue
            val link = if (rawPageUrl.startsWith("http")) rawPageUrl else "$mainUrl$rawPageUrl"
            val title = item.optString("title")
            if (title.isBlank() || !seen.add(link)) continue
            val thumb = item.optString("thumbURL").ifBlank { item.optString("imageURL") }
            val isUhd = item.optBoolean("isUHD", false)
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
                    this.posterUrl = thumb.ifBlank { null }
                    if (isUhd) this.quality = SearchQuality.UHD
                }
            )
        }
        return results
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val pageSuffix = if (page > 1) "?page=$page" else ""
        val filter = request.data
        val url = when {
            filter.isBlank() || filter == "home" -> if (page > 1) "$mainUrl/?page=$page" else "$mainUrl/"
            filter.startsWith("category:") -> "$mainUrl/categories/${filter.removePrefix("category:")}$pageSuffix"
            filter.startsWith("search:") -> "$mainUrl/search/${filter.removePrefix("search:")}$pageSuffix"
            else -> "$mainUrl/$filter$pageSuffix"
        }
        val list = fetchList(url)
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val encoded = q.replace(Regex("""\s+"""), "+")
        val pageSuffix = if (page > 1) "?page=$page" else ""
        val list = fetchList("$mainUrl/search/$encoded$pageSuffix")
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    override suspend fun load(url: String): LoadResponse? {
        val html = app.get(url, headers = browserHeaders).text
        val data = parseInitials(html) ?: return null
        val model = data.optJSONObject("videoModel") ?: JSONObject()
        val title = model.optString("title").ifBlank { "xHamster Video" }
        val image = model.optString("thumbURL").ifBlank { model.optString("previewThumbURL") }
        val tags = mutableListOf<String>()
        val cats = model.optJSONArray("categories")
        if (cats != null) {
            for (i in 0 until cats.length()) {
                val c = cats.opt(i)
                val name = when (c) {
                    is String -> c
                    is JSONObject -> c.optString("name").ifBlank { c.optString("title") }
                    else -> ""
                }
                if (name.isNotBlank()) tags.add(name)
            }
        }
        val durationSec = model.optInt("duration", 0)
        val durationMin = if (durationSec > 0) (durationSec / 60).coerceAtLeast(1) else null

        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = image.ifBlank { null }
            this.plot = if (tags.isNotEmpty()) "Categories: ${tags.joinToString(", ")}" else null
            this.tags = tags.ifEmpty { null }
            this.duration = durationMin
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val html = app.get(data, headers = browserHeaders).text
        val m = Regex("""https:(?:\\/|/)[^\s"'<>]+?\.m3u8[^\s"'<>]*""", RegexOption.IGNORE_CASE)
            .find(html) ?: return false
        val masterAv1 = m.value.replace("\\/", "/")
        val masterH264 = masterAv1.replace(".av1.", ".h264.", ignoreCase = true)

        val multiMatch = Regex("""multi=([^/]+)/""").find(masterH264)
        if (multiMatch != null && masterH264.contains("_TPL_")) {
            val qualities = multiMatch.groupValues[1]
                .split(",")
                .mapNotNull { variant ->
                    Regex(""":(\d+p):?$""").find(variant)?.groupValues?.get(1)
                }
                .filter { it != "144p" && it != "240p" }
                .distinct()
                .sortedByDescending { it.removeSuffix("p").toIntOrNull() ?: 0 }

            for (q in qualities) {
                callback.invoke(
                    newExtractorLink(
                        source = name,
                        name = "xHamster H264 $q",
                        url = masterH264.replace("_TPL_", q),
                        type = ExtractorLinkType.M3U8
                    ) {
                        this.referer = "$mainUrl/"
                        this.quality = getQualityFromName(q)
                        this.headers = browserHeaders
                    }
                )
            }
        }

        callback.invoke(
            newExtractorLink(
                source = name,
                name = "xHamster H264 (Auto)",
                url = masterH264,
                type = ExtractorLinkType.M3U8
            ) {
                this.referer = "$mainUrl/"
                this.quality = Qualities.Unknown.value
                this.headers = browserHeaders
            }
        )

        if (masterAv1 != masterH264) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "xHamster AV1 (Auto)",
                    url = masterAv1,
                    type = ExtractorLinkType.M3U8
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = Qualities.Unknown.value
                    this.headers = browserHeaders
                }
            )
        }
        return true
    }
}
