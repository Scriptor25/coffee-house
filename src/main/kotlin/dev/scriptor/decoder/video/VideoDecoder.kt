package dev.scriptor.decoder.video

import dev.scriptor.decoder.Decoder
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.DeviceId
import dev.scriptor.model.ffmpeg.ImplementationName

sealed interface VideoDecoder : Decoder {

    companion object {
        fun find(id: ImplementationName): VideoDecoder? =
            when (id) {
                else -> null
            }
    }

    operator fun invoke(index: Int): List<String>

    data object Null : VideoDecoder {

        override val id = ImplementationName("null")
        override val codec = CodecId("null")

        override fun invoke(index: Int): List<String> = error("null")
    }

    data class Generic(
        override val id: ImplementationName,
        override val codec: CodecId,
        val device: DeviceId? = null,
    ) : VideoDecoder {

        override fun invoke(index: Int): List<String> =
            when (device) {
                null -> listOf(
                    "-hwaccel", "none",
                )

                else -> listOf(
                    "-hwaccel", "$device",
                    "-hwaccel_output_format", "$device",
                )
            }
    }
}
