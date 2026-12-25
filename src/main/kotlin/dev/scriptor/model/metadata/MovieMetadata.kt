package dev.scriptor.model.metadata

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable

@JsonSerializable
data class MovieMetadata(
    @all:JsonProperty
    val title: String? = null,
    @all:JsonProperty
    val description: String? = null,
    @all:JsonProperty
    val poster: List<ImageMetadata> = emptyList(),
    @all:JsonProperty
    val backdrop: List<ImageMetadata> = emptyList(),
)
