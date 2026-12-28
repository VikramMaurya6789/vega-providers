package com.vikrammaurya.xvideos

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SearchResponseList
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.addQuality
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
import java.net.URLEncoder

class XVideosProvider : MainAPI() {
    override var mainUrl = "https://www.xvideos.com"
    override var name = "XVideos"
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
        "new" to "Newest",
        "best" to "Best of Month",
        "c:Amateur-65" to "Amateur",
        "c:Anal-12" to "Anal",
        "c:Ass-14" to "Ass",
    )

    private suspend fun fetchList(url: String): List<SearchResponse> {
        val doc = app.get(url, headers = browserHeaders).document
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        for (el in doc.select("div.thumb-block")) {
            val titleAnchor = el.selectFirst("p.title a") ?: continue
            val href = titleAnchor.attr("href")
            val title = (titleAnchor.attr("title").ifBlank { titleAnchor.text() })
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (href.isBlank() || title.isBlank() || !seen.add(href)) continue
            val img = el.selectFirst("img")
            val image = listOfNotNull(
                img?.attr("data-src"),
                img?.attr("src")
            ).firstOrNull { it.isNotBlank() && !it.startsWith("data:image") }.orEmpty()
            val hdMark = el.selectFirst("span.video-hd-mark")?.text()?.trim().orEmpty()
            val link = if (href.startsWith("http")) href else "$mainUrl$href"
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
                    this.posterUrl = image.ifBlank { null }
                    if (hdMark.isNotBlank()) addQuality(hdMark)
                }
            )
        }
        return results
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val p = page.coerceAtLeast(1)
        val filter = request.data
        val url = when {
            filter.isBlank() || filter == "home" -> if (p > 1) "$mainUrl/new/$p" else "$mainUrl/"
            filter == "new" -> "$mainUrl/new/$p"
            filter == "best" -> "$mainUrl/best/"
            filter.startsWith("c:") -> {
                val cat = filter.removePrefix("c:")
                if (p > 1) "$mainUrl/c/$cat/$p" else "$mainUrl/c/$cat"
            }
            filter.startsWith("tag:") -> {
                val tag = filter.removePrefix("tag:")
                if (p > 1) "$mainUrl/tags/$tag/$p" else "$mainUrl/tags/$tag"
            }
            else -> "$mainUrl/$filter"
        }
        val list = fetchList(url)
        return newHomePageResponse(request, list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val list = fetchList("$mainUrl/?k=$encoded&p=${page.coerceAtLeast(1)}")
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun extractSetter(html: String, fnName: String): String {
        val marker = "$fnName('"
        val idx = html.indexOf(marker)
        if (idx < 0) return ""
        val start = idx + marker.length
        val end = html.indexOf('\'', start)
        return if (end > start) html.substring(start, end) else ""
    }

    override suspend fun load(url: String): LoadResponse? {
        val res = app.get(url, headers = browserHeaders)
        val html = res.text
        val doc = res.document
        val title = extractSetter(html, "setVideoTitle").ifBlank {
            doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
                ?: "XVideos Video"
        }
        val image = extractSetter(html, "setThumbUrl").ifBlank {
            doc.selectFirst("""meta[property="og:image"]""")?.attr("content") ?: ""
        }
        val tags = mutableListOf<String>()
        for (el in doc.select("""a[href^="/tags/"]""")) {
            val t = el.text().trim()
            if (t.isNotBlank() && !tags.contains(t)) {
                tags.add(t)
                if (tags.size >= 20) break
            }
        }
        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = image.ifBlank { null }
            this.plot = if (tags.isNotEmpty()) "Tags: ${tags.joinToString(", ")}" else null
            this.tags = tags.ifEmpty { null }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        var html = ""
        for (i in 0 until 3) {
            val candidate = runCatching { app.get(data, headers = browserHeaders).text }.getOrNull()
            if (!candidate.isNullOrBlank()) {
                html = candidate
                break
            }
        }
        if (html.isBlank()) return false

        var emitted = false
        val hls = extractSetter(html, "setVideoHLS")
        if (hls.isNotBlank()) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "XVideos HLS",
                    url = hls,
                    type = ExtractorLinkType.M3U8
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = Qualities.Unknown.value
                    this.headers = browserHeaders
                }
            )
            emitted = true
        }

        suspend fun emitMp4(mp4Url: String, label: String, defaultQuality: Int) {
            if (mp4Url.isBlank()) return
            val qMatch = Regex("""_(\d{3,4})p""", RegexOption.IGNORE_CASE).find(mp4Url)
            val quality = if (qMatch != null) {
                getQualityFromName("${qMatch.groupValues[1]}p")
            } else {
                defaultQuality
            }
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "XVideos MP4 $label",
                    url = mp4Url,
                    type = ExtractorLinkType.VIDEO
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = quality
                    this.headers = browserHeaders
                }
            )
            emitted = true
        }

        emitMp4(extractSetter(html, "setVideoUrlHigh"), "High", Qualities.P720.value)
        emitMp4(extractSetter(html, "setVideoUrlLow"), "Low", Qualities.P360.value)
        return emitted
    }
}
