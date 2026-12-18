package dev.scriptor.rest

import dev.scriptor.component.*
import dev.scriptor.context.SessionContext
import dev.scriptor.jsonArray
import dev.scriptor.jsonObject
import dev.scriptor.jsonOf
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.show.*
import dev.scriptor.model.user.User
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.*
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.request.OriginRequestTarget
import dev.scriptor.server.request.Request
import dev.scriptor.server.result.Result
import dev.scriptor.server.result.StreamResult
import dev.scriptor.server.result.StringResult
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import dev.scriptor.ui.Bundle
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.*
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlInputElementType
import dev.scriptor.ui.js.JsNull
import dev.scriptor.ui.js.builder.JsNodeBuilder
import dev.scriptor.ui.js.proxy.HTMLElementProxy
import org.jetbrains.exposed.v1.core.SortOrder
import java.net.URLDecoder
import kotlin.time.Clock
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/")
class DashboardRest {

    private fun resource(name: String): Result {
        val stream = ClassLoader.getSystemResourceAsStream(name)
            ?: throw NotFoundSignal()

        val headers = ParameterList(
            // "cache-control" to "public, max-age=604800, immutable",
        )

        return StreamResult(
            headers = headers,
            value = stream,
        )
    }

    private fun Bundle.cache(statusCode: Int = 200, statusText: String = "OK"): Result {
        val headers = ParameterList(
            // "cache-control" to "public, max-age=86400, immutable",
        )

        return StringResult(
            statusCode = statusCode,
            statusText = statusText,
            contentType = "text/html",
            headers = headers,
            value = toString(),
        )
    }

    private fun Bundle.nocache(statusCode: Int = 200, statusText: String = "OK"): Result {
        return StringResult(
            statusCode = statusCode,
            statusText = statusText,
            contentType = "text/html",
            value = toString(),
        )
    }

    @Public
    @Get("/favicon.[]", "image/svg+xml")
    fun getFavicon(): Result {
        return resource("favicon.svg")
    }

    @Public
    @Get("/health")
    fun getHealth(): Unit = throw NoContentSignal()

