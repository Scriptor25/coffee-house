package dev.scriptor.rest

import dev.scriptor.context.ShowContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.show.Season
import dev.scriptor.model.show.Show
import dev.scriptor.server.jvm.annotation.*
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/show")
class ShowRest {

    @Get("/[id]", "application/json")
    context(shows: ShowContext)
    fun getShow(@PathParameter id: Uuid): Show =
        shows.getShow(id)

    @Post("/[id]/seasons", "application/json", "application/json")
    context(shows: ShowContext)
    fun getShowSeasons(
        @PathParameter id: Uuid,
        @Body body: OffsetLimitBody = OffsetLimitBody(),
    ): List<Season> =
        shows.getShowSeasons(
            id,
            body.offset,
            body.limit,
        )

    @Post("/list", "application/json", "application/json")
    context(shows: ShowContext)
    fun getShowList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Show> =
        shows.getShows(
            body.offset,
            body.limit,
        )
}
