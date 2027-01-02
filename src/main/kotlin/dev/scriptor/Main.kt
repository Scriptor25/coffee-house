package dev.scriptor

import dev.scriptor.context.PlaybackContext
import dev.scriptor.model.AuthorizationHeader
import dev.scriptor.model.CookieHeader
import dev.scriptor.model.TranscodingTable
import dev.scriptor.model.ffmpeg.*
import dev.scriptor.model.media.*
import dev.scriptor.model.movie.MovieMediaTable
import dev.scriptor.model.movie.MovieTable
import dev.scriptor.model.other.OtherTable
import dev.scriptor.model.playback.PlaybackMediaTable
import dev.scriptor.model.playback.PlaybackTable
import dev.scriptor.model.show.*
import dev.scriptor.model.user.User
import dev.scriptor.model.user.UserRole
import dev.scriptor.model.user.UserTable
import dev.scriptor.search.SearchIndex
import dev.scriptor.security.Chef
import dev.scriptor.security.Jwt
import dev.scriptor.server.Provider
import dev.scriptor.server.jvm.scan
import dev.scriptor.server.request.Request
import dev.scriptor.server.security.Authenticator
import dev.scriptor.server.security.Principal
import dev.scriptor.server.server
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.notLike
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import java.nio.file.Path
import java.sql.DriverManager
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.io.path.Path
import kotlin.io.path.createParentDirectories
import kotlin.io.path.div
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid

data class HeaderAuthenticator(
    val log: Logger,
    val defaultUsername: String?,
    val defaultPassword: String?,
    val secret: String?,
) : Authenticator {

    override fun authenticate(request: Request): Principal? {
        val authorization = request.headers["authorization"]
        val cookie = request.headers["cookie"]

        val token = when {
            authorization != null -> {
                val (scheme, credentials) = AuthorizationHeader.parse(authorization)

                if (scheme == "Bearer") credentials else null
            }

            cookie != null -> {
                val values = CookieHeader.parse(cookie)

                values["token"]
            }

            else -> null
        } ?: return null

        val jwt: Jwt
        try {
            jwt = Jwt.decode(token)
                ?: return null
        } catch (e: Throwable) {
            log.warning(e.stackTraceToString())
            return null
        }

        if (!jwt.verify(secret)) {
            return null
        }

        val instant = Clock.System.now()

        when (val exp = jwt.payload.exp) {
            null -> Unit
            else -> {
                val delta = exp - instant
                if (delta.isNegative()) {
                    return null
                }
            }
        }

        val id =
            when (val sub = jwt.payload.sub) {
                null -> Uuid.NIL
                else -> Uuid.parse(sub)
            }

        val role = when (id) {
            Uuid.NIL -> UserRole.ADMIN
            else -> {
                val user = sharedDb { User.findById(id) }
                    ?: return null
                user.role
            }
        }

        return Principal(id, setOf(role))
    }
}

fun getEnvironment(): Map<String, String> = System.getenv()