    fun <T> CssBuilder<T>.globalStyle() {
        define(":root") {
            this["--color-foreground"] = "#eee"
            this["--color-background"] = "#333"
            this["--color-panel"] = "#444"
            this["--color-panel-active"] = "#393939"
            this["--color-accent"] = "#7e1a97"
            this["--color-accent-faded"] = "#c679da"

            this["--border-radius"] = "8px"

            this["--space-xxs"] = "2px"
            this["--space-xs"] = "4px"
            this["--space-s"] = "8px"
            this["--space-m"] = "16px"
            this["--space-l"] = "32px"
            this["--space-xl"] = "64px"
            this["--space-xxl"] = "128px"

            this["--font-size-h1"] = "48pt"
            this["--font-size-h2"] = "32pt"
            this["--font-size-h3"] = "24pt"
            this["--font-size-h4"] = "20pt"
            this["--font-size-p"] = "16pt"
            this["--font-size-small"] = "12pt"
            this["--font-size-smaller"] = "8pt"

            define("@media (max-width: 719px)") {
                this["--font-size-h1"] = "40pt"
                this["--font-size-h2"] = "28pt"
                this["--font-size-h3"] = "20pt"
                this["--font-size-h4"] = "16pt"
                this["--font-size-p"] = "14pt"
            }
        }

        define("*") {
            appearance = "none"
            margin = "0"
            padding = "0"
            font = "inherit"
            color = "inherit"
            outline = "none"
        }

        define("body") {
            color = "var(--color-foreground)"
            backgroundColor = "var(--color-background)"
            fontFamily = "Arial, Helvetica, sans-serif"
            fontSize = "var(--font-size-p)"
        }

        define("main") {
            padding = "var(--space-l)"
        }

        define("a") {
            color = "var(--color-foreground)"
            textDecoration = "underline"
            cursor = "pointer"

            define("&:hover, &:focus-visible") {
                color = "var(--color-accent)"
                backgroundColor = "var(--color-foreground)"
            }
        }

        define("button") {
            color = "var(--color-foreground)"
            backgroundColor = "var(--color-panel)"
            border = "1px solid var(--color-panel)"
            padding = "var(--space-s) var(--space-m)"
            cursor = "pointer"

            define("&:hover, &:focus-visible") {
                color = "var(--color-panel)"
                backgroundColor = "var(--color-foreground)"
            }
        }

        define("ol, ul") {
            paddingLeft = "var(--space-l)"
            margin = "0 0 var(--space-xs) 0"
        }

        define("ol") {
            listStyleType = "decimal"
        }

        define("ul") {
            listStyleType = "disc"
        }

        define("h1") {
            fontSize = "var(--font-size-h1)"
            margin = "0 0 var(--space-l) 0"
        }

        define("h2") {
            fontSize = "var(--font-size-h2)"
            margin = "0 0 var(--space-l) 0"
        }

        define("h3") {
            fontSize = "var(--font-size-h3)"
            margin = "0 0 var(--space-m) 0"
        }

        define("h4") {
            fontSize = "var(--font-size-h4)"
            margin = "0 0 var(--space-m) 0"
        }

        define("p") {
            margin = "0 0 var(--space-m) 0"
        }

        define(".container") {
            width = "100%"
            marginLeft = "auto"
            marginRight = "auto"

            define("@media (max-width: 719px)") {
                paddingLeft = "var(--space-s)"
                paddingRight = "var(--space-s)"
            }

            define("@media (min-width: 720px)") {
                width = "700px"
            }

            define("@media (min-width: 960px)") {
                width = "900px"
            }

            define("@media (min-width: 1200px)") {
                width = "1000px"
            }
        }

        define("input, select") {
            border = "none"
            padding = "var(--space-xs)"
            backgroundColor = "var(--color-panel)"

            define("&:hover, &:focus-visible") {
                backgroundColor = "var(--color-panel-active)"
            }
        }

        define("select") {
            cursor = "pointer"

            define("&.active") {
                outline = "2px solid var(--color-foreground)"
            }
        }

        define("form.query") {
            flex = "1 1 auto"
            width = "auto"

            define("input") {
                minWidth = "0"
                maxWidth = "100%"
                width = "100%"
            }
        }
    }

    fun <T> JsNodeBuilder<T>.emitQuerySubmit() {
        val input = jsConst("input", document.querySelector("input[name=\"query\"]"))
        val inputElement = HTMLElementProxy(input)

        emit(
            window.sessionStorage.setItem(
                "query.selection",
                json.stringify(jsObject {
                    this["start"] = inputElement["selectionStart"]
                    this["end"] = inputElement["selectionEnd"]
                    this["direction"] = inputElement["selectionDirection"]
                }),
            ),
        )
    }

    fun <T> JsNodeBuilder<T>.emitQuerySelection() {
        val input = jsConst("input", document.querySelector("input[name=\"query\"]"))
        val inputElement = HTMLElementProxy(input)

        val selection = jsConst("selection", window.sessionStorage.getItem("query.selection"))

        jsIf(selection sne JsNull) {
            emit(window.sessionStorage.removeItem("query.selection"))

            val parsed = jsConst("parsed", json.parse(selection))

            val start = parsed["start"]
            val end = parsed["end"]
            val direction = parsed["direction"]

            emit(inputElement.focus())
            emit(input["setSelectionRange"](start, end, direction))
        }
    }

    fun <T> JsNodeBuilder<T>.emitPlayback(
        resource: String,
        extra: Boolean,
        id: Uuid,
        title: String,
        playlist: String = "playlist.m3u8",
    ) {
        val result = window
            .fetch(
                "/resource/$resource/${id}/playback${if (extra) "/extra" else ""}",
                jsObject {
                    this["method"] = jsString("post")
                },
            )
            .then { response ->
                jsReturn(response["text"]())
            }
            .then { text ->
                val origin = window.location.origin
                val url = jsFormat("", "/resource/playback/", "/$playlist", values = listOf(origin, text))

                jsReturn(url)
            }
            .then { url ->
                jsIf(window.navigator.share) {
                    emit(
                        window.navigator.share(
                            jsObject {
                                this["title"] = jsString(title)
                                this["url"] = url
                            },
                        ),
                    )
                    jsReturn()
                }

                jsIf(window.navigator.clipboard) {
                    // TODO: display message popup
                    emit(window.navigator.clipboard.writeText(url))
                    jsReturn()
                }

                emit(window.open(url))
            }

        emit(result)
    }

