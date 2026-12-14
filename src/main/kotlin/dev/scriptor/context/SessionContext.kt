package dev.scriptor.context

import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserTable
import dev.scriptor.security.Jwt
import dev.scriptor.security.JwtHeader
import dev.scriptor.security.JwtPayload
import dev.scriptor.server.Provider
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.eq
import java.time.Duration.ofMinutes
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toKotlinDuration
import kotlin.uuid.Uuid

@Context
class SessionContext {

    private fun generateToken(id: Uuid, instant: Instant, secret: String?): Jwt {

        val expires = instant + ofMinutes(60).toKotlinDuration()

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

    context(provider: Provider)
    fun createSession(username: String, password: String, instant: Instant = Clock.System.now()): Jwt? {
        val defaultUsername: String? = provider["username"]
        val defaultPassword: String? = provider["password"]
        val secret: String? = provider["jwt-secret"]

        val id: Uuid
        if (defaultUsername != null && defaultPassword != null && username == defaultUsername) {
            id = Uuid.NIL

            if (password != defaultPassword) {
                return null
            }
        } else {
            val user = sharedDb {
                User
                    .find { UserTable.name eq username }
                    .firstOrNull()
            } ?: return null

            id = user.id.value

            // TODO: generate password hash
            if (password != user.hash) {
                return null
            }
        }

        return generateToken(id, instant, secret)
    }

    context(provider: Provider)
    fun renewSession(principal: Principal, instant: Instant = Clock.System.now()): Jwt {
        val secret: String? = provider["jwt-secret"]

        return generateToken(principal.id, instant, secret)
    }
}
