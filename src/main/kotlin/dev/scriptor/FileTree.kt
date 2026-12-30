package dev.scriptor

import java.nio.file.FileVisitResult
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.io.path.*

data class MovieNode(
    val path: Path,
    val metadata: Path?,
    val items: List<Path>,
    val extra: List<Path>,
)

data class EpisodeNode(
    val path: Path,
    val metadata: Path?,
)

data class SeasonNode(
    val path: Path,
    val metadata: Path?,
    val episodes: List<EpisodeNode>,
)

data class ShowNode(
    val path: Path,
    val metadata: Path?,
    val seasons: List<SeasonNode>,
)

data class OtherNode(
    val path: Path,
    val metadata: Path?,
)

data class Nodes(
    val movies: List<MovieNode>,
    val shows: List<ShowNode>,
    val others: List<OtherNode>,
) {
    val paths: List<Path>
        get() = buildList {
            this += movies.flatMap { movie -> movie.items + movie.extra }
            this += shows.flatMap { show -> show.seasons.flatMap { season -> season.episodes.map(EpisodeNode::path) } }
            this += others.map(OtherNode::path)
        }
}

fun walkFileTree(log: Logger, root: Path): Nodes {
    var moviesPath: Path? = null
    var moviePath: Path? = null
    var extraPath: Path? = null

    var showsPath: Path? = null
    var showPath: Path? = null
    var seasonPath: Path? = null

    lateinit var movieNode: MovieNode
    lateinit var movieItems: MutableList<Path>
    lateinit var movieExtra: MutableList<Path>

    lateinit var showNode: ShowNode
    lateinit var showSeasons: MutableList<SeasonNode>
    lateinit var seasonNode: SeasonNode
    lateinit var seasonEpisodes: MutableList<EpisodeNode>

    val movies = mutableListOf<MovieNode>()
    val shows = mutableListOf<ShowNode>()
    val others = mutableListOf<OtherNode>()

    root.visitFileTree(followLinks = true) {
        onPreVisitDirectory { directory, _ ->
            when {
                directory.name.startsWith('.') -> FileVisitResult.SKIP_SUBTREE

                moviesPath != null -> when {
                    moviePath == null -> {
                        val metadata = directory / "metadata.json"

                        moviePath = directory
                        movieItems = mutableListOf()
                        movieExtra = mutableListOf()
                        movieNode = MovieNode(
                            directory,
                            metadata.takeIf(Path::exists),
                            movieItems,
                            movieExtra,
                        )
                        FileVisitResult.CONTINUE
                    }

                    extraPath == null -> {
                        extraPath = directory
                        FileVisitResult.CONTINUE
                    }

                    else -> FileVisitResult.CONTINUE
                }

                showsPath != null -> when {
                    showPath == null -> {
                        val metadata = directory / "metadata.json"

                        showPath = directory
                        showSeasons = mutableListOf()
                        showNode = ShowNode(
                            directory,
                            metadata.takeIf(Path::exists),
                            showSeasons,
                        )
                        FileVisitResult.CONTINUE
                    }

                    seasonPath == null -> {
                        val metadata = directory / "metadata.json"

                        seasonPath = directory
                        seasonEpisodes = mutableListOf()
                        seasonNode = SeasonNode(
                            directory,
                            metadata.takeIf(Path::exists),
                            seasonEpisodes,
                        )
                        FileVisitResult.CONTINUE
                    }

                    else -> FileVisitResult.CONTINUE
                }

                directory.name.equals("movies", true) -> {
                    moviesPath = directory
                    FileVisitResult.CONTINUE
                }

                directory.name.equals("shows", true) -> {
                    showsPath = directory
                    FileVisitResult.CONTINUE
                }

                else -> FileVisitResult.CONTINUE
            }
        }

        onPostVisitDirectory { directory, exception ->
            if (exception != null) {
                log.warning("error when visiting directory $directory: ${exception.stackTraceToString()}")
            }

            when (directory) {
                moviesPath -> moviesPath = null

                moviePath -> {
                    movies.add(movieNode)
                    moviePath = null
                }

                extraPath -> extraPath = null

                showsPath -> showsPath = null

                showPath -> {
                    shows.add(showNode)
                    showPath = null
                }

                seasonPath -> {
                    showSeasons.add(seasonNode)
                    seasonPath = null
                }

                else -> Unit
            }

            FileVisitResult.CONTINUE
        }

        onVisitFile { file, _ ->
            when {
                file.name.startsWith('.') -> FileVisitResult.CONTINUE
                file.extension == "json" -> Unit

                extraPath != null -> movieExtra.add(file)
                moviePath != null -> movieItems.add(file)

                seasonPath != null -> {
                    val metadata = file.parent / (file.nameWithoutExtension + ".json")

                    seasonEpisodes += EpisodeNode(
                        file,
                        metadata.takeIf(Path::exists),
                    )
                }

                else -> {
                    val metadata = file.parent / (file.nameWithoutExtension + ".json")

                    others += OtherNode(
                        file,
                        metadata.takeIf(Path::exists),
                    )
                }
            }

            FileVisitResult.CONTINUE
        }

        onVisitFileFailed { file, exception ->
            log.warning("error when visiting file $file: ${exception.stackTraceToString()}")

            FileVisitResult.CONTINUE
        }
    }

    return Nodes(
        movies,
        shows,
        others,
    )
}
