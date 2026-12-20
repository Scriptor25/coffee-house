package dev.scriptor

import dev.scriptor.context.TmdbContext
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.MediaTable
import dev.scriptor.model.movie.ImageData
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieMediaTable
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.show.*
import dev.scriptor.server.Provider
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import java.nio.file.Path
import kotlin.io.path.name

enum class TmdbImageType {
    BACKDROP,
    LOGO,
    POSTER,
    PROFILE,
    STILL,
}

fun buildTmdbImages(
    configuration: TmdbContext.Configuration?,
    type: TmdbImageType,
    path: String,
): List<ImageData> {
    if (configuration?.images == null)
        return emptyList()

    val base = configuration.images.secureBaseUrl
        ?: return emptyList()

    val sizes = when (type) {
        TmdbImageType.BACKDROP -> configuration.images.backdropSizes
        TmdbImageType.LOGO -> configuration.images.logoSizes
        TmdbImageType.POSTER -> configuration.images.posterSizes
        TmdbImageType.PROFILE -> configuration.images.profileSizes
        TmdbImageType.STILL -> configuration.images.stillSizes
    }

    return sizes.map {
        val url = "$base$it$path"
        val width = when (it) {
            "original" -> -1
            else -> it.slice(1 until it.length).toInt()
        }

        ImageData(url, width)
    }
}

val TMDB_ID_REGEX = """^[^\[]*\[tmdbid-(\d+)].*$""".toRegex()
val SEASON_NUMBER_REGEX = """^.*(\d{1,2}).*$""".toRegex()
val EPISODE_NUMBER_REGEX = """^.*[Ss](\d{1,2})[Ee](\d{1,2}).*$""".toRegex()

context(_: Provider)
fun getMovieMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    node: MovieNode,
    locale: String?,
): Movie {
    val movie = when (val entity = sharedDb {
        Movie
            .find(MovieTable.path eq node.path)
            .singleOrNull()
    }) {
        null -> {
            val match = TMDB_ID_REGEX.matchEntire(node.path.name)
            val movieId = match?.let { it.groupValues[1].toInt() }

            val translations = when (movieId) {
                null -> null
                else -> context.getMovieTranslations(movieId)?.translations
            } ?: emptyList()

            val translation = translations.find {
                it.iso6391 == locale || it.iso31661 == locale || "${it.iso6391}-${it.iso31661}" == locale
            } ?: translations.firstOrNull()

            val language = when (translation) {
                null -> null
                else -> "${translation.iso6391}-${translation.iso31661}"
            }

            val details = when (movieId) {
                null -> null
                else -> context.getMovieDetails(movieId, language)
            }

            sharedDb {
                Movie.new {
                    this.path = node.path

                    when (details) {
                        null -> {
                            this.tmdbId = null
                            this.title = node.path.name
                            this.description = null
                            this.poster = emptyList()
                            this.backdrop = emptyList()
                        }

                        else -> {
                            this.tmdbId = details.id
                            this.title = details.title ?: node.path.name
                            this.description = details.overview
                            this.poster = when (val path = details.posterPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                            }
                            this.backdrop = when (val path = details.backdropPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.BACKDROP, path)
                            }
                        }
                    }
                }
            }
        }

        else -> entity
    }

    sharedDb {
        val items = node.items
            .flatMap { Media.find(MediaTable.path eq it).toList() }
            .filter { it !in movie.items }
        val extra = node.extra
            .flatMap { Media.find(MediaTable.path eq it).toList() }
            .filter { it !in movie.extra }

        MovieMediaTable.batchInsert(items) { media ->
            this[MovieMediaTable.movie] = movie.id
            this[MovieMediaTable.media] = media.id
            this[MovieMediaTable.extra] = false
        }
        MovieMediaTable.batchInsert(extra) { media ->
            this[MovieMediaTable.movie] = movie.id
            this[MovieMediaTable.media] = media.id
            this[MovieMediaTable.extra] = true
        }
    }

    return movie
}

