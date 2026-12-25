package dev.scriptor.decoding

import dev.scriptor.decoder.video.VideoDecoder

data object VideoDecoding : Decoding<VideoDecoder> {

    override fun invoke(
        source: Int,
        decoder: VideoDecoder,
    ): List<String> =
        when {
            decoder is VideoDecoder.Null -> emptyList()
            else -> listOf(
                "-c:$source", "${decoder.id}",
                "-reinit_filter:$source", "0",
            ) + decoder(source)
        }
}
