package dev.scriptor

import dev.scriptor.encoder.audio.AudioEncoder
import dev.scriptor.encoder.subtitle.SubtitleEncoder
import dev.scriptor.encoder.video.VideoEncoder

sealed interface VideoEncoding {

    operator fun invoke(index: Int, encoder: VideoEncoder): List<String>

    data object Copy : VideoEncoding {

        override fun invoke(index: Int, encoder: VideoEncoder): List<String> =
            listOf("-c:$index", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val bitrate: Long,
    ) : VideoEncoding {

        override fun invoke(index: Int, encoder: VideoEncoder): List<String> = when {
            encoder is VideoEncoder.Null -> emptyList()
            else -> listOf(
                "-c:$index", "${encoder.id}",
            ) + encoder(index, profile, bitrate)
        }
    }
}

sealed interface AudioEncoding {

    operator fun invoke(index: Int, encoder: AudioEncoder): List<String>

    data object Copy : AudioEncoding {

        override fun invoke(index: Int, encoder: AudioEncoder): List<String> =
            listOf("-c:$index", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val channels: Int,
    ) : AudioEncoding {

        override fun invoke(index: Int, encoder: AudioEncoder): List<String> = when {
            encoder is AudioEncoder.Null -> emptyList()
            else -> listOf(
                "-c:$index", "${encoder.id}",
            ) + encoder(index, profile, channels)
        }
    }
}

sealed interface SubtitleEncoding {

    operator fun invoke(index: Int, encoder: SubtitleEncoder): List<String>

    data object Copy : SubtitleEncoding {

        override fun invoke(index: Int, encoder: SubtitleEncoder): List<String> =
            listOf("-c:$index", "copy")
    }

    data object Transcode : SubtitleEncoding {

        override fun invoke(index: Int, encoder: SubtitleEncoder): List<String> = when {
            encoder is SubtitleEncoder.Null -> emptyList()
            else -> listOf(
                "-c:$index", "${encoder.id}",
            ) + encoder(index)
        }
    }
}
