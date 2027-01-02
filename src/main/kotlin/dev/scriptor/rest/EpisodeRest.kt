package dev.scriptor.rest

import dev.scriptor.context.EpisodeContext
import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.UserContext
import dev.scriptor.model.show.Episode
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/episode")
class EpisodeRest {

    @Get("/[id]", "application/json")
    context(episodes: EpisodeContext)
    fun getEpisode(@PathParameter id: Uuid): Episode =
        episodes.getEpisode(id)

    @Post("/[id]/playback", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        episodes: EpisodeContext,
    )
    fun createEpisodePlayback(@PathParameter id: Uuid): Uuid =
        episodes.createEpisodePlayback(id)
}
