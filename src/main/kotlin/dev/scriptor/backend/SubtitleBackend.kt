package dev.scriptor.backend

import dev.scriptor.decoder.subtitle.SubtitleDecoder
import dev.scriptor.encoder.subtitle.SubtitleEncoder
import dev.scriptor.model.ffmpeg.Device

interface SubtitleBackend {
    val device: Device?

    val decoder: SubtitleDecoder
    val encoder: SubtitleEncoder
}
