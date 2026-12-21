package dev.scriptor.model.media

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import org.jetbrains.exposed.v1.dao.UuidEntity
import org.jetbrains.exposed.v1.dao.UuidEntityClass
import kotlin.uuid.Uuid

object AudioTrackTable : UuidTable("audio_track") {
    val media = reference("media_id", MediaTable, onDelete = ReferenceOption.CASCADE)
    val index = integer("index")
    val codec = text("codec_id")
    val bitRate = long("bit_rate").nullable()
    val sampleFormat = text("sample_format").nullable()
    val sampleRate = long("sample_rate").nullable()
    val channels = integer("channels").nullable()
    val channelLayout = text("channel_layout").nullable()
    val language = text("language").nullable()
    val title = text("title").nullable()
    val default = bool("default")
    val forced = bool("forced")

    init {
        uniqueIndex(media, index)
    }
}

@JsonSerializable
class AudioTrack(id: EntityID<Uuid>) : UuidEntity(id) {
    companion object : UuidEntityClass<AudioTrack>(AudioTrackTable)

    @JsonProperty("id")
    val jsonId
        get() = id.value

    var media by Media referencedOn AudioTrackTable.media

    @JsonProperty
    var index by AudioTrackTable.index

    @JsonProperty
    var codec by AudioTrackTable.codec

    @JsonProperty
    var bitRate by AudioTrackTable.bitRate

    @JsonProperty
    var sampleFormat by AudioTrackTable.sampleFormat

    @JsonProperty
    var sampleRate by AudioTrackTable.sampleRate

    @JsonProperty
    var channels by AudioTrackTable.channels

    @JsonProperty
    var channelLayout by AudioTrackTable.channelLayout

    @JsonProperty
    var language by AudioTrackTable.language

    @JsonProperty
    var title by AudioTrackTable.title

    @JsonProperty
    var default by AudioTrackTable.default

    @JsonProperty
    var forced by AudioTrackTable.forced

    override fun toString(): String {
        return "AudioTrack(id=$id, media=${media.id}, index=$index, codec=${codec}, bitRate=$bitRate, sampleRate=$sampleRate, channels=$channels, language=$language, title=$title, default=$default)"
    }
}
