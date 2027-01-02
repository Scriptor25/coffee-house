package dev.scriptor.context

import dev.scriptor.model.media.Media
import dev.scriptor.model.media.MediaTable
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.uuid.Uuid

@Context
class MediaContext {

    fun getMedia(id: Uuid): Media =
        sharedDb { Media.findById(id) }
            ?: throw NotFoundSignal()

    fun getMedia(
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Media> = sharedDb {
        Media
            .all()
            .orderBy(MediaTable.title to SortOrder.ASC)
            .offset(offset)
            .limit(limit)
            .toList()
    }
}
