package com.vikrammaurya.pornhub

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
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
import com.lagradost.nicehttp.NiceResponse
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder

class PornHubProvider : MainAPI() {
    override var mainUrl = "https://www.pornhub.org"
    override var name = "PornHub"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    override var sequentialMainPage = true
    override var sequentialMainPageDelay = 250L

    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$mainUrl/"
    )

    private val defaultCookies = mapOf(
        "accessAgeDisclaimerPH" to "1",
        "platform" to "pc"
    )

    override val mainPage = mainPageOf(
        "home" to "Home",
        "video" to "Latest Videos",
        "search:Amateur" to "Amateur",
        "search:Indian" to "Indian",
        "search:MILF" to "MILF",
        "search:Asian" to "Asian",
    )

    private fun originOf(url: String): String = runCatching {
        val u = URI(url)
        if (!u.scheme.isNullOrBlank() && !u.authority.isNullOrBlank()) "${u.scheme}://${u.authority}" else mainUrl
    }.getOrDefault(mainUrl)

    private suspend fun getWithMirrorFallback(url: String): NiceResponse {
        val altUrl = when {
            url.contains("pornhub.org") -> url.replace("pornhub.org", "pornhub.com")
            url.contains("pornhub.com") -> url.replace("pornhub.com", "pornhub.org")
            else -> url
        }
        val candidates = if (altUrl != url) listOf(url, url, url, altUrl) else listOf(url, url, url)
        var lastError: Throwable? = null
        for (target in candidates) {
            try {
                val res = app.get(
                    target,
                    headers = browserHeaders + ("Referer" to "${originOf(target)}/"),
                    cookies = defaultCookies
                )
                if (res.isSuccessful && res.text.isNotBlank()) return res
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("PornHub: failed to load $url")
    }

    private suspend fun fetchList(url: String): List<SearchResponse> {
        val res = getWithMirrorFallback(url)
        val origin = originOf(res.url)
        val doc = Jsoup.parse(res.text)
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        for (el in doc.select("li[data-video-vkey]")) {
            val vkey = el.attr("data-video-vkey")
            if (vkey.isBlank() || !seen.add(vkey)) continue
            val anchor = el.selectFirst("a")
            val img = el.selectFirst("img.js-videoThumb, img.videoThumb, img")
            val title = (img?.attr("alt")?.ifBlank { anchor?.attr("title") } ?: "").trim()
            if (title.isBlank()) continue
            val image = listOfNotNull(
                img?.attr("data-image"),
                img?.attr("data-mediumthumb"),
                img?.attr("data-src"),
                anchor?.attr("data-poster"),
                img?.attr("src")
            ).firstOrNull { it.isNotBlank() && !it.startsWith("data:image") }.orEmpty()
            results.add(
                newMovieSearchResponse(
                    title,
                    "$origin/view_video.php?viewkey=$vkey",
                    TvType.NSFW,
                    fix = false
                ) {
                    this.posterUrl = image.ifBlank { null }
                }
            )
        }
        return results
    }

    private fun pageSuffix(page: Int, hasQuery: Boolean): String =
        if (page > 1) "${if (hasQuery) "&" else "?"}page=$page" else ""

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val filter = request.data
        val url = when {
            filter.isBlank() || filter == "home" -> "$mainUrl/${pageSuffix(page, false)}"
            filter.startsWith("search:") -> {
                val q = URLEncoder.encode(filter.removePrefix("search:"), "UTF-8")
                "$mainUrl/video/search?search=$q${pageSuffix(page, true)}"
            }
            else -> "$mainUrl/$filter${pageSuffix(page, filter.contains("?"))}"
        }
        val list = fetchList(url)
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val list = fetchList("$mainUrl/video/search?search=$encoded${pageSuffix(page, true)}")
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun extractFlashvars(html: String): JSONObject? {
        val m = Regex("""var\s+flashvars(?:_\d+)?\s*=\s*\{""").find(html) ?: return null
        val start = m.range.last
        var depth = 0
        var inString = false
        var escape = false
        for (i in start until html.length) {
            val ch = html[i]
            if (escape) {
                escape = false
                continue
            }
            if (inString) {
                if (ch == '\\') escape = true else if (ch == '"') inString = false
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        val jsonStr = html.substring(start, i + 1)
                        return runCatching { JSONObject(jsonStr) }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    override suspend fun load(url: String): LoadResponse? {
        val res = getWithMirrorFallback(url)
        val html = res.text
        val doc = Jsoup.parse(html)
        val flashvars = extractFlashvars(html)
        val title = flashvars?.optString("video_title")?.ifBlank { null }
            ?: doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
            ?: "PornHub Video"
        val image = doc.selectFirst("""meta[property="og:image"]""")?.attr("content")?.ifBlank { null }
            ?: flashvars?.optString("image_url")?.ifBlank { null }

        val tags = mutableListOf<String>()
        for (el in doc.select("a.item, .categoriesWrapper a, .tagsWrapper a")) {
            val t = el.text().trim()
            if (t.isNotBlank() && !tags.contains(t)) {
                tags.add(t)
                if (tags.size >= 20) break
            }
        }
        val durationSec = flashvars?.optInt("video_duration", 0) ?: 0
        val durationMin = if (durationSec > 0) (durationSec / 60).coerceAtLeast(1) else null

        return newMovieLoadResponse(title, res.url, TvType.NSFW, res.url) {
            this.posterUrl = image
            this.plot = if (tags.isNotEmpty()) "Tags: ${tags.joinToString(", ")}" else null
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
        val vkey = Regex("""viewkey=([A-Za-z0-9]+)""").find(data)?.groupValues?.get(1)
        val pageCandidates = listOfNotNull(
            data,
            vkey?.let { "$mainUrl/embed/$it" }
        ).distinct()

        var flashvars: JSONObject? = null
        var activeOrigin = originOf(data)
        for (candidateUrl in pageCandidates) {
            val res = runCatching { getWithMirrorFallback(candidateUrl) }.getOrNull() ?: continue
            val fv = extractFlashvars(res.text)
            if (fv != null && (fv.optJSONArray("mediaDefinitions")?.length() ?: 0) > 0) {
                flashvars = fv
                activeOrigin = originOf(res.url)
                break
            }
        }
        val defs = flashvars?.optJSONArray("mediaDefinitions") ?: return false

        val activeHeaders = browserHeaders + ("Referer" to "$activeOrigin/")
        val entries = mutableListOf<Pair<Int, String>>()
        for (i in 0 until defs.length()) {
            val def = defs.optJSONObject(i) ?: continue
            if (def.optString("format").lowercase() != "hls") continue
            val videoUrl = def.optString("videoUrl")
            if (videoUrl.isBlank()) continue
            val qVal = def.opt("quality")
            val qInt = when (qVal) {
                is Number -> qVal.toInt()
                is String -> qVal.replace("p", "", ignoreCase = true).toIntOrNull() ?: 0
                is JSONArray -> qVal.optInt(0, 0)
                else -> 0
            }
            entries.add(qInt to videoUrl)
        }
        if (entries.isEmpty()) return false

        entries.sortByDescending { it.first }
        for ((qInt, videoUrl) in entries) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "PornHub HLS",
                    url = videoUrl,
                    type = ExtractorLinkType.M3U8
                ) {
                    this.referer = "$activeOrigin/"
                    this.quality = if (qInt > 0) getQualityFromName("${qInt}p") else Qualities.Unknown.value
                    this.headers = activeHeaders
                }
            )
        }
        return true
    }
}
