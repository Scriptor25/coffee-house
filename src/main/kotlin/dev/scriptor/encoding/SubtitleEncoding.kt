package dev.scriptor.encoding

import dev.scriptor.encoder.subtitle.SubtitleEncoder

sealed interface SubtitleEncoding : Encoding<SubtitleEncoder> {

    data object Copy : SubtitleEncoding {

        override fun invoke(
            index: Int,
            encoder: SubtitleEncoder,
        ): List<String> =
            listOf("-c:$index", "copy")
    }

    data object Transcode : SubtitleEncoding {

        override fun invoke(
            index: Int,
            encoder: SubtitleEncoder,
        ): List<String> =
            when {
                encoder is SubtitleEncoder.Null -> emptyList()
                else -> listOf(
                    "-c:$index", "${encoder.id}",
                ) + encoder(index)
            }
    }
}
