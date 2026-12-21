package dev.scriptor.encoder.video

import dev.scriptor.Profile
import dev.scriptor.model.ffmpeg.CodecId
import dev.scriptor.model.ffmpeg.ImplementationName

sealed interface VulkanVideoEncoder : VideoEncoder {

    companion object {
        fun find(id: ImplementationName): VulkanVideoEncoder? = when (id) {
            AV1.id -> AV1
            H264.id -> H264
            HEVC.id -> HEVC

            else -> null
        }
    }

    data object AV1 : VulkanVideoEncoder {

        override val id = ImplementationName("av1_vulkan")
        override val codec = CodecId("av1")

        override fun invoke(
            index: Int,
            profile: Profile,
            bitrate: Long,
        ): List<String> = listOf(
            "-qp:v:$index", qp(profile).toString(),
            "-b:v:$index", bitrate.toString(),
            "-maxrate:v:$index", bitrate.toString(),
            "-bufsize:v:$index", (bitrate * 2).toString(),
        )

        private fun qp(profile: Profile): Int = when (profile) {
            Profile.ARCHIVAL -> 18
            Profile.HIGH -> 25
            Profile.MEDIUM -> 30
            Profile.LOW -> 35
            Profile.POTATO -> 40
        }
    }

    data object H264 : VulkanVideoEncoder {

        override val id = ImplementationName("h264_vulkan")
        override val codec = CodecId("h264")

        override fun invoke(
            index: Int,
            profile: Profile,
            bitrate: Long,
        ): List<String> = listOf(
            "-qp:v:$index", qp(profile).toString(),
            "-b:v:$index", bitrate.toString(),
            "-maxrate:v:$index", bitrate.toString(),
            "-bufsize:v:$index", (bitrate * 2).toString(),
        )

        private fun qp(profile: Profile): Int = when (profile) {
            Profile.ARCHIVAL -> 18
            Profile.HIGH -> 20
            Profile.MEDIUM -> 22
            Profile.LOW -> 24
            Profile.POTATO -> 26
        }
    }

    data object HEVC : VulkanVideoEncoder {

        override val id = ImplementationName("hevc_vulkan")
        override val codec = CodecId("hevc")

        override fun invoke(
            index: Int,
            profile: Profile,
            bitrate: Long,
        ): List<String> = listOf(
            "-qp:v:$index", qp(profile).toString(),
            "-b:v:$index", bitrate.toString(),
            "-maxrate:v:$index", bitrate.toString(),
            "-bufsize:v:$index", (bitrate * 2).toString(),
        )

        private fun qp(profile: Profile): Int = when (profile) {
            Profile.ARCHIVAL -> 24
            Profile.HIGH -> 26
            Profile.MEDIUM -> 28
            Profile.LOW -> 30
            Profile.POTATO -> 32
        }
    }
}
