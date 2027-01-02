package dev.scriptor.rest

import dev.scriptor.component.HeaderComponent
import dev.scriptor.context.UserContext
import dev.scriptor.hash
import dev.scriptor.model.user.UserRole
import dev.scriptor.security.Chef
import dev.scriptor.server.*
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.server.security.Principal
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.*
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlHidden
import dev.scriptor.ui.html.builder.HtmlInputElementType
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/user")
class UserPageRest {

    @ETag("/", weak = true)
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserPageETag(): String {
        val user = users.getCurrentUser()
            ?: throw ForbiddenSignal()

        return hash {
            add("user")
            add(user.id)
            add(user.name)
        }
    }

    @Get("/", "text/html")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserPage(): Result {
        val user = users.getCurrentUser()
            ?: throw ForbiddenSignal()

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title(user.name)
                }
                body {
                    +component(::HeaderComponent) {}

                    main {
                        h1 { +user.name }

                        h2 { +"Change Username" }

                        form({
                            htmlClass = "form"
                            encType = "application/x-www-form-urlencoded"
                            method = "post"
                        }) {
                            label {
                                span { +"Username" }
                                input {
                                    name = "username"
                                    type = HtmlInputElementType.TEXT
                                    required = true
                                    placeholder = "Username"
                                }
                            }

                            button({ type = HtmlButtonElementType.SUBMIT }) { +"Submit" }
                        }

                        h2 { +"Change Password" }

                        form({
                            htmlClass = "form"
                            encType = "application/x-www-form-urlencoded"
                            method = "post"
                        }) {
                            label {
                                span { +"Password" }
                                input {
                                    name = "password"
                                    type = HtmlInputElementType.PASSWORD
                                    required = true
                                    placeholder = "Password"
                                    autoComplete = "new-password"
                                }
                            }

                            button({ type = HtmlButtonElementType.SUBMIT }) { +"Submit" }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("form.form") {
                    display = CssDisplay.GRID
                    gridTemplateColumns = "auto 1fr"
                    gap = "10px"
                    alignItems = CssAlignItems.CENTER

                    maxWidth = "500px"

                    marginBottom = "var(--space-xl)"

                    define("label") {
                        display = CssDisplay.CONTENTS

                        define("input") {
                            minWidth = "0"
                            maxWidth = "100%"
                            width = "auto"
                        }
                    }
                }

                define("@media (max-width:  719px)") {
                    define("form.form") {
                        display = CssDisplay.FLEX
                        flexDirection = CssFlexDirection.COLUMN
                        flexWrap = CssFlexWrap.NOWRAP
                        alignItems = CssAlignItems.STRETCH
                        justifyContent = CssJustifyContent.FLEX_START

                        width = "100%"

                        define("label") {
                            display = CssDisplay.FLEX
                            flexDirection = CssFlexDirection.COLUMN
                            flexWrap = CssFlexWrap.NOWRAP
                            alignItems = CssAlignItems.STRETCH
                            justifyContent = CssJustifyContent.FLEX_START

                            define("span") {
                                display = CssDisplay.NONE
                            }
                        }
                    }
                }
            }
        }.cache()
    }

    @Post("/", "application/x-www-form-urlencoded")
    context(
        provider: Provider,
        _: Principal,
        _: Chef,
        users: UserContext,
    )
    fun updateUser(@Body body: String): Result {
        val defaultUsername: String? = provider["username"]

        val user = users.getCurrentUser()
            ?: throw ForbiddenSignal()

        val parameters = body
            .split("&")
            .map { it.trim().split("=", limit = 2) }
            .associate { URLDecoder.decode(it[0], Charsets.UTF_8) to URLDecoder.decode(it[1], Charsets.UTF_8) }

        val username = parameters["username"]?.trim()
        val password = parameters["password"]

        when {
            username.isNullOrEmpty() -> Unit

            username == defaultUsername ->
                throw BadRequestSignal(content = "invalid username")

            username != user.name && users.existsUserWithName(username) ->
                throw BadRequestSignal(content = "invalid username")
        }

        users.updateUser(
            user.id.value,
            name = username,
            password = password,
        )

        return FoundSignal(
            headers = ParameterList("location" to "/user"),
        ).generate()
    }

    @ETag("/list", weak = true)
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserListPageETag(): String {
        val entities = users.getUsers()

        return hash {
            add("users")
            for (entity in entities) {
                add(entity.id)
                add(entity.name)
            }
        }
    }

    @RequireRole(UserRole.ADMIN)
    @Get("/list", "text/html")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserListPage(): Result {
        val entities = users.getUsers()

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Users")
                }
                body {
                    +component(::HeaderComponent) {}

                    main {
                        h1 { +"Users" }

                        ul({ htmlClass = "list" }) {
                            for (entity in entities) {
                                li {
                                    div {
                                        span { +entity.name }
                                        a({ href = "/user/delete/${entity.id}" }) { +"Delete" }
                                    }
                                }
                            }
                        }

                        p {
                            a({ href = "/user/create" }) { +"Create User" }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("ul.list") {
                    display = CssDisplay.GRID

                    width = "fit-content"

                    marginBottom = "var(--space-l)"

                    define("> li > div") {
                        display = CssDisplay.GRID
                        gridTemplateColumns = "1fr auto"
                        gridTemplateRows = "subgrid"
                        gap = "var(--space-m)"
                    }
                }
            }
        }.cache()
    }

