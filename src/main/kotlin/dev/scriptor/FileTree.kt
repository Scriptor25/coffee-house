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
    val name: String,
    val parts: List<Path>,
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
            this += shows.flatMap { show -> show.seasons.flatMap { season -> season.episodes.flatMap(EpisodeNode::parts) } }
            this += others.map(OtherNode::path)
        }
}

private class MovieBuilder(
    val path: Path,
    val metadata: Path?,
    val items: MutableList<Path> = mutableListOf(),
    val extra: MutableList<Path> = mutableListOf(),
) {
    fun build() = MovieNode(
        path,
        metadata,
        items,
        extra,
    )
}

private class EpisodeBuilder(
    val name: String,
    val metadata: Path?,
    val parts: MutableList<Pair<Int, Path>> = mutableListOf(),
) {
    fun build() = EpisodeNode(
        name,
        parts.sortedBy { it.first }.map { it.second },
        metadata,
    )
}

private class SeasonBuilder(
    val path: Path,
    val metadata: Path?,
    val episodes: MutableMap<String, EpisodeBuilder> = mutableMapOf(),
) {
    fun build() = SeasonNode(
        path,
        metadata,
        episodes.values.map(EpisodeBuilder::build),
    )
}

private class ShowBuilder(
    val path: Path,
    val metadata: Path?,
    val seasons: MutableList<SeasonBuilder> = mutableListOf(),
) {
    fun build() = ShowNode(
        path,
        metadata,
        seasons.map(SeasonBuilder::build),
    )
}

private val PART_REGEX = """^(.*?)\s+-\s+[Pp]art\s+(\d+)$""".toRegex()

fun walkFileTree(log: Logger, root: Path): Nodes {
    // /
    // +- movies
    // |  +- <movie>
    // |  |  +- metadata.json          -> movie metadata
    // |  |  +- <item>
    // +- shows
    // |  +- <show>
    // |  |  +- metadata.json          -> show metadata
    // |  |  +- <season>
    // |  |  |  +- metadata.json       -> season metadata
    // |  |  |  +- <season>.json       -> episode metadata
    // |  |  |  +- <season>.*          -> episode part 0
    // |  |  |  +- <season> - Part X.* -> episode part X
    // +- <other>.*                    -> other
    // +- <other>.json                 -> other metadata

    val movies = mutableListOf<MovieBuilder>()
    val shows = mutableListOf<ShowBuilder>()
    val others = mutableListOf<OtherNode>()

    val movieLookup = mutableMapOf<Path, MovieBuilder>()
    val showLookup = mutableMapOf<Path, ShowBuilder>()
    val seasonLookup = mutableMapOf<Path, SeasonBuilder>()

    root.visitFileTree(followLinks = true) {
        onPreVisitDirectory { directory, _ ->
            if (directory.name.startsWith('.')) {
                FileVisitResult.SKIP_SUBTREE
            } else {
                val relative = root.relativize(directory)
                val depth = relative.nameCount

                when (depth) {
                    1 -> Unit

                    2 -> when (relative.getName(0).toString().lowercase()) {
                        "movies" -> {
                            val builder = MovieBuilder(
                                directory,
                                (directory / "metadata.json").takeIf(Path::exists),
                            )

                            movies += builder
                            movieLookup[directory] = builder
                        }

                        "shows" -> {
                            val builder = ShowBuilder(
                                directory,
                                (directory / "metadata.json").takeIf(Path::exists),
                            )

                            shows += builder
                            showLookup[directory] = builder
                        }
                    }

                    3 -> when (val show = showLookup[directory.parent]) {
                        null -> Unit
                        else -> {
                            val builder = SeasonBuilder(
                                directory,
                                (directory / "metadata.json").takeIf(Path::exists),
                            )

                            show.seasons += builder
                            seasonLookup[directory] = builder
                        }
                    }
                }

                FileVisitResult.CONTINUE
            }
        }

        onVisitFile { file, _ ->
            if (!file.name.startsWith('.') &&
                !file.extension.equals("json", ignoreCase = true)
            ) {
                val relative = root.relativize(file)
                val depth = relative.nameCount

                when {
                    depth >= 3 && relative.getName(0).toString().equals("movies", ignoreCase = true) -> {
                        val moviePath = root / relative.subpath(0, 2)
                        when (val movie = movieLookup[moviePath]) {
                            null -> Unit
                            else -> when {
                                depth == 3 && file.name.startsWith(movie.path.name, ignoreCase = true) ->
                                    movie.items.add(file)

                                else ->
                                    movie.extra.add(file)
                            }
                        }
                    }

                    depth == 4 && relative.getName(0).toString().equals("shows", ignoreCase = true) -> {
                        when (val season = seasonLookup[file.parent]) {
                            null -> Unit
                            else -> {
                                val filename = file.nameWithoutExtension
                                val match = PART_REGEX.matchEntire(filename)

                                val episodeName = match?.groupValues?.get(1)
                                    ?.takeIf(String::isNotEmpty)
                                    ?: filename

                                val partNumber = match?.groupValues?.get(2)
                                    ?.toIntOrNull()
                                    ?: 0

                                val episode = season.episodes.getOrPut(episodeName.lowercase()) {
                                    EpisodeBuilder(
                                        episodeName,
                                        (file.parent / "$episodeName.json").takeIf(Path::exists),
                                    )
                                }

                                episode.parts += partNumber to file
                            }
                        }
                    }

                    else -> {
                        others += OtherNode(
                            file,
                            (file.parent / "${file.nameWithoutExtension}.json").takeIf(Path::exists),
                        )
                    }
                }
            }

            FileVisitResult.CONTINUE
        }

        onVisitFileFailed { file, exception ->
            log.warning("error when visiting file $file: ${exception.stackTraceToString()}")

            FileVisitResult.CONTINUE
        }

        onPostVisitDirectory { directory, exception ->
            if (exception != null) {
                log.warning("error when visiting directory $directory: ${exception.stackTraceToString()}")
            }

            FileVisitResult.CONTINUE
        }
    }

    return Nodes(
        movies.map(MovieBuilder::build),
        shows.map(ShowBuilder::build),
        others,
    )
}