context(_: Provider)
fun getEpisodeMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    show: Show,
    season: Season,
    index: Int,
    path: Path,
    locale: String?,
): Episode {
    val episode = when (val entity = sharedDb {
        Episode
            .find(EpisodeTable.path eq path)
            .singleOrNull()
    }) {
        null -> {
            val showId = show.tmdbId

            val match = EPISODE_NUMBER_REGEX.matchEntire(path.name)
            val seasonNumber = match?.let { it.groupValues[1].toInt() }
            val episodeNumber = match?.let { it.groupValues[2].toInt() }

            val translations = when {
                showId == null || seasonNumber == null || episodeNumber == null -> null
                else -> context.getEpisodeTranslations(showId, seasonNumber, episodeNumber)?.translations
            } ?: emptyList()

            val translation = translations.find {
                it.iso6391 == locale || it.iso31661 == locale || "${it.iso6391}-${it.iso31661}" == locale
            } ?: translations.firstOrNull()

            val language = when (translation) {
                null -> null
                else -> "${translation.iso6391}-${translation.iso31661}"
            }

            val details = when {
                showId == null || seasonNumber == null || episodeNumber == null -> null
                else -> context.getEpisodeDetails(showId, seasonNumber, episodeNumber, language)
            }

            sharedDb {
                Episode.new {
                    this.path = path
                    this.season = season
                    this.media = Media.find(MediaTable.path eq path).first()

                    when (details) {
                        null -> {
                            this.index = episodeNumber ?: index
                            this.title = media.title
                            this.description = null
                            this.still = emptyList()
                        }

                        else -> {
                            this.index = details.episodeNumber ?: episodeNumber ?: index
                            this.title = details.name ?: media.title
                            this.description = details.overview
                            this.still = when (val path = details.stillPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.STILL, path)
                            }
                        }
                    }
                }
            }
        }

        else -> entity
    }

    return episode
}

context(_: Provider)
fun getSeasonMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    show: Show,
    index: Int,
    node: SeasonNode,
    locale: String?,
): Season {
    val season = when (val entity = sharedDb {
        Season
            .find(SeasonTable.path eq node.path)
            .singleOrNull()
    }) {
        null -> {
            val showId = show.tmdbId

            val match = SEASON_NUMBER_REGEX.matchEntire(node.path.name)
            val seasonNumber = match?.let { it.groupValues[1].toInt() }

            val translations = when {
                showId == null || seasonNumber == null -> null
                else -> context.getSeasonTranslations(showId, seasonNumber)?.translations
            } ?: emptyList()

            val translation = translations.find {
                it.iso6391 == locale || it.iso31661 == locale || "${it.iso6391}-${it.iso31661}" == locale
            } ?: translations.firstOrNull()

            val language = when (translation) {
                null -> null
                else -> "${translation.iso6391}-${translation.iso31661}"
            }

            val details = when {
                showId == null || seasonNumber == null -> null
                else -> context.getSeasonDetails(showId, seasonNumber, language)
            }

            sharedDb {
                Season.new {
                    this.path = node.path
                    this.show = show

                    when (details) {
                        null -> {
                            this.index = seasonNumber ?: index
                            this.title = node.path.name
                            this.description = null
                            this.poster = emptyList()
                        }

                        else -> {
                            this.index = details.seasonNumber ?: seasonNumber ?: index
                            this.title = details.name ?: node.path.name
                            this.description = details.overview
                            this.poster = when (val path = details.posterPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                            }
                        }
                    }
                }
            }
        }

        else -> entity
    }

    for ((index, path) in node.episodes.withIndex()) {
        getEpisodeMetadata(
            context,
            configuration,
            show,
            season,
            index,
            path,
            locale,
        )
    }

    return season
}

