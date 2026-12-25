package dev.scriptor.decoder.subtitle

import dev.scriptor.decoder.Decoder
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

sealed interface SubtitleDecoder : Decoder {

    companion object {
        fun find(id: ImplementationName): SubtitleDecoder? =
            when (id) {
                else -> null
            }
    }

    operator fun invoke(source: Int): List<String>

    data object Null : SubtitleDecoder {

        override val id = ImplementationName("null")
        override val codec = CodecId("null")

        override fun invoke(source: Int): List<String> = error("null")
    }

    data class Generic(
        override val id: ImplementationName,
        override val codec: CodecId,
    ) : SubtitleDecoder {

        override fun invoke(source: Int): List<String> = emptyList()
    }
}
