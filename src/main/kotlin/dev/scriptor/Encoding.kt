package dev.scriptor

import dev.scriptor.encoder.audio.AudioEncoder
import dev.scriptor.encoder.subtitle.SubtitleEncoder
import dev.scriptor.encoder.video.VideoEncoder

sealed interface VideoEncoding {

    operator fun invoke(source: Int, encoder: VideoEncoder): List<String>

    data object Copy : VideoEncoding {

        override fun invoke(source: Int, encoder: VideoEncoder): List<String> =
            listOf("-c:$source", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val bitrate: Long,
    ) : VideoEncoding {

        override fun invoke(source: Int, encoder: VideoEncoder): List<String> =
            listOf("-c:$source", "${encoder.id}") + encoder(source, profile, bitrate)
    }
}

sealed interface AudioEncoding {

    operator fun invoke(source: Int, encoder: AudioEncoder): List<String>

    data object Copy : AudioEncoding {

        override fun invoke(source: Int, encoder: AudioEncoder): List<String> =
            listOf("-c:$source", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val channels: Int,
    ) : AudioEncoding {

        override fun invoke(source: Int, encoder: AudioEncoder): List<String> =
            listOf("-c:$source", "${encoder.id}") + encoder(source, profile, channels)
    }
}

sealed interface SubtitleEncoding {

    operator fun invoke(source: Int, encoder: SubtitleEncoder): List<String>

    data object Copy : SubtitleEncoding {

        override fun invoke(source: Int, encoder: SubtitleEncoder): List<String> =
            listOf("-c:$source", "copy")
    }

    data object Transcode : SubtitleEncoding {

        override fun invoke(source: Int, encoder: SubtitleEncoder): List<String> =
            listOf("-c:$source", "${encoder.id}") + encoder(source)
    }
}
