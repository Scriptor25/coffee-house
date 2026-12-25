package dev.scriptor.encoder

import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

interface Encoder {

    val id: ImplementationName
    val codec: CodecId
}
