package dev.scriptor.rest

import dev.scriptor.*
import dev.scriptor.component.ImageComponent
import dev.scriptor.component.MediaListComponent
import dev.scriptor.component.MediaListItem
import dev.scriptor.component.MediaListMode
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.model.show.Show
import dev.scriptor.model.show.ShowTable
import dev.scriptor.model.user.User
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchHit
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.*
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.request.OriginRequestTarget
import dev.scriptor.server.request.Request
import dev.scriptor.server.result.Result
import dev.scriptor.server.result.StreamResult
import dev.scriptor.server.result.StringResult
import dev.scriptor.server.security.Principal
import dev.scriptor.ui.Bundle
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.CssBuilder
import dev.scriptor.ui.html.builder.HtmlGenericBuilder
import dev.scriptor.ui.html.builder.HtmlInputElementType
import dev.scriptor.ui.js.JsBlock
import dev.scriptor.ui.js.JsExpression
import dev.scriptor.ui.js.JsIfElse
import dev.scriptor.ui.js.JsNull
import dev.scriptor.ui.js.builder.JsNodeBuilder
import dev.scriptor.ui.js.builder.JsNodesBuilder
import dev.scriptor.ui.js.proxy.HTMLElementProxy
import org.jetbrains.exposed.v1.core.SortOrder
import java.net.URLDecoder
import kotlin.uuid.Uuid

@Controller("/")
class DashboardRest {

    @Get("/favicon.[]", "image/svg+xml")
    fun getFavicon(): Result {
        return resource("favicon.svg")
    }

