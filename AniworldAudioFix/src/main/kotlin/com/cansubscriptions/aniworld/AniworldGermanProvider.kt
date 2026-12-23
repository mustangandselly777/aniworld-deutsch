package com.mustangandselly777.aniworld

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import java.net.URI

class AniworldGermanProvider : MainAPI() {
    override var mainUrl = "https://aniworld.to"
    override var name = "AniWorld Deutsch"
    override var lang = "de"
    override val supportedTypes = setOf(TvType.Anime)

    private val seriesPath = Regex("""/anime/[a-z0-9-]+""")
    private val episodePath = Regex("""/anime/[a-z0-9-]+/staffel-(\d+)/episode-(\d+)""")

    override suspend fun search(query: String): List<SearchResponse> =
        app.get("$mainUrl/animes").document.select("a[href^=/anime/]")
            .filter { seriesPath.matches(it.attr("href")) && it.text().contains(query.trim(), true) }
            .distinctBy { it.attr("href") }
            .take(50)
            .map { newAnimeSearchResponse(it.text().trim(), mainUrl + it.attr("href"), TvType.Anime) }

    override suspend fun load(url: String): LoadResponse {
        val series = app.get(url).document
        val title = series.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: url.substringAfterLast('/')
        val episodes = series.select("a[href*=/episode-]")
            .map { it.attr("href") }
            .distinct()
            .mapNotNull { path ->
                val match = episodePath.matchEntire(path) ?: return@mapNotNull null
                newEpisode(mainUrl + path) {
                    season = match.groupValues[1].toIntOrNull()
                    episode = match.groupValues[2].toIntOrNull()
                }
            }
        return newAnimeLoadResponse(title, url, TvType.Anime) {
            posterUrl = series.selectFirst("meta[property=og:image]")?.attr("content")
            addEpisodes(DubStatus.Dubbed, episodes)
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ): Boolean {
        val hosts = app.get(data).document
            .select("button[data-track-key=de][data-play-url]")
        var found = false
        val emit: (ExtractorLink) -> Unit = {
            found = true
            callback(it)
        }
        for (host in hosts) {
            val path = host.attr("data-play-url")
            if (!path.startsWith("/r?")) continue
            val redirect = app.get(mainUrl + path, referer = data, allowRedirects = false)
            val target = redirect.headers["Location"] ?: continue
            val uri = runCatching { URI(target) }.getOrNull() ?: continue
            if (uri.scheme != "https" || uri.host.isNullOrBlank()) continue
            if (host.attr("data-provider-name").equals("VOE", true)) {
                if (uri.host == "voe.sx") {
                    VoeAudioFixExtractor().getUrl(target, data, subtitleCallback, emit)
                }
            } else {
                loadExtractor(target, data, subtitleCallback, emit)
            }
        }
        return found
    }
}
