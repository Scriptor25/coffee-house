package dev.scriptor.rest

import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.io.path.nameWithoutExtension
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/movie")
class MovieRest {

    @Get("/[id]", "application/json")
    fun getMovie(@PathParameter id: Uuid): Movie {
        return sharedDb { Movie.findById(id) }
            ?: throw NotFoundSignal()
    }

    @Post("/list", "application/json", "application/json")
    fun getMovieList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Movie> {
        return sharedDb {
            Movie
                .all()
                .orderBy(MovieTable.title to SortOrder.ASC)
                .offset(body.offset)
                .limit(body.limit)
                .toList()
        }
    }

    @Post("/[id]/playback", "*/*", "text/plain")
    context(principal: Principal, context: PlaybackContext)
    fun createMoviePlayback(@PathParameter id: Uuid): Uuid {
        val movie = sharedDb { Movie.findById(id) }
            ?: throw NotFoundSignal()

        val items = sharedDb {
            movie.items.map { media ->
                val title = media.path.nameWithoutExtension
                    .substringAfter(movie.path.nameWithoutExtension)
                    .substringAfter('-')
                    .trim()

                PlaybackItem(
                    media.id.value,
                    title,
                )
            }
        }

        return context.createPlayback(
            principal.id,
            movie.title,
            items,
        )
    }

    @Post("/[id]/playback/extra", "*/*", "text/plain")
    context(principal: Principal, context: PlaybackContext)
    fun createMoviePlaybackExtra(@PathParameter id: Uuid): Uuid {
        val movie = sharedDb { Movie.findById(id) }
            ?: throw NotFoundSignal()

        val items = sharedDb {
            movie.extra.map { media ->
                val title = media.path.nameWithoutExtension.trim()

                PlaybackItem(
                    media.id.value,
                    title,
                )
            }
        }

        return context.createPlayback(
            principal.id,
            movie.title,
            items,
        )
    }
}
