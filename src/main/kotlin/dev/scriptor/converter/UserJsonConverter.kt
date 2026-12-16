package dev.scriptor.converter

import dev.scriptor.JsonNode
import dev.scriptor.model.user.User
import dev.scriptor.serialize
import dev.scriptor.server.Provider
import dev.scriptor.server.converter.Converter
import dev.scriptor.sharedDb

class UserJsonConverter : Converter<User, JsonNode> {

    context(provider: Provider?)
    override fun convert(value: User): JsonNode = sharedDb { value.serialize() }
}
