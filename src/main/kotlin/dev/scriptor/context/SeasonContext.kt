package dev.scriptor.context

import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@Context
class SeasonContext {

    fun getSeason(id: Uuid): Season =
        sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()

    fun getSeasons(
        ids: List<Uuid>,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): Map<Uuid, Season> = sharedDb {
        Season
            .forIds(ids)
            .offset(offset)
            .limit(limit)
            .associateBy { it.id.value }
    }

    fun getSeasonEpisodes(
        id: Uuid,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Episode> {
        val season = sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()

        return sharedDb {
            season.episodes
                .offset(offset)
                .limit(limit)
                .toList()
        }
    }

    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createSeasonPlayback(id: Uuid): Uuid {
        val season = getSeason(id)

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

        return playbacks.createPlayback(
            season.title,
            items,
        )
    }
}
