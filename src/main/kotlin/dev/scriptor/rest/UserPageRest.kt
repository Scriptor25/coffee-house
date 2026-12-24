package dev.scriptor.rest

import dev.scriptor.component.HeaderComponent
import dev.scriptor.hash
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.model.user.UserTable
import dev.scriptor.server.*
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.sharedDb
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.*
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlHidden
import dev.scriptor.ui.html.builder.HtmlInputElementType
import org.jetbrains.exposed.v1.core.eq
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@RequireRole(UserRole.ADMIN)
@Controller("/user")
class UserPageRest {

    @ETag("/", weak = true)
    fun getUserListPageETag(): String {
        val users = sharedDb { User.all().toList() }

        return hash {
            add("users")
            for (user in users) {
                add(user.id)
                add(user.name)
            }
        }
    }

    @Get("/", "text/html")
    fun getUserListPage(): Result {
        val users = sharedDb { User.all().toList() }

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

                        ul {
                            for (user in users) {
                                li {
                                    span { +user.name }
                                    a({ href = "/user/delete/${user.id}" }) { +"Delete" }
                                }
                            }
                        }

                        a({ href = "/user/create" }) { +"Create User" }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.cache()
    }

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

    @Post("/create", "application/x-www-form-urlencoded")
    context(provider: Provider)
    fun postUserCreate(@Body body: String): Result {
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

            username == defaultUsername || sharedDb { !User.find(UserTable.name eq username).empty() } ->
                throw BadRequestSignal(content = "invalid username")
        }

        sharedDb {
            User.new {
                this.name = username
                // TODO: generate password hash
                this.hash = password
                this.role = role
            }
        }

        return FoundSignal(
            headers = ParameterList("location" to "/user"),
        ).generate()
    }

    @ETag("/delete/[id]", weak = true)
    fun getUserDeletePageETag(@PathParameter id: Uuid): String {
        val user = sharedDb { User.findById(id) }
            ?: throw NotFoundSignal()

        return hash {
            add("user")
            add(user.id)
            add(user.name)
        }
    }

    @Get("/delete/[id]", "text/html")
    fun getUserDeletePage(@PathParameter id: Uuid): Result {
        val user = sharedDb { User.findById(id) }
            ?: throw NotFoundSignal()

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

    @Get("/delete/[id]/confirm")
    fun getUserDeleteConfirmPage(@PathParameter id: Uuid): Result {
        val user = sharedDb { User.findById(id) }
            ?: throw NotFoundSignal()

        sharedDb { user.delete() }

        return FoundSignal(
            headers = ParameterList("location" to "/user"),
        ).generate()
    }
}
