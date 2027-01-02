package dev.scriptor.context

import dev.scriptor.security.Chef
import dev.scriptor.security.Jwt
import dev.scriptor.security.JwtHeader
import dev.scriptor.security.JwtPayload
import dev.scriptor.server.Provider
import dev.scriptor.server.UnauthorizedSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.Uuid

@Context
class SessionContext {

    private fun generateToken(id: Uuid, instant: Instant, secret: String?): Jwt {

        val expires = instant + 60.minutes

        return Jwt.encode(
            JwtHeader(
                alg = "HS256",
            ),
            JwtPayload(
                sub = id.toString(),
                iat = instant,
                exp = expires,
                aud = "coffee-house",
                iss = "dev.scriptor.coffee-house", // TODO: change to application domain
            ),
            secret,
        )
    }

    context(
        provider: Provider,
        chef: Chef,
        users: UserContext,
    )
    fun createSession(
        username: String,
        password: String,
        instant: Instant = Clock.System.now(),
    ): Jwt {
        val defaultUsername: String? = provider["username"]
        val defaultPassword: String? = provider["password"]
        val secret: String? = provider["jwt-secret"]

        val id: Uuid
        if (defaultUsername != null && defaultPassword != null && username == defaultUsername) {
            id = Uuid.NIL

            if (password != defaultPassword) {
                throw UnauthorizedSignal()
            }
        } else {
            val user = users.findUserWithName(username)
                ?: throw UnauthorizedSignal()

            id = user.id

            if (!chef.verify(password, user.hash)) {
                throw UnauthorizedSignal()
            }
        }

        return generateToken(id, instant, secret)
    }

    context(
        provider: Provider,
        principal: Principal,
    )
    fun renewSession(instant: Instant = Clock.System.now()): Jwt {
        val secret: String? = provider["jwt-secret"]

        return generateToken(principal.id, instant, secret)
    }
}
