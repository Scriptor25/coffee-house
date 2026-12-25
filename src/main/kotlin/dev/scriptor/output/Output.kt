package dev.scriptor.output

import dev.scriptor.encoding.AudioEncoding
import dev.scriptor.encoding.SubtitleEncoding
import dev.scriptor.encoding.VideoEncoding
import dev.scriptor.model.media.Media
import dev.scriptor.output.builder.OutputBuilder

sealed interface Output {
    val name: String
    val source: Int

    data class Video(
        override val name: String,
        override val source: Int,
        val attachedPic: Boolean,
        val encoding: VideoEncoding,
        val scaled: Boolean,
        val width: Int,
        val height: Int,
    ) : Output

    data class Audio(
        override val name: String,
        override val source: Int,
        val encoding: AudioEncoding,
        val language: String?,
        val title: String?,
        val default: Boolean,
    ) : Output

    data class Subtitle(
        override val name: String,
        override val source: Int,
        val encoding: SubtitleEncoding,
        val language: String?,
        val title: String?,
        val default: Boolean,
    ) : Output
}

fun outputs(metadata: Media, block: OutputBuilder.() -> Unit): List<Output> =
    OutputBuilder(metadata).apply(block).build()
