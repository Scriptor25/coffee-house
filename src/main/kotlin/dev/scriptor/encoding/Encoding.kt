package dev.scriptor.encoding

import dev.scriptor.encoder.Encoder

interface Encoding<E : Encoder> {

    operator fun invoke(
        index: Int,
        encoder: E,
    ): List<String>
}
