package dev.scriptor.rest

import dev.scriptor.context.UserContext
import dev.scriptor.model.CreateUserBody
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.UpdateUserBody
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/user")
class UserRest {

    @RequireRole(UserRole.ADMIN)
    @Post("/", "application/json", "application/json")
    context(context: UserContext)
    fun createUser(@Body body: CreateUserBody): User =
        context.createUser(
            body.name,
            body.password,
            body.role,
        )

    @Get("/[id]", "application/json")
    context(
        _: Principal,
        context: UserContext,
    )
    fun getUser(@PathParameter id: Uuid): User =
        context.getUser(id)

    @Put("/[id]", "application/json", "application/json")
    context(
        _: Principal,
        context: UserContext,
    )
    fun updateUser(
        @PathParameter id: Uuid,
        @Body body: UpdateUserBody,
    ): User =
        context.updateUser(
            id,
            name = body.name,
            role = body.role,
        )

    @Delete("/[id]")
    context(
        _: Principal,
        context: UserContext,
    )
    fun deleteUser(@PathParameter id: Uuid) =
        context.deleteUser(id)

    @Post("/list", "application/json", "application/json")
    context(
        _: Principal,
        context: UserContext,
    )
    fun getUserList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<User> =
        context.getUsers(
            body.offset,
            body.limit,
        )
}
