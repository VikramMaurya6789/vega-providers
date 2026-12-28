package com.vikrammaurya.naughtyamerica

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.jsoup.Jsoup

class NaughtyAmericaProvider : MainAPI() {
    override var mainUrl = "https://www.naughtyamerica.com"
    override var name = "Naughty America Trailers"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    private val browserHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$mainUrl/"
    )

    override val mainPage = mainPageOf(
        "porn" to "Tour",
        "new-porn-videos" to "New Videos",
        "hd" to "HD",
        "gold" to "Gold",
    )

    private suspend fun fetchHtml(url: String, tries: Int = 3): String {
        var lastError: Throwable? = null
        repeat(tries) {
            try {
                val text = app.get(url, headers = browserHeaders).text
                if (text.isNotBlank()) return text
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("NaughtyAmerica: failed to fetch $url")
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        if (page > 1) return newHomePageResponse(request, emptyList(), hasNext = false)
        val path = request.data.ifBlank { "porn" }.let { if (it == "home") "porn" else it }
        val html = fetchHtml("$mainUrl/$path")
        val doc = Jsoup.parse(html)
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        val sceneRegex = Regex("""/scene/[a-z0-9-]+-\d+/?$""")

        for (el in doc.select("""a[href*="/scene/"]""")) {
            val href = el.attr("href")
            if (!sceneRegex.containsMatchIn(href) || !seen.add(href)) continue
            val container = el.closest("div, li, article") ?: el.parent()
            val img = container?.selectFirst("img")
            val title = (el.attr("title")
                .ifBlank { img?.attr("alt").orEmpty() }
                .ifBlank { el.text() })
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (title.isBlank()) continue
            val image = img?.attr("src")?.ifBlank {
                img.attr("data-src").ifBlank { img.attr("data-lazy-src") }
            } ?: ""
            val link = if (href.startsWith("http")) href else "$mainUrl$href"
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
                    this.posterUrl = image.ifBlank { null }
                }
            )
        }
        return newHomePageResponse(request, results, hasNext = false)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        // No public search listing verified.
        return emptyList()
    }

    override suspend fun load(url: String): LoadResponse? {
        val html = fetchHtml(url)
        val doc = Jsoup.parse(html)
        val title = doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
            ?: "Naughty America Scene"
        val image = doc.selectFirst("""meta[property="og:image"]""")?.attr("content") ?: ""
        val synopsis = doc.selectFirst("""meta[property="og:description"]""")?.attr("content") ?: ""
        val fullPlot = "$synopsis [Trailer only — full scene needs Naughty America membership]".trim()
        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = image.ifBlank { null }
            this.plot = fullPlot
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val html = fetchHtml(data)
        val unescaped = html.replace("\\/", "/")
        var emitted = false

        val hls = Regex("""https://abr2\.naughtycdn\.com/[^"'\s]*?master\.m3u8""").find(unescaped)?.value
        if (!hls.isNullOrBlank()) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "NA Trailer HLS",
                    url = hls,
                    type = ExtractorLinkType.M3U8
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = Qualities.P1080.value
                    this.headers = browserHeaders
                }
            )
            emitted = true
        }

        val vr = Regex("""https://videos\.naughtycdn\.com/[^"'\s]*?teaser[^"'\s]*?\.mp4""").find(unescaped)?.value
        if (!vr.isNullOrBlank()) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "NA VR Teaser",
                    url = vr,
                    type = ExtractorLinkType.VIDEO
                ) {
                    this.referer = "$mainUrl/"
                    this.quality = Qualities.Unknown.value
                    this.headers = browserHeaders
                }
            )
            emitted = true
        }
        return emitted
    }
}
