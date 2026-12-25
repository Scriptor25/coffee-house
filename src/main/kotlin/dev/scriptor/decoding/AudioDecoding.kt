package dev.scriptor.decoding

import dev.scriptor.decoder.audio.AudioDecoder

data object AudioDecoding : Decoding<AudioDecoder> {

    override fun invoke(
        source: Int,
        decoder: AudioDecoder,
    ): List<String> =
        when {
            decoder is AudioDecoder.Null -> emptyList()
            else -> listOf(
                "-c:$source", "${decoder.id}",
            ) + decoder(source)
        }
}
