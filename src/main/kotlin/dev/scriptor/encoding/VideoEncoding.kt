package dev.scriptor.encoding

import dev.scriptor.encoder.video.VideoEncoder
import dev.scriptor.transcode.Profile

sealed interface VideoEncoding : Encoding<VideoEncoder> {

    data object Copy : VideoEncoding {

        override fun invoke(
            index: Int,
            encoder: VideoEncoder,
        ): List<String> =
            listOf("-c:$index", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val bitrate: Long,
    ) : VideoEncoding {

        override fun invoke(
            index: Int,
            encoder: VideoEncoder,
        ): List<String> =
            when {
                encoder is VideoEncoder.Null -> emptyList()
                else -> listOf(
                    "-c:$index", "${encoder.id}",
                ) + encoder(index, profile, bitrate)
            }
    }
}
