package dev.scriptor

import dev.scriptor.context.TmdbContext
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.MediaTable
import dev.scriptor.model.metadata.*
import dev.scriptor.model.movie.Movie
import dev.scriptor.model.movie.MovieMediaTable
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.other.Other
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.show.*
import dev.scriptor.server.Provider
import dev.scriptor.ui.dom.escapeText
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import java.nio.file.Path
import kotlin.io.path.div
import kotlin.io.path.name
import kotlin.io.path.readText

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
): List<ImageMetadata> {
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

        ImageMetadata(url, width)
    }
}

val TMDB_ID_REGEX = """^[^\[]*\[tmdbid-(\d+)].*$""".toRegex()
val SEASON_REGEX = """^.*?(\d{1,2})(?:\D.*)?$""".toRegex()
val EPISODE_REGEX = """^.*[Ss](\d{1,2})[Ee](\d{1,2}).*$""".toRegex()

private fun Movie.fill(
    configuration: TmdbContext.Configuration?,
    node: MovieNode,
    metadata: MovieMetadata?,
    details: TmdbContext.MovieDetails?,
) {
    val overrideTitle = metadata?.title
    val overrideDescription = metadata?.description
    val overridePoster = metadata?.poster?.ifEmpty { null }
    val overrideBackdrop = metadata?.backdrop?.ifEmpty { null }

    this.path = node.path

    when (details) {
        null -> {
            this.tmdbId = null
            this.title = overrideTitle ?: node.path.name
            this.description = overrideDescription
            this.poster = overridePoster.orEmpty()
            this.backdrop = overrideBackdrop.orEmpty()
        }

        else -> {
            this.tmdbId = details.id
            this.title = overrideTitle ?: details.title ?: node.path.name
            this.description = overrideDescription ?: details.overview?.let {
                "<p>${escapeText(it, '&', '<', '>')}</p>"
            }
            this.poster = overridePoster
                ?: when (val path = details.posterPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                }
            this.backdrop = overrideBackdrop
                ?: when (val path = details.backdropPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.BACKDROP, path)
                }
        }
    }
}

context(_: Provider)
fun getMovieMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    node: MovieNode,
    locale: String?,
): Movie {
    val metadata = node.metadata?.let { parseJson(it.readText()).deserialize<MovieMetadata>() }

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

    val movie = sharedDb {
        when (val entity = Movie.find(MovieTable.path eq node.path).singleOrNull()) {
            null -> Movie.new {
                fill(
                    configuration,
                    node,
                    metadata,
                    details,
                )
            }

            else -> entity.apply {
                fill(
                    configuration,
                    node,
                    metadata,
                    details,
                )
            }
        }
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

private fun Episode.fill(
    configuration: TmdbContext.Configuration?,
    season: Season,
    index: Int,
    node: EpisodeNode,
    path: Path,
    episodeNumber: Int?,
    metadata: EpisodeMetadata?,
    details: TmdbContext.EpisodeDetails?,
) {
    val overrideTitle = metadata?.title
    val overrideDescription = metadata?.description
    val overrideStill = metadata?.still?.ifEmpty { null }

    this.path = path
    this.season = season

    when (details) {
        null -> {
            this.index = episodeNumber ?: index
            this.title = overrideTitle ?: node.name
            this.description = overrideDescription
            this.still = overrideStill.orEmpty()
        }

        else -> {
            this.index = details.episodeNumber ?: episodeNumber ?: index
            this.title = overrideTitle ?: details.name ?: node.name
            this.description = overrideDescription ?: details.overview?.let {
                "<p>${escapeText(it, '&', '<', '>')}</p>"
            }
            this.still = overrideStill
                ?: when (val path = details.stillPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.STILL, path)
                }
        }
    }
}

context(_: Provider)
fun getEpisodeMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    show: Show,
    season: Season,
    index: Int,
    node: EpisodeNode,
    locale: String?,
): Episode {
    val metadata = node.metadata?.let { parseJson(it.readText()).deserialize<EpisodeMetadata>() }

    val path = season.path / node.name

    val showId = show.tmdbId

    val match = EPISODE_REGEX.matchEntire(node.name)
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

    val episode = sharedDb {
        when (val entity = Episode.find(EpisodeTable.path eq path).singleOrNull()) {
            null ->
                Episode.new {
                    fill(
                        configuration,
                        season,
                        index,
                        node,
                        path,
                        episodeNumber,
                        metadata,
                        details,
                    )
                }

            else -> entity.apply {
                fill(
                    configuration,
                    season,
                    index,
                    node,
                    path,
                    episodeNumber,
                    metadata,
                    details,
                )
            }
        }
    }

    sharedDb {
        val parts = node.parts
            .mapNotNull { Media.find(MediaTable.path eq it).singleOrNull() }
            .filter { it !in episode.parts }

        EpisodeMediaTable.batchInsert(parts) { media ->
            this[EpisodeMediaTable.episode] = episode.id
            this[EpisodeMediaTable.media] = media.id
            this[EpisodeMediaTable.index] = node.parts.indexOf(media.path)
        }
    }

    return episode
}