fun main() {
    val provider = Provider()
    scan(provider, "dev.scriptor")

    val env = getEnvironment()

    val host = env["HOST"]
    val port = env["PORT"]?.toInt()

    val data = Path(env["DATA"] ?: "/data")
    val cache = Path(env["CACHE"] ?: "/cache")

    val cacheLimit = env["CACHE_LIMIT"]?.toLimit()

    val defaultUsername = env["USERNAME"]
    val defaultPassword = env["PASSWORD"]

    val pepper = env["PEPPER"]?.encodeToByteArray()

    val jwtSecret = env["JWT_SECRET"]

    val transcodingEnable = env["TRANSCODING"].toBoolean()
    val transcodingDevice = env["TRANSCODING_DEVICE"]

    val targetVideoCodec = env["TARGET_VIDEO_CODEC"]?.lowercase() ?: "h264"
    val targetAudioCodec = env["TARGET_AUDIO_CODEC"]?.lowercase() ?: "aac"
    val targetSubtitleCodec = env["TARGET_SUBTITLE_CODEC"]?.lowercase() ?: "dvb_subtitle"

    val forceSoftwareDecode = env["FORCE_SOFTWARE_DECODE"]?.split(",").orEmpty().toSet()
    val strategy = env["HLS_STRATEGY"]?.let { HlsStrategy.valueOf(it.uppercase()) } ?: HlsStrategy.PARTIAL
    val segmentType = env["HLS_SEGMENT_TYPE"]?.let { HlsSegmentType.valueOf(it.uppercase()) } ?: HlsSegmentType.FMP4

    val ffmpeg = env["FFMPEG"] ?: "ffmpeg"
    val ffprobe = env["FFPROBE"] ?: "ffprobe"

    val tmdbSecret = env["TMDB_SECRET"]

    val locale = env["LOCALE"]

    val sharedDatabaseUrl = env["DATABASE"]

    provider["host"] = host
    provider["port"] = port

    provider["data"] = data
    provider["cache"] = cache

    provider["cache-limit"] = cacheLimit

    provider["username"] = defaultUsername
    provider["password"] = defaultPassword

    val chef = Chef(pepper)

    provider.set(chef)

    provider["jwt-secret"] = jwtSecret

    provider["transcoding-enable"] = transcodingEnable
    provider["transcoding-device"] = transcodingDevice

    provider["target-video-codec"] = targetVideoCodec
    provider["target-audio-codec"] = targetAudioCodec
    provider["target-subtitle-codec"] = targetSubtitleCodec

    provider["force-software-decode"] = forceSoftwareDecode

    provider["ffmpeg"] = ffmpeg
    provider["ffprobe"] = ffprobe

    provider["tmdb-secret"] = tmdbSecret

    provider["locale"] = locale

    val log = getLogger("coffee-house")
    log.level = Level.ALL

    provider.set(log)

    val searchIndexPath = cache / "index"
    val searchIndex = SearchIndex(searchIndexPath)

    provider.set(searchIndex)

    val localDatabasePath = cache / "local.db"
    localDatabasePath.createParentDirectories()

    val localDatabase = Database.connect({
        val connection = DriverManager.getConnection("jdbc:sqlite:$localDatabasePath")
        connection.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
        connection
    })

    val localDatabaseThread = Thread { DatabaseController.local.run(localDatabase) }
    localDatabaseThread.name = "local-database"
    localDatabaseThread.isDaemon = true
    localDatabaseThread.start()

    val sharedDatabase = Database.connect({
        val url = when (sharedDatabaseUrl) {
            null -> {
                val sharedDatabasePath = cache / "shared.db"
                sharedDatabasePath.createParentDirectories()

                "jdbc:sqlite:$sharedDatabasePath"
            }

            else -> sharedDatabaseUrl
        }

        val connection = DriverManager.getConnection(url)
        if (url.startsWith("jdbc:sqlite:")) {
            connection.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
        }
        connection
    })

    val sharedDatabaseThread = Thread { DatabaseController.shared.run(sharedDatabase) }
    sharedDatabaseThread.name = "shared-database"
    sharedDatabaseThread.isDaemon = true
    sharedDatabaseThread.start()

    // TODO: drain database controller queue on shutdown

    localDb {
        SchemaUtils.create(
            DeviceTable,
            DeviceToDeviceTable,
            FormatTable,
            FilterTable,
            CodecTable,
            ImplementationTable,
            ImplementationDeviceTable,
            ImplementationFormatTable,

            TranscodingTable,
        )
    }

    sharedDb {
        SchemaUtils.create(
            MediaTable,
            VideoTrackTable,
            AudioTrackTable,
            SubtitleTrackTable,
            ChapterTable,

            UserTable,

            PlaybackTable,
            PlaybackMediaTable,

            MovieTable,
            MovieMediaTable,

            ShowTable,
            SeasonTable,
            EpisodeTable,
            EpisodeMediaTable,

            ParentGroupTable,
            GroupTable,
            EpisodeGroupTable,

            OtherTable,
        )
    }

    Probe(log, ffmpeg, transcodingDevice)()

    val transcoding = TranscodingManager(
        log,
        ffmpeg,
        cache,
        cacheLimit,
        TranscodingRequirements(
            transcodingEnable,
            transcodingDevice,
            CodecId(targetVideoCodec),
            CodecId(targetAudioCodec),
            CodecId(targetSubtitleCodec),
            forceSoftwareDecode,
            strategy,
            segmentType,
        ),
    )
    provider.set(transcoding)

    val server = server(log, provider) {
        when {
            host == null && port != null -> bind(port)
            host != null && port == null -> bind(host, 0)
            host != null && port != null -> bind(host, port)
            else -> Unit
        }

        authenticator = HeaderAuthenticator(
            log,
            defaultUsername,
            defaultPassword,
            jwtSecret,
        )
    }

    Runtime.getRuntime().addShutdownHook(Thread {
        try {
            server.stop()
            server.close()
            searchIndex.close()
        } catch (e: Throwable) {
            log.warning(e.stackTraceToString())
        }
    })

    // TODO: remove once all passwords are updated
    sharedDb {
        User
            .find(UserTable.hash notLike $$"$argon2id$%")
            .forEach { user ->
                log.info("migrate password of user '${user.name}' (${user.id})")
                user.hash = chef.hash(user.hash)
            }
    }

    server.use { server ->
        scan(server, "dev.scriptor")

        server.register(
            "scan-filesystem",
            Duration.ZERO,
            24L.hours,
        ) {
            context(provider) {
                scanFilesystem(data)
            }
        }

        server.register(
            "cleanup-playbacks",
            Duration.ZERO,
            60L.minutes,
        ) {
            val playbacks: PlaybackContext = provider.get()
                ?: error("missing playback context")
            playbacks.deleteExpiredPlaybacks()
        }

        server.register(
            "cleanup-transcoding",
            Duration.ZERO,
            12L.hours,
        ) {
            val transcodingTasks: TranscodingManager = provider.get()
                ?: error("missing transcoding manager")
            transcodingTasks.deleteExpiredTranscodingTasks()
        }

        server.start()
    }
}

context(provider: Provider)
fun scanFilesystem(root: Path) {
    val log: Logger = provider.get()
        ?: error("missing log")
    val searchIndex: SearchIndex = provider.get()
        ?: error("missing search index")

    log.info("walk file tree")

    val nodes = walkFileTree(log, root)
    val paths = nodes.paths

    log.info("found ${paths.size} files (${nodes.movies.size} movies, ${nodes.shows.size} shows, ${nodes.others.size} others)")

    sharedDb {
        val entries = Media.find(MediaTable.path notInList paths)

        for (entry in entries) {
            entry.delete()
        }
    }

    context(provider) {
        getFileMetadata(paths)
        getTmdbMetadata(nodes)
    }

    log.info("rebuild search index")

    searchIndex.rebuild()

    log.info("search index done")
}
