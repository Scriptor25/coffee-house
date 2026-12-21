package dev.scriptor.encoder.audio

import dev.scriptor.Profile
import dev.scriptor.encoder.Encoder
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

sealed interface AudioEncoder : Encoder {

    companion object {
        fun find(id: ImplementationName): AudioEncoder? = when (id) {
            Aac.id -> Aac
            Opus.id -> Opus
            Mp3.id -> Mp3
            Vorbis.id -> Vorbis
            Flac.id -> Flac

            else -> null
        }
    }

    operator fun invoke(
        index: Int,
        profile: Profile,
        channels: Int,
    ): List<String>

    data object Null : AudioEncoder {

        override val id = ImplementationName("null")
        override val codec = CodecId("null")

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

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Aac : AudioEncoder {

        override val id = ImplementationName("aac")
        override val codec = CodecId("aac")

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> {
            val bitrate = when (channels) {
                1 -> 128
                2 -> 256
                in 3..4 -> 384
                in 5..6 -> 512
                else -> 640
            }

            return listOf("-b:a:$index", "${bitrate}k")
        }
    }

    data object Opus : AudioEncoder {

        override val id = ImplementationName("libopus")
        override val codec = CodecId("opus")

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Mp3 : AudioEncoder {

        override val id = ImplementationName("libmp3lame")
        override val codec = CodecId("mp3")

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Vorbis : AudioEncoder {

        override val id = ImplementationName("libvorbis")
        override val codec = CodecId("vorbis")

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }

    data object Flac : AudioEncoder {

        override val id = ImplementationName("flac")
        override val codec = CodecId("flac")

        override fun invoke(
            index: Int,
            profile: Profile,
            channels: Int,
        ): List<String> = emptyList()
    }
}
