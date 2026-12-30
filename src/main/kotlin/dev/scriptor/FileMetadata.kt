package dev.scriptor

import dev.scriptor.model.media.*
import dev.scriptor.server.Provider
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.logging.Logger
import kotlin.io.path.absolutePathString
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.time.toKotlinInstant

@JsonSerializable
data class FormatTagsNode(
    @all:JsonProperty
    val title: String? = null,
)

@JsonSerializable
data class FormatNode(
    @all:JsonProperty
    val size: String,
    @all:JsonProperty
    val duration: String,
    @all:JsonProperty
    val tags: FormatTagsNode = FormatTagsNode(),
)

@JsonSerializable
data class StreamTagsNode(
    @all:JsonProperty
    val title: String? = null,
    @all:JsonProperty
    val language: String? = null,
    @all:JsonProperty
    val filename: String? = null,
    @all:JsonProperty
    val mimetype: String? = null,
)

@JsonSerializable
data class StreamDispositionNode(
    @all:JsonProperty
    val default: Number? = null,
    @all:JsonProperty
    val forced: Number? = null,
    @all:JsonProperty("attached_pic")
    val attachedPic: Number? = null,
)

@JsonSerializable
data class StreamNode(
    @all:JsonProperty
    val index: Number,
    @all:JsonProperty("codec_type")
    val codecType: String,
    @all:JsonProperty("codec_name")
    val codecName: String? = null,
    @all:JsonProperty
    val width: Number? = null,
    @all:JsonProperty
    val height: Number? = null,
    @all:JsonProperty("bit_rate")
    val bitRate: String? = null,
    @all:JsonProperty("avg_frame_rate")
    val avgFrameRate: String? = null,
    @all:JsonProperty
    val profile: String? = null,
    @all:JsonProperty
    val level: Number? = null,
    @all:JsonProperty("sample_fmt")
    val sampleFmt: String? = null,
    @all:JsonProperty("sample_rate")
    val sampleRate: String? = null,
    @all:JsonProperty
    val channels: Number? = null,
    @all:JsonProperty("channel_layout")
    val channelLayout: String? = null,
    @all:JsonProperty
    val tags: StreamTagsNode = StreamTagsNode(),
    @all:JsonProperty
    val disposition: StreamDispositionNode = StreamDispositionNode(),
)

@JsonSerializable
data class ChapterTagsNode(
    @all:JsonProperty
    val title: String? = null,
    @all:JsonProperty
    val language: String? = null,
)

@JsonSerializable
data class ChapterNode(
    @all:JsonProperty("start_time")
    val startTime: String,
    @all:JsonProperty("end_time")
    val endTime: String,
    @all:JsonProperty
    val tags: ChapterTagsNode = ChapterTagsNode(),
)

@JsonSerializable
data class MetadataNode(
    @all:JsonProperty
    val format: FormatNode,
    @all:JsonProperty
    val streams: List<StreamNode>,
    @all:JsonProperty
    val chapters: List<ChapterNode>,
)

private fun parseFrameRate(value: String?): Double {
    if (value == null || value == "0/0") return 0.0

    val (num, den) = value
        .split("/")
        .map(String::toDouble)

    return if (den == 0.0) 0.0 else num / den
}