    @Public
    @Get("/manifest.json", "application/json")
    fun getManifest(): Result {
        val node = jsonObject {
            this["name"] = jsonOf("Coffee House")
            this["icons"] = jsonArray {
                add(jsonObject {
                    this["src"] = jsonOf("/favicon.svg")
                    this["type"] = jsonOf("image/svg+xml")
                    this["sizes"] = jsonOf("any")
                })
            }
            this["start_url"] = jsonOf("/")
            this["display"] = jsonOf("standalone")
            this["display_override"] = jsonArray {
                add(jsonOf("fullscreen"))
                add(jsonOf("minimal-ui"))
            }
        }

        return StringResult(
            contentType = "application/json",
            headers = ParameterList(
                // "cache-control" to "public, max-age=86400, immutable",
            ),
            value = node.toString(),
        )
    }

    @Get("/", "text/html")
    context(principal: Principal)
    fun getDashboardPage(): Result {
        val movies = sharedDb {
            Movie
                .all()
                .orderBy(MovieTable.title to SortOrder.ASC)
                .limit(4)
                .toList()
        }

        val shows = sharedDb {
            Show
                .all()
                .orderBy(ShowTable.title to SortOrder.ASC)
                .limit(4)
                .toList()
        }

        val others = sharedDb {
            Other
                .all()
                .orderBy(OtherTable.title to SortOrder.ASC)
                .limit(4)
                .toList()
        }

        val user = sharedDb { User.findById(principal.id) }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Dashboard")
                }
                body {
                    main {
                        h1 { +"Dashboard" }
                        h2 { +"Welcome back${if (user != null) ", ${user.name}" else ""}" }

                        if (movies.isNotEmpty()) {
                            section({ htmlClass = "section" }) {
                                h3 { +"Movies" }

                                +component(::MediaListComponent) {
                                    items = movies.map {
                                        MediaListItem(
                                            href = "/movie/${it.id}",
                                            title = it.title,
                                            thumbnail = { htmlClass, sizes ->
                                                +component(::ImageComponent) {
                                                    this.htmlClass = htmlClass
                                                    this.sizes = sizes
                                                    this.src = it.poster
                                                }
                                            },
                                        )
                                    }
                                    end = MediaListItem(
                                        href = "/movie",
                                        title = "All movies",
                                    )
                                    mode = MediaListMode.GRID
                                }
                            }
                        }

                        if (shows.isNotEmpty()) {
                            section({ htmlClass = "section" }) {
                                h3 { +"Shows" }

                                +component(::MediaListComponent) {
                                    items = shows.map {
                                        MediaListItem(
                                            href = "/show/${it.id}",
                                            title = it.title,
                                            thumbnail = { htmlClass, sizes ->
                                                +component(::ImageComponent) {
                                                    this.htmlClass = htmlClass
                                                    this.sizes = sizes
                                                    this.src = it.poster
                                                }
                                            },
                                        )
                                    }
                                    end = MediaListItem(
                                        href = "/show",
                                        title = "All shows",
                                    )
                                    mode = MediaListMode.GRID
                                }
                            }
                        }

                        if (others.isNotEmpty()) {
                            section({ htmlClass = "section" }) {
                                h3 { +"Others" }

                                +component(::MediaListComponent) {
                                    items = others.map {
                                        MediaListItem(
                                            href = "/other/${it.id}",
                                            title = it.title,
                                        )
                                    }
                                    end = MediaListItem(
                                        href = "/other",
                                        title = "All others",
                                    )
                                    mode = MediaListMode.GRID
                                }
                            }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define(".section") {
                    marginBottom = "var(--space-xl)"
                }
            }
        }.cache()
    }