private fun Season.fill(
    configuration: TmdbContext.Configuration?,
    show: Show,
    index: Int,
    node: SeasonNode,
    seasonNumber: Int?,
    metadata: SeasonMetadata?,
    details: TmdbContext.SeasonDetails?,
) {
    val overrideTitle = metadata?.title
    val overrideDescription = metadata?.description
    val overridePoster = metadata?.poster?.ifEmpty { null }

    this.path = node.path
    this.show = show

    when (details) {
        null -> {
            this.index = seasonNumber ?: index
            this.title = overrideTitle ?: node.path.name
            this.description = overrideDescription
            this.poster = overridePoster.orEmpty()
        }

        else -> {
            this.index = details.seasonNumber ?: seasonNumber ?: index
            this.title = overrideTitle ?: details.name ?: node.path.name
            this.description = overrideDescription ?: details.overview?.let {
                "<p>${escapeText(it, '&', '<', '>')}</p>"
            }
            this.poster = overridePoster
                ?: when (val path = details.posterPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                }
        }
    }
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
    val metadata = node.metadata?.let { parseJson(it.readText()).deserialize<SeasonMetadata>() }

    val showId = show.tmdbId

    val match = SEASON_REGEX.matchEntire(node.path.name)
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

    val season = sharedDb {
        when (val entity = Season.find(SeasonTable.path eq node.path).singleOrNull()) {
            null -> Season.new {
                fill(
                    configuration,
                    show,
                    index,
                    node,
                    seasonNumber,
                    metadata,
                    details,
                )
            }

            else -> entity.apply {
                fill(
                    configuration,
                    show,
                    index,
                    node,
                    seasonNumber,
                    metadata,
                    details,
                )
            }
        }
    }

    for ((index, node) in node.episodes.withIndex()) {
        getEpisodeMetadata(
            context,
            configuration,
            show,
            season,
            index,
            node,
            locale,
        )
    }

    return season
}

private fun Show.fill(
    configuration: TmdbContext.Configuration?,
    node: ShowNode,
    metadata: ShowMetadata?,
    details: TmdbContext.ShowDetails?,
) {
    val overrideTitle = metadata?.title
    val overrideDescription = metadata?.description
    val overridePoster = metadata?.poster?.ifEmpty { null }
    val overrideBackdrop = metadata?.backdrop?.ifEmpty { null }

    this.path = node.path

    when (details) {
        null -> {
            this.tmdbId = null
            this.title = overrideTitle ?: node.path.name
            this.description = overrideDescription
            this.poster = overridePoster.orEmpty()
            this.backdrop = overrideBackdrop.orEmpty()
        }

        else -> {
            this.tmdbId = details.id
            this.title = overrideTitle ?: details.name ?: node.path.name
            this.description = overrideDescription ?: details.overview?.let {
                "<p>${escapeText(it, '&', '<', '>')}</p>"
            }
            this.poster = overridePoster
                ?: when (val path = details.posterPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.POSTER, path)
                }
            this.backdrop = overrideBackdrop
                ?: when (val path = details.backdropPath) {
                    null -> emptyList()
                    else -> buildTmdbImages(configuration, TmdbImageType.BACKDROP, path)
                }
        }
    }
}

