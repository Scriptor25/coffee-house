package dev.scriptor.context

import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Group
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@Context
class GroupContext {

    fun getGroup(id: Uuid): Group =
        sharedDb { Group.findById(id) }
            ?: throw NotFoundSignal()

    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createGroupPlayback(id: Uuid): Uuid {
        val group = getGroup(id)

        val items = sharedDb {
            group.episodes.flatMap { episode ->
                val parts = episode.parts.toList()

                when (parts.size) {
                    1 -> listOf(
                        PlaybackItem(
                            parts.single().id.value,
                            episode.title,
                        )
                    )

                    else -> parts.mapIndexed { index, media ->
                        PlaybackItem(
                            media.id.value,
                            "${episode.title} - Part ${index + 1}",
                        )
                    }
                }
            }
        }

        return playbacks.createPlayback(
            group.title ?: "${group.id}",
            items,
        )
    }
}
