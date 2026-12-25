package dev.scriptor.output.builder

import dev.scriptor.model.media.AudioTrack
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.SubtitleTrack
import dev.scriptor.model.media.VideoTrack
import dev.scriptor.output.Output

class OutputBuilder(
    private val metadata: Media,
) {
    private val outputs = mutableListOf<Output>()

    fun video(index: Int, block: VideoOutputBuilder.() -> Unit) {
        video(metadata.video.single { it.index == index }, block)
    }

    fun video(metadata: VideoTrack, block: VideoOutputBuilder.() -> Unit) {
        VideoOutputBuilder(
            metadata,
            metadata.index,
            metadata.attachedPic,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun audio(index: Int, block: AudioOutputBuilder.() -> Unit) {
        audio(metadata.audio.single { it.index == index }, block)
    }

    fun audio(metadata: AudioTrack, block: AudioOutputBuilder.() -> Unit) {
        AudioOutputBuilder(
            metadata,
            metadata.index,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun subtitle(index: Int, block: SubtitleOutputBuilder.() -> Unit) {
        subtitle(metadata.subtitles.single { it.index == index }, block)
    }

    fun subtitle(metadata: SubtitleTrack, block: SubtitleOutputBuilder.() -> Unit) {
        SubtitleOutputBuilder(
            metadata,
            metadata.index,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun build(): List<Output> = outputs
}
