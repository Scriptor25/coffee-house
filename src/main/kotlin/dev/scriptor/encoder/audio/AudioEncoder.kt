package dev.scriptor.encoder.audio

import dev.scriptor.encoder.Encoder
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName
import dev.scriptor.transcode.Profile

sealed interface AudioEncoder : Encoder {

    companion object {
        fun find(id: ImplementationName): AudioEncoder? =
            when (id) {
                Aac.id -> Aac
                Opus.id -> Opus
                Mp3.id -> Mp3
                Vorbis.id -> Vorbis
                Flac.id -> Flac

                else -> null
            }
    }

    fun bitrate(
        profile: Profile,
        channels: Int,
    ): Long?

    operator fun invoke(
        index: Int,
        profile: Profile,
        channels: Int,
    ): List<String>

    data object Null : AudioEncoder {

        override val id = ImplementationName("null")
        override val codec = CodecId("null")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = error("null")
    }

    data class Generic(
        override val id: ImplementationName,
        override val codec: CodecId,
    ) : AudioEncoder {

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Aac : AudioEncoder {

        override val id = ImplementationName("aac")
        override val codec = CodecId("aac")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long = when (channels) {
            1 -> 128_000L
            2 -> 256_000L
            in 3..4 -> 384_000L
            in 5..6 -> 512_000L
            else -> 640_000L
        }

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = listOf("-b:$index", bitrate(profile, channels).toString())
    }

    data object Opus : AudioEncoder {

        override val id = ImplementationName("libopus")
        override val codec = CodecId("opus")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Mp3 : AudioEncoder {

        override val id = ImplementationName("libmp3lame")
        override val codec = CodecId("mp3")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Vorbis : AudioEncoder {

        override val id = ImplementationName("libvorbis")
        override val codec = CodecId("vorbis")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Flac : AudioEncoder {

        override val id = ImplementationName("flac")
        override val codec = CodecId("flac")

        override fun bitrate(
            profile: Profile,
            channels: Int,
        ): Long? = null

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }
}