    @Get("/health")
    fun getHealth(): Unit = throw NoContentSignal()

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
                "cache-control" to "public, max-age=86400, immutable",
            ),
            value = node.toString(),
        )
    }

    @ETag("/", weak = true)
    context(
        provider: Provider,
        principal: Principal,
        searchIndex: SearchIndex,
    )
    fun getDashboardPageETag(@QueryParameter query: String? = null): String? {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            return null

        val defaultUsername: String? = provider["username"]

        val user = sharedDb {
            when (principal.id) {
                Uuid.NIL -> null
                else -> User.findById(principal.id)
                    ?: throw NotFoundSignal()
            }
        }

        return hash {
            add("query")
            add(decoded)

            add("user")
            when (user) {
                null -> {
                    add(Uuid.NIL)
                    add(defaultUsername)
                }

                else -> {
                    add(user.id)
                    add(user.name)
                }
            }

            when (decoded) {
                null -> generateDefaultDashboardETag()
                else -> generateQueryDashboardETag(decoded)
            }
        }
    }

    private fun HashBuilder.generateDefaultDashboardETag() {
        lateinit var movies: List<Movie>
        lateinit var shows: List<Show>
        lateinit var others: List<Other>

        sharedDb {
            movies = Movie
                .all()
                .orderBy(MovieTable.title to SortOrder.ASC)
                .limit(4)
                .toList()

            shows = Show
                .all()
                .orderBy(ShowTable.title to SortOrder.ASC)
                .limit(4)
                .toList()

            others =
                Other
                    .all()
                    .orderBy(OtherTable.title to SortOrder.ASC)
                    .limit(4)
                    .toList()
        }

        add("movies")
        for (movie in movies) {
            add(movie.id)
            add(movie.title)
            add(movie.poster)
        }

        add("shows")
        for (show in shows) {
            add(show.id)
            add(show.title)
            add(show.poster)
        }

        add("others")
        for (other in others) {
            add(other.id)
            add(other.title)
        }
    }

    context(searchIndex: SearchIndex)
    private fun HashBuilder.generateQueryDashboardETag(decoded: String) {
        val hits = searchIndex.search(decoded)
        val entities = sharedDb {
            val movieIds = hits
                .filter { it.type == MediaType.MOVIE }
                .map(SearchHit::id)
            val showIds = hits
                .filter { it.type == MediaType.SHOW }
                .map(SearchHit::id)
            val seasonIds = hits
                .filter { it.type == MediaType.SEASON }
                .map(SearchHit::id)
            val episodeIds = hits
                .filter { it.type == MediaType.EPISODE }
                .map(SearchHit::id)
            val otherIds = hits
                .filter { it.type == MediaType.OTHER }
                .map(SearchHit::id)

            val movies = Movie
                .forIds(movieIds)
                .associateBy { it.id.value }
            val shows = Show
                .forIds(showIds)
                .associateBy { it.id.value }
            val seasons = Season
                .forIds(seasonIds)
                .associateBy { it.id.value }
            val episodes = Episode
                .forIds(episodeIds)
                .associateBy { it.id.value }
            val others = Other
                .forIds(otherIds)
                .associateBy { it.id.value }

            hits.associateWith {
                when (it.type) {
                    MediaType.MOVIE -> movies.getValue(it.id)
                    MediaType.SHOW -> shows.getValue(it.id)
                    MediaType.SEASON -> seasons.getValue(it.id)
                    MediaType.EPISODE -> episodes.getValue(it.id)
                    MediaType.OTHER -> others.getValue(it.id)
                }
            }
        }

        add("entities")
        for ((hit, entity) in entities) {
            add(hit.id)
            add(hit.type)
            add(hit.title)
            add(hit.parentTitle)

            when (entity) {
                is Movie -> {
                    add(entity.id)
                    add(entity.title)
                    add(entity.description)
                    add(entity.poster)
                }

                is Show -> {
                    add(entity.id)
                    add(entity.title)
                    add(entity.description)
                    add(entity.poster)
                }

                is Season -> {
                    add(entity.id)
                    add(entity.title)
                    add(entity.description)
                    add(entity.poster)
                }

                is Episode -> {
                    add(entity.id)
                    add(entity.title)
                    add(entity.description)
                    add(entity.still)
                }

                is Other -> {
                    add(entity.id)
                    add(entity.title)
                }

                else -> error("dead code")
            }
        }
    }

    @RequireAuth
    @Get("/", "text/html")
    context(
        provider: Provider,
        principal: Principal,
        searchIndex: SearchIndex,
    )
    fun getDashboardPage(@QueryParameter query: String? = null): Result {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            throw PermanentRedirectSignal(ParameterList("location" to "/"))

        val defaultUsername: String? = provider["username"]

        val user = sharedDb {
            when (principal.id) {
                Uuid.NIL -> null
                else -> User.findById(principal.id)
                    ?: throw NotFoundSignal()
            }
        }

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
                        h2 {
                            +"Welcome back"

                            when (user) {
                                null -> when (defaultUsername) {
                                    null -> Unit
                                    else -> {
                                        +", "
                                        a({ href = "/user/list" }) { +defaultUsername }
                                    }
                                }

                                else -> {
                                    +", "
                                    a({ href = "/user" }) { +user.name }
                                }
                            }
                        }

                        form({ htmlClass = "query" }) {
                            input {
                                type = HtmlInputElementType.TEXT
                                name = "query"
                                placeholder = "Search..."
                                value = decoded
                            }

                            on("submit") {
                                emitQuerySubmit()
                            }
                        }

                        when (decoded) {
                            null -> renderDefaultDashboard()
                            else -> renderQueryDashboard(decoded)
                        }
                    }
                }
            }

            style {
                globalStyle()

                define("form.query") {
                    marginBottom = "var(--space-l)"
                }

                define("section.section") {
                    marginBottom = "var(--space-xl)"
                }
            }

            script {
                emitQuerySelection(true)
            }
        }.cache()
    }

    context(_: Bundle)
    private fun HtmlGenericBuilder.renderDefaultDashboard() {
        lateinit var movies: List<Movie>
        lateinit var shows: List<Show>
        lateinit var others: List<Other>

        sharedDb {
            movies = Movie
                .all()
                .orderBy(MovieTable.title to SortOrder.ASC)
                .limit(4)
                .toList()

            shows = Show
                .all()
                .orderBy(ShowTable.title to SortOrder.ASC)
                .limit(4)
                .toList()

            others =
                Other
                    .all()
                    .orderBy(OtherTable.title to SortOrder.ASC)
                    .limit(4)
                    .toList()
        }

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

    context(_: Bundle, searchIndex: SearchIndex)
    private fun HtmlGenericBuilder.renderQueryDashboard(decoded: String) {
        val hits = searchIndex.search(decoded)
        val entities = sharedDb {
            val movieIds = hits
                .filter { it.type == MediaType.MOVIE }
                .map(SearchHit::id)
            val showIds = hits
                .filter { it.type == MediaType.SHOW }
                .map(SearchHit::id)
            val seasonIds = hits
                .filter { it.type == MediaType.SEASON }
                .map(SearchHit::id)
            val episodeIds = hits
                .filter { it.type == MediaType.EPISODE }
                .map(SearchHit::id)
            val otherIds = hits
                .filter { it.type == MediaType.OTHER }
                .map(SearchHit::id)

            val movies = Movie
                .forIds(movieIds)
                .associateBy { it.id.value }
            val shows = Show
                .forIds(showIds)
                .associateBy { it.id.value }
            val seasons = Season
                .forIds(seasonIds)
                .associateBy { it.id.value }
            val episodes = Episode
                .forIds(episodeIds)
                .associateBy { it.id.value }
            val others = Other
                .forIds(otherIds)
                .associateBy { it.id.value }

            hits.associateWith {
                when (it.type) {
                    MediaType.MOVIE -> movies.getValue(it.id)
                    MediaType.SHOW -> shows.getValue(it.id)
                    MediaType.SEASON -> seasons.getValue(it.id)
                    MediaType.EPISODE -> episodes.getValue(it.id)
                    MediaType.OTHER -> others.getValue(it.id)
                }
            }
        }

        +component(::MediaListComponent) {
            items = entities.map { (hit, entity) ->
                when (entity) {
                    is Movie -> MediaListItem(
                        href = "/movie/${entity.id}",
                        title = entity.title,
                        description = entity.description,
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                                this.src = entity.poster
                            }
                        },
                    )

                    is Show -> MediaListItem(
                        href = "/show/${entity.id}",
                        title = entity.title,
                        description = entity.description,
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                                this.src = entity.poster
                            }
                        },
                    )

                    is Season -> MediaListItem(
                        href = "/season/${entity.id}",
                        title = "${hit.parentTitle} - ${entity.title}",
                        description = entity.description,
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                                this.src = entity.poster
                            }
                        },
                    )

                    is Episode -> MediaListItem(
                        href = "/episode/${entity.id}",
                        title = "${hit.parentTitle} - ${entity.title}",
                        description = entity.description,
                        thumbnail = { htmlClass, sizes ->
                            +component(::ImageComponent) {
                                this.htmlClass = htmlClass
                                this.sizes = sizes
                                this.src = entity.still
                            }
                        },
                    )

                    is Other -> MediaListItem(
                        href = "/other/${entity.id}",
                        title = entity.title,
                    )

                    else -> error("dead code")
                }
            }
            mode = MediaListMode.LIST
        }
    }

    @Handle(UnauthorizedSignal::class)
    fun handleUnauthorizedSignal(
        request: Request,
        signal: UnauthorizedSignal,
    ): Result {
        val pathname = when (val target = request.target) {
            is OriginRequestTarget -> target.path
            else -> null
        }

        val location = if (pathname == null) "/login" else "/login?next=$pathname"

        return FoundSignal(
            headers = ParameterList("location" to location),
        ).generate()
    }

    @Handle(NotFoundSignal::class)
    fun handleNotFoundSignal(
        request: Request,
        signal: NotFoundSignal,
    ): Result {
        val pathname = when (val target = request.target) {
            is OriginRequestTarget -> target.path
            else -> null
        }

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

                        p { +"The requested resource '$pathname' does not exist." }
                        p { a({ href = "/" }) { +"Dashboard" } }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.cache(signal.code, signal.text)
    }

    @Handle(ForbiddenSignal::class)
    fun handleForbiddenSignal(
        request: Request,
        signal: ForbiddenSignal,
    ): Result {
        val pathname = when (val target = request.target) {
            is OriginRequestTarget -> target.path
            else -> null
        }

        return bundle {
            html {
                head {
                    meta(charset = "utf-8")
                    meta(name = "viewport", content = "width=device-width, initial-scale=1.0")
                    link(rel = "manifest", href = "/manifest.json")
                    title("Forbidden")
                }

                body {
                    main {
                        h1 { +"403" }
                        h2 { +"Forbidden" }

                        p { +"The requested resource '$pathname' is not accessible to the current user." }
                        p { a({ href = "/" }) { +"Dashboard" } }
                    }
                }
            }

            style {
                globalStyle()
            }
        }.cache(signal.code, signal.text)
    }
}

