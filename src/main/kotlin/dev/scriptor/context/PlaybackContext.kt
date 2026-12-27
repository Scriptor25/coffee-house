package dev.scriptor.context

import dev.scriptor.model.playback.Playback
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.playback.PlaybackMediaTable
import dev.scriptor.model.playback.PlaybackTable
import dev.scriptor.model.user.User
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.uuid.Uuid

@Context
class PlaybackContext {

    fun createPlayback(
        userId: Uuid,
        name: String,
        items: List<PlaybackItem>,
    ): Uuid {
        val user = when (userId) {
            Uuid.NIL -> null
            else -> sharedDb { User.findById(userId) }
                ?: throw NotFoundSignal()
        }

        val createdAt = Clock.System.now()
        val expiresAt = createdAt + 24.hours

        return sharedDb {
            val candidates = Playback
                .find((PlaybackTable.user eq user?.id) and (PlaybackTable.name eq name))
                .filter { it.expiresAt >= createdAt }

            val candidateIds = candidates.map(Playback::id)

            val existing = when {
                candidateIds.isNotEmpty() -> {
                    val candidateEntries = PlaybackMediaTable
                        .selectAll()
                        .where(PlaybackMediaTable.playback inList candidateIds)
                        .orderBy(PlaybackMediaTable.index)
                        .groupBy { row -> row[PlaybackMediaTable.playback].value }
                        .mapValues { (_, entries) ->
                            entries.map { row ->
                                PlaybackItem(
                                    row[PlaybackMediaTable.media].value,
                                    row[PlaybackMediaTable.title],
                                )
                            }
                        }

                    candidates.firstOrNull { playback ->
                        when (val entries = candidateEntries[playback.id.value]) {
                            null -> false
                            else -> (entries.size == items.size) &&
                                    entries.withIndex().all { (index, entry) -> items[index] == entry }
                        }
                    }
                }

                else -> null
            }

            when (existing) {
                null -> {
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

                    playback.id.value
                }

                else -> {
                    existing.expiresAt = expiresAt

                    existing.id.value
                }
            }
        }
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

