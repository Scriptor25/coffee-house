package dev.scriptor.rest

import dev.scriptor.*
import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.metadata.ImageMetadata
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Show
import dev.scriptor.model.show.ShowTable
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Controller
import dev.scriptor.server.jvm.annotation.Get
import dev.scriptor.server.jvm.annotation.PathParameter
import dev.scriptor.server.jvm.annotation.QueryParameter
import dev.scriptor.server.security.Principal
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.uuid.Uuid

@Controller("/stremio")
class StremioRest {

    private companion object {
        const val MOVIE_CATALOG = "coffee-house-movies"
        const val SERIES_CATALOG = "coffee-house-series"
    }

    @Get("/manifest.json", "application/json")
    fun manifest(): JsonNode = jsonObject {
        this["id"] = jsonOf("dev.scriptor.coffee-house")
        this["version"] = jsonOf("1.0.0")
        this["name"] = jsonOf("Coffee House")
        this["description"] = jsonOf("Browse and stream your Coffee House library.")
        this["resources"] = jsonArray {
            add(jsonOf("catalog"))
            add(jsonOf("meta"))
            add(jsonOf("stream"))
        }
        this["types"] = jsonArray {
            add(jsonOf("movie"))
            add(jsonOf("series"))
        }
        this["idPrefixes"] = jsonArray {
            add(jsonOf("coffee-house:movie:"))
            add(jsonOf("coffee-house:show:"))
            add(jsonOf("coffee-house:episode:"))
        }
        this["catalogs"] = jsonArray {
            add(jsonObject {
                this["type"] = jsonOf("movie")
                this["id"] = jsonOf(MOVIE_CATALOG)
                this["name"] = jsonOf("Movies")
            })
            add(jsonObject {
                this["type"] = jsonOf("series")
                this["id"] = jsonOf(SERIES_CATALOG)
                this["name"] = jsonOf("Series")
            })
        }
    }

    @Get("/catalog/[type]/[id].json", "application/json")
    fun catalog(
        @PathParameter type: String,
        @PathParameter id: String,
        @QueryParameter skip: Int = 0,
    ): JsonNode {
        val metas = sharedDb {
            when (type) {
                "movie" if id == MOVIE_CATALOG -> Movie
                    .all()
                    .orderBy(MovieTable.title to SortOrder.ASC)
                    .drop(skip.coerceAtLeast(0))
                    .map(::movieCatalogMeta)

                "series" if id == SERIES_CATALOG -> Show
                    .all()
                    .orderBy(ShowTable.title to SortOrder.ASC)
                    .drop(skip.coerceAtLeast(0))
                    .map(::showCatalogMeta)

                else -> throw NotFoundSignal()
            }
        }

        return jsonObject {
            this["metas"] = jsonArray {
                metas.forEach { add(it) }
            }
        }
    }

    @Get("/meta/[type]/[id].json", "application/json")
    fun meta(
        @PathParameter type: String,
        @PathParameter id: String,
    ): JsonNode {
        val meta = sharedDb {
            when (type) {
                "movie" -> Movie.findById(parseId(id, "coffee-house:movie:"))
                    ?.let(::movieMeta)

                "series" -> Show.findById(parseId(id, "coffee-house:show:"))
                    ?.let(::showMeta)

                else -> null
            }
        } ?: throw NotFoundSignal()

        return jsonObject { this["meta"] = meta }
    }

    @Get("/stream/[type]/[id].json", "application/json")
    context(principal: Principal, context: PlaybackContext)
    fun stream(
        @PathParameter type: String,
        @PathParameter id: String,
    ): JsonNode {
        val (name, items) = sharedDb {
            when (type) {
                "movie" -> {
                    val movie = Movie.findById(parseId(id, "coffee-house:movie:"))
                        ?: throw NotFoundSignal()
                    movie.title to movie.items.map { PlaybackItem(it.id.value, it.title) }
                }

                "series" -> {
                    val episode = Episode.findById(parseId(id, "coffee-house:episode:"))
                        ?: throw NotFoundSignal()
                    episode.title to listOf(PlaybackItem(episode.media.id.value, episode.title))
                }

                else -> throw NotFoundSignal()
            }
        }

        if (items.isEmpty()) throw NotFoundSignal()

        val token = context.createPlayback(
            principal.id,
            name,
            items,
        )

        return jsonObject {
            this["streams"] = jsonArray {
                add(jsonObject {
                    this["name"] = jsonOf("Coffee House")
                    this["title"] = jsonOf(name)
                    this["url"] = jsonOf("/resource/playback/$token/playlist.m3u8")
                })
            }
        }
    }

    private fun parseId(value: String, prefix: String): Uuid {
        if (!value.startsWith(prefix))
            throw NotFoundSignal()

        return Uuid.parseOrNull(value.removePrefix(prefix))
            ?: throw NotFoundSignal()
    }

    private fun movieCatalogMeta(movie: Movie) = jsonObject {
        this["id"] = jsonOf("coffee-house:movie:${movie.id.value}")
        this["type"] = jsonOf("movie")
        this["name"] = jsonOf(movie.title)
        movie.poster.largestImage()?.let { this["poster"] = jsonOf(it.url) }
        movie.backdrop.largestImage()?.let { this["background"] = jsonOf(it.url) }
    }

    private fun showCatalogMeta(show: Show) = jsonObject {
        this["id"] = jsonOf("coffee-house:show:${show.id.value}")
        this["type"] = jsonOf("series")
        this["name"] = jsonOf(show.title)
        show.poster.largestImage()?.let { this["poster"] = jsonOf(it.url) }
        show.backdrop.largestImage()?.let { this["background"] = jsonOf(it.url) }
    }

    private fun movieMeta(movie: Movie) = jsonObject {
        this["id"] = jsonOf("coffee-house:movie:${movie.id.value}")
        this["type"] = jsonOf("movie")
        this["name"] = jsonOf(movie.title)
        movie.description?.let { this["description"] = jsonOf(it) }
        movie.poster.largestImage()?.let { this["poster"] = jsonOf(it.url) }
        movie.backdrop.largestImage()?.let { this["background"] = jsonOf(it.url) }
    }

    private fun showMeta(show: Show) = jsonObject {
        this["id"] = jsonOf("coffee-house:show:${show.id.value}")
        this["type"] = jsonOf("series")
        this["name"] = jsonOf(show.title)
        show.description?.let { this["description"] = jsonOf(it) }
        show.poster.largestImage()?.let { this["poster"] = jsonOf(it.url) }
        show.backdrop.largestImage()?.let { this["background"] = jsonOf(it.url) }
        this["videos"] = jsonArray {
            show.seasons.forEach { season ->
                season.episodes.forEach { episode ->
                    add(jsonObject {
                        this["id"] = jsonOf("coffee-house:episode:${episode.id.value}")
                        this["title"] = jsonOf(episode.title)
                        this["season"] = jsonOf(season.index)
                        this["episode"] = jsonOf(episode.index)
                        episode.description?.let { this["overview"] = jsonOf(it) }
                        episode.still.largestImage()?.let { this["thumbnail"] = jsonOf(it.url) }
                    })
                }
            }
        }
    }

    private fun List<ImageMetadata>.largestImage(): ImageMetadata? = maxByOrNull { it.width }
}
