package dev.scriptor.rest

import dev.scriptor.component.*
import dev.scriptor.hash
import dev.scriptor.model.show.ParentGroup
import dev.scriptor.model.show.Show
import dev.scriptor.model.show.ShowTable
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.FoundSignal
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.ParameterList
import dev.scriptor.server.PermanentRedirectSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.sharedDb
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.*
import dev.scriptor.ui.html.builder.HtmlInputElementType
import org.jetbrains.exposed.v1.core.SortOrder
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/show")
class ShowPageRest {

    @ETag("/", weak = true)
    context(searchIndex: SearchIndex)
    fun getShowListPageETag(@QueryParameter query: String? = null): String? {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            return null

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

        return hash {
            add("query")
            add(decoded)

            add("shows")
            for (show in shows) {
                add(show.id)
                add(show.title)
                add(show.poster)
            }
        }
    }

    @Get("/", "text/html")
    context(searchIndex: SearchIndex)
    fun getShowListPage(@QueryParameter query: String? = null): Result {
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
                                    type = HtmlInputElementType.TEXT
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

    @ETag("/[id]", weak = true)
    fun getShowDetailPageETag(
        @PathParameter id: Uuid,
        @QueryParameter view: String? = null,
    ): String? {
        lateinit var show: Show
        lateinit var groups: List<ParentGroup>
        lateinit var items: List<Any?>
        var viewGroup: ParentGroup? = null

        sharedDb {
            show = Show.findById(id)
                ?: throw NotFoundSignal()
            groups = show.groups.toList()

            viewGroup = view
                ?.let(Uuid::parseOrNull)
                ?.let(ParentGroup::findById)

            items = when (val g = viewGroup) {
                null -> {
                    val seasons = show.seasons

                    seasons.flatMap {
                        listOf(
                            it.id,
                            it.title,
                            it.poster,
                        )
                    }
                }

                else -> {
                    val groups = g.groups.filter { !it.episodes.empty() }

                    groups.flatMap {
                        listOf(
                            it.id,
                            it.title,
                        )
                    }
                }
            }
        }

        if (viewGroup == null && view != null)
            return null

        return hash {
            add("show")
            add(show.id)
            add(show.title)
            add(show.description)
            add(show.backdrop)
            add(show.poster)

            add("groups")
            for (group in groups) {
                add(group.id)
                add(group.title)
            }

            add("items")
            for (item in items) {
                add(item)
            }
        }
    }

    @Get("/[id]", "text/html")
    fun getShowDetailPage(
        @PathParameter id: Uuid,
        @QueryParameter view: String? = null,
    ): Result {
        lateinit var show: Show
        lateinit var groups: List<ParentGroup>
        lateinit var items: List<MediaListItem>
        var viewGroup: ParentGroup? = null

        sharedDb {
            show = Show.findById(id)
                ?: throw NotFoundSignal()
            groups = show.groups.toList()

            viewGroup = view
                ?.let(Uuid::parseOrNull)
                ?.let(ParentGroup::findById)

            items = when (val g = viewGroup) {
                null -> {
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

                else -> {
                    val groups = g.groups.filter { !it.episodes.empty() }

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
        }

        if (viewGroup == null && view != null) {
            throw FoundSignal(
                ParameterList(
                    "location" to "/show/$id",
                ),
            )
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
}
