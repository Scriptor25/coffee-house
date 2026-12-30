package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Group
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Controller
import dev.scriptor.server.jvm.annotation.PathParameter
import dev.scriptor.server.jvm.annotation.Post
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@Controller("/resource/group")
class GroupRest {

    @Post("/[id]/playback", "*/*", "text/plain")
    context(principal: Principal, context: PlaybackContext)
    fun createGroupPlayback(@PathParameter id: Uuid): Uuid {
        val group = sharedDb { Group.findById(id) }
            ?: throw NotFoundSignal()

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

        return context.createPlayback(
            principal.id,
            group.title ?: "${group.id}",
            items,
        )
    }
}
