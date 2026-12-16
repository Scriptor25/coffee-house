package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import kotlin.uuid.Uuid

class UuidJsonConverter : Converter<Uuid, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: Uuid): JsonNode = value.toString().serialize()
}
