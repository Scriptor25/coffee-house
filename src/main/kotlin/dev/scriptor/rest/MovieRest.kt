package dev.scriptor.rest

import dev.scriptor.context.MovieContext
import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.UserContext
import dev.scriptor.model.OffsetLimitBody
import dev.scriptor.model.movie.Movie
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.security.Principal
import kotlin.uuid.Uuid

@RequireAuth
@Controller("/resource/movie")
class MovieRest {

    @Get("/[id]", "application/json")
    context(movies: MovieContext)
    fun getMovie(@PathParameter id: Uuid): Movie =
        movies.getMovie(id)

    @Post("/list", "application/json", "application/json")
    context(movies: MovieContext)
    fun getMovieList(@Body body: OffsetLimitBody = OffsetLimitBody()): List<Movie> =
        movies.getMovies(
            body.offset,
            body.limit,
        )

    @Post("/[id]/playback", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        movies: MovieContext,
    )
    fun createMoviePlayback(@PathParameter id: Uuid): Uuid =
        movies.createMoviePlayback(id, false)

    @Post("/[id]/playback/extra", "*/*", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        _: PlaybackContext,
        movies: MovieContext,
    )
    fun createMoviePlaybackExtra(@PathParameter id: Uuid): Uuid =
        movies.createMoviePlayback(id, true)
}
