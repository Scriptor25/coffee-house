package dev.scriptor

import dev.scriptor.hls.HlsPlaylist
import dev.scriptor.hls.HlsPlaylistEntry
import dev.scriptor.hls.deserialize
import dev.scriptor.model.Transcoding
import dev.scriptor.model.TranscodingState
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.media.Media
import dev.scriptor.pipeline.AudioPipeline
import dev.scriptor.pipeline.SubtitlePipeline
import dev.scriptor.pipeline.VideoPipeline
import org.jetbrains.exposed.v1.core.eq
import java.nio.file.Path
import java.util.*
import java.util.logging.Logger
import kotlin.io.path.*
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.time.Clock

sealed interface TranscodingTask {

    val media: Media
    val path: Path
    val strategy: HlsStrategy

    context(_: Logger)
    fun master(): HlsPlaylist? {
        val masterPath = waitFor(path / "master.m3u8")
            ?: return null
        val playlist = masterPath
            .readText()
            .let(HlsPlaylist::deserialize)

        return playlist
    }

    context(_: Logger)
    fun index(name: String): HlsPlaylist? {
        val indexPath = waitFor(path / name / "index.m3u8")
            ?: return null
        val playlist = indexPath
            .readText()
            .let(HlsPlaylist::deserialize)

        if (strategy == HlsStrategy.PARTIAL)
            return playlist

        val extM3U = playlist.find(HlsPlaylistEntry.EXT_M3U)
            ?: HlsPlaylistEntry(
                name = HlsPlaylistEntry.EXT_M3U,
            )
        val extXVersion = playlist.find(HlsPlaylistEntry.EXT_X_VERSION)
            ?: HlsPlaylistEntry(
                name = HlsPlaylistEntry.EXT_X_VERSION,
                attributes = listOf(null to "7"),
            )
        val extXTargetDuration = playlist.find(HlsPlaylistEntry.EXT_X_TARGET_DURATION)
            ?: HlsPlaylistEntry(
                name = HlsPlaylistEntry.EXT_X_TARGET_DURATION,
                attributes = listOf(null to "6"),
            )
        val extXMediaSequence = playlist.find(HlsPlaylistEntry.EXT_X_MEDIA_SEQUENCE)
            ?: HlsPlaylistEntry(
                name = HlsPlaylistEntry.EXT_X_MEDIA_SEQUENCE,
                attributes = listOf(null to "0"),
            )

        val extXIndependentSegments = playlist.find(HlsPlaylistEntry.EXT_X_INDEPENDENT_SEGMENTS)

        val extXPlaylistType = HlsPlaylistEntry(
            name = HlsPlaylistEntry.EXT_X_PLAYLIST_TYPE,
            attributes = listOf(null to "VOD"),
        )

        val extXMap = HlsPlaylistEntry(
            name = HlsPlaylistEntry.EXT_X_MAP,
            attributes = listOf("URI" to "\"init_$name.mp4\""),
        )

        val extInfCurrent = playlist.filter(HlsPlaylistEntry.EXT_INF)

        val current = extInfCurrent
            .mapNotNull { it.attributes?.get(0)?.second?.toDouble() }
            .sum()
        val remainder = media.duration - current

        val extInf = when {
            remainder.absoluteValue < 0.1 -> extInfCurrent
            else -> {
                val count = ceil(remainder / 6.0).toInt()

                extInfCurrent + buildList {
                    for (index in 0 until count) {
                        val duration = (remainder - 6.0 * index).coerceIn(0.0, 6.0)

                        this += HlsPlaylistEntry(
                            name = HlsPlaylistEntry.EXT_INF,
                            attributes = listOf(
                                null to "%.6f".format(Locale.ROOT, duration),
                                null to null,
                            ),
                            value = "segment${extInfCurrent.size + index}.mp4"
                        )
                    }
                }
            }
        }

        val extXEndList = HlsPlaylistEntry(
            name = HlsPlaylistEntry.EXT_X_END_LIST,
        )

        return HlsPlaylist(
            buildList {
                this += extM3U
                this += extXVersion
                this += extXTargetDuration
                this += extXMediaSequence
                extXIndependentSegments?.let(this::add)
                this += extXPlaylistType
                this += extXMap
                this += extInf
                this += extXEndList
            }
        )
    }

    context(_: Logger)
    fun segment(name: String, segment: String): Path? =
        waitFor(path / name / "$segment.mp4")

    context(log: Logger)
    fun waitFor(path: Path): Path?
}

data class CachedTranscodingTask(
    override val media: Media,
    override val path: Path,
    override val strategy: HlsStrategy,
) : TranscodingTask {

    context(log: Logger)
    override fun waitFor(path: Path): Path? {
        localDb {
            Transcoding.findSingleByAndUpdate(TranscodingTable.media eq media.id.value) {
                it.access = Clock.System.now()
            }
        }

        return path.takeIf(Path::exists)
    }
}

data class NewTranscodingTask(
    override val media: Media,
    override val path: Path,
    override val strategy: HlsStrategy,
    val group: ThreadGroup,
    val outputs: List<Output>,
    val ffmpeg: String,
    val enable: Boolean,
    val device: String?,
    val videoPipelines: Map<Int, VideoPipeline>,
    val audioPipelines: Map<Int, AudioPipeline>,
    val subtitlePipelines: Map<Int, SubtitlePipeline>,
    val reserve: () -> Boolean,
    val free: (Boolean) -> Unit,
) : TranscodingTask {

    private companion object {
        var next = 0L
    }

    val id = next++

    @Volatile
    var state: TranscodingState = TranscodingState.CREATED

    context(log: Logger)
    override fun waitFor(path: Path): Path? {
        while (state == TranscodingState.CREATED || path.notExists()) {
            when (state) {
                TranscodingState.CREATED -> start()
                TranscodingState.PROCESSING -> Thread.sleep(100)
                TranscodingState.FINISHED -> break
                TranscodingState.FAILED -> {
                    log.warning("transcoding task $id failed")
                    return null
                }
            }
        }

        return path.takeIf(Path::exists)
    }

    context(log: Logger)
    private fun run() {
        val success = try {
            process()
        } catch (e: Exception) {
            log.warning("transcoding task $id failed: ${e.message}")
            false
        }

        state = when {
            success -> TranscodingState.FINISHED
            else -> TranscodingState.FAILED
        }

        free(success)
    }

    @OptIn(ExperimentalPathApi::class)
    @Synchronized
    context(_: Logger)
    private fun start() {
        if (state != TranscodingState.CREATED)
            return

        if (!reserve()) {
            state = TranscodingState.FAILED
            return
        }

        try {
            if (path.exists())
                path.deleteRecursively()
            path.createDirectories()

            state = TranscodingState.PROCESSING

            Thread(group) { run() }.start()
        } catch (e: Exception) {
            state = TranscodingState.FAILED
            free(false)
            throw e
        }
    }

    context(log: Logger)
    private fun process(): Boolean {
        val command = CommandBuilder(
            ffmpeg,
            enable,
            device,
            media.path,
            path,
            outputs,
            videoPipelines,
            audioPipelines,
            subtitlePipelines,
            strategy,
        ).build()

        val code = start(command, "process-$id") {
            directory(path.toFile())
        }.waitFor()

        if (code != 0) {
            log.warning("process-$id failed with exit code $code")
            return false
        }

        return true
    }
}
