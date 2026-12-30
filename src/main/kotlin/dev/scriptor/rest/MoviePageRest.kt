package dev.scriptor.rest

import dev.scriptor.component.*
import dev.scriptor.hash
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.ParameterList
import dev.scriptor.server.PermanentRedirectSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.sharedDb
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.CssDisplay
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlInputElementType
import org.jetbrains.exposed.v1.core.SortOrder
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/movie")
class MoviePageRest {

    @ETag("/", weak = true)
    context(searchIndex: SearchIndex)
    fun getMovieListPageETag(@QueryParameter query: String? = null): String? {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            return null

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

        return hash {
            add("query")
            add(decoded)

            add("movies")
            for (movie in movies) {
                add(movie.id)
                add(movie.title)
                add(movie.poster)
            }
        }
    }

    @Get("/", "text/html")
    context(searchIndex: SearchIndex)
    fun getMovieListPage(@QueryParameter query: String? = null): Result {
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

    @ETag("/[id]", weak = true)
    fun getMovieDetailPageETag(@PathParameter id: Uuid): String {
        lateinit var movie: Movie
        var hasItems = false
        var hasExtra = false

        sharedDb {
            movie = Movie.findById(id)
                ?: throw NotFoundSignal()

            hasItems = movie.items.isNotEmpty()
            hasExtra = movie.extra.isNotEmpty()
        }

        return hash {
            add("movie")
            add(movie.id)
            add(movie.title)
            add(movie.description)
            add(movie.backdrop)
            add(movie.poster)

            add("items")
            add(hasItems)

            add("extra")
            add(hasExtra)
        }
    }

    @Get("/[id]", "text/html")
    fun getMovieDetailPage(@PathParameter id: Uuid): Result {
        lateinit var movie: Movie
        var hasItems = false
        var hasExtra = false

        sharedDb {
            movie = Movie.findById(id)
                ?: throw NotFoundSignal()

            hasItems = movie.items.isNotEmpty()
            hasExtra = movie.extra.isNotEmpty()
        }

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
                            eager = true
                        }

                        +component(::ImageComponent) {
                            htmlClass = "poster"
                            sizes = "200px"
                            src = movie.poster
                            noFallback = true
                            eager = true
                        }
                    }

                    main({ htmlClass = "content" }) {
                        h1 { +movie.title }

                        movie.description?.let(::raw)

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
}
