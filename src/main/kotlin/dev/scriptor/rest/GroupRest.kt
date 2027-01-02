package dev.scriptor.rest

import dev.scriptor.context.GroupContext
import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.UserContext
import dev.scriptor.server.jvm.annotation.Controller
import dev.scriptor.server.jvm.annotation.PathParameter
import dev.scriptor.server.jvm.annotation.Post
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@Controller("/resource/group")
class GroupRest {

    @Post("/[id]/playback", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        groups: GroupContext,
    )
    fun createGroupPlayback(@PathParameter id: Uuid): Uuid =
        groups.createGroupPlayback(id)
}
