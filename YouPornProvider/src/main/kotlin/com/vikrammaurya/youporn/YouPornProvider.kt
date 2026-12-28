package com.vikrammaurya.youporn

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
import org.json.JSONTokener
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder

class YouPornProvider : MainAPI() {
    override var mainUrl = "https://www.you-porn.com"
    override var name = "YouPorn"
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
        "platform" to "pc"
    )

    override val mainPage = mainPageOf(
        "home" to "Home",
        "recommended" to "Recommended",
        "most_viewed" to "Most Viewed",
        "top_rated" to "Top Rated",
        "most_favorited" to "Most Favorited",
    )

    private fun originOf(url: String): String = runCatching {
        val u = URI(url)
        if (!u.scheme.isNullOrBlank() && !u.authority.isNullOrBlank()) "${u.scheme}://${u.authority}" else mainUrl
    }.getOrDefault(mainUrl)

    private suspend fun getWithMirrorFallback(url: String): NiceResponse {
        val primary = runCatching {
            app.get(
                url,
                headers = browserHeaders + ("Referer" to "${originOf(url)}/"),
                cookies = defaultCookies
            )
        }.getOrNull()
        if (primary != null && primary.isSuccessful) return primary

        val altUrl = when {
            url.contains("you-porn.com") -> url.replace("you-porn.com", "youporn.com")
            url.contains("youporn.com") -> url.replace("youporn.com", "you-porn.com")
            else -> url
        }
        if (altUrl != url) {
            val alt = runCatching {
                app.get(
                    altUrl,
                    headers = browserHeaders + ("Referer" to "${originOf(altUrl)}/"),
                    cookies = defaultCookies
                )
            }.getOrNull()
            if (alt != null && alt.isSuccessful) return alt
        }
        return app.get(url, headers = browserHeaders + ("Referer" to "${originOf(url)}/"), cookies = defaultCookies)
    }

    private suspend fun fetchList(url: String): List<SearchResponse> {
        val res = getWithMirrorFallback(url)
        val origin = originOf(res.url)
        val doc = Jsoup.parse(res.text)
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        for (el in doc.select("article.video-box")) {
            val watchAnchors = el.select("""a[href^="/watch/"]""")
            val anchor = watchAnchors.firstOrNull { it.selectFirst("img") != null }
                ?: watchAnchors.firstOrNull()
                ?: continue
            val href = anchor.attr("href")
            if (href.isBlank() || !seen.add(href)) continue
            val img = el.selectFirst("img")
            val title = (el.selectFirst("a.video-title-text span")?.text()?.trim()
                ?.ifBlank { el.attr("aria-label") }
                ?.ifBlank { img?.attr("alt") }
                ?: "").trim()
            if (title.isBlank()) continue
            val image = listOfNotNull(
                img?.attr("data-src"),
                img?.attr("data-poster"),
                img?.attr("src")
            ).firstOrNull { it.isNotBlank() && !it.startsWith("data:image") }.orEmpty()
            val link = if (href.startsWith("http")) href else "$origin$href"
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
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
            filter.startsWith("category:") -> "$mainUrl/category/${filter.removePrefix("category:")}/${pageSuffix(page, false)}"
            else -> "$mainUrl/$filter/${pageSuffix(page, false)}"
        }
        val list = fetchList(url)
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val list = fetchList("$mainUrl/search/?query=$encoded${pageSuffix(page, true)}")
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun extractPlayerVar(html: String, key: String): String {
        val marker = "\"$key\""
        val ki = html.indexOf(marker)
        if (ki < 0) return ""
        val colon = html.indexOf(':', ki + marker.length)
        if (colon < 0) return ""
        val start = html.indexOf('"', colon)
        if (start < 0) return ""
        var i = start + 1
        while (i < html.length) {
            if (html[i] == '\\') {
                i += 2
                continue
            }
            if (html[i] == '"') break
            i++
        }
        if (i >= html.length) return ""
        val raw = html.substring(start, i + 1)
        return runCatching { JSONTokener(raw).nextValue()?.toString() ?: "" }.getOrElse {
            raw.substring(1, raw.length - 1).replace("\\/", "/")
        }
    }

    private fun extractMediaDefinitions(html: String): JSONArray? {
        val m = Regex(""""mediaDefinitions"\s*:\s*(\[[\s\S]*?\])\s*[,}]""").find(html) ?: return null
        return runCatching { JSONArray(m.groupValues[1].replace("\\/", "/")) }.getOrNull()
    }

    override suspend fun load(url: String): LoadResponse? {
        val res = getWithMirrorFallback(url)
        val html = res.text
        val doc = Jsoup.parse(html)
        val title = extractPlayerVar(html, "video_title").ifBlank {
            doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
                ?: "YouPorn Video"
        }
        val image = extractPlayerVar(html, "image_url").ifBlank {
            doc.selectFirst("""meta[property="og:image"]""")?.attr("content") ?: ""
        }
        return newMovieLoadResponse(title, res.url, TvType.NSFW, res.url) {
            this.posterUrl = image.ifBlank { null }
        }
    }

    private data class ResolvedStream(
        val server: String,
        val url: String,
        val isHls: Boolean,
        val qualityInt: Int
    )

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        var defs: JSONArray? = null
        var activeOrigin = originOf(data)
        for (i in 0 until 3) {
            val res = runCatching { getWithMirrorFallback(data) }.getOrNull() ?: continue
            val html = runCatching { res.text }.getOrNull() ?: continue
            val candidate = extractMediaDefinitions(html)
            if (candidate != null && candidate.length() > 0) {
                defs = candidate
                activeOrigin = originOf(res.url)
                break
            }
        }
        if (defs == null || defs.length() == 0) return false

        val activeHeaders = browserHeaders + ("Referer" to "$activeOrigin/")
        val resolved = mutableListOf<ResolvedStream>()
        for (i in 0 until defs.length()) {
            val def = defs.optJSONObject(i) ?: continue
            val rawVideoUrl = def.optString("videoUrl")
            if (rawVideoUrl.isBlank()) continue
            val videoUrl = if (rawVideoUrl.startsWith("http")) rawVideoUrl else "$activeOrigin$rawVideoUrl"
            val format = def.optString("format").lowercase()
            val body = runCatching { app.get(videoUrl, headers = activeHeaders, cookies = defaultCookies).text }.getOrNull() ?: continue
            val items = runCatching { JSONArray(body) }.getOrNull() ?: continue
            for (j in 0 until items.length()) {
                val item = items.optJSONObject(j) ?: continue
                val streamUrl = item.optString("videoUrl")
                if (streamUrl.isBlank()) continue
                val isHls = format == "hls" || streamUrl.contains(".m3u8", ignoreCase = true)
                val qInt = item.opt("quality")?.toString()?.toIntOrNull() ?: 0
                resolved.add(
                    ResolvedStream(
                        server = if (isHls) "YouPorn HLS" else "YouPorn MP4",
                        url = streamUrl,
                        isHls = isHls,
                        qualityInt = qInt
                    )
                )
            }
        }
        if (resolved.isEmpty()) return false

        resolved.sortWith(compareBy<ResolvedStream> { it.isHls }.thenByDescending { it.qualityInt })
        for (s in resolved) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = s.server,
                    url = s.url,
                    type = if (s.isHls) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                ) {
                    this.referer = "$activeOrigin/"
                    this.quality = if (s.qualityInt > 0) getQualityFromName("${s.qualityInt}p") else Qualities.Unknown.value
                    this.headers = activeHeaders
                }
            )
        }
        return true
    }
}