fun resource(name: String): Result {
    val stream = ClassLoader.getSystemResourceAsStream(name)
        ?: throw NotFoundSignal()

    val headers = ParameterList(
        "cache-control" to "public, max-age=604800, immutable",
    )

    return StreamResult(
        headers = headers,
        value = stream,
    )
}

fun Bundle.cache(statusCode: Int = 200, statusText: String = "OK"): Result =
    StringResult(
        statusCode = statusCode,
        statusText = statusText,
        contentType = "text/html",
        headers = ParameterList(
            "cache-control" to "private, no-cache",
        ),
        value = toString(),
    )

fun CssBuilder<*>.globalStyle() {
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
        margin = "0 0 var(--space-m) 0"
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

fun JsNodeBuilder<*>.emitQuerySubmit() {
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

fun JsNodeBuilder<*>.jsIfOptionalElse(
    condition: JsExpression,
    thenBlock: JsNodesBuilder.() -> Unit,
    elseBlock: (JsNodesBuilder.() -> Unit)?,
) {
    val thenNodes = JsNodesBuilder().apply(thenBlock).build()
    val elseNodes = elseBlock?.let { JsNodesBuilder().apply(it).build() }

    emit(
        JsIfElse(
            condition,
            JsBlock(thenNodes),
            elseNodes?.let { JsBlock(it) },
        )
    )
}

fun JsNodeBuilder<*>.emitQuerySelection(initial: Boolean = false) {
    val input = jsConst("input", document.querySelector("input[name=\"query\"]"))
    val inputElement = HTMLElementProxy(input)

    val selection = jsConst("selection", window.sessionStorage.getItem("query.selection"))

    jsIfOptionalElse(
        selection sne JsNull,
        thenBlock = {
            emit(window.sessionStorage.removeItem("query.selection"))

            val parsed = jsConst("parsed", json.parse(selection))

            val start = parsed["start"]
            val end = parsed["end"]
            val direction = parsed["direction"]

            emit(inputElement.focus())
            emit(input["setSelectionRange"](start, end, direction))
        },
        elseBlock = when {
            initial -> ({ emit(inputElement.focus()) })
            else -> null
        },
    )
}

fun JsNodeBuilder<*>.emitPlayback(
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
