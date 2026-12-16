package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter

class ListJsonConverter : Converter<List<*>, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: List<*>): JsonNode = value.serialize()
}
