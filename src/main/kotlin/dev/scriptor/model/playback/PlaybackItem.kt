package dev.scriptor.model.playback

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import kotlin.uuid.Uuid

@JsonSerializable
data class PlaybackItem(
    @all:JsonProperty
    val id: Uuid,
    @all:JsonProperty
    val title: String?,
)
