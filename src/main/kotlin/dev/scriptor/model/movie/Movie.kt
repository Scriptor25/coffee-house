package dev.scriptor.model.movie

import dev.scriptor.*
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.path
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.UuidEntity
import org.jetbrains.exposed.v1.dao.UuidEntityClass
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.uuid.Uuid

@JsonSerializable
data class ImageData(
    @all:JsonProperty
    val url: String,
    @all:JsonProperty
    val width: Int,
)

object MovieTable : UuidTable("movie") {
    val path = path("path").uniqueIndex()
    val tmdbId = integer("tmdb_id").nullable()
    val title = text("title")
    val description = text("description").nullable()
    val poster = json<List<ImageData>>(
        "poster",
        from = { it.fromJsonNoContext() },
        to = { it.toJsonNoContext() },
    )
    val backdrop = json<List<ImageData>>(
        "backdrop",
        from = { it.fromJsonNoContext() },
        to = { it.toJsonNoContext() },
    )
}

@JsonSerializable
class Movie(id: EntityID<Uuid>) : UuidEntity(id) {
    companion object : UuidEntityClass<Movie>(MovieTable)

    @JsonProperty("id")
    val jsonId
        get() = id.value

    @JsonProperty
    var path by MovieTable.path

    @JsonProperty
    var tmdbId by MovieTable.tmdbId

    @JsonProperty
    var title by MovieTable.title

    @JsonProperty
    var description by MovieTable.description

    @JsonProperty
    var poster by MovieTable.poster

    @JsonProperty
    var backdrop by MovieTable.backdrop

    @JsonProperty
    val items
        get() = MovieMediaTable
            .selectAll()
            .where { (MovieMediaTable.movie eq id) and (MovieMediaTable.extra eq false) }
            .map { row -> Media[row[MovieMediaTable.media]] }

    @JsonProperty
    val extra
        get() = MovieMediaTable
            .selectAll()
            .where { (MovieMediaTable.movie eq id) and (MovieMediaTable.extra eq true) }
            .map { row -> Media[row[MovieMediaTable.media]] }

    override fun toString(): String {
        return "Movie(id=$id, path=$path, tmdbId=$tmdbId, title=$title, description=$description, poster=$poster, backdrop=$backdrop)"
    }
}
