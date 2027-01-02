package dev.scriptor.security

import de.mkammerer.argon2.Argon2
import de.mkammerer.argon2.Argon2Factory
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class Chef(
    pepper: ByteArray?,
) {
    private companion object {
        const val ITERATIONS = 3
        const val MEMORY = 65_536
        const val PARALLELISM = 1
    }

    private val argon2: Argon2 = Argon2Factory.create(
        Argon2Factory.Argon2Types.ARGON2id,
    )

    private val pepper: ByteArray? = pepper?.copyOf()

    private fun prepare(bytes: ByteArray): ByteArray {
        val key = pepper ?: return bytes.copyOf()

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))

        return mac.doFinal(bytes)
    }

    init {
        require(this.pepper == null || this.pepper.size >= 32) {
            "pepper must be at least 32 bytes"
        }
    }

    fun hash(password: String): String {
        val bytes = password.encodeToByteArray()
        val input = prepare(bytes)

        return try {
            argon2.hash(
                ITERATIONS,
                MEMORY,
                PARALLELISM,
                input,
            )
        } finally {
            argon2.wipeArray(bytes)
            argon2.wipeArray(input)
        }
    }

    fun verify(
        password: String,
        hash: String,
    ): Boolean {
        val bytes = password.encodeToByteArray()
        val input = prepare(bytes)

        return try {
            try {
                argon2.verify(hash, input)
            } catch (_: IllegalArgumentException) {
                false
            }
        } finally {
            argon2.wipeArray(bytes)
            argon2.wipeArray(input)
        }
    }
}
