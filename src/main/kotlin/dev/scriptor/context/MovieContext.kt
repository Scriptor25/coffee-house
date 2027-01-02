package dev.scriptor.context

import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.search.MediaType
import dev.scriptor.search.SearchIndex
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.SortOrder
import kotlin.io.path.nameWithoutExtension
import kotlin.uuid.Uuid

@Context
class MovieContext {

    fun getMovie(id: Uuid): Movie =
        sharedDb { Movie.findById(id) }
            ?: throw NotFoundSignal()

    fun getMovies(
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Movie> = sharedDb {
        Movie
            .all()
            .orderBy(MovieTable.title to SortOrder.ASC)
            .offset(offset)
            .limit(limit)
            .toList()
    }

    fun getMovies(
        ids: List<Uuid>,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): Map<Uuid, Movie> = sharedDb {
        Movie
            .forIds(ids)
            .offset(offset)
            .limit(limit)
            .associateBy { it.id.value }
    }

    context(index: SearchIndex)
    fun queryMovies(
        text: String,
        offset: Long = 0L,
        limit: Int = Int.MAX_VALUE,
    ): List<Movie> {
        val ids = index
            .search(text, MediaType.MOVIE)
            .map { it.id }

        val entities = getMovies(
            ids,
            offset,
            limit,
        )

        return ids.map(entities::getValue)
    }

    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createMoviePlayback(
        id: Uuid,
        extra: Boolean,
    ): Uuid {
        val movie = getMovie(id)

        val items = sharedDb {
            when {
                extra -> movie.extra.map { media ->
                    PlaybackItem(
                        media.id.value,
                        media.title,
                    )
                }

                else -> movie.items.map { media ->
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
        }

        return playbacks.createPlayback(
            movie.title,
            items,
        )
    }
}
