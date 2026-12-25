package dev.scriptor.decoder.audio

import dev.scriptor.decoder.Decoder
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

sealed interface AudioDecoder : Decoder {

    companion object {
        fun find(id: ImplementationName): AudioDecoder? =
            when (id) {
                else -> null
            }
    }

    operator fun invoke(source: Int): List<String>

    data object Null : AudioDecoder {

        override val id = ImplementationName("null")
        override val codec = CodecId("null")

        override fun invoke(source: Int): List<String> = error("null")
    }

    data class Generic(
        override val id: ImplementationName,
        override val codec: CodecId,
    ) : AudioDecoder {

        override fun invoke(source: Int): List<String> = emptyList()
    }
}
