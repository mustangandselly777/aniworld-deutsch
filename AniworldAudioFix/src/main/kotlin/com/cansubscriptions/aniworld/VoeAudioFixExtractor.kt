package com.cansubscriptions.aniworld

import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.base64Decode
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * VOE keeps audio in an HLS EXT-X-MEDIA group. Splitting the master playlist
 * into its video variants drops that relationship and produces silent video.
 * Keep the master playlist intact so ExoPlayer can select and mux the audio.
 */
class VoeAudioFixExtractor : ExtractorApi() {
    override val name = "VOE (AniWorld Audio Fix)"
    override val mainUrl = "https://voe.sx"
    override val requiresReferer = true

    private val redirectRegex = Regex("""window\.location\.href\s*=\s*'([^']+)';""")

    override suspend fun getUrl(
        url: String,
        referer: String?,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit,
    ) {
        var response = app.get(url, referer = referer)
        redirectRegex.find(response.document.data())?.groupValues?.getOrNull(1)?.let { redirected ->
            response = app.get(redirected, referer = url)
        }

        val encoded = response.document.selectFirst("script[type=application/json]")
            ?.data()?.trim()?.substringAfter("[\"")?.substringBeforeLast("\"]")
            ?: return
        val data = decrypt(encoded) ?: return

        data.source?.let { masterUrl ->
            callback(
                newExtractorLink(name, "$name HLS", masterUrl, ExtractorLinkType.M3U8) {
                    this.referer = response.url
                    this.quality = Qualities.Unknown.value
                    this.headers = mapOf("Origin" to originOf(response.url))
                }
            )
        }

        // MP4 is a fallback. It normally contains muxed audio and is useful if
        // an old player cannot load the HLS master.
        data.directAccessUrl?.let { mp4 ->
            callback(
                newExtractorLink(name, "$name MP4", mp4, ExtractorLinkType.VIDEO) {
                    this.referer = response.url
                    this.quality = Qualities.Unknown.value
                }
            )
        }
    }

    private fun originOf(url: String): String =
        Regex("""^(https?://[^/]+)""").find(url)?.groupValues?.get(1) ?: mainUrl

    private fun decrypt(input: String): VoeData? = runCatching {
        val rot13 = input.map { c ->
            when (c) {
                in 'A'..'Z' -> ((c - 'A' + 13) % 26 + 'A'.code).toChar()
                in 'a'..'z' -> ((c - 'a' + 13) % 26 + 'a'.code).toChar()
                else -> c
            }
        }.joinToString("")
        val cleaned = listOf("@$", "^^", "~@", "%?", "*~", "!!", "#&")
            .fold(rot13) { value, marker -> value.replace(marker, "_") }
            .replace("_", "")
        val shifted = base64Decode(cleaned).map { (it.code - 3).toChar() }.joinToString("")
        parseJson<VoeData>(base64Decode(shifted.reversed()))
    }.getOrNull()

    @Serializable
    private data class VoeData(
        @JsonProperty("source") @SerialName("source") val source: String? = null,
        @JsonProperty("direct_access_url") @SerialName("direct_access_url")
        val directAccessUrl: String? = null,
    )
}
