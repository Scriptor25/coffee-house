package dev.scriptor.model.media

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import org.jetbrains.exposed.v1.dao.UuidEntity
import org.jetbrains.exposed.v1.dao.UuidEntityClass
import kotlin.uuid.Uuid

object VideoTrackTable : UuidTable("video_track") {
    val media = reference("media_id", MediaTable, onDelete = ReferenceOption.CASCADE)
    val index = integer("index")
    val codec = text("codec_id")
    val width = integer("width")
    val height = integer("height")
    val bitRate = long("bit_rate").nullable()
    val frameRate = double("frame_rate")
    val profile = text("profile").nullable()
    val level = integer("level").nullable()
    val language = text("language").nullable()
    val title = text("title").nullable()
    val default = bool("default")
    val attachedPic = bool("attachedPic")

    init {
        uniqueIndex(media, index)
    }
}

@JsonSerializable
class VideoTrack(id: EntityID<Uuid>) : UuidEntity(id) {
    companion object : UuidEntityClass<VideoTrack>(VideoTrackTable)

    @JsonProperty("id")
    val jsonId
        get() = id.value

    var media by Media referencedOn VideoTrackTable.media

    @JsonProperty
    var index by VideoTrackTable.index

    @JsonProperty
    var codec by VideoTrackTable.codec

    @JsonProperty
    var width by VideoTrackTable.width

    @JsonProperty
    var height by VideoTrackTable.height

    @JsonProperty
    var bitRate by VideoTrackTable.bitRate

    @JsonProperty
    var frameRate by VideoTrackTable.frameRate

    @JsonProperty
    var profile by VideoTrackTable.profile

    @JsonProperty
    var level by VideoTrackTable.level

    @JsonProperty
    var language by VideoTrackTable.language

    @JsonProperty
    var title by VideoTrackTable.title

    @JsonProperty
    var default by VideoTrackTable.default

    @JsonProperty
    var attachedPic by VideoTrackTable.attachedPic

    override fun toString(): String {
        return "VideoTrack(id=$id, media=${media.id}, index=$index, codec=${codec}, width=$width, height=$height, bitRate=$bitRate, frameRate=$frameRate, profile=$profile, level=$level, language=$language, title=$title, default=$default)"
    }
}
