package dev.scriptor.rest

import dev.scriptor.model.CreateUserBody
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.UpdateUserBody
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.server.ForbiddenSignal
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/user")
class UserRest {

    @RequireRole(UserRole.ADMIN)
    @Post("/", "application/json", "application/json")
    fun createUser(@Body body: CreateUserBody): User {
        return sharedDb {
            User.new {
                this.name = body.username
                // TODO: generate password hash
                this.hash = body.password
                this.role = body.role
            }
        }
    }

    @Get("/[id]", "application/json")
    context(principal: Principal)
    fun getUser(@PathParameter id: Uuid): User {
        if (UserRole.ADMIN !in principal.roles && principal.id != id) {
            throw ForbiddenSignal()
        }

        return sharedDb { User.findById(id) }
            ?: throw NotFoundSignal()
    }

    @Put("/[id]", "application/json", "application/json")
    context(principal: Principal)
    fun updateUser(
        @PathParameter id: Uuid,
        @Body body: UpdateUserBody,
    ): User {
        if (UserRole.ADMIN !in principal.roles && principal.id != id) {
            throw ForbiddenSignal()
        }

        // TODO: route for updating password

        return sharedDb {
            User.findByIdAndUpdate(id) {
                it.name = body.username
                it.role = body.role
            }
        } ?: throw NotFoundSignal()
    }

    @Delete("/[id]", "application/json")
    context(principal: Principal)
    fun deleteUser(@PathParameter id: Uuid): User {
        if (UserRole.ADMIN !in principal.roles && principal.id != id) {
            throw ForbiddenSignal()
        }

        return sharedDb {
            User.findByIdAndUpdate(id) {
                it.delete()
            }
        } ?: throw NotFoundSignal()
    }

    @Post("/list", "application/json", "application/json")
    context(principal: Principal)
    fun getUserList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<User> {
        return when {
            UserRole.ADMIN in principal.roles -> sharedDb {
                User
                    .all()
                    .offset(body.offset)
                    .limit(body.limit)
                    .toList()
            }

            else -> {
                val self = sharedDb { User.findById(principal.id) }
                listOfNotNull(self)
            }
        }
    }
}
