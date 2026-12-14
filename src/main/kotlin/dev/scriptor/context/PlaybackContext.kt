package dev.scriptor.context

import dev.scriptor.model.playback.Playback
import dev.scriptor.model.playback.PlaybackItem
import dev.scriptor.model.playback.PlaybackMediaTable
import dev.scriptor.model.playback.PlaybackTable
import dev.scriptor.model.user.User
import dev.scriptor.server.jvm.annotation.Context
import dev.scriptor.sharedDb
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import java.security.SecureRandom
import java.time.Duration.ofHours
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.time.toKotlinDuration
import kotlin.uuid.Uuid

@Context
class PlaybackContext {

    private val random = SecureRandom()
    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    fun createPlayback(
        userId: Uuid,
        name: String,
        items: List<PlaybackItem>,
    ): String {
        val user = sharedDb { User.findById(userId) }

        val createdAt = Clock.System.now()
        val expiresAt = createdAt + ofHours(24).toKotlinDuration()

        while (true) {
            val bytes = ByteArray(32)
            random.nextBytes(bytes)

            val token = base64.encode(bytes)
            if (!sharedDb { Playback.find { PlaybackTable.token eq token }.empty() })
                continue

            sharedDb {
                val playback = Playback.new {
                    this.token = token
                    this.user = user
                    this.name = name
                    this.createdAt = createdAt
                    this.expiresAt = expiresAt
                }

                PlaybackMediaTable.batchInsert(items) { item ->
                    this[PlaybackMediaTable.playback] = playback.id
                    this[PlaybackMediaTable.media] = item.id
                    this[PlaybackMediaTable.title] = item.title
                }
            }

            return token
        }
    }

    fun getPlayback(token: String): Playback? {
        val instant = Clock.System.now()

        return sharedDb {
            when (val playback = Playback.find { PlaybackTable.token eq token }.singleOrNull()) {
                null -> null

                else if (playback.expiresAt - instant).isNegative() -> {
                    playback.delete()
                    null
                }

                else -> playback
            }
        }
    }

    fun deletePlayback(token: String): Boolean {
        return sharedDb {
            when (val playback = Playback.find { PlaybackTable.token eq token }.singleOrNull()) {
                null -> false
                else -> {
                    playback.delete()
                    true
                }
            }
        }
    }

    fun cleanup() {
        val instant = Clock.System.now()

        sharedDb {
            Playback
                .all()
                .forUpdate()
                .filter { (it.expiresAt - instant).isNegative() }
                .forEach { it.delete() }
        }
    }
}

