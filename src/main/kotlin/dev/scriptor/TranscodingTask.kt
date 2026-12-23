package dev.scriptor

import dev.scriptor.model.Transcoding
import dev.scriptor.model.TranscodingState
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.media.Media
import dev.scriptor.pipeline.AudioPipeline
import dev.scriptor.pipeline.SubtitlePipeline
import dev.scriptor.pipeline.VideoPipeline
import org.jetbrains.exposed.v1.core.eq
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.io.path.*
import kotlin.math.ceil
import kotlin.time.Clock

sealed interface TranscodingTask {

    val media: Media
    val path: Path

    context(_: Logger)
    fun master(): String? =
        waitFor(path / "master.m3u8")?.readText()

    context(_: Logger)
    fun index(name: String): String? =
        waitFor(path / name / "index.m3u8")?.readText()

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

        return path.takeIf(Path::exists)
    }
}

data class NewTranscodingTask(
    override val media: Media,
    override val path: Path,
    val group: ThreadGroup,
    val variants: Map<Int, List<Variant>>,
    val ffmpeg: String,
    val enable: Boolean,
    val device: String?,
    val videoPipelines: Map<Int, VideoPipeline>,
    val audioPipelines: Map<Int, AudioPipeline>,
    val subtitlePipelines: Map<Int, SubtitlePipeline>,
    val strategy: HlsStrategy,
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

    val active: Boolean
        get() = state == TranscodingState.CREATED || state == TranscodingState.PROCESSING

    context(_: Logger)
    override fun index(name: String): String? = when (strategy) {
        HlsStrategy.VIRTUAL if active -> {
            val count = ceil(media.duration / 6.0).toInt()

            buildString {
                appendLine("#EXTM3U")
                appendLine("#EXT-X-VERSION:7")
                appendLine("#EXT-X-TARGETDURATION:6")
                appendLine("#EXT-X-MEDIA-SEQUENCE:0")
                appendLine("#EXT-X-PLAYLIST-TYPE:VOD")
                appendLine("""#EXT-X-MAP:URI="init_$name.mp4"""")

                repeat(count) { index ->
                    appendLine("#EXTINF:6.000000")
                    appendLine("segment$index.mp4")
                }

                appendLine("#EXT-X-ENDLIST")
            }
        }

        HlsStrategy.VIRTUAL_KEYFRAMES if active -> {
            val count = ceil(media.duration / 6.0).toInt()

            buildString {
                appendLine("#EXTM3U")
                appendLine("#EXT-X-VERSION:7")
                appendLine("#EXT-X-TARGETDURATION:6")
                appendLine("#EXT-X-MEDIA-SEQUENCE:0")
                appendLine("#EXT-X-PLAYLIST-TYPE:VOD")
                appendLine("#EXT-X-INDEPENDENT-SEGMENTS")
                appendLine("""#EXT-X-MAP:URI="init_$name.mp4"""")

                repeat(count) { index ->
                    appendLine("#EXTINF:6.000000")
                    appendLine("segment$index.mp4")
                }

                appendLine("#EXT-X-ENDLIST")
            }
        }

        else -> super.index(name)
    }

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
        val command = run {
            val outputs = sharedDb {
                outputs(media) {
                    when {
                        enable -> {
                            for (video in media.video) {
                                if (video.attachedPic)
                                    continue

                                video(video) {
                                    for (variant in variants[video.index].orEmpty()) {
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

                            for (track in media.audio) {
                                audio(track) {
                                    transcode()
                                }
                            }

                            for (track in media.subtitles) {
                                if (CodecId(track.codec) !in text)
                                    continue

                                subtitle(track) {
                                    transcode()
                                }
                            }
                        }

                        else -> {
                            for (video in media.video) {
                                if (video.attachedPic)
                                    continue

                                video(video) {
                                    for (variant in variants[video.index].orEmpty()) {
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

                            for (track in media.audio) {
                                audio(track) {
                                    copy()
                                }
                            }

                            for (track in media.subtitles) {
                                if (CodecId(track.codec) !in text)
                                    continue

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
                videoPipelines,
                audioPipelines,
                subtitlePipelines,
                strategy,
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
