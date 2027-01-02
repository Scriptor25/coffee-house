package dev.scriptor.rest

import dev.scriptor.context.UserContext
import dev.scriptor.model.CreateUserBody
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.UpdateUserBody
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.security.Chef
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/user")
class UserRest {

    @RequireRole(UserRole.ADMIN)
    @Post("/", "application/json", "application/json")
    context(
        _: Chef,
        users: UserContext,
    )
    fun createUser(@Body body: CreateUserBody): User =
        users.createUser(
            body.name,
            body.password,
            body.role,
        )

    @Get("/[id]", "application/json")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUser(@PathParameter id: Uuid): User =
        users.getUser(id)

    @Put("/[id]", "application/json", "application/json")
    context(
        _: Principal,
        _: Chef,
        users: UserContext,
    )
    fun updateUser(
        @PathParameter id: Uuid,
        @Body body: UpdateUserBody,
    ): User =
        users.updateUser(
            id,
            name = body.name,
            role = body.role,
        )

    @Delete("/[id]")
    context(
        _: Principal,
        users: UserContext,
    )
    fun deleteUser(@PathParameter id: Uuid) =
        users.deleteUser(id)

    @Post("/list", "application/json", "application/json")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<User> =
        users.getUsers(
            body.offset,
            body.limit,
        )
}
