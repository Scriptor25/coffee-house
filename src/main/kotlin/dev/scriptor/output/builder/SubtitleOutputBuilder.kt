package dev.scriptor.output.builder

import dev.scriptor.encoding.SubtitleEncoding
import dev.scriptor.model.media.SubtitleTrack
import dev.scriptor.output.Output

class SubtitleOutputBuilder(
    private val metadata: SubtitleTrack,
    private val source: Int,
) {
    private var output: Output.Subtitle? = null

    fun copy(name: String = "subtitle$source") {
        output = Output.Subtitle(
            name,
            source,
            SubtitleEncoding.Copy,
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun transcode(name: String = "subtitle$source") {
        output = Output.Subtitle(
            name,
            source,
            SubtitleEncoding.Transcode,
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun build(): List<Output.Subtitle> =
        listOfNotNull(output)
}
