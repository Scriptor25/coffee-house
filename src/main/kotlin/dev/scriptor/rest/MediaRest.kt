package dev.scriptor.rest

import dev.scriptor.context.MediaContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.media.Media
import dev.scriptor.server.jvm.annotation.*
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/media")
class MediaRest {

    @Get("/[id]", "application/json")
    context(mediaItems: MediaContext)
    fun getMedia(@PathParameter id: Uuid): Media =
        mediaItems.getMedia(id)

    @Post("/list", "application/json", "application/json")
    context(mediaItems: MediaContext)
    fun getMediaList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Media> =
        mediaItems.getMedia(
            body.offset,
            body.limit,
        )
}
