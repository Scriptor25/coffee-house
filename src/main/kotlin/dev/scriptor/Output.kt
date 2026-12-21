package dev.scriptor

import dev.scriptor.model.media.AudioTrack
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.SubtitleTrack
import dev.scriptor.model.media.VideoTrack

sealed interface Output {
    val name: String
    val source: Int
}

data class VideoOutput(
    override val name: String,
    override val source: Int,
    val encoding: VideoEncoding,
    val scaled: Boolean,
    val width: Int,
    val height: Int,
) : Output

data class AudioOutput(
    override val name: String,
    override val source: Int,
    val encoding: AudioEncoding,
    val language: String?,
    val title: String?,
    val default: Boolean,
) : Output

data class SubtitleOutput(
    override val name: String,
    override val source: Int,
    val encoding: SubtitleEncoding,
    val language: String?,
    val title: String?,
    val default: Boolean,
) : Output

class OutputQuery(
    private val metadata: Media,
) {
    private val outputs = mutableListOf<Output>()

    fun video(source: Int, block: VideoQuery.() -> Unit) {
        VideoQuery(
            metadata.video.single { it.index == source },
            source,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun video(metadata: VideoTrack, block: VideoQuery.() -> Unit) {
        VideoQuery(
            metadata,
            metadata.index,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun audio(source: Int, block: AudioQuery.() -> Unit) {
        AudioQuery(
            metadata.audio.single { it.index == source },
            source,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun audio(metadata: AudioTrack, block: AudioQuery.() -> Unit) {
        AudioQuery(
            metadata,
            metadata.index,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun subtitle(source: Int, block: SubtitleQuery.() -> Unit) {
        SubtitleQuery(
            metadata.subtitles.single { it.index == source },
            source,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun subtitle(metadata: SubtitleTrack, block: SubtitleQuery.() -> Unit) {
        SubtitleQuery(
            metadata,
            metadata.index,
        )
            .apply(block)
            .build()
            .also(outputs::addAll)
    }

    fun build(): List<Output> = outputs
}

fun outputs(metadata: Media, block: OutputQuery.() -> Unit): List<Output> = OutputQuery(metadata).apply(block).build()

class VideoQuery(
    private val metadata: VideoTrack,
    private val source: Int,
) {
    private val outputs = mutableListOf<VideoOutput>()

    fun copy(name: String = "original") {
        outputs += VideoOutput(
            name,
            source,
            VideoEncoding.Copy,
            false,
            metadata.width,
            metadata.height,
        )
    }

    fun transcode(
        name: String = "original",
        profile: Profile = Profile.ARCHIVAL,
        bitrate: Long = metadata.bitRate ?: OriginalVariant.BITRATE,
    ) {
        outputs += VideoOutput(
            name,
            source,
            VideoEncoding.Transcode(profile, bitrate),
            false,
            metadata.width,
            metadata.height,
        )
    }

    fun copy(
        name: String,
        width: Int,
        height: Int,
    ) {
        outputs += VideoOutput(
            name,
            source,
            VideoEncoding.Copy,
            true,
            width,
            height,
        )
    }

    fun transcode(
        name: String,
        profile: Profile,
        bitrate: Long,
        width: Int,
        height: Int,
    ) {
        outputs += VideoOutput(
            name,
            source,
            VideoEncoding.Transcode(profile, bitrate),
            true,
            width,
            height,
        )
    }

    fun build(): List<VideoOutput> = outputs
}

class AudioQuery(
    private val metadata: AudioTrack,
    private val source: Int,
) {
    private var output: AudioOutput? = null

    fun copy(name: String = "audio$source") {
        output = AudioOutput(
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
        output = AudioOutput(
            name,
            source,
            AudioEncoding.Transcode(profile, metadata.channels ?: error("track channels is null")),
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun build(): List<AudioOutput> = listOfNotNull(output)
}

class SubtitleQuery(
    private val metadata: SubtitleTrack,
    private val source: Int,
) {
    private var output: SubtitleOutput? = null

    fun copy(name: String = "subtitle$source") {
        output = SubtitleOutput(
            name,
            source,
            SubtitleEncoding.Copy,
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun transcode(name: String = "subtitle$source") {
        output = SubtitleOutput(
            name,
            source,
            SubtitleEncoding.Transcode,
            metadata.language,
            metadata.title,
            metadata.default,
        )
    }

    fun build(): List<SubtitleOutput> = listOfNotNull(output)
}
