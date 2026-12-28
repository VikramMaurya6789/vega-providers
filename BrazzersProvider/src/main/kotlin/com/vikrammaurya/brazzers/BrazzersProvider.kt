package com.vikrammaurya.brazzers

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
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class BrazzersProvider : MainAPI() {
    override var mainUrl = "https://www.brazzers.com"
    override var name = "Brazzers Previews"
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
        "videos" to "Latest Scenes",
    )

    private fun cleanLink(link: String): String = link.substringBefore("#")

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val p = page.coerceAtLeast(1)
        val url = if (p > 1) "$mainUrl/videos?page=$p" else "$mainUrl/videos"
        val doc = app.get(url, headers = browserHeaders).document
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()

        for (el in doc.select("div.card")) {
            val anchor = el.selectFirst("a.js-card-link") ?: continue
            val href = anchor.attr("href")
            if (href.isBlank() || !seen.add(href)) continue
            val title = (anchor.attr("title").ifBlank { el.selectFirst("img")?.attr("alt") ?: "" }).trim()
            if (title.isBlank()) continue
            val source = el.selectFirst("picture source")?.attr("srcset").orEmpty()
            val image = source.split(",").firstOrNull()?.trim()?.split(" ")?.firstOrNull().orEmpty()
                .ifBlank { el.selectFirst("img")?.attr("src").orEmpty() }
            val mediabook = el.selectFirst("[data-mediabook-src]")?.attr("data-mediabook-src").orEmpty()
            val mbBase = mediabook.replace(Regex("""mediabook_\d+p\.mp4.*$"""), "")
            val fullLink = buildString {
                if (href.startsWith("http")) append(href) else append("$mainUrl$href")
                if (mbBase.isNotBlank()) append("#mb=$mbBase")
            }
            results.add(
                newMovieSearchResponse(title, fullLink, TvType.NSFW, fix = false) {
                    this.posterUrl = image.ifBlank { null }
                }
            )
        }
        return newHomePageResponse(request, results, hasNext = results.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        // Brazzers exposes no public search listing.
        return emptyList()
    }

    override suspend fun load(url: String): LoadResponse? {
        val pageUrl = cleanLink(url)
        val doc = app.get(pageUrl, headers = browserHeaders).document
        var title = doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
            ?: "Brazzers Scene"
        var image = doc.selectFirst("""meta[property="og:image"]""")?.attr("content") ?: ""
        var synopsis = doc.selectFirst("""meta[property="og:description"]""")?.attr("content") ?: ""

        for (el in doc.select("""script[type="application/ld+json"]""")) {
            val raw = el.html().trim()
            if (raw.isBlank()) continue
            runCatching {
                val parsed = JSONTokener(raw).nextValue()
                val items = when (parsed) {
                    is JSONArray -> (0 until parsed.length()).mapNotNull { parsed.optJSONObject(it) }
                    is JSONObject -> listOf(parsed)
                    else -> emptyList()
                }
                for (item in items) {
                    if (item.optString("@type") == "VideoObject") {
                        item.optString("name").takeIf { it.isNotBlank() }?.let { title = it }
                        val thumbVal = item.opt("thumbnailUrl")
                        when (thumbVal) {
                            is String -> if (thumbVal.isNotBlank()) image = thumbVal
                            is JSONArray -> thumbVal.optString(0).takeIf { it.isNotBlank() }?.let { image = it }
                        }
                        item.optString("description").takeIf { it.isNotBlank() }?.let { synopsis = it }
                    }
                }
            }
        }

        val fullPlot = "$synopsis [Preview only — full scene needs Brazzers membership]".trim()
        return newMovieLoadResponse(title, pageUrl, TvType.NSFW, url) {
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
        var mbBase = Regex("""#mb=(.+)$""").find(data)?.groupValues?.get(1).orEmpty()
        if (mbBase.isBlank()) {
            val html = app.get(cleanLink(data), headers = browserHeaders).text
            mbBase = Regex("""https://prog-public-ht\.project1content\.com/[^"'\s]*?mediabook/""")
                .find(html)?.value.orEmpty()
        }
        if (mbBase.isBlank()) return false

        callback.invoke(
            newExtractorLink(
                source = name,
                name = "Brazzers Preview 720p",
                url = "${mbBase}mediabook_720p.mp4",
                type = ExtractorLinkType.VIDEO
            ) {
                this.referer = "$mainUrl/"
                this.quality = Qualities.P720.value
                this.headers = browserHeaders
            }
        )
        callback.invoke(
            newExtractorLink(
                source = name,
                name = "Brazzers Preview 320p",
                url = "${mbBase}mediabook_320p.mp4",
                type = ExtractorLinkType.VIDEO
            ) {
                this.referer = "$mainUrl/"
                this.quality = Qualities.P360.value
                this.headers = browserHeaders
            }
        )
        return true
    }
}
