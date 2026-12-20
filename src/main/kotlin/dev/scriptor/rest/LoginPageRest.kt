package dev.scriptor.rest

import dev.scriptor.context.SessionContext
import dev.scriptor.server.*
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.server.security.Principal
import dev.scriptor.ui.bundle
import dev.scriptor.ui.css.builder.*
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlInputElementType
import java.net.URLDecoder
import kotlin.time.Clock

@Controller("/login")
class LoginPageRest {

    @Post("/", "application/x-www-form-urlencoded")
    context(_: Provider, sessions: SessionContext)
    fun login(
        @QueryParameter next: String = "/",
        @Body body: String,
    ): dev.scriptor.server.result.Result {
        val parameters = body
            .split("&")
            .map { it.trim().split("=", limit = 2) }
            .associate { URLDecoder.decode(it[0], Charsets.UTF_8) to URLDecoder.decode(it[1], Charsets.UTF_8) }

        val username = parameters["username"]
            ?: throw BadRequestSignal()
        val password = parameters["password"]
            ?: throw BadRequestSignal()

        val instant = Clock.System.now()

        val token = sessions.createSession(username, password, instant)
            ?: throw UnauthorizedSignal()

        val maxAge = when (val exp = token.payload.exp) {
            null -> null
            else -> {
                val delta = exp - instant
                if (delta.isNegative())
                    null
                else
                    delta.inWholeSeconds
            }
        }

        return FoundSignal(
            ParameterList(
                "set-cookie" to "token=$token; Path=/; HttpOnly; ${if (maxAge != null) "Max-Age=$maxAge; " else ""}SameSite=Strict",
                "location" to if (next.startsWith("/login")) "/" else next,
            ),
        ).generate()
    }

    @Get("/", "text/html")
    context(principal: Principal?)
    fun getLoginPage(
        @QueryParameter next: String = "/",
    ): Result {
        if (principal != null) {
            throw FoundSignal(
                ParameterList(
                    "location" to if (next.startsWith("/login")) "/" else next,
                ),
            )
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Login")
                }

                body {
                    main {
                        h1 { +"Login" }

                        form({
                            htmlClass = "form"
                            encType = "application/x-www-form-urlencoded"
                            method = "post"
                        }) {
                            div({ htmlClass = "set" }) {
                                label {
                                    span { +"Username" }
                                    input {
                                        type = HtmlInputElementType.TEXT
                                        name = "username"
                                        autoComplete = "username"
                                        required = true
                                        placeholder = "Username"
                                    }
                                }
                                label {
                                    span { +"Password" }
                                    input {
                                        type = HtmlInputElementType.PASSWORD
                                        name = "password"
                                        autoComplete = "current-password"
                                        required = true
                                        placeholder = "Password"
                                    }
                                }
                            }
                            button({ type = HtmlButtonElementType.SUBMIT }) { +"Login" }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("form.form") {
                    display = CssDisplay.FLEX
                    flexDirection = CssFlexDirection.COLUMN
                    flexWrap = CssFlexWrap.NOWRAP
                    alignItems = CssAlignItems.STRETCH
                    justifyContent = CssJustifyContent.FLEX_START
                    gap = "10px"

                    define("div.set") {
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

                    define("button") {
                        marginRight = "auto"
                    }
                }

                define("@media (max-width:  719px)") {
                    define("form.form") {
                        define("div.set") {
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
            }
        }.cache()
    }
}
