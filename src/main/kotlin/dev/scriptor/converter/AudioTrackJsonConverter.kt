package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.media.AudioTrack
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb

class AudioTrackJsonConverter : Converter<AudioTrack, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: AudioTrack): JsonNode = sharedDb { value.serialize() }
}
