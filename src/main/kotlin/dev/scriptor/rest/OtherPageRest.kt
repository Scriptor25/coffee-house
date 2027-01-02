package dev.scriptor.rest

import dev.scriptor.component.HeaderComponent
import dev.scriptor.component.MediaListComponent
import dev.scriptor.component.MediaListItem
import dev.scriptor.component.MediaListMode
import dev.scriptor.context.OtherContext
import dev.scriptor.hash
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.ParameterList
import dev.scriptor.server.PermanentRedirectSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.Result
import dev.scriptor.ui.bundle
import dev.scriptor.ui.component
import dev.scriptor.ui.html.builder.HtmlButtonElementType
import dev.scriptor.ui.html.builder.HtmlInputElementType
import java.net.URLDecoder
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/other")
class OtherPageRest {

    @ETag("/", weak = true)
    context(
        _: SearchIndex,
        others: OtherContext,
    )
    fun getOtherListPageETag(@QueryParameter query: String? = null): String? {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            return null

        val entities = when (decoded) {
            null -> others.getOthers()
            else -> others.queryOthers(decoded)
        }

        return hash {
            add("query")
            add(decoded)

            add("others")
            for (entity in entities) {
                add(entity.id)
                add(entity.title)
            }
        }
    }

    @Get("/", "text/html")
    context(
        _: SearchIndex,
        others: OtherContext,
    )
    fun getOtherListPage(@QueryParameter query: String? = null): Result {
        val decoded = query?.let { URLDecoder.decode(it, Charsets.UTF_8).trim() }
        if (decoded != null && decoded.isEmpty())
            throw PermanentRedirectSignal(ParameterList("location" to "/other"))

        val entities = when (decoded) {
            null -> others.getOthers()
            else -> others.queryOthers(decoded)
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
                        h1 { +"Others" }

                        +component(::MediaListComponent) {
                            items = entities.map { entity ->
                                MediaListItem(
                                    href = "/other/${entity.id}",
                                    title = entity.title,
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

    @ETag("/[id]", weak = true)
    context(others: OtherContext)
    fun getOtherDetailPageETag(@PathParameter id: Uuid): String {
        val other = others.getOther(id)

        return hash {
            add("other")
            add(other.id)
            add(other.title)
        }
    }

    @Get("/[id]", "text/html")
    context(others: OtherContext)
    fun getOtherDetailPage(@PathParameter id: Uuid): Result {
        val other = others.getOther(id)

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
