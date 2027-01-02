package dev.scriptor.security

class Chef(
    private val pepper: ByteArray?,
) {
    fun hash(password: String): String {
        TODO("hash")
    }

    fun verify(
        password: String,
        hash: String,
    ): Boolean {
        TODO("verify")
    }
}
