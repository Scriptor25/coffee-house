package dev.scriptor

import dev.scriptor.decoder.audio.AudioDecoder
import dev.scriptor.decoder.subtitle.SubtitleDecoder
import dev.scriptor.decoder.video.VideoDecoder

data object VideoDecoding {

    operator fun invoke(index: Int, decoder: VideoDecoder): List<String> = when {
        decoder is VideoDecoder.Null -> emptyList()
        else -> listOf(
            "-c:v:$index", "${decoder.id}",
            "-reinit_filter:v:$index", "0",
        ) + decoder(index)
    }
}

data object AudioDecoding {

    operator fun invoke(index: Int, decoder: AudioDecoder): List<String> = when {
        decoder is AudioDecoder.Null -> emptyList()
        else -> listOf(
            "-c:a:$index", "${decoder.id}",
        ) + decoder(index)
    }
}

data object SubtitleDecoding {

    operator fun invoke(index: Int, decoder: SubtitleDecoder): List<String> = when {
        decoder is SubtitleDecoder.Null -> emptyList()
        else -> listOf(
            "-c:s:$index", "${decoder.id}",
        ) + decoder(index)
    }
}
