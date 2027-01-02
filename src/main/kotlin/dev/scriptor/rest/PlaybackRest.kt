package dev.scriptor.rest

import dev.scriptor.JsonArrayNode
import dev.scriptor.TranscodingManager
import dev.scriptor.context.PlaybackContext
import dev.scriptor.context.UserContext
import dev.scriptor.hls.HlsPlaylist
import dev.scriptor.hls.HlsPlaylistEntry
import dev.scriptor.hls.serialize
import dev.scriptor.jsonOf
import dev.scriptor.model.CreatePlaybackBody
import dev.scriptor.model.RangeHeader
import dev.scriptor.model.media.Chapter
import dev.scriptor.model.media.Media
import dev.scriptor.server.NotFoundSignal
import dev.scriptor.server.ParameterList
import dev.scriptor.server.RangeNotSatisfiableSignal
import dev.scriptor.server.RangeReadableByteChannel
import dev.scriptor.server.jvm.annotation.*
import dev.scriptor.server.result.ChannelResult
import dev.scriptor.server.result.Result
import dev.scriptor.server.security.Principal
import dev.scriptor.sharedDb
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.util.logging.Logger
import kotlin.uuid.Uuid

@Controller("/resource/playback")
class PlaybackRest {

    context(playbacks: PlaybackContext)
    private fun item(
        id: Uuid,
        index: Int,
    ): Media {
        val playback = playbacks.getPlayback(id)

        val media = sharedDb { playback.media.toList() }
        if (index !in media.indices)
            throw NotFoundSignal()

        return media[index]
    }

    private fun stream(
        range: RangeHeader?,
        path: Path,
        type: String,
    ): Result {
        val channel = FileChannel.open(path)

        if (range == null) {
            return ChannelResult(value = channel)
        }

        val total = channel.size()

        val begin = range.begin
        val end = range.end ?: minOf(begin + 2L * 1024L * 1024L, total - 1L)

        val headers = ParameterList()

        if (begin < 0 || end < 0 || begin >= total || end >= total || begin > end) {
            headers["content-range"] = "bytes */$total"

            throw RangeNotSatisfiableSignal(headers)
        }

        headers["content-type"] = type
        headers["content-length"] = (end + 1L - begin).toString()
        headers["content-range"] = "bytes $begin-$end/$total"

        return ChannelResult(
            206,
            "Partial Content",
            headers = headers,
            value = RangeReadableByteChannel(channel, begin..end),
        )
    }

    @RequireAuth
    @Post("/", "application/json", "text/plain")
    context(
        _: Principal,
        _: UserContext,
        playbacks: PlaybackContext,
    )
    fun createPlayback(@Body body: CreatePlaybackBody): Uuid =
        playbacks.createPlayback(
            body.name,
            body.items,
        )

    @Get("/[id]/playlist.m3u8", "application/x-mpegurl")
    context(playbacks: PlaybackContext)
    fun getPlaylist(
        @PathParameter id: Uuid,
        @QueryParameter direct: Boolean = false,
    ): String {
        val playback = playbacks.getPlayback(id)

        val items = sharedDb {
            playback.items.mapNotNull {
                when (val value = Media.findById(it.id)) {
                    null -> null
                    else -> value to (it.title ?: value.title)
                }
            }
        }

        return HlsPlaylist(
            buildList {
                this += HlsPlaylistEntry(
                    name = HlsPlaylistEntry.EXT_M3U,
                )
                this += HlsPlaylistEntry(
                    name = HlsPlaylistEntry.Name("PLAYLIST"),
                    attributes = listOf(
                        null to playback.name,
                    ),
                )
                for ((index, item) in items.withIndex()) {
                    this += HlsPlaylistEntry(
                        name = HlsPlaylistEntry.EXT_INF,
                        attributes = listOf(
                            null to "${item.first.duration}",
                            null to item.second,
                        ),
                        value = when {
                            direct -> "$index"
                            else -> "$index/master.m3u8"
                        }
                    )
                }
            },
        ).serialize()
    }

    @Get("/[id]/[index]")
    context(_: PlaybackContext)
    fun getStream(
        @PathParameter id: Uuid,
        @PathParameter index: Int,
        @Header range: RangeHeader? = null,
    ): Result {
        val item = item(id, index)

        return stream(
            range,
            item.path,
            item.type,
        )
    }

    @Get("/[id]/[index]/master.m3u8", "application/vnd.apple.mpegurl")
    context(
        _: Logger,
        _: PlaybackContext,
        transcoding: TranscodingManager,
    )
    fun getMaster(
        @PathParameter id: Uuid,
        @PathParameter index: Int,
    ): String {
        val item = item(id, index)

        val task = transcoding.task(item)
        val playlist = task.master()
            ?: throw NotFoundSignal()

        val extended = HlsPlaylist(
            playlist.entries + HlsPlaylistEntry(
                name = HlsPlaylistEntry.EXT_X_SESSION_DATA,
                attributes = listOf(
                    "DATA-ID" to "\"com.apple.hls.chapters\"",
                    "URI" to "\"chapters.json\"",
                ),
            ),
        )

        return extended.serialize()
    }

    @Get("/[id]/[index]/[name]/index.m3u8", "application/vnd.apple.mpegurl")
    context(
        _: Logger,
        _: PlaybackContext,
        transcoding: TranscodingManager,
    )
    fun getIndex(
        @PathParameter id: Uuid,
        @PathParameter index: Int,
        @PathParameter name: String,
    ): String {
        val item = item(id, index)

        val task = transcoding.task(item)
        val playlist = task.index(name)
            ?: throw NotFoundSignal()

        return playlist.serialize()
    }

    @Get("/[id]/[index]/[name]/[segment].[extension]")
    context(
        _: Logger,
        _: PlaybackContext,
        transcoding: TranscodingManager,
    )
    fun getSegment(
        @PathParameter id: Uuid,
        @PathParameter index: Int,
        @PathParameter name: String,
        @PathParameter segment: String,
        @PathParameter extension: String,
        @Header range: RangeHeader? = null,
    ): Result {
        val item = item(id, index)

        val task = transcoding.task(item)
        val path = task.segment(name, segment, extension)
            ?: throw NotFoundSignal()

        val type = when (extension) {
            "mp4" -> "video/mp4"
            "ts" -> "video/mp2t"
            else -> error("dead code")
        }

        return stream(
            range,
            path,
            type,
        )
    }

    @Get("/[id]/[index]/chapters.json", "application/json")
    context(_: PlaybackContext)
    fun getChapters(
        @PathParameter id: Uuid,
        @PathParameter index: Int,
    ): JsonArrayNode {
        val item = item(id, index)

        val chapters = sharedDb { item.chapters.toList() }

        return jsonOf(
            *chapters
                .sortedBy(Chapter::index)
                .mapIndexed { index, chapter ->
                    jsonOf(
                        "chapter" to jsonOf(chapter.index + 1),
                        "start-time" to jsonOf(chapter.start),
                        "duration" to jsonOf(chapter.end - chapter.start),
                        "titles" to jsonOf(
                            jsonOf(
                                "language" to jsonOf(chapter.language ?: "und"),
                                "title" to jsonOf(chapter.title ?: "Chapter $index"),
                            ),
                        ),
                    )
                }
                .toTypedArray()
        )
    }
}

