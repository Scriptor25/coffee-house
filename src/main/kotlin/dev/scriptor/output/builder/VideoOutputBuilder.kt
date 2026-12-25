package dev.scriptor.output.builder

import dev.scriptor.encoding.VideoEncoding
import dev.scriptor.model.media.VideoTrack
import dev.scriptor.output.Output
import dev.scriptor.transcode.Profile
import dev.scriptor.transcode.Variant

class VideoOutputBuilder(
    private val metadata: VideoTrack,
    private val source: Int,
    private val attachedPic: Boolean,
) {
    private val outputs = mutableListOf<Output.Video>()

    fun copy(name: String = "original") {
        outputs += Output.Video(
            name,
            source,
            attachedPic,
            VideoEncoding.Copy,
            false,
            metadata.width,
            metadata.height,
        )
    }

    fun transcode(
        name: String = "original",
        profile: Profile = Profile.ARCHIVAL,
        bitrate: Long = metadata.bitRate ?: Variant.Original.BITRATE,
    ) {
        outputs += Output.Video(
            name,
            source,
            attachedPic,
            VideoEncoding.Transcode(
                profile,
                bitrate,
            ),
            false,
            metadata.width,
            metadata.height,
        )
    }

    fun copy(
        name: String,
        width: Int,
        height: Int,
    ) {
        outputs += Output.Video(
            name,
            source,
            attachedPic,
            VideoEncoding.Copy,
            true,
            width,
            height,
        )
    }

    fun transcode(
        name: String,
        profile: Profile,
        bitrate: Long,
        width: Int,
        height: Int,
    ) {
        outputs += Output.Video(
            name,
            source,
            attachedPic,
            VideoEncoding.Transcode(
                profile,
                bitrate,
            ),
            true,
            width,
            height,
        )
    }

    fun build(): List<Output.Video> =
        outputs.toList()
}
