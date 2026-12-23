package com.mustangandselly777.aniworld

/** Uses CloudStream's maintained VOE implementation, including its HLS audio handling. */
class VoeAudioFixExtractor : com.lagradost.cloudstream3.extractors.Voe() {
    override val name: String = "VOE (Deutsch)"
}
