package dev.scriptor.hls

data class HlsPlaylistEntry(
    val name: Name,
    val attributes: List<Pair<String?, String?>>? = null,
    val value: String? = null,
) {
    companion object {
        val EXT_M3U = Name("EXTM3U")
        val EXT_INF = Name("EXTINF")
        val EXT_X_START = Name("EXT-X-START")
        val EXT_X_INDEPENDENT_SEGMENTS = Name("EXT-X-INDEPENDENT-SEGMENTS")
        val EXT_X_PLAYLIST_TYPE = Name("EXT-X-PLAYLIST-TYPE")
        val EXT_X_TARGET_DURATION = Name("EXT-X-TARGETDURATION")
        val EXT_X_VERSION = Name("EXT-X-VERSION")
        val EXT_X_MEDIA_SEQUENCE = Name("EXT-X-MEDIA-SEQUENCE")
        val EXT_X_MEDIA = Name("EXT-X-MEDIA")
        val EXT_X_STREAM_INF = Name("EXT-X-STREAM-INF")
        val EXT_X_BYTE_RANGE = Name("EXT-X-BYTERANGE")
        val EXT_X_DISCONTINUITY = Name("EXT-X-DISCONTINUITY")
        val EXT_X_DISCONTINUITY_SEQUENCE = Name("EXT-X-DISCONTINUITY-SEQUENCE")
        val EXT_X_GAP = Name("EXT-X-GAP")
        val EXT_X_KEY = Name("EXT-X-KEY")
        val EXT_X_MAP = Name("EXT-X-MAP")
        val EXT_X_PROGRAM_DATE_TIME = Name("EXT-X-PROGRAM-DATE-TIME")
        val EXT_X_DATE_RANGE = Name("EXT-X-DATERANGE")
        val EXT_X_I_FRAMES_ONLY = Name("EXT-X-I-FRAMES-ONLY")
        val EXT_X_SESSION_DATA = Name("EXT-X-SESSION-DATA")
        val EXT_X_SESSION_KEY = Name("EXT-X-SESSION-KEY")
        val EXT_X_END_LIST = Name("EXT-X-ENDLIST")
    }

    @JvmInline
    value class Name(val value: String)
}

fun HlsPlaylistEntry.serialize(): String = buildString {
    append('#')
    append(name.value)

    if (attributes != null) {
        append(':')

        var first = true
        for ((key, value) in attributes) {
            when {
                first -> first = false
                else -> append(',')
            }

            if (key != null) {
                append(key)
                append('=')
            }
            if (value != null) {
                append(value)
            }
        }
    }

    if (value != null) {
        appendLine()
        append(value)
    }
}
