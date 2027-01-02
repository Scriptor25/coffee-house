package dev.scriptor.rest

import dev.scriptor.context.SessionContext
import dev.scriptor.context.UserContext
import dev.scriptor.model.CreateSessionBody
import dev.scriptor.security.Chef
import dev.scriptor.security.Jwt
import dev.scriptor.server.Provider
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal

@Controller("/resource/session")
class SessionRest {

    @Post("/", "application/json", "text/plain")
    context(
        _: Provider,
        _: Chef,
        _: UserContext,
        sessions: SessionContext,
    )
    fun createSession(@Body body: CreateSessionBody): Jwt =
        sessions.createSession(
            body.username,
            body.password,
        )

    @RequireAuth
    @Get("/renew", "text/plain")
    context(
        _: Provider,
        _: Principal,
        sessions: SessionContext,
    )
    fun renewSession(): Jwt =
        sessions.renewSession()
}
