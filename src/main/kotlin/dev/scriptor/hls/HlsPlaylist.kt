package dev.scriptor.hls

data class HlsPlaylist(
    val entries: List<HlsPlaylistEntry>,
) {
    companion object

    fun find(name: HlsPlaylistEntry.Name): HlsPlaylistEntry? {
        return entries.find { it.name == name }
    }

    fun filter(name: HlsPlaylistEntry.Name): List<HlsPlaylistEntry> {
        return entries.filter { it.name == name }
    }
}

private data class PendingEntry(
    val name: HlsPlaylistEntry.Name,
    val attributes: List<Pair<String?, String?>>? = null,
)

private enum class State {
    NON,
    KEY,
    VAL,
}

fun HlsPlaylist.Companion.deserialize(text: String): HlsPlaylist {
    val lines = text
        .lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toList()

    require(lines.firstOrNull() == "#EXTM3U")

    val entries = mutableListOf<HlsPlaylistEntry>()
    var pending: PendingEntry? = null

    for (line in lines) {
        when {
            line.startsWith("#") -> {
                if (pending != null) {
                    entries += HlsPlaylistEntry(
                        pending.name,
                        pending.attributes,
                    )
                    pending = null
                }

                val colon = line.indexOf(':')
                pending = when {
                    colon < 0 -> {
                        val name = HlsPlaylistEntry.Name(line.substring(1))

                        PendingEntry(name)
                    }

                    else -> {
                        val name = HlsPlaylistEntry.Name(line.substring(1, colon))
                        val text = line.substring(colon + 1)

                        val attributes = mutableListOf<Pair<String?, String?>>()

                        var key = ""
                        var value = ""
                        var escape = false
                        var state = State.NON

                        for (c in text) {
                            when (state) {
                                State.NON -> when (c) {
                                    ',' -> {
                                        attributes += null to null
                                    }

                                    else -> {
                                        state = State.KEY
                                        key = "$c"
                                    }
                                }

                                State.KEY -> when (c) {
                                    ',' -> {
                                        state = State.NON
                                        attributes += null to key
                                    }

                                    '=' -> {
                                        state = State.VAL
                                        value = ""
                                        escape = false
                                    }

                                    else -> {
                                        key += c
                                    }
                                }

                                State.VAL -> when {
                                    escape -> when (c) {
                                        '"' -> {
                                            value += c
                                            escape = false
                                        }

                                        else -> {
                                            value += c
                                        }
                                    }

                                    else -> when (c) {
                                        ',' -> {
                                            state = State.NON
                                            attributes += key to value
                                        }

                                        '"' -> {
                                            value += c
                                            escape = true
                                        }

                                        else -> {
                                            value += c
                                        }
                                    }
                                }
                            }
                        }

                        attributes += when (state) {
                            State.NON -> null to null
                            State.KEY -> null to key
                            State.VAL -> when {
                                escape -> error("unescaped string")
                                else -> key to value
                            }
                        }

                        PendingEntry(name, attributes)
                    }
                }
            }

            pending != null -> {
                entries += HlsPlaylistEntry(
                    pending.name,
                    pending.attributes,
                    line,
                )
                pending = null
            }

            else -> error("invalid line '$line'")
        }
    }

    if (pending != null) {
        entries += HlsPlaylistEntry(
            pending.name,
            pending.attributes,
        )
        pending = null
    }

    return HlsPlaylist(entries.toList())
}

fun HlsPlaylist.serialize(): String = buildString {
    for (entry in entries) {
        appendLine(entry.serialize())
    }
}
