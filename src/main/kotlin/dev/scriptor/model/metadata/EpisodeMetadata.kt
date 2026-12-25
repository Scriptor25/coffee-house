package dev.scriptor.model.metadata

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable

@JsonSerializable
data class EpisodeMetadata(
    @all:JsonProperty
    val title: String? = null,
    @all:JsonProperty
    val description: String? = null,
    @all:JsonProperty
    val still: List<ImageMetadata> = emptyList(),
)
