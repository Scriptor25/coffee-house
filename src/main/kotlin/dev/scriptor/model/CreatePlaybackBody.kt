package dev.scriptor.model

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import dev.scriptor.model.playback.PlaybackItem

@JsonSerializable
data class CreatePlaybackBody(
    @all:JsonProperty
    val name: String,
    @all:JsonProperty
    val items: List<PlaybackItem>,
)