private fun ParentGroup.fill(
    show: Show,
    preview: TmdbContext.ShowEpisodeGroup,
    details: TmdbContext.EpisodeGroupDetails,
) {
    this.show = show
    this.tmdbId = details.id ?: preview.id
    this.title = details.name ?: preview.name
    this.description = (details.description ?: preview.description)?.let {
        "<p>${escapeText(it, '&', '<', '>')}</p>"
    }
}

private fun Group.fill(
    index: Int,
    parent: ParentGroup,
    group: TmdbContext.EpisodeGroup,
) {
    this.parent = parent
    this.tmdbId = group.id
    this.title = group.name
    this.index = group.order ?: index
}

context(_: Provider)
fun getShowMetadata(
    context: TmdbContext,
    configuration: TmdbContext.Configuration?,
    node: ShowNode,
    locale: String?,
): Show {
    val metadata = node.metadata?.let { parseJson(it.readText()).deserialize<ShowMetadata>() }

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

    val show = sharedDb {
        when (val entity = Show.find(ShowTable.path eq node.path).firstOrNull()) {
            null -> Show.new {
                fill(
                    configuration,
                    node,
                    metadata,
                    details,
                )
            }

            else -> entity.apply {
                fill(
                    configuration,
                    node,
                    metadata,
                    details,
                )
            }
        }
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

    if (groups == null)
        return show

    for (preview in groups.results) {
        if (preview.id == null)
            continue

        val details = context.getEpisodeGroupDetails(preview.id)
            ?: continue

        val parent = sharedDb {
            when (val entity = ParentGroup.find(ParentGroupTable.tmdbId eq preview.id).firstOrNull()) {
                null -> ParentGroup.new {
                    fill(
                        show,
                        preview,
                        details,
                    )
                }

                else -> entity.apply {
                    fill(
                        show,
                        preview,
                        details,
                    )
                }
            }
        }

        for ((index, group) in details.groups.withIndex()) {
            val child = sharedDb {
                when (val entity = Group.find(GroupTable.tmdbId eq group.id).firstOrNull()) {
                    null -> Group.new {
                        fill(
                            index,
                            parent,
                            group,
                        )
                    }

                    else -> entity.apply {
                        fill(
                            index,
                            parent,
                            group,
                        )
                    }
                }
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

    return show
}

private fun Other.fill(
    node: OtherNode,
    media: Media,
    metadata: OtherMetadata?,
) {
    val overrideTitle = metadata?.title

    this.path = node.path
    this.media = media
    this.title = overrideTitle ?: media.title
}

context(_: Provider)
fun getOtherMetadata(node: OtherNode): Other {
    val metadata = node.metadata?.let { parseJson(it.readText()).deserialize<OtherMetadata>() }

    val other = sharedDb {
        val media = Media.find(MediaTable.path eq node.path).single()

        when (val entity = Other.find(OtherTable.path eq node.path).singleOrNull()) {
            null -> Other.new {
                fill(
                    node,
                    media,
                    metadata,
                )
            }

            else -> entity.apply {
                fill(
                    node,
                    media,
                    metadata,
                )
            }
        }
    }

    return other
}

context(provider: Provider)
fun getTmdbMetadata(nodes: Nodes) {
    val locale: String? = provider["locale"]

    val context = TmdbContext()
    val configuration = context.getConfiguration()

    sharedDb {
        Movie.all().filter { it.items.isEmpty() && it.extra.isEmpty() }.forEach(Movie::delete)
        Season.all().filter { it.episodes.empty() }.forEach(Season::delete)
        Show.all().filter { it.seasons.empty() }.forEach(Show::delete)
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

    for (node in nodes.others) {
        getOtherMetadata(node)
    }
}
