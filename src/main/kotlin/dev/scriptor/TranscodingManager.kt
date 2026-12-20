package dev.scriptor

import dev.scriptor.backend.VideoBackend
import dev.scriptor.decoder.video.VideoDecoder
import dev.scriptor.encoder.video.VideoEncoder
import dev.scriptor.model.Transcoding
import dev.scriptor.model.TranscodingState
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.ffmpeg.*
import dev.scriptor.model.media.Media
import dev.scriptor.model.media.VideoTrack
import org.jetbrains.exposed.v1.core.eq
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Logger
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
import kotlin.time.Clock
import kotlin.uuid.Uuid

class TranscodingManager(
    private val log: Logger,
    private val ffmpeg: String,
    private val base: Path,
    private val limit: StorageLimit?,
    private val requirements: TranscodingRequirements,
    private val allowed: Set<String> = setOf("2160p", "1440p", "1080p", "720p", "480p", "360p", "144p"),
) {
    private val definedVariants: List<Variant> = listOf(
        ScaleVariant("2160p", 3840, 2160, 16_000_000L, Profile.HIGH),
        ScaleVariant("1440p", 2560, 1440, 8_000_000L, Profile.HIGH),
        ScaleVariant("1080p", 1920, 1080, 6_000_000L, Profile.MEDIUM),
        ScaleVariant("720p", 1280, 720, 3_000_000L, Profile.MEDIUM),
        ScaleVariant("480p", 854, 480, 1_500_000L, Profile.LOW),
        ScaleVariant("360p", 640, 360, 750_000L, Profile.LOW),
        ScaleVariant("144p", 256, 144, 300_000L, Profile.POTATO),
    )

    private val group = ThreadGroup("transcoding")
    private val tasks: MutableMap<Uuid, TranscodingTask> = ConcurrentHashMap()

    private fun variants(item: VideoTrack): List<Variant> {
        val sourceWidth = item.width - (item.width % 2)
        val sourceHeight = item.height - (item.height % 2)

        val result = mutableListOf(
            if (requirements.enable && (sourceWidth != item.width || sourceHeight != item.height))
                ScaleVariant(
                    "original",
                    sourceWidth,
                    sourceHeight,
                    item.bitRate,
                    Profile.ARCHIVAL,
                )
            else
                OriginalVariant
        )

        if (requirements.enable) {
            for (variant in definedVariants) {
                if (variant.name !in allowed) continue
                if (variant !is ScaleVariant) continue

                // no upscaling
                if (variant.width > item.width || variant.height > item.height) continue
                if (variant.width == item.width && variant.height == item.height) continue

                val aspect = item.width.toDouble() / item.height.toDouble()
                val width = (variant.height * aspect).toInt()
                val height = variant.height

                result += ScaleVariant(
                    variant.name,
                    width - (width % 2),
                    height - (height % 2),
                    variant.bitrate,
                    variant.profile,
                )
            }
        }

        return result
    }

    private fun createBackend(device: Device?, input: Codec, output: Codec): VideoBackend {
        val decoders = Capabilities.getDecoders(input, device)
        val encoders = Capabilities.getEncoders(output, device)

        val decoder = decoders
            .toSortedSet(Capabilities::compare)
            .firstOrNull()
            ?.id?.value
        val encoder = encoders
            .toSortedSet(Capabilities::compare)
            .firstOrNull()
            ?.id?.value

        val videoDecoder = when (decoder) {
            null -> VideoDecoder.Null
            else -> when (val x = VideoDecoder.find(decoder)) {
                null -> {
                    log.warning("decoder '$decoder' not implemented")
                    VideoDecoder.Generic(decoder, input.id.value, device?.id?.value)
                }

                else -> x
            }
        }
        val videoEncoder = when (encoder) {
            null -> VideoEncoder.Null
            else -> when (val x = VideoEncoder.find(encoder)) {
                null -> {
                    log.warning("encoder '$encoder' not implemented")
                    VideoEncoder.Generic(encoder, output.id.value)
                }

                else -> x
            }
        }

        return when (device) {
            null -> object : VideoBackend {
                override val device = null

                override val decoder = videoDecoder
                override val encoder = videoEncoder

                override fun upload(): List<String> = emptyList()
                override fun download(): List<String> = emptyList()

                override fun scale(width: Int, height: Int): List<String> =
                    listOf("scale=w=$width:h=$height")
            }

            else -> {
                val backend = DeviceBackend.find(device.id.value)
                    ?: error("device '$device' not implemented")

                val scale = backend.scale

                object : VideoBackend {
                    override val device = device

                    override val decoder = videoDecoder
                    override val encoder = videoEncoder

                    override fun upload(): List<String> = listOf("format=nv12", "hwupload")
                    override fun download(): List<String> = listOf("hwdownload", "format=nv12")

                    override fun scale(width: Int, height: Int): List<String> =
                        listOf("$scale=w=$width:h=$height")
                }
            }
        }
    }

    private fun createNewTranscodingTask(media: Media, path: Path): NewTranscodingTask {
        lateinit var variants: List<Variant>
        lateinit var pipeline: Pipeline

        val video = sharedDb { media.video.firstOrNull { it.index == 0 } }

        when (video) {
            null -> {
                variants = emptyList()
                pipeline = Pipeline(object : VideoBackend {
                    override val device = null
                    override val decoder = VideoDecoder.Null
                    override val encoder = VideoEncoder.Null

                    override fun upload(): List<String> = emptyList()
                    override fun download(): List<String> = emptyList()
                    override fun scale(width: Int, height: Int): List<String> =
                        listOf("scale=w=$width:h=$height")
                })
            }

            else -> localDb {
                variants = variants(video)

                val input = Codec[CodecId(video.codec)]
                val output = Codec[requirements.video]

                val forceSoftwareDecode = video.codec in requirements.forceSoftwareDecode

                val decodeDevices = Capabilities.getDevicesForDecoding(input)
                val encodeDevices = Capabilities.getDevicesForEncoding(output)

                val transcodeDevice = when {
                    forceSoftwareDecode -> null
                    else -> decodeDevices
                        .filter(encodeDevices::contains)
                        .toSortedSet(Capabilities::compare)
                        .firstOrNull()
                }

                pipeline =
                    if (transcodeDevice == null) {
                        val decodeDevice = when {
                            forceSoftwareDecode -> null
                            else -> decodeDevices
                                .toSortedSet(Capabilities::compare)
                                .firstOrNull()
                        }
                        val encodeDevice = encodeDevices
                            .toSortedSet(Capabilities::compare)
                            .firstOrNull()

                        val decodeBackend = createBackend(decodeDevice, input, output)
                        val encodeBackend =
                            if (decodeDevice == encodeDevice) decodeBackend
                            else createBackend(encodeDevice, input, output)

                        Pipeline(
                            decodeBackend,
                            encodeBackend,
                            encodeBackend,
                            encodeBackend,
                        )
                    } else {
                        val backend = createBackend(transcodeDevice, input, output)

                        Pipeline(backend)
                    }
            }
        }

        return NewTranscodingTask(
            media,
            path,
            group,
            video,
            variants,
            ffmpeg,
            requirements.enable,
            requirements.device,
            pipeline,
        )
    }

    fun task(media: Media): TranscodingTask {
        val key = media.id.value
        val now = Clock.System.now()

        val entry = localDb {
            Transcoding
                .find(TranscodingTable.media eq media.id.value)
                .firstOrNull()
                ?: Transcoding.new {
                    this.media = media.id.value
                    this.path = base / key.toString()
                    this.state = TranscodingState.CREATED
                    this.access = now
                }
        }

        return when (val task = tasks[key]) {
            null -> tasks.computeIfAbsent(key) {
                when (entry.state) {
                    TranscodingState.FINISHED -> CachedTranscodingTask(media, entry.path)
                    TranscodingState.CREATED -> createNewTranscodingTask(media, entry.path)
                    else -> {
                        localDb {
                            entry.state = TranscodingState.CREATED
                            entry.access = now
                        }

                        createNewTranscodingTask(media, entry.path)
                    }
                }
            }

            else -> {
                when (task) {
                    is NewTranscodingTask -> localDb {
                        entry.state = task.state
                        entry.access = now
                    }

                    is CachedTranscodingTask -> localDb {
                        entry.access = now
                    }
                }

                task
            }
        }
    }

    @OptIn(ExperimentalPathApi::class)
    fun cleanup() {
        val now = Clock.System.now()

        val entries = localDb {
            Transcoding
                .all()
                .filter { it.media == null || (now - it.access).inWholeHours > 12 }
                .toList()
        }

        for (entry in entries) {
            entry.path.deleteRecursively()
            localDb { entry.delete() }
        }
    }
}
