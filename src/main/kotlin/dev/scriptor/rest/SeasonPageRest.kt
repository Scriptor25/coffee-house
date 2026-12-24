package dev.scriptor.rest

import dev.scriptor.component.*
import dev.scriptor.hash
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Season
import dev.scriptor.model.show.Show
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.sharedDb
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.css.builder.CssDisplay
import dev.scriptor.ui.css.builder.CssFlexDirection
import dev.scriptor.ui.css.builder.CssFlexWrap
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/season")
class SeasonPageRest {

    @ETag("/[id]", weak = true)
    fun getSeasonDetailPageETag(@PathParameter id: Uuid): String {
        lateinit var season: Season
        lateinit var show: Show
        lateinit var episodes: List<Episode>

        sharedDb {
            season = Season.findById(id)
                ?: throw NotFoundSignal()

            show = season.show
            episodes = season.episodes.toList()
        }

        return hash {
            add("season")
            add(season.id)
            add(season.title)
            add(season.description)
            add(season.poster)

            add("show")
            add(show.id)
            add(show.title)

            add("episodes")
            for (episode in episodes) {
                add(episode.id)
                add(episode.index)
                add(episode.title)
                add(episode.description)
                add(episode.still)
            }
        }
    }

    @Get("/[id]", "text/html")
    fun getSeasonDetailPage(@PathParameter id: Uuid): Result {
        lateinit var season: Season
        lateinit var show: Show
        lateinit var episodes: List<Episode>

        sharedDb {
            season = Season.findById(id)
                ?: throw NotFoundSignal()

            show = season.show
            episodes = season.episodes.toList()
        }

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
}
