package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.media.Chapter
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb

class ChapterJsonConverter : Converter<Chapter, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: Chapter): JsonNode = sharedDb { value.serialize() }
}
