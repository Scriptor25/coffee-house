package dev.scriptor.context

import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.uuid.Uuid

@Context
class OtherContext {

    fun getOther(id: Uuid): Other =
        sharedDb { Other.findById(id) }
            ?: throw NotFoundSignal()

    fun getOthers(
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Other> = sharedDb {
        Other
            .all()
            .orderBy(OtherTable.title to SortOrder.ASC)
            .offset(offset)
            .limit(limit)
            .toList()
    }

    fun getOthers(
        ids: List<Uuid>,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): Map<Uuid, Other> = sharedDb {
        Other
            .forIds(ids)
            .offset(offset)
            .limit(limit)
            .associateBy { it.id.value }
    }

    context(index: SearchIndex)
    fun queryOthers(
        text: String,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Other> {
        val ids = index
            .search(text, MediaType.OTHER)
            .map { it.id }

        val entities = getOthers(
            ids,
            offset,
            limit,
        )

        return ids.map(entities::getValue)
    }

    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createOtherPlayback(id: Uuid): Uuid {
        val other = getOther(id)

        val item = sharedDb {
            PlaybackItem(
                other.media.id.value,
                other.title,
            )
        }

        return playbacks.createPlayback(
            other.title,
            listOf(item),
        )
    }
}
