package dev.scriptor.transcode

sealed interface Variant {

    val name: String

    data object Original : Variant {
        override val name: String = "original"

        const val BITRATE = 24_000_000L
    }

    data class Scale(
        override val name: String,

        val width: Int,
        val height: Int,
        val bitrate: Long,
        val profile: Profile,
    ) : Variant
}
