package dev.scriptor.context

import dev.scriptor.model.show.Season
import dev.scriptor.model.show.Show
import dev.scriptor.model.show.ShowTable
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.uuid.Uuid

@Context
class ShowContext {

    fun getShow(id: Uuid): Show =
        sharedDb { Show.findById(id) }
            ?: throw NotFoundSignal()

    fun getShowSeasons(
        id: Uuid,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Season> {
        val show = getShow(id)

        return sharedDb {
            show.seasons
                .offset(offset)
                .limit(limit)
                .toList()
        }
    }

    fun getShows(
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Show> = sharedDb {
        Show
            .all()
            .orderBy(ShowTable.title to SortOrder.ASC)
            .offset(offset)
            .limit(limit)
            .toList()
    }

    fun getShows(
        ids: List<Uuid>,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): Map<Uuid, Show> = sharedDb {
        Show
            .forIds(ids)
            .offset(offset)
            .limit(limit)
            .associateBy { it.id.value }
    }

    context(index: SearchIndex)
    fun queryShows(
        text: String,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Show> {
        val ids = index
            .search(text, MediaType.SHOW)
            .map { it.id }

        val entities = getShows(
            ids,
            offset,
            limit,
        )

        return ids.map(entities::getValue)
    }
}
