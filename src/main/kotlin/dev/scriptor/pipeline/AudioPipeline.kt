package dev.scriptor.pipeline

import dev.scriptor.backend.AudioBackend

class AudioPipeline(
    val decode: AudioBackend,
    val encode: AudioBackend,
) {
    constructor(backend: AudioBackend) : this(
        backend,
        backend,
    )

    val devices = setOfNotNull(
        decode.device,
        encode.device,
    )
}
