package com.vikrammaurya.porntrex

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

class PornTrexProvider : MainAPI() {
    override var mainUrl = "https://www.porntrex.com"
    override var name = "PornTrex 4K"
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
        "latest" to "Latest",
        "category:4k-porn" to "4K / UHD Videos",
        "home" to "Home",
        "category:milf" to "MILF",
        "category:asian" to "Asian",
        "category:teen" to "Teen",
    )

    private suspend fun fetchList(url: String): List<SearchResponse> {
        val doc = app.get(url, headers = browserHeaders).document
        val seen = HashSet<String>()
        val results = ArrayList<SearchResponse>()
        for (el in doc.select("div.video-item")) {
            val anchor = el.selectFirst("a.thumb") ?: continue
            val href = anchor.attr("href")
            if (href.isBlank() || !seen.add(href)) continue
            val coverImg = el.selectFirst("img.cover")
            val title = (el.selectFirst("p.inf a")?.attr("title")
                ?.ifBlank { coverImg?.attr("alt").orEmpty() }
                ?: "").trim()
            if (title.isBlank()) continue
            var image = coverImg?.attr("data-src")?.ifBlank { coverImg.attr("src") } ?: ""
            if (image.startsWith("//")) image = "https:$image"
            val qualityText = el.selectFirst("span.quality")?.text()?.trim().orEmpty()
            val link = if (href.startsWith("http")) href else "$mainUrl$href"
            results.add(
                newMovieSearchResponse(title, link, TvType.NSFW, fix = false) {
                    this.posterUrl = image.ifBlank { null }
                    if (qualityText.isNotBlank()) addQuality(qualityText)
                }
            )
        }
        return results
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val p = page.coerceAtLeast(1)
        val filter = request.data
        val isPaginated = filter.isBlank() || filter == "latest"
        if (!isPaginated && p > 1) {
            return newHomePageResponse(request, emptyList(), hasNext = false)
        }
        val url = when {
            filter.isBlank() || filter == "latest" -> if (p > 1) "$mainUrl/latest-updates/$p/" else "$mainUrl/latest-updates/"
            filter == "home" -> "$mainUrl/"
            filter.startsWith("category:") -> "$mainUrl/categories/${filter.removePrefix("category:")}/"
            else -> "$mainUrl/$filter"
        }
        val list = fetchList(url)
        return newHomePageResponse(request, list, hasNext = isPaginated && list.isNotEmpty())
    }

    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim().replace(Regex("""\s+"""), "-")
        if (q.isEmpty()) return newSearchResponseList(emptyList(), false)
        val p = page.coerceAtLeast(1)
        val url = if (p > 1) "$mainUrl/search/$q/$p/" else "$mainUrl/search/$q/"
        val list = fetchList(url)
        return newSearchResponseList(list, hasNext = list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        return search(query, 1)?.items ?: emptyList()
    }

    private fun flashvar(html: String, key: String): String {
        val m = Regex("""${Regex.escape(key)}\s*:\s*'([^']*)'""").find(html)
        return m?.groupValues?.get(1).orEmpty()
    }

    override suspend fun load(url: String): LoadResponse? {
        val res = app.get(url, headers = browserHeaders)
        val html = res.text
        val doc = res.document
        val title = flashvar(html, "video_title").ifBlank {
            doc.selectFirst("""meta[property="og:title"]""")?.attr("content")?.ifBlank { null }
                ?: "PornTrex Video"
        }
        val image = doc.selectFirst("""meta[property="og:image"]""")?.attr("content") ?: ""
        val categories = flashvar(html, "video_categories")
        val tags = categories.split(",").map { it.trim() }.filter { it.isNotBlank() }

        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = image.ifBlank { null }
            this.plot = if (categories.isNotBlank()) "Categories: $categories" else null
            this.tags = tags.ifEmpty { null }
        }
    }

    private data class LadderItem(
        val url: String,
        val qualityInt: Int
    )

    private data class ResolvedLink(
        val url: String,
        val qualityInt: Int,
        val headers: Map<String, String>
    )

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val pageHeaders = browserHeaders + ("Referer" to data)
        val pageRes = app.get(data, headers = pageHeaders)
        val html = pageRes.text
        val cookies = pageRes.cookies
        val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val sessionHeaders = if (cookieHeader.isNotBlank()) {
            pageHeaders + ("Cookie" to cookieHeader)
        } else {
            pageHeaders
        }

        val keys = listOf("video_url", "video_alt_url", "video_alt_url2", "video_alt_url3")
        val ladder = mutableListOf<LadderItem>()
        for (key in keys) {
            val fileUrl = flashvar(html, key)
            if (fileUrl.isBlank()) continue
            val label = flashvar(html, "${key}_text")
            val qMatch = Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE).find(label)
            val qInt = when {
                qMatch != null -> qMatch.groupValues[1].toIntOrNull() ?: 0
                label.contains("4k", ignoreCase = true) || key == "video_alt_url3" -> 2160
                else -> 0
            }
            ladder.add(LadderItem(fileUrl, qInt))
        }
        if (ladder.isEmpty()) return false

        val resolved = mutableListOf<ResolvedLink>()
        for (item in ladder) {
            val finalUrl = runCatching {
                val r = app.get(
                    item.url,
                    headers = sessionHeaders,
                    cookies = cookies,
                    allowRedirects = false
                )
                try {
                    r.headers["location"] ?: r.headers["Location"] ?: ""
                } finally {
                    r.okhttpResponse.close()
                }
            }.getOrDefault("")

            if (finalUrl.isNotBlank() && finalUrl != item.url) {
                resolved.add(ResolvedLink(finalUrl, item.qualityInt, pageHeaders))
            } else {
                resolved.add(ResolvedLink(item.url, item.qualityInt, sessionHeaders))
            }
        }

        resolved.sortByDescending { it.qualityInt }
        for (r in resolved) {
            callback.invoke(
                newExtractorLink(
                    source = name,
                    name = "PornTrex MP4",
                    url = r.url,
                    type = ExtractorLinkType.VIDEO
                ) {
                    this.referer = data
                    this.quality = if (r.qualityInt > 0) getQualityFromName("${r.qualityInt}p") else Qualities.Unknown.value
                    this.headers = r.headers
                }
            )
        }
        return true
    }
}
