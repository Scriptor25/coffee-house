package dev.scriptor.encoder.video

import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName
import dev.scriptor.transcode.Profile

sealed interface AmdVideoEncoder : VideoEncoder {

    companion object {
        fun find(id: ImplementationName): AmdVideoEncoder? =
            when (id) {
                AV1.id -> AV1
                H264.id -> H264
                HEVC.id -> HEVC

                else -> null
            }
    }

    override fun invoke(
        index: Int,
        profile: Profile,
        bitrate: Long,
    ): List<String> =
        listOf(
            "-quality:$index", quality(profile),
            "-rc:$index", "vbr_peak",
            "-b:$index", bitrate.toString(),
            "-maxrate:$index", bitrate.toString(),
            "-bufsize:$index", (bitrate * 2).toString(),
        )

    fun quality(profile: Profile): String

    data object AV1 : AmdVideoEncoder {

        override val id = ImplementationName("av1_amf")
        override val codec = CodecId("av1")

        override fun quality(profile: Profile): String =
            when (profile) {
                Profile.ARCHIVAL -> "high_quality"
                Profile.HIGH -> "quality"
                Profile.MEDIUM -> "balanced"
                Profile.LOW -> "speed"
                Profile.POTATO -> "speed"
            }
    }

    data object H264 : AmdVideoEncoder {

        override val id = ImplementationName("h264_amf")
        override val codec = CodecId("h264")

        override fun quality(profile: Profile): String =
            when (profile) {
                Profile.ARCHIVAL -> "quality"
                Profile.HIGH -> "quality"
                Profile.MEDIUM -> "balanced"
                Profile.LOW -> "speed"
                Profile.POTATO -> "speed"
            }
    }

    data object HEVC : AmdVideoEncoder {

        override val id = ImplementationName("hevc_amf")
        override val codec = CodecId("hevc")

        override fun quality(profile: Profile): String =
            when (profile) {
                Profile.ARCHIVAL -> "quality"
                Profile.HIGH -> "quality"
                Profile.MEDIUM -> "balanced"
                Profile.LOW -> "speed"
                Profile.POTATO -> "speed"
            }
    }
}
