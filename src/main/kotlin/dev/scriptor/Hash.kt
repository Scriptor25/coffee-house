package dev.scriptor

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.*

class HashBuilder {

    private val digest = MessageDigest.getInstance("SHA-256")

    fun add(bytes: ByteArray?) {
        digest.update(ByteBuffer.allocate(4).putInt(bytes?.size ?: -1).array())
        if (bytes != null)
            digest.update(bytes)
    }

    fun add(value: String?) {
        add(value?.toByteArray(Charsets.UTF_8))
    }

    fun add(value: Any?) {
        add(value?.toString())
    }

    fun build(): String {
        return HexFormat.of().formatHex(digest.digest())
    }
}

fun hash(block: HashBuilder.() -> Unit): String {
    return HashBuilder().apply(block).build()
}
