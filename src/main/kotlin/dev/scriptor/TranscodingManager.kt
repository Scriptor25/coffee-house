package dev.scriptor

import dev.scriptor.backend.AudioBackend
import dev.scriptor.backend.SubtitleBackend
import dev.scriptor.backend.VideoBackend
import dev.scriptor.decoder.audio.AudioDecoder
import dev.scriptor.decoder.subtitle.SubtitleDecoder
import dev.scriptor.decoder.video.VideoDecoder
import dev.scriptor.encoder.audio.AudioEncoder
import dev.scriptor.encoder.subtitle.SubtitleEncoder
import dev.scriptor.encoder.video.VideoEncoder
import dev.scriptor.model.Transcoding
import dev.scriptor.model.TranscodingState
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.ffmpeg.*
import dev.scriptor.model.media.*
import dev.scriptor.pipeline.AudioPipeline
import dev.scriptor.pipeline.SubtitlePipeline
import dev.scriptor.pipeline.VideoPipeline
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import java.util.logging.Logger
import kotlin.concurrent.withLock
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.div
import kotlin.io.path.notExists
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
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

    private val evictionAge = 1.hours

    private val storageLock = ReentrantLock()
    private val reservations = mutableMapOf<Uuid, Long>()

    private val reservedBytes: Long
        get() = reservations.values.sum()

    private val committedBytes: Long
        get() {
            val entries = localDb {
                Transcoding
                    .all()
                    .filter { it.state == TranscodingState.FINISHED }
                    .map { it.path }
            }

            return entries.sumOf(::directorySize)
        }

    private fun directorySize(path: Path): Long {
        if (path.notExists()) return 0L

        return Files.walk(path).use { paths ->
            paths
                .filter(Files::isRegularFile)
                .mapToLong(Files::size)
                .sum()
        }
    }

    private fun estimateSize(
        media: Media,
        video: VideoTrack?,
        variants: List<Variant>,
    ): Long = sharedDb {
        val videoBitrate = variants.sumOf {
            when (it) {
                is OriginalVariant -> video?.bitRate ?: 0L
                is ScaleVariant -> it.bitrate
            }
        }

        val audioBitrate = media.audio.sumOf(AudioTrack::bitRate)

        val totalBitrate = videoBitrate + audioBitrate

        val estimated = media.duration * totalBitrate / 8.0 * 1.3

        maxOf(estimated.toLong(), media.size)
    }

    private fun reserve(
        media: Media,
        required: Long,
    ): Boolean = storageLock.withLock {
        val capacity = limit?.value
            ?: return true

        if (required > capacity) {
            log.warning("transcoding ${media.id.value} ($required) exceeds cache capacity ($capacity)")
            return false
        }

        evictUntilAvailable(required, capacity)

        val used = reservedBytes + committedBytes

        if (used + required > capacity) {
            log.warning("not enough cache space for ${media.id.value} (missing ${used + required - capacity})")
            return false
        }

        reservations[media.id.value] = required
        return true
    }

    @OptIn(ExperimentalPathApi::class)
    private fun free(
        media: Media,
        path: Path,
        success: Boolean,
    ) = storageLock.withLock {
        when {
            !success -> path.deleteRecursively()
        }

        localDb {
            Transcoding
                .find(TranscodingTable.media eq media.id.value)
                .singleOrNull()
                ?.let {
                    it.state = when {
                        success -> TranscodingState.FINISHED
                        else -> TranscodingState.FAILED
                    }
                }
        }

        reservations.remove(media.id.value)
    }

    @OptIn(ExperimentalPathApi::class)
    private fun evictUntilAvailable(
        required: Long,
        capacity: Long,
    ) {
        var used = reservedBytes + committedBytes

        if (used + required <= capacity)
            return

        val cutoff = Clock.System.now() - evictionAge

        val media = sharedDb {
            MediaTable
                .select(MediaTable.id)
                .map { it[MediaTable.id].value }
                .toSet()
        }

        val entries = localDb {
            Transcoding
                .all()
                .filter { it.media !in media || ((it.state == TranscodingState.FINISHED || it.state == TranscodingState.FAILED) && it.access < cutoff) }
                .sortedBy { it.access }
                .toList()
        }

        for (entry in entries) {
            if (used + required <= capacity)
                break

            val size = directorySize(entry.path)

            entry.path.deleteRecursively()
            localDb { entry.delete() }

            used -= size

            tasks.remove(entry.media)

            log.info("evicted transcoding cache entry ${entry.media}")
        }
    }

    private fun variants(item: VideoTrack): List<Variant> {
        val sourceWidth = (item.width ushr 1) shl 1
        val sourceHeight = (item.height ushr 1) shl 1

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
                    (width ushr 1) shl 1,
                    (height ushr 1) shl 1,
                    variant.bitrate,
                    variant.profile,
                )
            }
        }

        return result
    }

    private fun createVideoBackend(
        track: VideoTrack,
        device: Device?,
        input: Codec,
        output: Codec,
    ): VideoBackend {
        val deviceName = device?.id?.value
        val inputName = input.id.value
        val outputName = output.id.value

        val decoderName = Capabilities.selectDecoder(track, input, device)?.name
        val encoderName = Capabilities.selectEncoder(track, output, device)?.name

        val videoDecoder = when (decoderName) {
            null -> {
                log.warning("no decoder for codec '${inputName}' with device '${deviceName}'")
                VideoDecoder.Null
            }

            else -> when (val x = VideoDecoder.find(decoderName)) {
                null -> {
                    log.warning("decoder '$decoderName' not implemented")
                    VideoDecoder.Generic(decoderName, inputName, deviceName)
                }

                else -> x
            }
        }
        val videoEncoder = when (encoderName) {
            null -> {
                log.warning("no encoder for codec '${outputName}' with device '${deviceName}'")
                VideoEncoder.Null
            }

            else -> when (val x = VideoEncoder.find(encoderName)) {
                null -> {
                    log.warning("encoder '$encoderName' not implemented")
                    VideoEncoder.Generic(encoderName, outputName)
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
                val backend = DeviceBackend.find(deviceName!!)
                    ?: error("device '$deviceName' not implemented")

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

    private fun createAudioBackend(
        track: AudioTrack,
        device: Device?,
        input: Codec,
        output: Codec,
    ): AudioBackend {
        val deviceName = device?.id?.value
        val inputName = input.id.value
        val outputName = output.id.value

        val decoderName = Capabilities.selectDecoder(track, input, device)?.name
        val encoderName = Capabilities.selectEncoder(track, output, device)?.name

        val audioDecoder = when (decoderName) {
            null -> {
                log.warning("no decoder for codec '${inputName}' with device '${deviceName}'")
                AudioDecoder.Null
            }

            else -> when (val x = AudioDecoder.find(decoderName)) {
                null -> {
                    log.warning("decoder '$decoderName' not implemented")
                    AudioDecoder.Generic(decoderName, inputName)
                }

                else -> x
            }
        }
        val audioEncoder = when (encoderName) {
            null -> {
                log.warning("no encoder for codec '${outputName}' with device '${deviceName}'")
                AudioEncoder.Null
            }

            else -> when (val x = AudioEncoder.find(encoderName)) {
                null -> {
                    log.warning("encoder '$encoderName' not implemented")
                    AudioEncoder.Generic(encoderName, outputName)
                }

                else -> x
            }
        }

        return object : AudioBackend {
            override val device = device

            override val decoder = audioDecoder
            override val encoder = audioEncoder
        }
    }

    private fun createSubtitleBackend(
        track: SubtitleTrack,
        device: Device?,
        input: Codec,
        output: Codec,
    ): SubtitleBackend {
        val deviceName = device?.id?.value
        val inputName = input.id.value
        val outputName = output.id.value

        val decoderName = Capabilities.selectDecoder(track, input, device)?.name
        val encoderName = Capabilities.selectEncoder(track, output, device)?.name

        val subtitleDecoder = when (decoderName) {
            null -> {
                log.warning("no decoder for codec '${inputName}' with device '${deviceName}'")
                SubtitleDecoder.Null
            }

            else -> when (val x = SubtitleDecoder.find(decoderName)) {
                null -> {
                    log.warning("decoder '$decoderName' not implemented")
                    SubtitleDecoder.Generic(decoderName, inputName)
                }

                else -> x
            }
        }
        val subtitleEncoder = when (encoderName) {
            null -> {
                log.warning("no encoder for codec '${outputName}' with device '${deviceName}'")
                SubtitleEncoder.Null
            }

            else -> when (val x = SubtitleEncoder.find(encoderName)) {
                null -> {
                    log.warning("encoder '$encoderName' not implemented")
                    SubtitleEncoder.Generic(encoderName, outputName)
                }

                else -> x
            }
        }

        return object : SubtitleBackend {
            override val device = device

            override val decoder = subtitleDecoder
            override val encoder = subtitleEncoder
        }
    }

    private fun createNewTranscodingTask(media: Media, path: Path): NewTranscodingTask {
        lateinit var variants: List<Variant>
        lateinit var videoPipeline: VideoPipeline

        val video = sharedDb { media.video.toList() }
        val audio = sharedDb { media.audio.toList() }
        val subtitles = sharedDb { media.subtitles.toList() }

        require(video.size in 0..1) { "too many video tracks" }

        val videoTrack = video.singleOrNull()

        when (videoTrack) {
            null -> {
                variants = emptyList()
                videoPipeline = VideoPipeline(object : VideoBackend {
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
                variants = variants(videoTrack)

                val input = Codec[CodecId(videoTrack.codec)]
                val output = Codec[requirements.video]

                val forceSoftwareDecode = videoTrack.codec in requirements.forceSoftwareDecode

                val decodeDevices = Capabilities.getDevicesForDecoding(input)
                val encodeDevices = Capabilities.getDevicesForEncoding(output)

                val transcodeDevice = when {
                    forceSoftwareDecode -> null
                    else -> decodeDevices
                        .intersect(encodeDevices)
                        .filter { device ->
                            Capabilities.selectDecoder(videoTrack, input, device) != null &&
                                    Capabilities.selectEncoder(videoTrack, output, device) != null
                        }
                        .minWithOrNull(compareBy<Device> { device ->
                            Capabilities.selectEncoder(videoTrack, output, device)
                                ?.let { Capabilities.requirementPenalty(videoTrack, it) }
                                ?: Int.MAX_VALUE
                        }.thenComparing(Capabilities::compare))
                }

                videoPipeline = when (transcodeDevice) {
                    null -> {
                        val decodeDevice = when {
                            forceSoftwareDecode -> null
                            else -> decodeDevices
                                .filter { device -> Capabilities.selectDecoder(videoTrack, input, device) != null }
                                .minWithOrNull(Capabilities::compare)
                        }
                        val encodeDevice = encodeDevices
                            .filter { device -> Capabilities.selectEncoder(videoTrack, output, device) != null }
                            .minWithOrNull(compareBy<Device> { device ->
                                Capabilities.selectEncoder(videoTrack, output, device)
                                    ?.let { Capabilities.requirementPenalty(videoTrack, it) }
                                    ?: Int.MAX_VALUE
                            }.thenComparing(Capabilities::compare))

                        val decodeBackend = createVideoBackend(videoTrack, decodeDevice, input, output)
                        val encodeBackend = when {
                            decodeDevice == encodeDevice -> decodeBackend
                            else -> createVideoBackend(videoTrack, encodeDevice, input, output)
                        }

                        val splitScaleBackend = when {
                            encodeDevice == null -> decodeBackend
                            else -> encodeBackend
                        }

                        VideoPipeline(
                            decodeBackend,
                            splitScaleBackend,
                            splitScaleBackend,
                            encodeBackend,
                        )
                    }

                    else -> {
                        val backend = createVideoBackend(videoTrack, transcodeDevice, input, output)

                        VideoPipeline(backend)
                    }
                }
            }
        }

        val audioPipelines = audio.associate { track ->
            track.index to localDb {
                val input = Codec[CodecId(track.codec)]
                val output = Codec[requirements.audio]

                val forceSoftwareDecode = track.codec in requirements.forceSoftwareDecode

                val decodeDevices = Capabilities.getDevicesForDecoding(input)
                val encodeDevices = Capabilities.getDevicesForEncoding(output)

                val transcodeDevice = when {
                    forceSoftwareDecode -> null
                    else -> decodeDevices
                        .intersect(encodeDevices)
                        .filter { device ->
                            Capabilities.selectDecoder(track, input, device) != null &&
                                    Capabilities.selectEncoder(track, output, device) != null
                        }
                        .minWithOrNull(compareBy<Device> { device ->
                            Capabilities.selectEncoder(track, output, device)
                                ?.let { Capabilities.requirementPenalty(track, it) }
                                ?: Int.MAX_VALUE
                        }.thenComparing(Capabilities::compare))
                }

                when (transcodeDevice) {
                    null -> {
                        val decodeDevice = when {
                            forceSoftwareDecode -> null
                            else -> decodeDevices
                                .filter { device -> Capabilities.selectDecoder(track, input, device) != null }
                                .minWithOrNull(Capabilities::compare)
                        }
                        val encodeDevice = encodeDevices
                            .filter { device -> Capabilities.selectEncoder(track, output, device) != null }
                            .minWithOrNull(compareBy<Device> { device ->
                                Capabilities.selectEncoder(track, output, device)
                                    ?.let { Capabilities.requirementPenalty(track, it) }
                                    ?: Int.MAX_VALUE
                            }.thenComparing(Capabilities::compare))

                        val decodeBackend = createAudioBackend(track, decodeDevice, input, output)
                        val encodeBackend = when {
                            decodeDevice == encodeDevice -> decodeBackend
                            else -> createAudioBackend(track, encodeDevice, input, output)
                        }

                        AudioPipeline(
                            decodeBackend,
                            encodeBackend,
                        )
                    }

                    else -> {
                        val backend = createAudioBackend(track, transcodeDevice, input, output)

                        AudioPipeline(backend)
                    }
                }
            }
        }

        val subtitlePipelines = subtitles.associate { track ->
            track.index to localDb {
                val input = Codec[CodecId(track.codec)]
                val output = Codec[requirements.subtitle]

                val forceSoftwareDecode = track.codec in requirements.forceSoftwareDecode

                val decodeDevices = Capabilities.getDevicesForDecoding(input)
                val encodeDevices = Capabilities.getDevicesForEncoding(output)

                val transcodeDevice = when {
                    forceSoftwareDecode -> null
                    else -> decodeDevices
                        .intersect(encodeDevices)
                        .filter { device ->
                            Capabilities.selectDecoder(track, input, device) != null &&
                                    Capabilities.selectEncoder(track, output, device) != null
                        }
                        .minWithOrNull(compareBy<Device> { device ->
                            Capabilities.selectEncoder(track, output, device)
                                ?.let { Capabilities.requirementPenalty(track, it) }
                                ?: Int.MAX_VALUE
                        }.thenComparing(Capabilities::compare))
                }

                when (transcodeDevice) {
                    null -> {
                        val decodeDevice = when {
                            forceSoftwareDecode -> null
                            else -> decodeDevices
                                .filter { device -> Capabilities.selectDecoder(track, input, device) != null }
                                .minWithOrNull(Capabilities::compare)
                        }
                        val encodeDevice = encodeDevices
                            .filter { device -> Capabilities.selectEncoder(track, output, device) != null }
                            .minWithOrNull(compareBy<Device> { device ->
                                Capabilities.selectEncoder(track, output, device)
                                    ?.let { Capabilities.requirementPenalty(track, it) }
                                    ?: Int.MAX_VALUE
                            }.thenComparing(Capabilities::compare))

                        val decodeBackend = createSubtitleBackend(track, decodeDevice, input, output)
                        val encodeBackend = when {
                            decodeDevice == encodeDevice -> decodeBackend
                            else -> createSubtitleBackend(track, encodeDevice, input, output)
                        }

                        SubtitlePipeline(
                            decodeBackend,
                            encodeBackend,
                        )
                    }

                    else -> {
                        val backend = createSubtitleBackend(track, transcodeDevice, input, output)

                        SubtitlePipeline(backend)
                    }
                }
            }
        }

        val estimatedSize = estimateSize(
            media,
            videoTrack,
            variants,
        )

        return NewTranscodingTask(
            media,
            path,
            group,
            videoTrack,
            variants,
            ffmpeg,
            requirements.enable,
            requirements.device,
            videoPipeline,
            audioPipelines,
            subtitlePipelines,
            { reserve(media, estimatedSize) },
            { success -> free(media, path, success) },
        )
    }

    fun task(media: Media): TranscodingTask {
        val key = media.id.value
        val now = Clock.System.now()

        val entry = localDb {
            Transcoding
                .find(TranscodingTable.media eq media.id.value)
                .singleOrNull()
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
        val cutoff = Clock.System.now() - 12.hours

        val media = sharedDb {
            MediaTable
                .select(MediaTable.id)
                .map { it[MediaTable.id].value }
                .toSet()
        }

        val entries = localDb {
            Transcoding
                .all()
                .filter { it.media !in media || ((it.state == TranscodingState.FINISHED || it.state == TranscodingState.FAILED) && it.access < cutoff) }
                .toList()
        }

        for (entry in entries) {
            entry.path.deleteRecursively()
            localDb { entry.delete() }
        }
    }
}
