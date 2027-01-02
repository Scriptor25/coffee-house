package dev.scriptor.context

import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Episode
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@Context
class EpisodeContext {

    fun getEpisode(id: Uuid): Episode =
        sharedDb { Episode.findById(id) }
            ?: throw NotFoundSignal()

    fun getEpisodes(
        ids: List<Uuid>,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): Map<Uuid, Episode> = sharedDb {
        Episode
            .forIds(ids)
            .offset(offset)
            .limit(limit)
            .associateBy { it.id.value }
    }

    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createEpisodePlayback(id: Uuid): Uuid {
        val episode = getEpisode(id)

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

        return playbacks.createPlayback(
            episode.title,
            items,
        )
    }
}
