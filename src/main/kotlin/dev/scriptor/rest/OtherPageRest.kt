package dev.scriptor.rest

import dev.scriptor.component.HeaderComponent
import dev.scriptor.component.MediaListComponent
import dev.scriptor.component.MediaListItem
import dev.scriptor.component.MediaListMode
import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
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
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlInputElementType
import org.jetbrains.exposed.v1.core.SortOrder
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/other")
class OtherPageRest {

    @Get("/", "text/html")
    context(searchIndex: SearchIndex)
    fun getOtherListPage(
        @QueryParameter query: String? = null,
    ): dev.scriptor.server.result.Result {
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

    @Get("/[id]", "text/html")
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
}
