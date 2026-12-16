package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.media.VideoTrack
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb

class VideoTrackJsonConverter : Converter<VideoTrack, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: VideoTrack): JsonNode = sharedDb { value.serialize() }
}
