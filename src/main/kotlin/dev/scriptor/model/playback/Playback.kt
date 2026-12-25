package dev.scriptor.model.playback

import dev.scriptor.JsonProperty
import dev.scriptor.JsonSerializable
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.MediaTable
import dev.scriptor.model.media.instant
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserTable
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.Entity
import org.jetbrains.exposed.v1.dao.EntityClass
import org.jetbrains.exposed.v1.jdbc.selectAll

object PlaybackTable : IdTable<String>("playback") {
    val token = text("token")
    val user = reference("user_id", UserTable, onDelete = ReferenceOption.CASCADE).nullable()
    val name = text("name")
    val createdAt = instant("created_at")
    val expiresAt = instant("expires_at")

    override val id = token.entityId()
}

object PlaybackMediaTable : Table("playback_media") {
    val playback = reference("playback_id", PlaybackTable, onDelete = ReferenceOption.CASCADE)
    val media = reference("media_id", MediaTable, onDelete = ReferenceOption.CASCADE)
    val index = integer("index")
    val title = text("title").nullable()

    override val primaryKey = PrimaryKey(playback, media)
}

@JsonSerializable
class Playback(id: EntityID<String>) : Entity<String>(id) {
    companion object : EntityClass<String, Playback>(PlaybackTable)

    @JsonProperty("id")
    val jsonId
        get() = id.value

    @JsonProperty
    val token by PlaybackTable.token

    @JsonProperty
    var user by User optionalReferencedOn PlaybackTable.user

    @JsonProperty
    var name by PlaybackTable.name

    @JsonProperty
    var createdAt by PlaybackTable.createdAt

    @JsonProperty
    var expiresAt by PlaybackTable.expiresAt

    @JsonProperty
    val media by Media via PlaybackMediaTable orderBy PlaybackMediaTable.index

    @JsonProperty
    val items
        get() = PlaybackMediaTable
            .selectAll()
            .where(PlaybackMediaTable.playback eq id)
            .orderBy(PlaybackMediaTable.index)
            .map { row ->
                PlaybackItem(
                    row[PlaybackMediaTable.media].value,
                    row[PlaybackMediaTable.title],
                )
            }

    override fun toString(): String {
        return "Playback(token=$token, user=${user?.id}, name=$name, createdAt=$createdAt, expiresAt=$expiresAt)"
    }
}
