package dev.scriptor.backend

import dev.scriptor.decoder.audio.AudioDecoder
import dev.scriptor.encoder.audio.AudioEncoder
import dev.scriptor.model.ffmpeg.Device

interface AudioBackend {
    val device: Device?

    val decoder: AudioDecoder
    val encoder: AudioEncoder
}
