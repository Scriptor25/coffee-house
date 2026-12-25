package dev.scriptor.output.builder

import dev.scriptor.encoding.AudioEncoding
import dev.scriptor.model.media.AudioTrack
import dev.scriptor.output.Output
import dev.scriptor.transcode.Profile

class AudioOutputBuilder(
    private val metadata: AudioTrack,
    private val source: Int,
) {
    private var output: Output.Audio? = null

    fun copy(name: String = "audio$source") {
        output = Output.Audio(
            name,
            source,
            AudioEncoding.Copy,
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun transcode(
        name: String = "audio$source",
        profile: Profile = Profile.ARCHIVAL,
    ) {
        output = Output.Audio(
            name,
            source,
            AudioEncoding.Transcode(
                profile,
                metadata.channels ?: error("track channels is null"),
            ),
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun build(): List<Output.Audio> =
        listOfNotNull(output)
}
