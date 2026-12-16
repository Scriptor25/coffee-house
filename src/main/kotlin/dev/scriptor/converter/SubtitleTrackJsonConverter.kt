package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.media.SubtitleTrack
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb

class SubtitleTrackJsonConverter : Converter<SubtitleTrack, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: SubtitleTrack): JsonNode = sharedDb { value.serialize() }
}
