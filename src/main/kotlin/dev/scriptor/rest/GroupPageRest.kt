package dev.scriptor.rest

import dev.scriptor.component.*
import dev.scriptor.hash
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Group
import dev.scriptor.model.show.ParentGroup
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
@Controller("/group")
class GroupPageRest {

    @ETag("/[id]", weak = true)
    fun getGroupDetailPageETag(@PathParameter id: Uuid): String {
        lateinit var group: Group
        lateinit var parent: ParentGroup
        lateinit var show: Show
        lateinit var episodes: List<Episode>

        sharedDb {
            group = Group.findById(id)
                ?: throw NotFoundSignal()

            parent = group.parent
            show = parent.show
            episodes = group.episodes.toList()
        }

        return hash {
            add("group")
            add(group.id)
            add(group.title)

            add("parent")
            add(parent.id)

            add("show")
            add(show.id)
            add(show.title)

            add("episodes")
            for (episode in episodes) {
                add(episode.id)
                add(episode.title)
                add(episode.description)
                add(episode.still)
            }
        }
    }

    @Get("/[id]", "text/html")
    fun getGroupDetailPage(@PathParameter id: Uuid): Result {
        lateinit var group: Group
        lateinit var parent: ParentGroup
        lateinit var show: Show
        lateinit var episodes: List<Episode>

        sharedDb {
            group = Group.findById(id)
                ?: throw NotFoundSignal()

            parent = group.parent
            show = parent.show
            episodes = group.episodes.toList()
        }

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
}
