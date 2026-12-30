package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Episode
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/episode")
class EpisodeRest {

    @Get("/[id]", "application/json")
    fun getEpisode(@PathParameter id: Uuid): Episode {
        return sharedDb { Episode.findById(id) }
            ?: throw NotFoundSignal()
    }

    @Post("/[id]/playback", "*/*", "text/plain")
    context(principal: Principal, context: PlaybackContext)
    fun createEpisodePlayback(@PathParameter id: Uuid): Uuid {
        val episode = sharedDb { Episode.findById(id) }
            ?: throw NotFoundSignal()

        val items = sharedDb {
            val parts = episode.parts.toList()

            when (parts.size) {
                1 -> listOf(
                    PlaybackItem(
                        parts.single().id.value,
                        episode.title,
                    ),
                )

                else -> parts.mapIndexed { index, media ->
                    PlaybackItem(
                        media.id.value,
                        "${episode.title} - Part ${index + 1}",
                    )
                }
            }
        }

        return context.createPlayback(
            principal.id,
            episode.title,
            items,
        )
    }
}
