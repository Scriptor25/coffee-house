package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/season")
class SeasonRest {

    @Get("/[id]", "application/json")
    fun getSeason(@PathParameter id: Uuid): Season {
        return sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()
    }

    @Post("/[id]/episodes", "application/json", "application/json")
    fun getSeasonEpisodes(
        @PathParameter id: Uuid,
        @Body body: OffsetLimitBody = OffsetLimitBody(),
    ): List<Episode> {
        val season = sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()

        return sharedDb {
            season.episodes
                .offset(body.offset)
                .limit(body.limit)
                .toList()
        }
    }

    @Post("/[id]/playback", "*/*", "text/plain")
    context(principal: Principal, context: PlaybackContext)
    fun createSeasonPlayback(@PathParameter id: Uuid): Uuid {
        val season = sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()

        val items = sharedDb {
            season.episodes.flatMap { episode ->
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
            season.title,
            items,
        )
    }
}
