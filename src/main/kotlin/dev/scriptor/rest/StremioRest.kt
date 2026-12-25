package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.jsonArray
import dev.scriptor.jsonObject
import dev.scriptor.jsonOf
import dev.scriptor.model.metadata.ImageMetadata
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.show.Episode
import dev.scriptor.model.show.Show
import dev.scriptor.model.show.ShowTable
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.security.Jwt
import dev.scriptor.security.JwtHeader
import dev.scriptor.security.JwtPayload
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.Provider
import dev.scriptor.server.UnauthorizedSignal
import dev.scriptor.server.jvm.annotation.Controller
import dev.scriptor.server.jvm.annotation.Get
import dev.scriptor.server.jvm.annotation.PathParameter
import dev.scriptor.server.jvm.annotation.QueryParameter
import dev.scriptor.server.jvm.annotation.RequireAuth
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import java.time.Duration.ofDays
import kotlin.time.Clock
import kotlin.time.toKotlinDuration
import kotlin.uuid.Uuid

private const val STREMIO_AUDIENCE = "coffee-house-stremio"
private const val MOVIE_CATALOG = "coffee-house-movies"
private const val SERIES_CATALOG = "coffee-house-series"

@Controller("/stremio")
class StremioRest {

    @RequireAuth
    @Get("/configure", "application/json")
    context(provider: Provider, principal: Principal)
    fun configure(): dev.scriptor.JsonObjectNode {
        val secret: String = provider["jwt-secret"]
            ?: error("JWT_SECRET must be configured")
        val publicUrl: String = provider["public-url"]
            ?: error("PUBLIC_URL must be configured")

        val now = Clock.System.now()
        val token = Jwt.encode(
            JwtHeader(alg = "HS256"),
            JwtPayload(
                sub = principal.id.toString(),
                aud = STREMIO_AUDIENCE,
                iat = now,
                exp = now + ofDays(365).toKotlinDuration(),
            ),
            secret,
        )

        val manifestUrl = "${publicUrl.trimEnd('/')}/stremio/$token/manifest.json"
        return jsonObject {
            this["manifestUrl"] = jsonOf(manifestUrl)
            this["expiresAt"] = jsonOf((now + ofDays(365).toKotlinDuration()).toString())
        }
    }

    @Get("/[token]/manifest.json", "application/json")
    context(provider: Provider)
    fun manifest(@PathParameter token: String): dev.scriptor.JsonObjectNode {
        authenticate(token, provider)

        return jsonObject {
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
    }

    @Get("/[token]/catalog/[type]/[id].json", "application/json")
    context(provider: Provider)
    fun catalog(
        @PathParameter token: String,
        @PathParameter type: String,
        @PathParameter id: String,
        @QueryParameter skip: Int = 0,
    ): dev.scriptor.JsonObjectNode {
        authenticate(token, provider)

        val metas = sharedDb {
            when {
                type == "movie" && id == MOVIE_CATALOG -> Movie
                    .all()
                    .orderBy(MovieTable.title to SortOrder.ASC)
                    .drop(skip.coerceAtLeast(0))
                    .map(::movieCatalogMeta)

                type == "series" && id == SERIES_CATALOG -> Show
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

    @Get("/[token]/meta/[type]/[id].json", "application/json")
    context(provider: Provider)
    fun meta(
        @PathParameter token: String,
        @PathParameter type: String,
        @PathParameter id: String,
    ): dev.scriptor.JsonObjectNode {
        authenticate(token, provider)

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

    @Get("/[token]/stream/[type]/[id].json", "application/json")
    context(provider: Provider, playbackContext: PlaybackContext)
    fun stream(
        @PathParameter token: String,
        @PathParameter type: String,
        @PathParameter id: String,
    ): dev.scriptor.JsonObjectNode {
        val principal = authenticate(token, provider)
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

        val playbackId = playbackContext.createPlayback(principal.id, name, items)
        val publicUrl: String = provider["public-url"]
            ?: error("PUBLIC_URL must be configured")
        val url = "${publicUrl.trimEnd('/')}/resource/playback/$playbackId/playlist.m3u8"

        return jsonObject {
            this["streams"] = jsonArray {
                add(jsonObject {
                    this["name"] = jsonOf("Coffee House")
                    this["title"] = jsonOf(name)
                    this["url"] = jsonOf(url)
                })
            }
        }
    }

    private fun authenticate(token: String, provider: Provider): Principal {
        val secret: String = provider["jwt-secret"] ?: throw UnauthorizedSignal()
        val jwt = try {
            Jwt.decode(token)
        } catch (_: Throwable) {
            null
        } ?: throw UnauthorizedSignal()

        val now = Clock.System.now()
        if (jwt.header.alg != "HS256" ||
            jwt.signature?.size != 32 ||
            jwt.payload.aud != STREMIO_AUDIENCE ||
            jwt.payload.exp == null ||
            jwt.payload.exp <= now ||
            (jwt.payload.nbf != null && jwt.payload.nbf > now) ||
            !jwt.verify(secret)
        ) {
            throw UnauthorizedSignal()
        }

        val id = try {
            Uuid.parse(jwt.payload.sub ?: throw IllegalArgumentException())
        } catch (_: IllegalArgumentException) {
            throw UnauthorizedSignal()
        }

        val role = if (id == Uuid.NIL) {
            UserRole.ADMIN
        } else {
            sharedDb { User.findById(id)?.role } ?: throw UnauthorizedSignal()
        }

        return Principal(id, setOf(role))
    }

    private fun parseId(value: String, prefix: String): Uuid {
        if (!value.startsWith(prefix)) throw NotFoundSignal()
        return try {
            Uuid.parse(value.removePrefix(prefix))
        } catch (_: IllegalArgumentException) {
            throw NotFoundSignal()
        }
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
