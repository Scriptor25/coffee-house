package dev.scriptor.rest

import dev.scriptor.component.HeaderComponent
import dev.scriptor.component.ImageComponent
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
@Controller("/episode")
class EpisodePageRest {

    @ETag("/[id]", weak = true)
    fun getEpisodeDetailPageETag(@PathParameter id: Uuid): String {
        lateinit var episode: Episode
        lateinit var season: Season
        lateinit var show: Show

        sharedDb {
            episode = Episode.findById(id)
                ?: throw NotFoundSignal()

            season = episode.season
            show = season.show
        }

        return hash {
            add("episode")
            add(episode.id)
            add(episode.title)
            add(episode.description)
            add(episode.still)

            add("season")
            add(season.id)
            add(season.title)

            add("show")
            add(show.id)
            add(show.title)
        }
    }

    @Get("/[id]", "text/html")
    fun getEpisodeDetailPage(@PathParameter id: Uuid): Result {
        lateinit var episode: Episode
        lateinit var season: Season
        lateinit var show: Show

        sharedDb {
            episode = Episode.findById(id)
                ?: throw NotFoundSignal()

            season = episode.season
            show = season.show
        }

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
}
