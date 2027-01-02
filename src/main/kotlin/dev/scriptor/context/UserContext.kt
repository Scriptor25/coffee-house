package dev.scriptor.context

import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserCredentials
import dev.scriptor.model.user.UserRole
import dev.scriptor.model.user.UserTable
import dev.scriptor.security.Chef
import dev.scriptor.server.ForbiddenSignal
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import kotlin.uuid.Uuid

@Context
class UserContext {

    context(chef: Chef)
    fun createUser(
        name: String,
        password: String,
        role: String,
    ): User = sharedDb {
        User.new {
            this.name = name
            this.hash = chef.hash(password)
            this.role = role
        }
    }

    context(principal: Principal)
    fun getUser(id: Uuid): User {
        if (UserRole.ADMIN !in principal.roles && principal.id != id) {
            throw ForbiddenSignal()
        }

        return sharedDb { User.findById(id) }
            ?: throw NotFoundSignal()
    }

    context(
        principal: Principal,
        chef: Chef,
    )
    fun updateUser(
        id: Uuid,
        name: String? = null,
        password: String? = null,
        role: String? = null,
    ): User {
        val user = getUser(id)

        sharedDb {
            if (!name.isNullOrEmpty())
                user.name = name
            if (!password.isNullOrEmpty())
                user.hash = chef.hash(password)
            if (!role.isNullOrEmpty())
                user.role = role
        }

        return user
    }

    context(principal: Principal)
    fun deleteUser(id: Uuid) {
        val user = getUser(id)

        sharedDb { user.delete() }
    }

    context(principal: Principal)
    fun getUsers(
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<User> {
        return when {
            UserRole.ADMIN in principal.roles -> sharedDb {
                User
                    .all()
                    .orderBy(UserTable.name to SortOrder.ASC)
                    .offset(offset)
                    .limit(limit)
                    .toList()
            }

            else -> {
                val self = sharedDb { User.findById(principal.id) }
                listOfNotNull(self)
            }
        }
    }

    context(principal: Principal)
    fun getCurrentUser(): User? =
        when (principal.id) {
            Uuid.NIL -> null
            else -> getUser(principal.id)
        }

    fun existsUserWithName(name: String): Boolean =
        sharedDb { !User.find(UserTable.name eq name).empty() }

    fun findUserWithName(name: String): UserCredentials? =
        sharedDb {
            User
                .find(UserTable.name eq name)
                .singleOrNull()
                ?.let {
                    UserCredentials(
                        it.id.value,
                        it.hash,
                    )
                }
        }
}