context(_: Provider)
fun getShowMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    node: ShowNode,
    locale: String?,
): Show {
    val show = when (val entity = sharedDb {
        Show
            .find(ShowTable.path eq node.path)
            .firstOrNull()
    }) {
        null -> {
            val match = TMDB_ID_REGEX.matchEntire(node.path.name)
            val showId = match?.let { it.groupValues[1].toInt() }

            val translations = when (showId) {
                null -> null
                else -> context.getShowTranslations(showId)?.translations
            } ?: emptyList()

            val translation = translations.find {
                it.iso6391 == locale || it.iso31661 == locale || "${it.iso6391}-${it.iso31661}" == locale
            } ?: translations.firstOrNull()

            val language = when (translation) {
                null -> null
                else -> "${translation.iso6391}-${translation.iso31661}"
            }

            val details = when (showId) {
                null -> null
                else -> context.getShowDetails(showId, language)
            }

            sharedDb {
                Show.new {
                    this.path = node.path

                    when (details) {
                        null -> {
                            this.tmdbId = null
                            this.title = node.path.name
                            this.description = null
                            this.poster = emptyList()
                            this.backdrop = emptyList()
                        }

                        else -> {
                            this.tmdbId = details.id
                            this.title = details.name ?: node.path.name
                            this.description = details.overview
                            this.poster = when (val path = details.posterPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                            }
                            this.backdrop = when (val path = details.backdropPath) {
                                null -> listOf()
                                else -> buildTmdbImages(configuration, TmdbImageType.BACKDROP, path)
                            }
                        }
                    }
                }
            }
        }

        else -> entity
    }

    for ((index, node) in node.seasons.withIndex()) {
        getSeasonMetadata(
            context,
            configuration,
            show,
            index,
            node,
            locale,
        )
    }

    val groups = when (val id = show.tmdbId) {
        null -> null
        else -> context.getShowEpisodeGroups(id)
    }

    if (groups != null) {
        for (result in groups.results) {
            if (result.id == null)
                continue

            val details = context.getEpisodeGroupDetails(result.id)
                ?: continue

            val parent = when (val entity = sharedDb {
                ParentGroup
                    .find(ParentGroupTable.tmdbId eq result.id)
                    .firstOrNull()
            }) {
                null -> sharedDb {
                    ParentGroup.new {
                        this.show = show
                        this.tmdbId = details.id ?: result.id
                        this.title = details.name ?: result.name
                        this.description = details.description ?: result.description
                    }
                }

                else -> entity
            }

            for ((index, group) in details.groups.withIndex()) {
                val child = when (val entity = sharedDb {
                    Group
                        .find(GroupTable.tmdbId eq group.id)
                        .firstOrNull()
                }) {
                    null -> sharedDb {
                        Group.new {
                            this.parent = parent
                            this.tmdbId = group.id
                            this.title = group.name
                            this.index = group.order ?: index
                        }
                    }

                    else -> entity
                }

                sharedDb {
                    val episodes = group.episodes
                        .mapIndexedNotNull { index, ref ->
                            val episode = show.seasons
                                .firstOrNull { it.index == ref.seasonNumber }
                                ?.episodes
                                ?.firstOrNull { it.index == ref.episodeNumber }

                            if (episode != null)
                                episode to (ref.order ?: index)
                            else null
                        }
                        .filter { it.first !in child.episodes }

                    EpisodeGroupTable.batchInsert(episodes) { (episode, index) ->
                        this[EpisodeGroupTable.episode] = episode.id
                        this[EpisodeGroupTable.group] = child.id
                        this[EpisodeGroupTable.index] = index
                    }
                }
            }
        }
    }

    return show
}

fun getOtherMetadata(path: Path): Other {
    when (val other = sharedDb {
        Other
            .find(OtherTable.path eq path)
            .singleOrNull()
    }) {
        null -> Unit
        else -> return other
    }

    val media = sharedDb {
        Media
            .find(MediaTable.path eq path)
            .first()
    }

    return sharedDb {
        Other.new {
            this.media = media
            this.path = path
            this.title = media.title
        }
    }
}

context(provider: Provider)
fun getTmdbMetadata(nodes: Nodes) {
    val locale: String? = provider["locale"]

    val context = TmdbContext()
    val configuration = context.getConfiguration()

    sharedDb {
        Movie.all().filter { it.items.isEmpty() && it.extra.isEmpty() }.forEach { it.delete() }
        Season.all().filter { it.episodes.empty() }.forEach { it.delete() }
        Show.all().filter { it.seasons.empty() }.forEach { it.delete() }
    }

    for (node in nodes.movies) {
        getMovieMetadata(
            context,
            configuration,
            node,
            locale,
        )
    }

    for (node in nodes.shows) {
        getShowMetadata(
            context,
            configuration,
            node,
            locale,
        )
    }

    for (path in nodes.others) {
        getOtherMetadata(path)
    }
}
