package dev.scriptor.pipeline

import dev.scriptor.backend.SubtitleBackend

class SubtitlePipeline(
    val decode: SubtitleBackend,
    val encode: SubtitleBackend,
) {
    constructor(backend: SubtitleBackend) : this(
        backend,
        backend,
    )

    val devices = setOfNotNull(
        decode.device,
        encode.device,
    )
}
