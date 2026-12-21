package dev.scriptor

import dev.scriptor.model.Transcoding
import dev.scriptor.model.TranscodingState
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.VideoTrack
import dev.scriptor.pipeline.AudioPipeline
import dev.scriptor.pipeline.SubtitlePipeline
import dev.scriptor.pipeline.VideoPipeline
import org.jetbrains.exposed.v1.core.eq
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.io.path.*
import kotlin.time.Clock

sealed interface TranscodingTask {

    val media: Media
    val path: Path

    context(_: Logger)
    fun master(): Path? =
        waitFor(path / "master.m3u8")

    context(_: Logger)
    fun index(name: String): Path? =
        waitFor(path / name / "index.m3u8")

    context(_: Logger)
    fun segment(name: String, segment: String): Path? =
        waitFor(path / name / "$segment.mp4")

    context(log: Logger)
    fun waitFor(path: Path): Path?
}

data class CachedTranscodingTask(
    override val media: Media,
    override val path: Path,
) : TranscodingTask {

    context(log: Logger)
    override fun waitFor(path: Path): Path? {
        localDb {
            Transcoding.findSingleByAndUpdate(TranscodingTable.media eq media.id.value) {
                it.access = Clock.System.now()
            }
        }

        if (path.exists())
            return path
        return null
    }
}

data class NewTranscodingTask(
    override val media: Media,
    override val path: Path,
    val group: ThreadGroup,
    val video: VideoTrack?,
    val variants: List<Variant>,
    val ffmpeg: String,
    val enable: Boolean,
    val device: String?,
    val videoPipeline: VideoPipeline,
    val audioPipelines: Map<Int, AudioPipeline>,
    val subtitlePipelines: Map<Int, SubtitlePipeline>,
    val reserve: () -> Boolean,
    val free: (Boolean) -> Unit,
) : TranscodingTask {

    private companion object {
        var next = 0L

        val bitmap = setOf(
            CodecId("dvb_subtitle"),
            CodecId("dvd_subtitle"),
            CodecId("hdmv_pgs_subtitle"),
            CodecId("xsub"),
        )

        val text = setOf(
            CodecId("ass"),
            CodecId("ssa"),
            CodecId("jacosub"),
            CodecId("microdvd"),
            CodecId("mov_text"),
            CodecId("mpl2"),
            CodecId("pjs"),
            CodecId("realtext"),
            CodecId("sami"),
            CodecId("srt"),
            CodecId("subrip"),
            CodecId("subviewer"),
            CodecId("subviewer1"),
            CodecId("text"),
            CodecId("ttml"),
            CodecId("vplayer"),
            CodecId("webvtt"),
        )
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

        return path.takeIf { it.exists() }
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
        val command = run {
            val outputs = sharedDb {
                outputs(media) {
                    when {
                        enable -> {
                            when (video) {
                                null -> Unit
                                else -> {
                                    video(video) {
                                        for (variant in variants) {
                                            when (variant) {
                                                is OriginalVariant -> transcode(
                                                    variant.name,
                                                )

                                                is ScaleVariant -> transcode(
                                                    variant.name,
                                                    variant.profile,
                                                    variant.bitrate,
                                                    variant.width,
                                                    variant.height,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            for (track in media.audio) {
                                audio(track) {
                                    transcode()
                                }
                            }

                            for (track in media.subtitles) {
                                if (CodecId(track.codec) !in text) continue

                                subtitle(track) {
                                    transcode()
                                }
                            }
                        }

                        else -> {
                            when (video) {
                                null -> Unit
                                else -> {
                                    video(video) {
                                        for (variant in variants) {
                                            when (variant) {
                                                is OriginalVariant -> copy(
                                                    variant.name,
                                                )

                                                is ScaleVariant -> copy(
                                                    variant.name,
                                                    variant.width,
                                                    variant.height,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            for (track in media.audio) {
                                audio(track) {
                                    copy()
                                }
                            }

                            for (track in media.subtitles) {
                                if (CodecId(track.codec) !in text) continue

                                subtitle(track) {
                                    copy()
                                }
                            }
                        }
                    }
                }
            }

            CommandBuilder(
                ffmpeg,
                enable,
                device,
                media.path,
                path,
                outputs,
                videoPipeline,
                audioPipelines,
                subtitlePipelines,
            ).build()
        }

        val code = start(command, "process-$id").waitFor()
        if (code != 0) {
            log.warning("process-$id failed with exit code $code")
            return false
        }

        return true
    }
}