    @RequireRole(UserRole.ADMIN)
    @Get("/create")
    fun getUserCreatePage(): Result {
        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Create User")
                }
                body {
                    +component(::HeaderComponent) {}

                    main {
                        h1 { +"Create User" }

                        form({
                            htmlClass = "form"
                            encType = "application/x-www-form-urlencoded"
                            method = "post"
                        }) {
                            label {
                                span { +"Username" }
                                input {
                                    name = "username"
                                    type = HtmlInputElementType.TEXT
                                    required = true
                                    placeholder = "Username"
                                }
                            }
                            label {
                                span { +"Password" }
                                input {
                                    name = "password"
                                    type = HtmlInputElementType.PASSWORD
                                    required = true
                                    placeholder = "Password"
                                    autoComplete = "new-password"
                                }
                            }
                            label {
                                span { +"Role" }
                                select({
                                    name = "role"
                                    this["required"] = true
                                }) {
                                    option({
                                        value = ""
                                        disabled = true
                                        selected = true
                                        hidden = HtmlHidden.HIDDEN
                                    }) { +"None" }
                                    option({ value = UserRole.ADMIN }) { +"Admin" }
                                    option({ value = UserRole.USER }) { +"User" }
                                }
                            }

                            button({ type = HtmlButtonElementType.SUBMIT }) { +"Create" }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("form.form") {
                    display = CssDisplay.GRID
                    gridTemplateColumns = "auto 1fr"
                    gap = "10px"
                    alignItems = CssAlignItems.CENTER

                    maxWidth = "500px"

                    define("label") {
                        display = CssDisplay.CONTENTS

                        define("input") {
                            minWidth = "0"
                            maxWidth = "100%"
                            width = "auto"
                        }
                    }
                }

                define("@media (max-width:  719px)") {
                    define("form.form") {
                        display = CssDisplay.FLEX
                        flexDirection = CssFlexDirection.COLUMN
                        flexWrap = CssFlexWrap.NOWRAP
                        alignItems = CssAlignItems.STRETCH
                        justifyContent = CssJustifyContent.FLEX_START

                        width = "100%"

                        define("label") {
                            display = CssDisplay.FLEX
                            flexDirection = CssFlexDirection.COLUMN
                            flexWrap = CssFlexWrap.NOWRAP
                            alignItems = CssAlignItems.STRETCH
                            justifyContent = CssJustifyContent.FLEX_START

                            define("span") {
                                display = CssDisplay.NONE
                            }
                        }
                    }
                }
            }
        }.cache()
    }

    @RequireRole(UserRole.ADMIN)
    @Post("/create", "application/x-www-form-urlencoded")
    context(
        provider: Provider,
        _: Principal,
        _: Chef,
        users: UserContext,
    )
    fun createUser(@Body body: String): Result {
        val parameters = body
            .split("&")
            .map { it.trim().split("=", limit = 2) }
            .associate { URLDecoder.decode(it[0], Charsets.UTF_8) to URLDecoder.decode(it[1], Charsets.UTF_8) }

        val username = parameters["username"]?.trim()
        val password = parameters["password"]
        val role = parameters["role"]?.trim()

        val defaultUsername: String? = provider["username"]

        when {
            username.isNullOrEmpty() ->
                throw BadRequestSignal(content = "invalid username")

            password.isNullOrEmpty() ->
                throw BadRequestSignal(content = "invalid password")

            role.isNullOrEmpty() || role !in setOf(UserRole.ADMIN, UserRole.USER) ->
                throw BadRequestSignal(content = "invalid role")

            username == defaultUsername ->
                throw BadRequestSignal(content = "invalid username")

            users.existsUserWithName(username) ->
                throw BadRequestSignal(content = "invalid username")
        }

        users.createUser(
            username,
            password,
            role,
        )

        return FoundSignal(
            headers = ParameterList("location" to "/user/list"),
        ).generate()
    }

    @ETag("/delete/[id]", weak = true)
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserDeletePageETag(@PathParameter id: Uuid): String {
        val user = users.getUser(id)

        return hash {
            add("user")
            add(user.id)
            add(user.name)
        }
    }

    @RequireRole(UserRole.ADMIN)
    @Get("/delete/[id]", "text/html")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserDeletePage(@PathParameter id: Uuid): Result {
        val user = users.getUser(id)

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Delete User")
                }
                body {
                    +component(::HeaderComponent) {}

                    main {
                        h1 { +"Delete User" }

                        p { +"Are you sure you want to delete user '${user.name}'? This action cannot be undone." }

                        p { a({ href = "/user/delete/$id/confirm" }) { +"Do it." } }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.cache()
    }

    @RequireRole(UserRole.ADMIN)
    @Get("/delete/[id]/confirm")
    context(
        _: Principal,
        users: UserContext,
    )
    fun getUserDeleteConfirmPage(@PathParameter id: Uuid): Result {
        users.deleteUser(id)

        return FoundSignal(
            headers = ParameterList("location" to "/user/list"),
        ).generate()
    }
}
