package com.cansubscriptions.aniworld

import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin

@CloudstreamPlugin
class AniworldAudioFixPlugin : BasePlugin() {
    override fun load() {
        // Registered after CloudStream's built-in VOE extractor, so it wins the
        // reverse-order extractor lookup for voe.sx links.
        registerExtractorAPI(VoeAudioFixExtractor())
    }
}
