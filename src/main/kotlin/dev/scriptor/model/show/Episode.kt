package dev.scriptor.model.show

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import dev.scriptor.json
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.path
import dev.scriptor.model.metadata.ImageMetadata
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import org.jetbrains.exposed.v1.dao.UuidEntity
import org.jetbrains.exposed.v1.dao.UuidEntityClass
import kotlin.uuid.Uuid

object EpisodeTable : UuidTable("episode") {
    val path = path("path").uniqueIndex()
    val season = reference("season_id", SeasonTable, onDelete = ReferenceOption.CASCADE)
    val index = integer("index")
    val title = text("title")
    val description = text("description").nullable()
    val still = json<List<ImageMetadata>>("still")
}

@JsonSerializable
class Episode(id: EntityID<Uuid>) : UuidEntity(id) {
    companion object : UuidEntityClass<Episode>(EpisodeTable)

    @JsonProperty("id")
    val jsonId
        get() = id.value

    @JsonProperty
    var path by EpisodeTable.path

    var season by Season referencedOn EpisodeTable.season

    @JsonProperty
    var index by EpisodeTable.index

    @JsonProperty
    var title by EpisodeTable.title

    @JsonProperty
    var description by EpisodeTable.description

    @JsonProperty
    var still by EpisodeTable.still

    val groups by Group via EpisodeGroupTable orderBy EpisodeGroupTable.index

    val parts by Media via EpisodeMediaTable orderBy EpisodeMediaTable.index

    override fun toString(): String {
        return "Episode(id=$id, path=$path, season=${season.id}, index=$index, title=$title, description=$description, still=$still)"
    }
}
