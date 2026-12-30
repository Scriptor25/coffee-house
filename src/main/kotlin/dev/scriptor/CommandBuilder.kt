package dev.scriptor

import dev.scriptor.decoding.AudioDecoding
import dev.scriptor.decoding.SubtitleDecoding
import dev.scriptor.decoding.VideoDecoding
import dev.scriptor.model.ffmpeg.Device
import dev.scriptor.output.Output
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
    val videoPipelines: Map<Int, VideoPipeline>,
    val audioPipelines: Map<Int, AudioPipeline>,
    val subtitlePipelines: Map<Int, SubtitlePipeline>,
    val strategy: HlsStrategy,
    val segmentType: HlsSegmentType,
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
        val devices: Set<Device> =
            buildSet {
                val normalVideoSources = outputs
                    .filterIsInstance<Output.Video>()
                    .filterNot(Output.Video::attachedPic)
                    .map(Output.Video::source)
                    .toSet()
                val normalVideoPipelines = videoPipelines
                    .filterKeys { it in normalVideoSources }

                this += normalVideoPipelines.values.flatMap { it.devices }
                this += audioPipelines.values.flatMap { it.devices }
                this += subtitlePipelines.values.flatMap { it.devices }
            }

        return when {
            enable -> when (device) {
                null -> devices.flatMap { listOf("-init_hw_device", "${it.id}") }
                else -> devices.flatMap { listOf("-init_hw_device", "${it.id}:$device") }
            }

            else -> emptyList()
        }
    }

    private fun buildDecode(): List<String> = when {
        enable -> buildList {
            val videoSources = outputs
                .filterIsInstance<Output.Video>()
                .filterNot(Output.Video::attachedPic)
                .map(Output.Video::source)
                .distinct()

            for (source in videoSources) {
                val videoPipeline = videoPipelines.getValue(source)
                this += VideoDecoding(source, videoPipeline.decode.decoder)
            }

            val audioSources = outputs
                .filterIsInstance<Output.Audio>()
                .map(Output.Audio::source)
                .distinct()

            for (source in audioSources) {
                val audioPipeline = audioPipelines.getValue(source)
                this += AudioDecoding(source, audioPipeline.decode.decoder)
            }

            val subtitleSources = outputs
                .filterIsInstance<Output.Subtitle>()
                .map(Output.Subtitle::source)
                .distinct()

            for (source in subtitleSources) {
                val subtitlePipeline = subtitlePipelines.getValue(source)
                this += SubtitleDecoding(source, subtitlePipeline.decode.decoder)
            }
        }

        else -> emptyList()
    }

    private fun buildFilter(): List<String> {
        val video = outputs.filterIsInstance<Output.Video>()
        val filters = mutableListOf<String>()

        if (video.isEmpty()) {
            filters += "color=c=black:s=640x360:r=25,format=yuv420p[black]"
        }

        for ((index, output) in video.withIndex()) {
            if (!output.attachedPic)
                continue

            filters += buildString {
                append("[0:${output.source}]")
                append("loop=loop=-1:size=1:start=0")
                append(",fps=25")
                append(",scale=${output.width}:${output.height}")
                append(",setsar=1")
                append(",format=yuv420p")
                append("[s$index]")
            }
        }

        if (enable) {
            val normalVideo = video.withIndex()
                .filterNot { it.value.attachedPic }

            val sources = normalVideo
                .map { it.value.source }
                .distinct()

            for (source in sources) {
                val sourceOutputs = normalVideo
                    .filter { it.value.source == source }

                val videoPipeline = videoPipelines.getValue(source)

                filters += buildString {
                    append("[0:$source]")
                    append(videoPipeline.split(sourceOutputs.size).joinToString(","))

                    for ((index, _) in sourceOutputs) {
                        append("[v$index]")
                    }

                    for ((index, output) in sourceOutputs) {
                        val transform = when {
                            output.scaled -> videoPipeline.scaleEncode(
                                output.width,
                                output.height,
                            )

                            else -> videoPipeline.encode()
                        }

                        append(";")
                        append("[v$index]")
                        append(transform.ifEmpty { listOf("null") }.joinToString(","))
                        append("[s$index]")
                    }
                }
            }
        }

        return when {
            filters.isEmpty() -> emptyList()
            else -> listOf("-filter_complex", filters.joinToString(";"))
        }
    }

    private fun buildStreamMap(): List<String> = buildList {
        var filtered = 0

        for (output in outputs) {
            this += when (output) {
                is Output.Video -> listOf(
                    "-map", when {
                        enable or output.attachedPic -> "[s${filtered++}]"
                        else -> "0:${output.source}"
                    }
                )

                is Output.Audio -> listOf("-map", "0:${output.source}")
                is Output.Subtitle -> listOf("-map", "0:${output.source}")
            }
        }

        if (outputs.none { it is Output.Video }) {
            this += listOf("-map", "[black]")
        }
    }

    private fun buildEncode(): List<String> = buildList {
        var videoIndex = 0

        for ((index, output) in outputs.withIndex()) {
            this += when (output) {
                is Output.Video -> {
                    val videoIndex = videoIndex++

                    when {
                        output.attachedPic -> buildSyntheticEncode(videoIndex)
                        else -> buildVideoEncode(index, output)
                    }
                }

                is Output.Audio -> buildAudioEncode(index, output)
                is Output.Subtitle -> buildSubtitleEncode(index, output)
            }
        }

        if (outputs.none { it is Output.Video }) {
            this += buildSyntheticEncode(videoIndex)
        }
    }

    private fun buildSyntheticEncode(videoIndex: Int): List<String> = listOf(
        "-c:v:$videoIndex", "libx264",
        "-preset:v:$videoIndex", "veryfast",
        "-tune:v:$videoIndex", "stillimage",
        "-pix_fmt:v:$videoIndex", "yuv420p",
    )

    private fun buildVideoEncode(index: Int, output: Output.Video): List<String> {
        val videoPipeline = videoPipelines.getValue(output.source)

        val extra = when (strategy) {
            HlsStrategy.PARTIAL, HlsStrategy.VIRTUAL -> emptyList()
            HlsStrategy.VIRTUAL_KEYFRAMES -> listOf("-force_key_frames:$index", "expr:gte(t,n_forced*6)")
        }

        return output.encoding(index, videoPipeline.encode.encoder) + extra
    }

    private fun buildAudioEncode(index: Int, output: Output.Audio): List<String> {
        val audioPipeline = audioPipelines.getValue(output.source)

        return output.encoding(index, audioPipeline.encode.encoder)
    }

    private fun buildSubtitleEncode(index: Int, output: Output.Subtitle): List<String> {
        val subtitlePipeline = subtitlePipelines.getValue(output.source)

        return output.encoding(index, subtitlePipeline.encode.encoder)
    }

    private fun buildVariantMap(): String {
        var video = 0
        var audio = 0
        var subtitle = 0

        val hasVideo = outputs.any { it is Output.Video }
        val hasAudio = outputs.any { it is Output.Audio }
        val hasSubtitles = outputs.any { it is Output.Subtitle }

        val hasDefaultAudio = outputs
            .filterIsInstance<Output.Audio>()
            .any { it.default }

        return buildList {
            if (!hasVideo) {
                this += listOfNotNull(
                    "v:${video++}",
                    if (hasAudio) "agroup:audio" else null,
                    if (hasSubtitles) "sgroup:subtitles" else null,
                    "name:background",
                ).joinToString(",")
            }

            for (output in outputs) {
                val segments = when (output) {
                    is Output.Video -> listOfNotNull(
                        "v:${video++}",
                        if (hasAudio) "agroup:audio" else null,
                        if (hasSubtitles) "sgroup:subtitles" else null,
                        "name:${output.name}",
                    )

                    is Output.Audio -> listOfNotNull(
                        "a:${audio++}",
                        "agroup:audio",
                        if (output.language != null) "language:${output.language}" else null,
                        "name:${output.name}",
                        "default:${if (output.default || (!hasDefaultAudio && audio == 1)) "yes" else "no"}",
                    )

                    is Output.Subtitle -> listOfNotNull(
                        "s:${subtitle++}",
                        "sgroup:subtitles",
                        if (output.language != null) "language:${output.language}" else null,
                        "name:${output.name}",
                        "default:${if (output.default) "yes" else "no"}",
                    )
                }

                this += segments.joinToString(",")
            }
        }.joinToString(" ")
    }

    private fun buildMuxer(): List<String> {
        val variantMap = buildVariantMap()

        val flags = when (strategy) {
            HlsStrategy.PARTIAL, HlsStrategy.VIRTUAL_KEYFRAMES ->
                arrayOf(
                    "-hls_flags", "independent_segments+temp_file",
                )

            HlsStrategy.VIRTUAL ->
                arrayOf(
                    "-hls_flags", "split_by_time+temp_file",
                )
        }

        val segments = when (segmentType) {
            HlsSegmentType.MPEGTS ->
                arrayOf(
                    "-hls_segment_type", "mpegts",
                    "-hls_segment_filename", (cache / "%v" / "segment%d.ts").absolutePathString(),
                )

            HlsSegmentType.FMP4 ->
                arrayOf(
                    "-hls_segment_type", "fmp4",
                    "-hls_fmp4_init_filename", "init_%v.mp4",
                    "-hls_segment_filename", (cache / "%v" / "segment%d.mp4").absolutePathString(),
                )
        }

        return listOf(
            "-shortest",
            "-f", "hls",
            "-var_stream_map", variantMap,
            "-master_pl_name", "master.m3u8",
            "-copyts",
            "-start_at_zero",
            "-hls_time", "6",
            "-hls_list_size", "0",
            *flags,
            *segments,
            (cache / "%v" / "index.m3u8").absolutePathString(),
        )
    }
}
