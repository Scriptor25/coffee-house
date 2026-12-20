package dev.scriptor

sealed interface StorageLimit {

    val value: Long

    data class Bytes(val b: Long) : StorageLimit {
        override val value = b
        override fun toString(): String = "${b}B"
    }

    data class KiloBytes(val kb: Long) : StorageLimit {
        override val value = kb * 1000L
        override fun toString(): String = "${kb}KB"
    }

    data class MegaBytes(val mb: Long) : StorageLimit {
        override val value = mb * 1000L * 1000L
        override fun toString(): String = "${mb}MB"
    }

    data class GigaBytes(val gb: Long) : StorageLimit {
        override val value = gb * 1000L * 1000L * 1000L
        override fun toString(): String = "${gb}GB"
    }

    data class TeraBytes(val tb: Long) : StorageLimit {
        override val value = tb * 1000L * 1000L * 1000L * 1000L
        override fun toString(): String = "${tb}TB"
    }

    data class KiBiBytes(val kib: Long) : StorageLimit {
        override val value = kib * 1024L
        override fun toString(): String = "${kib}KiB"
    }

    data class MeBiBytes(val mib: Long) : StorageLimit {
        override val value = mib * 1024L * 1024L
        override fun toString(): String = "${mib}MiB"
    }

    data class GiBiBytes(val gib: Long) : StorageLimit {
        override val value = gib * 1024L * 1024L * 1024L
        override fun toString(): String = "${gib}GiB"
    }

    data class TeBiBytes(val tib: Long) : StorageLimit {
        override val value = tib * 1024L * 1024L * 1024L * 1024L
        override fun toString(): String = "${tib}TiB"
    }
}

fun String.toLimit(): StorageLimit = when {
    endsWith("TiB") -> StorageLimit.TeBiBytes(substring(0, length - 3).toLong())
    endsWith("GiB") -> StorageLimit.GiBiBytes(substring(0, length - 3).toLong())
    endsWith("MiB") -> StorageLimit.MeBiBytes(substring(0, length - 3).toLong())
    endsWith("KiB") -> StorageLimit.KiBiBytes(substring(0, length - 3).toLong())
    endsWith("TB") -> StorageLimit.TeraBytes(substring(0, length - 2).toLong())
    endsWith("GB") -> StorageLimit.GigaBytes(substring(0, length - 2).toLong())
    endsWith("MB") -> StorageLimit.MegaBytes(substring(0, length - 2).toLong())
    endsWith("KB") -> StorageLimit.KiloBytes(substring(0, length - 2).toLong())
    endsWith("B") -> StorageLimit.Bytes(substring(0, length - 1).toLong())
    else -> error("invalid unit for storage limit '$this'")
}
