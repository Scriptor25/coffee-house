package dev.scriptor.model.metadata

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable

@JsonSerializable
data class ImageMetadata(
    @all:JsonProperty
    val url: String,
    @all:JsonProperty
    val width: Int,
)
