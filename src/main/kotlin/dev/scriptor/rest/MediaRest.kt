package dev.scriptor.rest

import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.media.Media
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/media")
class MediaRest {

    @Get("/[id]", "application/json")
    fun getMedia(@PathParameter id: Uuid): Media {
        return sharedDb { Media.findById(id) }
            ?: throw NotFoundSignal()
    }

    @Post("/list", "application/json", "application/json")
    fun getMediaList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Media> {
        return sharedDb {
            Media
                .all()
                .offset(body.offset)
                .limit(body.limit)
                .toList()
        }
    }
}
