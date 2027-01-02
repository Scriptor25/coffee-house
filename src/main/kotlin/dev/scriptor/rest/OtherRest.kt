package dev.scriptor.rest

import dev.scriptor.context.OtherContext
import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.UserContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.other.Other
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/other")
class OtherRest {

    @Get("/[id]", "application/json")
    context(others: OtherContext)
    fun getOther(@PathParameter id: Uuid): Other =
        others.getOther(id)

    @Post("/list", "application/json", "application/json")
    context(others: OtherContext)
    fun getOtherList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Other> =
        others.getOthers(
            body.offset,
            body.limit,
        )

    @Post("/[id]/playback", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        others: OtherContext,
    )
    fun createOtherPlayback(@PathParameter id: Uuid): Uuid =
        others.createOtherPlayback(id)
}
