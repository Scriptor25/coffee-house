package dev.scriptor.encoding

import dev.scriptor.encoder.audio.AudioEncoder
import dev.scriptor.transcode.Profile

sealed interface AudioEncoding : Encoding<AudioEncoder> {

    data object Copy : AudioEncoding {

        override fun invoke(
            index: Int,
            encoder: AudioEncoder,
        ): List<String> =
            listOf("-c:$index", "copy")
    }

    data class Transcode(
        val profile: Profile,
        val channels: Int,
    ) : AudioEncoding {

        override fun invoke(
            index: Int,
            encoder: AudioEncoder,
        ): List<String> =
            when {
                encoder is AudioEncoder.Null -> emptyList()
                else -> listOf(
                    "-c:$index", "${encoder.id}",
                ) + encoder(index, profile, channels)
            }
    }
}
