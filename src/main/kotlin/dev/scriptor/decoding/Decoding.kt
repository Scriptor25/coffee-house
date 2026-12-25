package dev.scriptor.decoding

import dev.scriptor.decoder.Decoder

interface Decoding<D : Decoder> {

    operator fun invoke(
        source: Int,
        decoder: D,
    ): List<String>
}