    @Public
    @Post("/login", "application/x-www-form-urlencoded")
    context(_: Provider, sessions: SessionContext)
    fun login(
        @QueryParameter next: String = "/",
        @Body body: String,
    ): Result {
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

    @Public
    @Get("/login", "text/html")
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

                define(".form") {
                    display = CssDisplay.FLEX
                    flexDirection = CssFlexDirection.COLUMN
                    flexWrap = CssFlexWrap.NOWRAP
                    alignItems = CssAlignItems.STRETCH
                    justifyContent = CssJustifyContent.FLEX_START
                    gap = "10px"
                }

                define(".set") {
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

                define("@media (max-width:  719px)") {
                    define(".set") {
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

    @Get("/movie", "text/html")
    context(searchIndex: SearchIndex)
    fun getMovieListPage(
        @QueryParameter query: String? = null,
    ): Result {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            throw PermanentRedirectSignal(ParameterList("location" to "/movie"))

        val movies = when (decoded) {
            null -> sharedDb {
                Movie
                    .all()
                    .orderBy(MovieTable.title to SortOrder.ASC)
                    .toList()
            }

            else -> {
                val ids = searchIndex
                    .search(decoded, MediaType.MOVIE)
                    .map { it.id }

                sharedDb {
                    val entities = Movie
                        .forIds(ids)
                        .associateBy { it.id.value }

                    ids.mapNotNull { entities[it] }
                }
            }
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Movies")
                }

                body {
                    +component(::HeaderComponent) {
                        elements = {
                            form({ htmlClass = "query" }) {
                                input {
                                    type = HtmlInputElementType.SEARCH
                                    name = "query"
                                    placeholder = "Search..."
                                    value = decoded
                                }

                                on("submit") {
                                    emitQuerySubmit()
                                }
                            }
                        }
                    }

                    main {
                        h1 { +"Movies" }

                        +component(::MediaListComponent) {
                            items = movies.map {
                                MediaListItem(
                                    href = "/movie/${it.id}",
                                    title = it.title,
                                    thumbnail = { htmlClass, sizes ->
                                        +component(::ImageComponent) {
                                            this.htmlClass = htmlClass
                                            this.sizes = sizes
                                            this.src = it.poster
                                        }
                                    },
                                )
                            }
                            mode = MediaListMode.GRID_POSTER
                        }
                    }
                }
            }

            style {
                globalStyle()
            }

            script {
                emitQuerySelection()
            }
        }.cache()
    }

    @Get("/movie/[id]", "text/html")
    fun getMovieDetailPage(
        @PathParameter id: Uuid,
    ): Result {
        val movie = sharedDb { Movie.findById(id) }
            ?: throw NotFoundSignal()

        val hasItems = sharedDb { movie.items.isNotEmpty() }
        val hasExtra = sharedDb { movie.extra.isNotEmpty() }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("${movie.title} | Movies")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/movie" to "Movies",
                        )
                    }

                    div({ htmlClass = "banner" }) {
                        +component(::ImageComponent) {
                            htmlClass = "backdrop"
                            sizes = "100vw"
                            src = movie.backdrop
                        }

                        +component(::ImageComponent) {
                            htmlClass = "poster"
                            sizes = "200px"
                            src = movie.poster
                            noFallback = true
                        }
                    }

                    main({ htmlClass = "content" }) {
                        h1 { +movie.title }

                        movie.description?.let { p { +it } }

                        if (hasItems)
                            p {
                                button({ type = HtmlButtonElementType.BUTTON }) {
                                    +"Play"

                                    on("click") {
                                        emitPlayback(
                                            "movie",
                                            false,
                                            movie.id.value,
                                            movie.title,
                                        )
                                    }
                                }
                            }

                        if (hasExtra)
                            p {
                                button({ type = HtmlButtonElementType.BUTTON }) {
                                    +"Play Extra"

                                    on("click") {
                                        emitPlayback(
                                            "movie",
                                            true,
                                            movie.id.value,
                                            "${movie.title} Extra",
                                        )
                                    }
                                }
                            }
                    }
                }
            }

            style {
                globalStyle()

                define(".banner") {
                    display = CssDisplay.BLOCK
                    position = "relative"
                    width = "100%"

                    define(".backdrop") {
                        display = CssDisplay.BLOCK

                        width = "100%"
                        height = "400px"

                        objectFit = "cover"
                    }

                    define(".poster") {
                        display = CssDisplay.BLOCK

                        position = "absolute"
                        bottom = "0"
                        left = "100px"

                        transform = "translateY(50%)"

                        width = "200px"
                        height = "300px"

                        objectFit = "cover"
                    }
                }

                define("main.content") {
                    marginLeft = "300px"
                }

                define("@media (max-width: 719px)") {
                    define(".banner") {
                        define(".poster") {
                            display = CssDisplay.NONE
                        }
                    }

                    define("main.content") {
                        marginLeft = "0"
                    }
                }
            }
        }.cache()
    }

    @Get("/show", "text/html")
    context(searchIndex: SearchIndex)
    fun getShowListPage(
        @QueryParameter query: String? = null,
    ): Result {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            throw PermanentRedirectSignal(ParameterList("location" to "/show"))

        val shows = when (decoded) {
            null -> sharedDb {
                Show
                    .all()
                    .orderBy(ShowTable.title to SortOrder.ASC)
                    .toList()
            }

            else -> {
                val ids = searchIndex
                    .search(decoded, MediaType.SHOW)
                    .map { it.id }

                sharedDb {
                    val entities = Show
                        .forIds(ids)
                        .associateBy { it.id.value }

                    ids.mapNotNull { entities[it] }
                }
            }
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Shows")
                }

                body {
                    +component(::HeaderComponent) {
                        elements = {
                            form({ htmlClass = "query" }) {
                                input {
                                    type = HtmlInputElementType.SEARCH
                                    name = "query"
                                    placeholder = "Search..."
                                    value = decoded
                                }

                                on("submit") {
                                    emitQuerySubmit()
                                }
                            }
                        }
                    }

                    main {
                        h1 { +"Shows" }

                        +component(::MediaListComponent) {
                            items = shows.map {
                                MediaListItem(
                                    href = "/show/${it.id}",
                                    title = it.title,
                                    thumbnail = { htmlClass, sizes ->
                                        +component(::ImageComponent) {
                                            this.htmlClass = htmlClass
                                            this.sizes = sizes
                                            this.src = it.poster
                                        }
                                    },
                                )
                            }
                            mode = MediaListMode.GRID_POSTER
                        }
                    }
                }
            }

            style {
                globalStyle()
            }

            script {
                emitQuerySelection()
            }
        }.cache()
    }

    @Get("/show/[id]", "text/html")
    fun getShowDetailPage(
        @PathParameter id: Uuid,
        @QueryParameter view: String? = null,
    ): Result {
        val show = sharedDb { Show.findById(id) }
            ?: throw NotFoundSignal()

        val viewGroup = view?.let { Uuid.parseOrNull(it) }?.let { sharedDb { ParentGroup.findById(it) } }
        if (viewGroup == null && view != null) {
            throw FoundSignal(
                ParameterList(
                    "location" to "/show/$id",
                ),
            )
        }

        val groups = sharedDb { show.groups.toList() }

        val items = when (viewGroup) {
            null -> sharedDb {
                val seasons = show.seasons

                seasons.map {
                    MediaListItem(
                        href = "/season/${it.id}",
                        title = it.title,
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                                this.src = it.poster
                            }
                        },
                    )
                }
            }

            else -> sharedDb {
                val groups = viewGroup.groups.filter { !it.episodes.empty() }

                groups.map {
                    MediaListItem(
                        href = "/group/${it.id}",
                        title = it.title ?: "${it.id}",
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                            }
                        }
                    )
                }
            }
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("${show.title} | Shows")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/show" to "Shows",
                        )
                    }

                    div({ htmlClass = "banner" }) {
                        +component(::ImageComponent) {
                            htmlClass = "backdrop"
                            sizes = "100vw"
                            src = show.backdrop
                        }

                        +component(::ImageComponent) {
                            htmlClass = "poster"
                            sizes = "200px"
                            src = show.poster
                            noFallback = true
                        }
                    }

                    main({ htmlClass = "content" }) {
                        h1 { +show.title }

                        if (groups.isNotEmpty()) {
                            p {
                                label({ htmlClass = "view" }) {
                                    span { +"Select Episode Order" }
                                    select({ name = "view" }) {
                                        option({
                                            value = ""
                                            selected = viewGroup == null
                                        }) {
                                            +"Default"
                                        }

                                        for (group in groups) {
                                            option({
                                                value = group.id.toString()
                                                selected = group.id == viewGroup?.id
                                            }) {
                                                +(group.title ?: "${group.id}")
                                            }
                                        }

                                        on("change") { (event) ->
                                            val id = event["target"]["value"]
                                            val url = jsFormat("?view=", "", values = listOf(id))

                                            emit(window.navigation.navigate(url))
                                        }
                                    }
                                }
                            }
                        }

                        when (val desc = viewGroup?.description) {
                            null -> Unit
                            else -> {
                                p { +desc }
                            }
                        }

                        when (val description = show.description) {
                            null -> {}
                            else -> {
                                p { +description }
                            }
                        }

                        h2 { +"Seasons" }

                        +component(::MediaListComponent) {
                            this.items = items
                            this.mode =
                                if (viewGroup != null)
                                    MediaListMode.LIST_COMPACT
                                else
                                    MediaListMode.GRID_POSTER
                        }
                    }
                }
            }

            style {
                globalStyle()

                define(".banner") {
                    display = CssDisplay.BLOCK
                    position = "relative"
                    width = "100%"

                    define(".backdrop") {
                        display = CssDisplay.BLOCK

                        width = "100%"
                        height = "400px"

                        objectFit = "cover"
                    }

                    define(".poster") {
                        display = CssDisplay.BLOCK

                        position = "absolute"
                        bottom = "0"
                        left = "100px"

                        transform = "translateY(50%)"

                        width = "200px"
                        height = "300px"

                        objectFit = "cover"
                    }
                }

                define("label.view") {
                    display = CssDisplay.INLINE_FLEX
                    flexDirection = CssFlexDirection.ROW
                    flexWrap = CssFlexWrap.NOWRAP
                    alignItems = CssAlignItems.CENTER
                    justifyContent = CssJustifyContent.FLEX_START

                    gap = "var(--space-m)"

                    define("> span") {
                        flexShrink = "0"
                    }

                    define("> select") {
                        flexGrow = "0"
                        width = "100%"
                    }
                }

                define("main.content") {
                    marginLeft = "300px"
                }

                define("@media (max-width: 719px)") {
                    define(".banner") {
                        define(".poster") {
                            display = CssDisplay.NONE
                        }
                    }

                    define("label.view") {
                        flexDirection = CssFlexDirection.COLUMN
                        alignItems = CssAlignItems.FLEX_START
                    }

                    define("main.content") {
                        marginLeft = "0"
                    }
                }
            }
        }.cache()
    }

    @Get("/season/[id]", "text/html")
    fun getSeasonDetailPage(
        @PathParameter id: Uuid,
    ): Result {
        val season = sharedDb { Season.findById(id) }
            ?: throw NotFoundSignal()

        val show = sharedDb { season.show }
        val episodes = sharedDb { season.episodes.toList() }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("${show.title} - ${season.title} | Shows")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/show" to "Shows",
                            "/show/${show.id}" to show.title,
                        )
                    }

                    main {
                        section({ htmlClass = "header" }) {
                            +component(::ImageComponent) {
                                htmlClass = "poster"
                                sizes = "(max-width:  768px) 100vw, 30vw"
                                src = season.poster
                                noFallback = true
                            }

                            div {
                                h1 { +season.title }

                                when (val description = season.description) {
                                    null -> {}
                                    else -> {
                                        p { +description }
                                    }
                                }

                                p {
                                    button({ type = HtmlButtonElementType.BUTTON }) {
                                        +"Play all"

                                        on("click") {
                                            emitPlayback(
                                                "season",
                                                false,
                                                season.id.value,
                                                season.title,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        h2 { +"Episodes" }

                        +component(::MediaListComponent) {
                            items = episodes.map {
                                MediaListItem(
                                    href = "/episode/${it.id}",
                                    title = "Ep. ${it.index}: ${it.title}",
                                    description = it.description,
                                    thumbnail = { htmlClass, sizes ->
                                        +component(::ImageComponent) {
                                            this.htmlClass = htmlClass
                                            this.sizes = sizes
                                            this.src = it.still
                                        }
                                    },
                                )
                            }
                            mode = MediaListMode.LIST
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("section.header") {
                    display = CssDisplay.FLEX
                    flexDirection = CssFlexDirection.ROW
                    flexWrap = CssFlexWrap.NOWRAP
                    gap = "var(--space-l)"

                    marginBottom = "var(--space-l)"

                    define(".poster") {
                        width = "30vw"
                        height = "auto"
                        maxHeight = "400px"

                        objectFit = "contain"

                        flexShrink = "0"
                    }
                }

                define("@media (max-width: 719px)") {
                    define("section.header") {
                        flexDirection = CssFlexDirection.COLUMN
                        flexWrap = CssFlexWrap.NOWRAP

                        define(".poster") {
                            width = "100%"
                        }
                    }
                }
            }
        }.cache()
    }

    @Get("/group/[id]", "text/html")
    fun getGroupDetailPage(
        @PathParameter id: Uuid,
    ): Result {
        val group = sharedDb { Group.findById(id) }
            ?: throw NotFoundSignal()

        val show = sharedDb { group.parent.show }
        val parent = sharedDb { group.parent }
        val episodes = sharedDb { group.episodes.toList() }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("${show.title} - ${group.title} | Shows")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/show" to "Shows",
                            "/show/${show.id}?view=${parent.id}" to show.title,
                        )
                    }

                    main {
                        section({ htmlClass = "header" }) {
                            div {
                                h1 { +(group.title ?: "${group.id}") }

                                p {
                                    button({ type = HtmlButtonElementType.BUTTON }) {
                                        +"Play all"

                                        on("click") {
                                            emitPlayback(
                                                "group",
                                                false,
                                                group.id.value,
                                                group.title ?: "${group.id}",
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        h2 { +"Episodes" }

                        +component(::MediaListComponent) {
                            items = episodes.mapIndexed { index, it ->
                                MediaListItem(
                                    href = "/episode/${it.id}",
                                    title = "Ep. ${index + 1}: ${it.title}",
                                    description = it.description,
                                    thumbnail = { htmlClass, sizes ->
                                        +component(::ImageComponent) {
                                            this.htmlClass = htmlClass
                                            this.sizes = sizes
                                            this.src = it.still
                                        }
                                    },
                                )
                            }
                            mode = MediaListMode.LIST
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("section.header") {
                    display = CssDisplay.FLEX
                    flexDirection = CssFlexDirection.ROW
                    flexWrap = CssFlexWrap.NOWRAP
                    gap = "var(--space-l)"

                    marginBottom = "var(--space-l)"
                }

                define("@media (max-width: 719px)") {
                    define("section.header") {
                        flexDirection = CssFlexDirection.COLUMN
                        flexWrap = CssFlexWrap.NOWRAP
                    }
                }
            }
        }.cache()
    }

    @Get("/episode/[id]", "text/html")
    fun getEpisodeDetailPage(
        @PathParameter id: Uuid,
    ): Result {
        val episode = sharedDb { Episode.findById(id) }
            ?: throw NotFoundSignal()

        val season = sharedDb { episode.season }
        val show = sharedDb { season.show }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("${show.title} - ${season.title} - ${episode.title} | Shows")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/show" to "Shows",
                            "/show/${show.id}" to show.title,
                            "/season/${season.id}" to season.title,
                        )
                    }

                    main {
                        section({ htmlClass = "header" }) {
                            +component(::ImageComponent) {
                                htmlClass = "still"
                                sizes = "(max-width:  768px) 100vw, 30vw"
                                src = episode.still
                                noFallback = true
                            }

                            div({ htmlClass = "description" }) {
                                h1 { +episode.title }

                                when (val description = episode.description) {
                                    null -> {}
                                    else -> {
                                        p { +description }
                                    }
                                }

                                p {
                                    button({ type = HtmlButtonElementType.BUTTON }) {
                                        +"Play"

                                        on("click") {
                                            emitPlayback(
                                                "episode",
                                                false,
                                                episode.id.value,
                                                episode.title,
                                                "0/master.m3u8",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("section.header") {
                    display = CssDisplay.FLEX
                    flexDirection = CssFlexDirection.ROW
                    flexWrap = CssFlexWrap.NOWRAP
                    gap = "var(--space-l)"

                    marginBottom = "var(--space-l)"

                    define(".still") {
                        flex = "0 0 auto"

                        width = "30vw"
                        height = "auto"
                        maxHeight = "400px"

                        objectFit = "contain"
                    }

                    define(".description") {
                        flex = "1 1 auto"
                    }
                }

                define("@media (max-width: 719px)") {
                    define("section.header") {
                        flexDirection = CssFlexDirection.COLUMN
                        flexWrap = CssFlexWrap.NOWRAP

                        define(".still") {
                            width = "100%"
                        }
                    }
                }
            }
        }.cache()
    }

    @Get("/other", "text/html")
    context(searchIndex: SearchIndex)
    fun getOtherListPage(
        @QueryParameter query: String? = null,
    ): Result {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            throw PermanentRedirectSignal(ParameterList("location" to "/other"))

        val others = when (decoded) {
            null -> sharedDb {
                Other
                    .all()
                    .orderBy(OtherTable.title to SortOrder.ASC)
                    .toList()
            }

            else -> {
                val ids = searchIndex
                    .search(decoded, MediaType.OTHER)
                    .map { it.id }

                sharedDb {
                    val entities = Other
                        .forIds(ids)
                        .associateBy { it.id.value }

                    ids.mapNotNull { entities[it] }
                }
            }
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Others")
                }

                body {
                    +component(::HeaderComponent) {
                        elements = {
                            form({ htmlClass = "query" }) {
                                input {
                                    type = HtmlInputElementType.SEARCH
                                    name = "query"
                                    placeholder = "Search..."
                                    value = decoded
                                }

                                on("submit") {
                                    emitQuerySubmit()
                                }
                            }
                        }
                    }

                    main {
                        h1 { +"Others" }

                        +component(::MediaListComponent) {
                            items = others.map {
                                MediaListItem(
                                    href = "/other/${it.id}",
                                    title = it.title,
                                )
                            }
                            mode = MediaListMode.LIST_COMPACT
                        }
                    }
                }
            }

            style {
                globalStyle()
            }

            script {
                emitQuerySelection()
            }
        }.cache()
    }

    @Get("/other/[id]", "text/html")
    fun getOtherDetailPage(
        @PathParameter id: Uuid,
    ): Result {
        val other = sharedDb { Other.findById(id) }
            ?: throw NotFoundSignal()

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Others")
                }

                body {
                    +component(::HeaderComponent) {
                        links = listOf(
                            "/other" to "Others",
                        )
                    }

                    main {
                        h1 { +other.title }

                        p {
                            button({ type = HtmlButtonElementType.BUTTON }) {
                                +"Play"

                                on("click") {
                                    emitPlayback(
                                        "other",
                                        false,
                                        other.id.value,
                                        other.title,
                                        "0/master.m3u8",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.cache()
    }

    @Handle(UnauthorizedSignal::class)
    fun handleUnauthorizedSignal(
        request: Request,
        signal: UnauthorizedSignal,
    ): Result {
        val next = when (val target = request.target) {
            is OriginRequestTarget -> target.path
            else -> null
        }

        val location = if (next == null) "/login" else "/login?next=$next"

        return FoundSignal(ParameterList("location" to location)).generate()
    }

    @Handle(NotFoundSignal::class)
    fun handleNotFoundSignal(
        request: Request,
        signal: NotFoundSignal,
    ): Result {
        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Not Found")
                }

                body {
                    main {
                        h1 { +"404" }
                        h2 { +"Not Found" }

                        p { +"The requested resource does not exist." }
                        p { a({ href = "/" }) { +"Dashboard" } }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.nocache(signal.code, signal.text)
    }
}
