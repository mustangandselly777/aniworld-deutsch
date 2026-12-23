package com.mustangandselly777.aniworld

import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin

@CloudstreamPlugin
class AniworldAudioFixPlugin : BasePlugin() {
    override fun load() {
        registerMainAPI(AniworldGermanProvider())
    }
}
