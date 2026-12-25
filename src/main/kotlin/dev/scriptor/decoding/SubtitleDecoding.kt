package dev.scriptor.decoding

import dev.scriptor.decoder.subtitle.SubtitleDecoder

data object SubtitleDecoding : Decoding<SubtitleDecoder> {

    override fun invoke(
        source: Int,
        decoder: SubtitleDecoder,
    ): List<String> =
        when {
            decoder is SubtitleDecoder.Null -> emptyList()
            else -> listOf(
                "-c:$source", "${decoder.id}",
            ) + decoder(source)
        }
}
