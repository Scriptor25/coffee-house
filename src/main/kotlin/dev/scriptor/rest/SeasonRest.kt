package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.SeasonContext
import dev.scriptor.context.UserContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/season")
class SeasonRest {

    @Get("/[id]", "application/json")
    context(seasons: SeasonContext)
    fun getSeason(@PathParameter id: Uuid): Season =
        seasons.getSeason(id)

    @Post("/[id]/episodes", "application/json", "application/json")
    context(seasons: SeasonContext)
    fun getSeasonEpisodes(
        @PathParameter id: Uuid,
        @Body body: OffsetLimitBody = OffsetLimitBody(),
    ): List<Episode> =
        seasons.getSeasonEpisodes(
            id,
            body.offset,
            body.limit,
        )

    @Post("/[id]/playback", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        seasons: SeasonContext,
    )
    fun createSeasonPlayback(@PathParameter id: Uuid): Uuid =
        seasons.createSeasonPlayback(id)
}
