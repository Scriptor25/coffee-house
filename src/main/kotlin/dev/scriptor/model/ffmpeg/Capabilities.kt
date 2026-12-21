package dev.scriptor.model.ffmpeg

import dev.scriptor.model.media.AudioTrack
import dev.scriptor.model.media.SubtitleTrack
import dev.scriptor.model.media.VideoTrack
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq

data object Capabilities {

    fun getSoftwareDecoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.DECODE)
                        and (ImplementationTable.kind eq ImplementationKind.SOFTWARE)
            )
            .toList()
    }

    fun getSoftwareEncoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.ENCODE)
                        and (ImplementationTable.kind eq ImplementationKind.SOFTWARE)
            )
            .toList()
    }

    fun getHybridDecoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.DECODE)
                        and (ImplementationTable.kind eq ImplementationKind.HYBRID)
            )
            .toList()
    }

    fun getHybridEncoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.ENCODE)
                        and (ImplementationTable.kind eq ImplementationKind.HYBRID)
            )
            .toList()
    }

    fun getHardwareDecoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.DECODE)
                        and (ImplementationTable.kind eq ImplementationKind.HARDWARE)
            )
            .toList()
    }

    fun getHardwareEncoders(): List<Implementation> {
        return Implementation
            .find(
                (ImplementationTable.direction eq ImplementationDirection.ENCODE)
                        and (ImplementationTable.kind eq ImplementationKind.HARDWARE)
            )
            .toList()
    }

    fun getDeviceDecoders(device: Device): List<Implementation> {
        return device.implementations
            .filter { it.direction == ImplementationDirection.DECODE }
    }

    fun getDeviceEncoders(device: Device): List<Implementation> {
        return device.implementations
            .filter { it.direction == ImplementationDirection.ENCODE }
    }

    fun getCodecDecoders(codec: Codec): List<Implementation> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.DECODE }
    }

    fun getCodecEncoders(codec: Codec): List<Implementation> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.ENCODE }
    }

    fun getDeviceToDevice(src: Device, dst: Device): DeviceToDevice? {
        return DeviceToDevice
            .find((DeviceToDeviceTable.src eq src.id) and (DeviceToDeviceTable.dst eq dst.id))
            .firstOrNull()
    }

    fun getDevicesForDecoding(codec: Codec): Set<Device> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.DECODE }
            .flatMap { it.devices }
            .toSet()
    }

    fun getDevicesForEncoding(codec: Codec): Set<Device> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.ENCODE }
            .flatMap { it.devices }
            .toSet()
    }

    fun getDecoders(codec: Codec, device: Device?): Set<Implementation> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.DECODE }
            .filter {
                when (device) {
                    null -> it.kind == ImplementationKind.SOFTWARE
                    else -> device in it.devices
                }
            }
            .toSet()
    }

    fun getEncoders(codec: Codec, device: Device?): Set<Implementation> {
        return codec.implementations
            .filter { it.direction == ImplementationDirection.ENCODE }
            .filter {
                when (device) {
                    null -> it.kind == ImplementationKind.SOFTWARE
                    else -> device in it.devices
                }
            }
            .toSet()
    }

    fun compare(a: Device, b: Device): Int {
        val a = DeviceBackend.find(a.id.value) ?: return -1
        val b = DeviceBackend.find(b.id.value) ?: return 1

        return a.priority - b.priority
    }

    private fun sampleRatePenalty(
        source: Long?,
        supported: Set<Long>,
    ): Int = when {
        source == null || source in supported -> 0
        supported.isEmpty() -> 1
        else -> 2
    }

    private fun sampleFormatPenalty(
        source: String?,
        supported: Set<String>,
    ): Int = when {
        source == null || source in supported -> 0
        supported.isEmpty() -> 1
        else -> 2
    }

    private fun channelLayoutPenalty(
        source: String?,
        supported: Set<String>,
    ): Int = when {
        source == null || source in supported -> 0
        supported.isEmpty() -> 1
        else -> 2
    }

    fun requirementPenalty(
        track: VideoTrack,
        implementation: Implementation,
    ): Int {
        return 0
    }

    fun requirementPenalty(
        track: AudioTrack,
        implementation: Implementation,
    ): Int {
        return sampleRatePenalty(track.sampleRate, implementation.supportedSampleRates) +
                sampleFormatPenalty(track.sampleFormat, implementation.supportedSampleFormats) +
                channelLayoutPenalty(track.channelLayout, implementation.supportedChannelLayouts)
    }

    fun requirementPenalty(
        track: SubtitleTrack,
        implementation: Implementation,
    ): Int {
        return 0
    }

    private fun implementationPenalty(implementation: Implementation): Int {
        var penalty = 0

        if (implementation.experimental)
            penalty += 100

        if (implementation.kind == ImplementationKind.HYBRID)
            penalty += 10

        return penalty
    }

    fun selectDecoder(track: VideoTrack, codec: Codec, device: Device?): Implementation? {
        val decoders = getDecoders(codec, device)

        return decoders.minWithOrNull(compareBy(::implementationPenalty))
    }

    fun selectEncoder(track: VideoTrack, codec: Codec, device: Device?): Implementation? {
        val encoders = getEncoders(codec, device)

        return encoders.minWithOrNull(compareBy(::implementationPenalty))
    }

    fun selectDecoder(track: AudioTrack, codec: Codec, device: Device?): Implementation? {
        val decoders = getDecoders(codec, device)

        return decoders.minWithOrNull(compareBy(::implementationPenalty))
    }

    fun selectEncoder(track: AudioTrack, codec: Codec, device: Device?): Implementation? {
        val encoders = getEncoders(codec, device)

        return encoders.minWithOrNull(
            compareBy<Implementation> { requirementPenalty(track, it) }
                .thenBy(::implementationPenalty)
        )
    }

    fun selectDecoder(track: SubtitleTrack, codec: Codec, device: Device?): Implementation? {
        val decoders = getDecoders(codec, device)

        return decoders.minWithOrNull(compareBy(::implementationPenalty))
    }

    fun selectEncoder(track: SubtitleTrack, codec: Codec, device: Device?): Implementation? {
        val encoders = getEncoders(codec, device)

        return encoders.minWithOrNull(compareBy(::implementationPenalty))
    }
}
