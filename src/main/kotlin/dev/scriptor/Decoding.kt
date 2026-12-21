package dev.scriptor

import dev.scriptor.decoder.audio.AudioDecoder
import dev.scriptor.decoder.subtitle.SubtitleDecoder
import dev.scriptor.decoder.video.VideoDecoder

data object VideoDecoding {

    operator fun invoke(source: Int, decoder: VideoDecoder): List<String> = when {
        decoder is VideoDecoder.Null -> emptyList()
        else -> listOf(
            "-c:$source", "${decoder.id}",
            "-reinit_filter:$source", "0",
        ) + decoder(source)
    }
}

data object AudioDecoding {

    operator fun invoke(source: Int, decoder: AudioDecoder): List<String> = when {
        decoder is AudioDecoder.Null -> emptyList()
        else -> listOf(
            "-c:$source", "${decoder.id}",
        ) + decoder(source)
    }
}

data object SubtitleDecoding {

    operator fun invoke(source: Int, decoder: SubtitleDecoder): List<String> = when {
        decoder is SubtitleDecoder.Null -> emptyList()
        else -> listOf(
            "-c:$source", "${decoder.id}",
        ) + decoder(source)
    }
}
