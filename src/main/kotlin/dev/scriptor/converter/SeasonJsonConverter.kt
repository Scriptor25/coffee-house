package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.show.Season
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb
import dev.scriptor.toJson

class SeasonJsonConverter : Converter<Season, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: Season): JsonNode = sharedDb { value.toJson() }
}
