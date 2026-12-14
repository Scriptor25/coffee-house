package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.media.Media
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb
import dev.scriptor.toJson

class MediaJsonConverter : Converter<Media, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: Media): JsonNode = sharedDb { value.toJson() }
}