context(provider: Provider)
fun getFileMetadata(path: Path) {
    val ffprobe: String = provider["ffprobe"]
        ?: error("missing ffprobe")
    val log: Logger = provider.get()
        ?: error("missing log")

    when (val media = sharedDb {
        Media
            .find(MediaTable.path eq path)
            .singleOrNull()
    }) {
        null -> Unit
        else -> sharedDb { media.delete() }
    }

    val type = Files.probeContentType(path) ?: error("failed to get content type for '$path'")

    val attributes = Files.readAttributes(path, BasicFileAttributes::class.java)

    val createdAt = attributes.creationTime().toInstant().toKotlinInstant()
    val modifiedAt = attributes.lastModifiedTime().toInstant().toKotlinInstant()

    val process = context(log) {
        start(
            ffprobe,
            "-hide_banner",
            "-loglevel", "error",
            "-print_format", "json",
            "-show_format",
            "-show_streams",
            "-show_chapters",
            path.absolutePathString(),
        )
    }

    val json = process.inputStream.reader().readText()

    val value = process.waitFor()
    if (value != 0) {
        sharedDb {
            Media.new {
                this.path = path
                this.type = type
                this.size = 0
                this.title = path.name
                this.createdAt = createdAt
                this.modifiedAt = modifiedAt
                this.duration = 0.0
            }
        }

        log.warning("failed to get metadata for '$path'")
        return
    }

    val node: MetadataNode = parseJson(json).deserialize()

    val size = node.format.size.toLong()
    val duration = node.format.duration.toDouble()
    val title = /* node.format.tags.title ?: */path.nameWithoutExtension

    val media = sharedDb {
        Media.new {
            this.path = path
            this.type = type
            this.size = size
            this.title = title
            this.createdAt = createdAt
            this.modifiedAt = modifiedAt
            this.duration = duration
        }
    }

    for (stream in node.streams) {
        val index = stream.index.toInt()

        val codecType = stream.codecType.lowercase()

        val codec = stream.codecName?.lowercase()

        when (codecType) {
            "video" -> {
                requireNotNull(codec)

                val width = stream.width?.toInt()
                val height = stream.height?.toInt()

                requireNotNull(width)
                requireNotNull(height)

                val bitRate = stream.bitRate?.toLongOrNull()
                val frameRate = parseFrameRate(stream.avgFrameRate)
                val profile = stream.profile
                val level = stream.level?.toInt()

                val language = stream.tags.language
                val title = stream.tags.title

                val default = stream.disposition.default?.toInt() == 1
                val attachedPic = stream.disposition.attachedPic?.toInt() == 1

                sharedDb {
                    VideoTrack.new {
                        this.media = media
                        this.index = index
                        this.codec = codec
                        this.width = width
                        this.height = height
                        this.bitRate = bitRate
                        this.frameRate = frameRate
                        this.profile = profile
                        this.level = level
                        this.language = language
                        this.title = title
                        this.default = default
                        this.attachedPic = attachedPic
                    }
                }
            }

            "audio" -> {
                requireNotNull(codec)

                val bitRate = stream.bitRate?.toLongOrNull()
                val sampleFormat = stream.sampleFmt
                val sampleRate = stream.sampleRate?.toLong()
                val channels = stream.channels?.toInt()
                val channelLayout = stream.channelLayout

                val language = stream.tags.language
                val title = stream.tags.title

                val default = stream.disposition.default?.toInt() == 1
                val forced = stream.disposition.forced?.toInt() == 1

                sharedDb {
                    AudioTrack.new {
                        this.media = media
                        this.index = index
                        this.codec = codec
                        this.bitRate = bitRate
                        this.sampleFormat = sampleFormat
                        this.sampleRate = sampleRate
                        this.channels = channels
                        this.channelLayout = channelLayout
                        this.language = language
                        this.title = title
                        this.default = default
                        this.forced = forced
                    }
                }
            }

            "subtitle" -> {
                requireNotNull(codec)

                val language = stream.tags.language
                val title = stream.tags.title

                val default = stream.disposition.default?.toInt() == 1
                val forced = stream.disposition.forced?.toInt() == 1

                sharedDb {
                    SubtitleTrack.new {
                        this.media = media
                        this.index = index
                        this.codec = codec
                        this.language = language
                        this.title = title
                        this.default = default
                        this.forced = forced
                    }
                }
            }

            "attachment" -> {
                val filename = stream.tags.filename
                val mimetype = stream.tags.mimetype

                // TODO: Attachment.new { ... }
            }

            else -> Unit
        }
    }

    var i = 0
    for (chapter in node.chapters) {
        val index = i++

        val start = chapter.startTime.toDouble()
        val end = chapter.endTime.toDouble()

        val language = chapter.tags.language
        val title = chapter.tags.title

        sharedDb {
            Chapter.new {
                this.media = media
                this.index = index
                this.start = start
                this.end = end
                this.language = language
                this.title = title
            }
        }
    }
}

context(provider: Provider)
fun getFileMetadata(paths: List<Path>) {
    val log: Logger = provider.get()
        ?: error("missing log")

    val existing = sharedDb {
        MediaTable
            .select(MediaTable.path, MediaTable.modifiedAt)
            .associate { it[MediaTable.path] to it[MediaTable.modifiedAt] }
    }

    val revalidate = paths.filter {
        when (val lastModifiedAt = existing[it]) {
            null -> true
            else -> {
                val attributes = Files.readAttributes(it, BasicFileAttributes::class.java)

                val modifiedAt = attributes.lastModifiedTime().toInstant().toKotlinInstant()

                modifiedAt.epochSeconds != lastModifiedAt.epochSeconds
            }
        }
    }

    val executor = Executors.newFixedThreadPool(
        minOf(
            4,
            Runtime.getRuntime().availableProcessors(),
        ),
    )

    val tasks = mutableListOf<Callable<Unit>>()

    for ((index, path) in revalidate.withIndex()) {
        tasks.add {
            log.info("${index + 1} / ${revalidate.size}")

            getFileMetadata(path)
        }
    }

    val results = executor.invokeAll(tasks)

    executor.shutdown()

    for (result in results) {
        result.get()
    }
}
