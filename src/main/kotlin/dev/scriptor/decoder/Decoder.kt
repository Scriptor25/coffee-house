package dev.scriptor.decoder

import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

interface Decoder {

    val id: ImplementationName
    val codec: CodecId
}
