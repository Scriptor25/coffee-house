package dev.scriptor

import dev.scriptor.pipeline.AudioPipeline
import dev.scriptor.pipeline.SubtitlePipeline
import dev.scriptor.pipeline.VideoPipeline
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.div

class CommandBuilder(
    val ffmpeg: String,
    val enable: Boolean,
    val device: String?,
    val input: Path,
    val cache: Path,
    val outputs: List<Output>,
    val videoPipeline: VideoPipeline,
    val audioPipelines: Map<Int, AudioPipeline>,
    val subtitlePipelines: Map<Int, SubtitlePipeline>,
) {
    fun build(): List<String> = buildList {
        this += listOf(
            ffmpeg,
            "-hide_banner",
            "-loglevel", "verbose",
            "-y", // allow overriding existing files
        )

        this += buildDevices()
        this += buildDecode()
        this += listOf("-i", input.absolutePathString())
        this += buildFilter()
        this += buildStreamMap()
        this += buildEncode()
        this += buildMuxer()
    }

    private fun buildDevices(): List<String> {
        return when {
            enable -> when (device) {
                null -> buildList {
                    this += videoPipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}") }
                    this += audioPipelines.values.flatMap { audioPipeline ->
                        audioPipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}") }
                    }
                    this += subtitlePipelines.values.flatMap { subtitlePipeline ->
                        subtitlePipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}") }
                    }
                }

                else -> buildList {
                    this += videoPipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}:$device") }
                    this += audioPipelines.values.flatMap { audioPipeline ->
                        audioPipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}:$device") }
                    }
                    this += subtitlePipelines.values.flatMap { subtitlePipeline ->
                        subtitlePipeline.devices.flatMap { listOf("-init_hw_device", "${it.id}:$device") }
                    }
                }
            }

            else -> emptyList()
        }
    }

    private fun buildDecode(): List<String> {
        return when {
            enable -> buildList {
                val video = outputs.filterIsInstance<VideoOutput>()
                val audio = outputs.filterIsInstance<AudioOutput>()
                val subtitles = outputs.filterIsInstance<SubtitleOutput>()

                val videoSources = video.map(VideoOutput::source).distinct()
                for (source in videoSources) {
                    this += VideoDecoding(source, videoPipeline.decode.decoder)
                }

                val audioSources = audio.map(AudioOutput::source).distinct()
                for (source in audioSources) {
                    val audioPipeline = audioPipelines[source]
                        ?: error("missing audio pipeline for track $source")
                    this += AudioDecoding(source, audioPipeline.decode.decoder)
                }

                val subtitleSources = subtitles.map(SubtitleOutput::source).distinct()
                for (source in subtitleSources) {
                    val subtitlePipeline = subtitlePipelines[source]
                        ?: error("missing subtitle pipeline for track $source")
                    this += SubtitleDecoding(source, subtitlePipeline.decode.decoder)
                }
            }

            else -> emptyList()
        }
    }

    private fun buildFilter(): List<String> {
        val video = outputs.filterIsInstance<VideoOutput>()

        if (!enable || video.isEmpty()) {
            return emptyList()
        }

        val source = video
            .map(VideoOutput::source)
            .distinct()
            .singleOrNull()

        requireNotNull(source) { "video outputs do not share a single source" }

        val count = video.size

        val filter = buildString {
            append("[0:$source]")
            append(videoPipeline.split(count).joinToString(","))

            for (index in video.indices) {
                append("[v$index]")
            }

            for ((index, output) in video.withIndex()) {
                val transform = when {
                    output.scaled -> videoPipeline.scaleEncode(output.width, output.height)
                    else -> videoPipeline.encode()
                }

                append(";")
                append("[v$index]")
                append(transform.ifEmpty { listOf("null") }.joinToString(","))
                append("[s$index]")
            }
        }

        return listOf("-filter_complex", filter)
    }

    private fun buildStreamMap(): List<String> {
        var filtered = 0

        return outputs.flatMap {
            when (it) {
                is VideoOutput -> listOf("-map", if (enable) "[s${filtered++}]" else "0:${it.source}")
                is AudioOutput -> listOf("-map", "0:${it.source}")
                is SubtitleOutput -> listOf("-map", "0:${it.source}")
            }
        }
    }

    private fun buildEncode(): List<String> {
        return outputs.flatMap {
            when (it) {
                is VideoOutput -> buildVideoEncode(it)
                is AudioOutput -> buildAudioEncode(it)
                is SubtitleOutput -> buildSubtitleEncode(it)
            }
        }
    }

    private fun buildVideoEncode(output: VideoOutput): List<String> =
        output.encoding(output.source, videoPipeline.encode.encoder)

    private fun buildAudioEncode(output: AudioOutput): List<String> {
        val source = output.source
        val audioPipeline = audioPipelines[source]
            ?: error("missing audio pipeline for track $source")
        return output.encoding(source, audioPipeline.encode.encoder)
    }

    private fun buildSubtitleEncode(output: SubtitleOutput): List<String> {
        val source = output.source
        val subtitlePipeline = subtitlePipelines[source]
            ?: error("missing subtitle pipeline for track $source")
        return output.encoding(source, subtitlePipeline.encode.encoder)
    }

    private fun buildVariantMap(): String {
        var video = 0
        var audio = 0
        var subtitle = 0

        val hasAudio = outputs.any { it is AudioOutput }
        val hasSubtitles = outputs.any { it is SubtitleOutput }

        val hasDefaultAudio = outputs.filterIsInstance<AudioOutput>().any { it.default }

        return outputs.joinToString(" ") {
            val segments = when (it) {
                is VideoOutput -> listOfNotNull(
                    "v:${video++}",
                    if (hasAudio) "agroup:audio" else null,
                    if (hasSubtitles) "sgroup:subtitles" else null,
                    "name:${it.name}",
                )

                is AudioOutput -> listOfNotNull(
                    "a:${audio++}",
                    "agroup:audio",
                    if (it.language != null) "language:${it.language}" else null,
                    "name:${it.name}",
                    "default:${if (it.default || (!hasDefaultAudio && audio == 1)) "yes" else "no"}",
                )

                is SubtitleOutput -> listOfNotNull(
                    "s:${subtitle++}",
                    "sgroup:subtitles",
                    if (it.language != null) "language:${it.language}" else null,
                    "name:${it.name}",
                    "default:${if (it.default) "yes" else "no"}",
                )
            }

            segments.joinToString(",")
        }
    }

    private fun buildMuxer(): List<String> {
        val variantMap = buildVariantMap()

        return listOf(
            "-f", "hls",
            "-var_stream_map", variantMap,
            "-master_pl_name", "master.m3u8",
            "-copyts",
            "-start_at_zero",
            "-hls_time", "6",
            "-hls_list_size", "0",
            "-hls_flags", "independent_segments+temp_file",
            "-hls_segment_type", "fmp4",
            "-hls_segment_filename", (cache / "%v" / "segment%d.mp4").absolutePathString(),
            (cache / "%v" / "index.m3u8").absolutePathString(),
        )
    }
}
