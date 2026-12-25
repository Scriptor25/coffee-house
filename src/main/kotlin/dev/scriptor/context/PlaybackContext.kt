package dev.scriptor.context

import dev.scriptor.model.playback.Playback
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.playback.PlaybackMediaTable
import dev.scriptor.model.user.User
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.jdbc.batchInsert
import java.time.Duration.ofHours
import kotlin.time.Clock
import kotlin.time.toKotlinDuration
import kotlin.uuid.Uuid

@Context
class PlaybackContext {

    fun createPlayback(
        userId: Uuid,
        name: String,
        items: List<PlaybackItem>,
    ): Uuid {
        val user = sharedDb { User.findById(userId) }

        val createdAt = Clock.System.now()
        val expiresAt = createdAt + ofHours(24).toKotlinDuration()

        val playback = sharedDb {
            val playback = Playback.new {
                this.user = user
                this.name = name
                this.createdAt = createdAt
                this.expiresAt = expiresAt
            }

            PlaybackMediaTable.batchInsert(items.withIndex()) { (index, item) ->
                this[PlaybackMediaTable.playback] = playback.id
                this[PlaybackMediaTable.media] = item.id
                this[PlaybackMediaTable.index] = index
                this[PlaybackMediaTable.title] = item.title
            }

            playback
        }

        return playback.id.value
    }

    fun getPlayback(id: Uuid): Playback? {
        val instant = Clock.System.now()

        return sharedDb {
            when (val playback = Playback.findById(id)) {
                null -> null

                else if (playback.expiresAt - instant).isNegative() -> {
                    playback.delete()
                    null
                }

                else -> playback
            }
        }
    }

    fun cleanup() {
        val instant = Clock.System.now()

        sharedDb {
            val entries = Playback
                .all()
                .forUpdate()
                .filter { it.expiresAt < instant }
            for (entry in entries) {
                entry.delete()
            }
        }
    }
}

